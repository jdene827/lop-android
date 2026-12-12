#!/usr/bin/env python3
"""AI Coder — 이슈 내용대로 `android/` 아래 코드를 고쳐 파일로 저장합니다. (LOP, Gemini → 보조 AI 폴백)

.github/workflows/ai-coder.yml 의 'AI 호출 및 코드 수정' 단계에서 실행됩니다.
(예전에는 워크플로 안에 파이썬이 인라인으로 들어 있었는데, 보조 AI 폴백을 넣으면서
 이 파일로 옮겼습니다. 워크플로는 `python3 scripts/ai_coder.py` 만 부릅니다.)

입력:
  - /tmp/issue_title.txt, /tmp/issue_body.txt, /tmp/comment_body.txt (워크플로가 작성)
  - GEMINI_API_KEY, GEMINI_MODELS, ISSUE_NUMBER 환경변수
  - 보조 AI(선택): OPENROUTER_API_KEY / GROQ_API_KEY / NVIDIA_API_KEY /
    AI_FALLBACK_BASE_URL+AI_FALLBACK_API_KEY. 있으면 Gemini 가 막혔을 때 자동 전환합니다.
    GitHub Models 추론 API 는 2026-07-30 종료되어 쓰지 않습니다.
출력:
  - 변경된 파일들 (작업 폴더에 직접 기록)
  - /tmp/ai_summary.txt (PR 본문에 쓸 요약), /tmp/ai_model.txt (사용한 모델 이름)
"""
import json
import os
import subprocess
import sys
import time
import urllib.error
import urllib.request

GEMINI_API_KEY = os.environ.get("GEMINI_API_KEY", "").strip()


def log(message):
    print(message, flush=True)


def read(path):
    if not os.path.exists(path):
        return ""
    with open(path, "r", encoding="utf-8") as f:
        return f.read().strip()


issue_number = os.environ.get("ISSUE_NUMBER", "")
title = read("/tmp/issue_title.txt")
body = read("/tmp/issue_body.txt")
comment = read("/tmp/comment_body.txt")
hint = "\n".join([title, body, comment])

all_files = subprocess.check_output(
    ["git", "ls-files", "android/app/src", "android/README.md"], text=True
).splitlines()
file_list = "\n".join(all_files[:200])


def collect_sources():
    """프롬프트에 넣을 파일 본문 — 원래 규칙(앞 15개, 30KB 미만) 그대로."""
    picked = {}
    for path in all_files[:15]:
        if path.endswith((".kt", ".kts", ".xml", ".md")):
            try:
                if os.path.getsize(path) >= 30000:
                    continue
            except OSError:
                continue
            with open(path, "r", encoding="utf-8", errors="replace") as f:
                picked[path] = f.read()
    return picked


sources = collect_sources()


def build_prompt(sample_files):
    return f"""You are an Android coding assistant working on repository jdene827/lop-android.
Read the issue below and return ONLY valid JSON with files to create or update inside `android/`.
Never touch `.github/`, `gradle.properties`, `google-services.json`, or any keystore/secrets.

Issue #{issue_number}: {title}
Body:
{body}
Extra command:
{comment}

Repository files under android/app/src:
{file_list}

Sample file contents:
{json.dumps(sample_files, ensure_ascii=False)}

Return JSON strictly in this schema:
{{
  "summary": "short Korean summary of changes",
  "files": [
    {{"path": "android/...", "content": "full updated file content"}}
  ]
}}"""


prompt = build_prompt(sources)


# --------------------------------------------------------------------------- Gemini


def call_gemini(model):
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
    payload = json.dumps({
        "contents": [{"parts": [{"text": prompt}]}],
        "generationConfig": {"responseMimeType": "application/json", "temperature": 0.2, "maxOutputTokens": 65536},
    }).encode("utf-8")
    req = urllib.request.Request(
        url, data=payload,
        headers={"Content-Type": "application/json", "x-goog-api-key": GEMINI_API_KEY},
    )
    with urllib.request.urlopen(req, timeout=180) as resp:
        return json.loads(resp.read().decode("utf-8"))


def parse_answer(raw):
    """모델이 돌려준 JSON 을 읽습니다. 코드 펜스나 앞뒤 설명이 붙어도 읽어 봅니다."""
    text = raw.strip()
    if text.startswith("```"):
        text = text.split("\n", 1)[1] if "\n" in text else text
        if text.rstrip().endswith("```"):
            text = text.rstrip()[:-3]
    candidates = [text]
    start, end = text.find("{"), text.rfind("}")
    if start >= 0 and end > start:
        candidates.append(text[start:end + 1])
    last_err = None
    for candidate in candidates:
        try:
            return json.loads(candidate, strict=False)
        except json.JSONDecodeError as err:
            last_err = err
    raise last_err


def ask_gemini(models):
    """Gemini 를 순서대로 호출합니다. 모두 실패하면 (None, 오류)를 돌려줍니다."""
    last_err = "알 수 없는 오류"
    for model in models:
        for attempt in range(1, 4):
            try:
                data = call_gemini(model)
                return data, model
            except urllib.error.HTTPError as e:
                detail = e.read().decode("utf-8", "replace")
                log(f"[{model}] 시도 {attempt} 실패 — HTTP {e.code}: {detail[:400]}")
                last_err = f"{model} → HTTP {e.code}: {detail[:300]}"
                if e.code in (400, 401, 403, 404):
                    break
                time.sleep(5 * attempt)
            except Exception as e:  # noqa: BLE001 — 네트워크·타임아웃 모두 재시도
                log(f"[{model}] 시도 {attempt} 실패 — {type(e).__name__}: {e}")
                last_err = f"{model} → {type(e).__name__}: {e}"
                time.sleep(5 * attempt)
    return None, last_err


# --------------------------------------------------------------------------- 보조 AI (폴백)
#
# 2026-07-30 GitHub Models 추론 API가 완전히 종료되었습니다(models.github.ai 는 지금
# 200 + 본문 "OK" 만 돌려줍니다). 그래서 GITHUB_TOKEN 만으로 부르는 무료 보조 AI는 쓸 수
# 없고, OpenAI 호환 chat/completions 를 주는 무료 티어를 순서대로 씁니다. 키가 등록된
# 제공자만 호출하므로, 아무 것도 넣지 않으면 지금과 똑같이 Gemini 만 씁니다.

AI_FALLBACK_HELP = (
    "보조 AI를 쓰려면 저장소 Settings → Secrets and variables → Actions 에 아래 중 하나를 등록하세요"
    "(모두 카드 없이 무료 키 발급).\n"
    "  - OPENROUTER_API_KEY  https://openrouter.ai/keys  — ':free' 모델을 자동으로 골라 쓴다(권장)\n"
    "  - GROQ_API_KEY        https://console.groq.com/keys\n"
    "  - NVIDIA_API_KEY      https://build.nvidia.com\n"
    "  - AI_FALLBACK_BASE_URL + AI_FALLBACK_API_KEY (+ AI_FALLBACK_MODELS)\n"
)

# (이름, 시작 주소, 키 환경변수, 모델 환경변수, 기본 모델, 프롬프트 입력 한도 bytes)
FALLBACK_PRESETS = (
    ("openrouter", "https://openrouter.ai/api/v1", "OPENROUTER_API_KEY", "OPENROUTER_MODELS", "", 600_000),
    ("nvidia", "https://integrate.api.nvidia.com/v1", "NVIDIA_API_KEY", "NVIDIA_MODELS", "", 200_000),
    ("groq", "https://api.groq.com/openai/v1", "GROQ_API_KEY", "GROQ_MODELS",
     "openai/gpt-oss-120b,openai/gpt-oss-20b,qwen/qwen3.8-27b", 24_000),
)

# 무료 티어는 출력 한도가 4K~8K인 모델이 많습니다. 너무 크게 요청하면 400으로 거절되므로 8192로 둡니다.
FALLBACK_MAX_OUTPUT = int(os.environ.get("AI_FALLBACK_MAX_OUTPUT_TOKENS", "8192"))


def _provider(name, url, key, models_env, defaults, max_prompt):
    models = [item.strip() for item in (models_env or "").split(",") if item.strip()]
    return {
        "name": name,
        "base_url": url.rstrip("/"),
        "key": key,
        "models": models or [item.strip() for item in defaults.split(",") if item.strip()],
        "max_prompt": max_prompt,
    }


def fallback_providers():
    """키가 등록된 보조 AI만 앞에서부터 모읍니다."""
    providers = []
    custom_url = os.environ.get("AI_FALLBACK_BASE_URL", "").strip()
    custom_key = os.environ.get("AI_FALLBACK_API_KEY", "").strip()
    if custom_url and custom_key:
        providers.append(_provider(
            "custom", custom_url, custom_key, os.environ.get("AI_FALLBACK_MODELS", ""), "",
            int(os.environ.get("AI_FALLBACK_MAX_PROMPT_BYTES", "240000")),
        ))
    for name, url, key_env, models_env, defaults, max_prompt in FALLBACK_PRESETS:
        key = os.environ.get(key_env, "").strip()
        if key:
            providers.append(_provider(name, url, key, os.environ.get(models_env, ""), defaults, max_prompt))
    return providers


def discover_models(provider):
    """모델 이름을 모르면 제공자의 /models 에서 쓸 만한 것을 골라 옵니다."""
    try:
        request = urllib.request.Request(
            provider["base_url"] + "/models",
            headers={"Authorization": "Bearer " + provider["key"], "Accept": "application/json"},
        )
        with urllib.request.urlopen(request, timeout=60) as response:
            payload = json.loads(response.read().decode("utf-8", "replace"))
    except Exception as error:  # noqa: BLE001 — 모델 목록을 못 받아도 다른 제공자를 쓰면 된다
        log("[%s] 모델 목록을 받지 못했습니다 — %s: %s" % (provider["name"], type(error).__name__, error))
        return []
    items = payload.get("data") if isinstance(payload, dict) else payload
    skip = ("embed", "whisper", "tts", "guard", "rerank", "moderation", "image", "audio", "ocr")
    picked = []
    for item in items or []:
        if not isinstance(item, dict):
            continue
        model_id = str(item.get("id") or "")
        if not model_id or any(word in model_id.lower() for word in skip):
            continue
        if provider["name"] == "openrouter" and not model_id.endswith(":free"):
            continue
        picked.append((int(item.get("context_length") or 0), model_id))
    picked.sort(reverse=True)
    return [model_id for _, model_id in picked[:3]]


def call_openai_compatible(provider, model, text):
    """OpenAI 호환 chat/completions 호출. 본문 텍스트만 돌려줍니다."""
    body = {
        "model": model,
        "messages": [{"role": "user", "content": text}],
        "temperature": 0.2,
        "max_tokens": FALLBACK_MAX_OUTPUT,
        "stream": False,
    }
    request = urllib.request.Request(
        provider["base_url"] + "/chat/completions",
        data=json.dumps(body).encode("utf-8"),
        headers={
            "Content-Type": "application/json",
            "Accept": "application/json",
            "Authorization": "Bearer " + provider["key"],
            "HTTP-Referer": "https://github.com/" + os.environ.get("GITHUB_REPOSITORY", "jdene827"),
            "X-Title": "ai-coder",
        },
    )
    with urllib.request.urlopen(request, timeout=240) as response:
        raw = response.read().decode("utf-8", "replace")
    if not raw.lstrip().startswith("{"):
        # 종료된 GitHub Models 처럼 200 + "OK" 만 주는 응답을 걸러냅니다.
        raise ValueError("%s 응답이 JSON이 아닙니다: %r" % (model, raw[:200]))
    data = json.loads(raw)
    try:
        content = data["choices"][0]["message"]["content"]
    except (KeyError, IndexError, TypeError):
        raise ValueError("%s 응답에 content가 없습니다: %s" % (model, json.dumps(data, ensure_ascii=False)[:400]))
    if isinstance(content, list):
        content = "".join(part.get("text", "") for part in content if isinstance(part, dict))
    return str(content or "").strip()


def trim_sources(sample_files, budget):
    """보조 AI의 입력 한도에 맞춰 이슈에 나온 파일 위주로 컨텍스트를 줄입니다."""
    total = sum(len(value.encode("utf-8")) for value in sample_files.values())
    if total <= budget:
        return sample_files
    named = [path for path in sample_files if path in hint or os.path.basename(path) in hint]
    rest = sorted((path for path in sample_files if path not in named), key=lambda p: len(sample_files[p]))
    picked, used = {}, 0
    for path in named + rest:
        if path in picked:
            continue
        cost = len(sample_files[path].encode("utf-8"))
        if used + cost > budget:
            continue
        picked[path] = sample_files[path]
        used += cost
    log("보조 AI 입력 한도(%d bytes)에 맞춰 파일 %d개 → %d개로 줄였습니다." % (budget, len(sample_files), len(picked)))
    return picked


def ask_fallback():
    """보조 AI를 순서대로 호출합니다. 성공하면 (결과, 모델이름), 모두 실패하면 (None, 오류)."""
    providers = fallback_providers()
    if not providers:
        return None, "보조 AI 키가 없습니다."
    last_err = "알 수 없는 오류"
    for provider in providers:
        models = provider["models"] or discover_models(provider)
        if not models:
            log("[%s] 쓸 모델이 없어 건너뜁니다." % provider["name"])
            continue
        small_prompt = build_prompt(trim_sources(sources, provider["max_prompt"]))
        log("[%s] 보조 AI 시도 — 프롬프트 %d bytes, 후보 %s" % (
            provider["name"], len(small_prompt.encode("utf-8")), ", ".join(models)))
        provider_blocked = False
        for model in models:
            for attempt in (1, 2):
                try:
                    log("[%s/%s] 호출 시도 %d" % (provider["name"], model, attempt))
                    text = call_openai_compatible(provider, model, small_prompt)
                except urllib.error.HTTPError as error:
                    detail = error.read().decode("utf-8", "replace")
                    log("[%s/%s] 시도 %d 실패 — HTTP %s: %s" % (provider["name"], model, attempt, error.code, detail[:300]))
                    last_err = "%s/%s → HTTP %s" % (provider["name"], model, error.code)
                    if error.code in (401, 403):
                        provider_blocked = True
                        break
                    if error.code in (400, 404, 429):
                        break
                    time.sleep(5 * attempt)
                    continue
                except Exception as error:  # noqa: BLE001 — 네트워크·타임아웃 모두 다음 모델로
                    log("[%s/%s] 시도 %d 실패 — %s: %s" % (provider["name"], model, attempt, type(error).__name__, error))
                    last_err = "%s/%s → %s: %s" % (provider["name"], model, type(error).__name__, error)
                    time.sleep(5 * attempt)
                    continue
                try:
                    result = parse_answer(text)
                except json.JSONDecodeError as err:
                    log("[%s/%s] 응답을 JSON으로 읽지 못했습니다: %s" % (provider["name"], model, err))
                    log("---- 응답 앞부분 ----\n" + text[:600])
                    last_err = "%s/%s → JSON 파싱 실패" % (provider["name"], model)
                    break
                log("[%s/%s] 응답 %d자 — 파일 %d개" % (provider["name"], model, len(text), len(result.get("files") or [])))
                return result, "%s/%s" % (provider["name"], model)
            if provider_blocked:
                break
    return None, last_err


# --------------------------------------------------------------------------- 실행

result, used = None, None
if GEMINI_API_KEY:
    models = [m.strip() for m in os.environ.get("GEMINI_MODELS", "").split(",") if m.strip()]
    data, detail = ask_gemini(models)
    if data is not None:
        try:
            result = parse_answer(data["candidates"][0]["content"]["parts"][0]["text"].strip())
            used = detail
        except (KeyError, IndexError, TypeError) as err:
            detail = "Gemini 응답 형식 이상: %s" % err
            log(detail)
        except json.JSONDecodeError as err:
            detail = "Gemini 응답을 JSON으로 읽지 못했습니다: %s" % err
            log(detail + "\n" + data["candidates"][0]["content"]["parts"][0]["text"][:800])
else:
    detail = "GEMINI_API_KEY가 비어 있습니다."
    log(detail + " → 보조 AI로 전환합니다.")

if result is None:
    log("보조 AI로 전환합니다. (%s)" % detail)
    result, detail = ask_fallback()
    if result is None:
        print("Gemini 호출·응답이 모두 실패했습니다. 마지막 오류 — %s\n%s" % (detail, AI_FALLBACK_HELP),
              file=sys.stderr)
        sys.exit(1)
    used = detail

print("사용 모델: %s" % used)

changed = 0
for item in result.get("files", []):
    path = str(item.get("path", "")).lstrip("/")
    if not path.startswith("android/") or ".." in path:
        print("건너뜀(경로 규칙 위반): %s" % path)
        continue
    if any(x in path for x in (".github/", "keystore", "gradle.properties", "google-services.json")):
        print("건너뜀(보호된 경로): %s" % path)
        continue
    content = item.get("content", "")
    if not isinstance(content, str) or not content.strip():
        print("건너뜀(내용 없음): %s" % path)
        continue
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(content)
    print("수정: %s" % path)
    changed += 1

with open("/tmp/ai_summary.txt", "w", encoding="utf-8") as f:
    f.write(result.get("summary") or "AI 수정 완료")
with open("/tmp/ai_model.txt", "w", encoding="utf-8") as f:
    f.write(str(used))

if changed == 0:
    print("변경된 파일이 없습니다.", file=sys.stderr)
    sys.exit(1)
