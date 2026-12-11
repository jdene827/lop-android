# 선착순 (LOP) — Android 앱 · v0.0.06 (0006)

늦는 사람이 내는 약속 앱. 약속을 만들면 **벌칙 합의 대기(PENDING_AGREEMENT)** 로 방이 열리고,
**친구 전원이 [👍 이 벌칙에 OK]** 를 눌러야 카운트다운이 시작됩니다.
지도에는 목적지 핀과 **친구들의 마지막 공유 위치**가 함께 표시됩니다.

- 버전: **v0.0.06 (0006)** — `versionCode = 6`, `versionName = "0.0.06"`
- 패키지/애플리케이션 ID: `com.lop.app`
- 앱 이름: 한국어 `선착순` (기본) · English `Last One Pays` (짧은 이름 `LOP`)
- 초대 링크: `https://lop.app/r/{CODE}`
- 이번 버전은 **구글 플레이 비공개 테스트(.aab) 제출 준비본**입니다 (서명 설정·R8 축소·GitHub Actions 워크플로우 포함).

## 1) 바로 실행하기

1. 이 `android/` 폴더를 Android Studio로 엽니다.
2. `google-services.json` 이 없어도 **데모 저장소(DemoRoomRepository)** 로 바로 실행됩니다.
3. 실행하면 샘플 약속이 두 개 들어 있습니다.
   - `성수동 브런치 모임` : 벌칙 합의 대기 상태(나·지훈 OK, 수아·민재 대기)
   - `금요일 퇴근 후 강남` : 정산 완료된 지난 약속

데모에서 흐름을 끝까지 보려면:

- 약속방 → **[👍 이 벌칙에 OK]** → (테스트용 데모 도구) **👍 친구들 OK** → 전원 OK → 진행 중 전환
- **[✏️ 수정]** 으로 벌칙을 바꾸면 친구들의 OK가 초기화되어 다시 전원 OK를 받습니다.
- **[📍 내 위치 공유/갱신]** → 지도에 내 핀과 갱신 시각이 표시됩니다.
- **⏱ 5분/30분 진행** → 도착 인증 → **🏁 지금 정산** → 결과 카드

## 2) 2단 벌칙 엔진 (v0.0.06)

약속을 만들 때는 **① 누구에게 → ② 무엇을** 두 단계만 정합니다.
분배·추첨 방식(1/N · 순위별 차등 · 1명 추첨)은 **정산 화면에서 그날 실제로 걸린 인원을 보고** 고릅니다.
예외로 **한턱 쏘기**는 만들 때 **「사전 합의 · 분배/정산 방식」** 을 미리 정해 둡니다.

편집 UI는 `ui/components/PenaltyEditor.kt` 하나를 만들기 화면과 [✏️ 수정] 시트가 함께 씁니다.

### ① 누구에게 (벌칙 대상)

| 대상 | 규칙 |
|---|---|
| **1등 제외 전원** | 1등만 빼고 전원. **정시에 모두 와도 2등~꼴찌까지 대상** (벌금은 최소 1단위부터) |
| **지각생만** | 유예 시간을 넘긴 사람 + 미도착자 |
| **꼴찌만** | 가장 늦게 도착한 1명 — **단독 확정** (분배·추첨 없음) |

`꼴찌만` 을 고르면 ① 아래에 `🐢 꼴찌 1명 단독 확정 · 가장 늦은 1명이 혼자서 · 추첨·분배 없음` 안내가 붙고,
한턱 쏘기의 사전 합의 선택지는 숨겨집니다.

### ② 무엇을 (벌칙 내용)

| 종류 | 설정 | 정산 금액 |
|---|---|---|
| **벌금** | 10분당 금액(1,000/2,000/3,000/5,000 + 직접 입력) + 최대 한도(없음/1·2·3만원) | `올림(지각분 ÷ 10) × 10분당 금액`, 한도에서 자름. 대상이면 최소 1단위(10분분) |
| **한턱 쏘기** | 종류(커피/밥/술/직접 입력) + **항목 이름(글자)** + **사전 합의 방식** | 정산 화면에서 입력한 **실제 결제 총액**(기본 데모 60,000원) |
| **재밌는 프리셋** | 8종 선택 + 제목·규칙 수정 | 금액 없음(벌칙 수행) |
| **직접 입력** | **제목 + 상세 규칙(글자 전용, 금액 없음)** | 금액 없음(벌칙 수행) |

프리셋 8종: 가게 직원분께 칭찬 한마디 · 카톡 프사 24시간 엽사 · 거울 앞 하트 셀카 단톡방 인증 ·
10초 릴스/쇼츠 댄스 · 물·수저·잔 심부름 셔틀 · 다음 모임 맛집 3곳 투표 · 즉석 3행시 건배사 ·
오늘 하루 1등에게 "선배님/주인님" 호칭.

### 한턱 쏘기 · 사전 합의 (v0.0.06)

| 선택 (`TreatAgree`) | 만들 때 정하는 것 | 정산 화면 |
|---|---|---|
| **`SPLIT`** 🍰 1/N 나누기 | 없음 | 대상 인원으로 똑같이 나눠 계산 |
| **`RANK`** 📊 순위별 차등 | 프리셋(`ramp` 1:2:3 / `last` 10·20·70) 또는 **순위별 비율(%) 직접 입력** + 합계 배지 | 합의한 비율이 기본 적용된 상태로 열림 |
| **`DRAW`** 🎲 정산 때 1명 추첨 | 없음 (룰렛·주사위·사다리는 **정산 화면에서** 고름) | `1명 추첨` 탭이 열린 채로 열림 |

- 저장 필드: `Penalty.treatAgree`, `Penalty.tierPreset`, `Penalty.tierPercent`, `Penalty.treatActual`
- `꼴찌만`(대상 1명)이면 사전 합의를 쓰지 않습니다(안내만).
- 사전 합의 값은 `Penalty.syncedTreatHow()` 로 `how`(SPLIT·RANK·ROULETTE…)에 반영됩니다.
  옛 방(저장된 `treatAgree` 없음)은 `how` 에서 되짚어 열립니다.

## 3) 정산 화면 (v0.0.06)

`ui/screens/SettlementScreen.kt` + `data/Settlement.kt`(`PenaltyCalculator`) + `data/TierMath.kt`

| 대상 | 화면 |
|---|---|
| **0명** | `🎉 전원 면제` — 방식 선택 없음 |
| **1명** (또는 `꼴찌만`) | 방식 선택 없이 **단독 확정** (`SOLO`) — `🐢 꼴찌 1명 단독 확정` / `👤 1명 단독 확정` |
| **2명 이상** | **「어떻게 정산할까요?」** 3택 `🍰 1/N 나누기` · `📊 순위별 차등` · `🎲 1명 추첨` |

- **한턱 쏘기 + 대상 1명 이상** → 화면 맨 위 **「실제 얼마 나왔나요?」** 총 결제 금액 입력칸 + `+1만` · `+3만` · `+5만` · `초기화`.
  입력하면 분배·추첨·공유 카드·결과 목록이 즉시 다시 계산됩니다(총액 0원이면 `금액 입력 대기`).
- **순위별 차등** 에서는 룰렛·주사위·사다리를 화면에 만들지 않습니다. 대신 프리셋 2종 + 비율 입력 + 합계 배지(`✓ 합계 100%` / `합계 105% · 자동 정규화`) + 순위별 금액/강도.
- **1명 추첨** 을 골랐을 때만 `🎰 룰렛` · `🎲 주사위` · `🪜 사다리타기` 3개가 나타나고 바로 실행할 수 있습니다.
  추첨이 끝나면 방식 칩이 `추첨 확정 · 방법 바꾸기 잠김` 으로 바뀝니다.
- 계산은 { 대상 1명 → `SOLO` } 외에는 1/N(나머지는 앞 순위) · 순위별(끝수는 꼴찌가 부담) · 추첨 1명 전액.
- 정산 화면에서 방식·비율·총액을 바꾸는 것은 `RoomRepository.updatePenaltyLive()` 로 저장되어 **OK 상태를 초기화하지 않습니다.**

## 4) 지도 (국내 = 네이버 지도, 해외 = Google Maps)

| 구분 | 지도 | 코드 |
|---|---|---|
| 한국어 + 국내(한국 좌표·한국 기기) | **네이버 지도 SDK** (`com.naver.maps:map-sdk`) | `map/NaverMapProvider.kt` |
| 영어 등 비한국어 언어(좌표 무관) | Google Maps SDK (한국 지역도 구글 지도) | `map/GoogleMapProvider.kt` |
| 해외(그 외) | Google Maps SDK (`maps-compose`) | `map/GoogleMapProvider.kt` |
| 선택·폴백 | `map/MapProviders.kt` | 키/좌표/언어로 결정 |

### 네이버 지도 키

`android/gradle.properties` (또는 `local.properties`):

```properties
NAVER_MAP_CLIENT_ID=여기에_네이버_클라우드_플랫폼_Client_ID
```

1. [네이버 클라우드 플랫폼 콘솔](https://console.ncloud.com) → **AI·NAVER API → Maps** 이용 신청
2. **Application 등록** → Android 패키지명 `com.lop.app`
3. 발급된 **Client ID** 를 위 값에 넣기 → `BuildConfig.NAVER_MAP_CLIENT_ID` + manifest placeholder 로 주입

### Google Maps 키 (해외용)

```properties
GOOGLE_MAPS_API_KEY=AIza...
```

두 키가 모두 비어 있으면 지도 카드에 안내만 표시되고 앱은 정상 동작합니다.

### 위치 정책 (중요)

- 앱을 열었거나 **[도착 인증하기] / [📍 내 위치 공유/갱신]** 을 누른 순간에만 위치를 읽습니다.
- `ACCESS_BACKGROUND_LOCATION` 은 **선언하지 않습니다.** (24시간 추적 없음)
- 선언 권한은 `INTERNET` · `ACCESS_NETWORK_STATE` · `ACCESS_FINE_LOCATION` 세 개뿐입니다.

## 5) 초대: OS 공유 시트 + 카카오톡

- `util/ShareInviteHelper.kt`
  - **기본: Android 시스템 공유 시트(`Intent.ACTION_SEND`)** — 카톡·인스타 DM·문자·디스코드 등 선택
  - 초대장 문구에는 약속·시간·장소·벌칙 요약 + `대상 + 사전 합의 방식` + 링크가 들어갑니다.
  - **카카오톡 카드**(선택): `KAKAO_NATIVE_APP_KEY` 가 있으면 Kakao SDK v2 `ShareClient`, 없으면 시스템 공유로 폴백

## 6) 전원 OK → 진행 중

```
약속 만들기 → PENDING_AGREEMENT (벌칙 합의 대기)
   참가자 카드: OK 완료 / 대기 중
   [👍 이 벌칙에 OK] → agreedAtMillis 기록
   전원 OK → ACTIVE (진행 중) → 카운트다운·도착 인증·정산
```

- 상태 모델: `RoomStatus { PENDING_AGREEMENT, ACTIVE, SETTLED }`
- 관련 필드: `Room.agreedCount`, `Room.allAgreed`, `Participant.agreedAtMillis`
- 벌칙을 수정하면 **기존 OK 가 모두 초기화**됩니다.

## 7) 코드 구조

```
android/
├── .github/workflows/android-build.yml   GitHub 푸시 → Debug APK + Release AAB 자동 빌드
├── keystore.properties.example           릴리스 서명 정보 형식
├── gradle.properties                     API 키(비어 있어도 실행)
└── app/src/main/java/com/lop/app/
    ├── MainActivity.kt                  lop.app/r/{CODE} 초대 링크 처리
    ├── LopApp.kt                        AdMob + Kakao SDK 초기화
    ├── MainViewModel.kt                 방 생성/OK/위치 공유/벌칙 수정/정산
    ├── data/
    │   ├── model/Room.kt                Participant, Place, Penalty(2단), PenaltyDraw, Room
    │   ├── TierMath.kt                  순위별 차등 비율·금액·강도 계산
    │   ├── Settlement.kt                지각·대상·총액·방식 계산 + 카톡 공유 텍스트
    │   ├── RoomLogic.kt                 참가자 상태 계산
    │   ├── DrawEngine.kt                주사위(최저 눈)·사다리 추첨 엔진
    │   ├── RoomRepository.kt            저장소 경계(인터페이스)
    │   ├── DemoRoomRepository.kt        설정 없이 바로 실행되는 데모 저장소
    │   └── FirebaseRepository.kt        Firestore 연동
    ├── location/LocationHelper.kt       포그라운드 위치 조회
    ├── util/ShareInviteHelper.kt        초대장 공유
    ├── map/                             네이버 ↔ Google 지도 선택·표시
    ├── ui/components/                   PenaltyEditor(2단 편집) · RoomMapCard · AdBanner 등
    └── ui/screens/                      Home / CreateRoom / Room / Settlement
```

## 8) 비공개 테스트(.aab) 제출 준비

전체 제출 절차·체크리스트는 상위 문서 **`apps/lop/README.md` → 「비공개 테스트 제출 가이드」** 에 정리돼 있습니다.
여기서는 이 프로젝트에 이미 들어 있는 설정만 설명합니다.

### 릴리스 서명 (`keystore.properties`)

`android/keystore.properties` 를 만들면 `app/build.gradle.kts` 가 자동으로 `release` 에 서명합니다.
**파일이 없으면 서명 없이 빌드**하고 안내 로그만 남깁니다.

```properties
storeFile=release-keystore.jks
storePassword=********
keyAlias=lop
keyPassword=********
```

- 형식 예시: `keystore.properties.example`
- 키스토어 생성:
  ```bash
  keytool -genkeypair -v -keystore release-keystore.jks -alias lop \
    -keyalg RSA -keysize 2048 -validity 10000
  ```
- `keystore.properties` · `*.jks` · `app/google-services.json` 은 `.gitignore` 로 제외돼 있습니다.

### 릴리스 빌드 설정

| 항목 | 값 |
|---|---|
| `versionCode` / `versionName` | `6` / `"0.0.06"` |
| `isMinifyEnabled` (R8) | `true` |
| `isShrinkResources` | `true` |
| ProGuard | `app/proguard-rules.pro` — 모델·Firebase·AdMob·네이버지도·카카오·Gson·kotlinx.serialization 유지 |
| 서명 | `keystore.properties` 있으면 적용, 없으면 unsigned |

빌드 명령:

```bash
./gradlew :app:bundleRelease     # app/build/outputs/bundle/release/app-release.aab
./gradlew :app:assembleDebug     # 디버그 APK (테스트 배포용)
```

### GitHub Actions (`.github/workflows/android-build.yml`)

이 `android/` 폴더를 GitHub 저장소 루트로 올리면 푸시할 때마다 자동으로 빌드합니다.

- `Debug APK` · `Release AAB` 를 **Actions → 실행 → Artifacts** 에서 내려받기
- 서명본이 필요하면 Secrets 에 `KEYSTORE_BASE64` · `KEYSTORE_PASSWORD` · `KEY_ALIAS` · `KEY_PASSWORD` 등록
  (`KEYSTORE_BASE64` 는 `base64 release-keystore.jks` 결과)

## 9) Firebase 연동 (선택)

1. Firebase 콘솔에서 Android 앱 등록: 패키지 `com.lop.app`
2. `app/google-services.json` 추가 (`google-services.json.example` 참고)
3. `app/build.gradle.kts` 의 `buildConfigField("boolean", "USE_FIREBASE", "true")`
4. FirebaseAuth → 익명 로그인 사용 설정
5. `firestore.rules` 배포

## 10) 광고

- AdMob **테스트** 앱 ID/광고 단위가 들어 있어 그대로 두면 실제 과금이 없습니다.
- 실제 광고는 `res/values/strings.xml` 의 `admob_*` 값을 교체합니다.

---

LOP v0.0.06 (0006)

GitHub Actions 클라우드 빌드가 활성화되어 있습니다.
