package com.lop.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.lop.app.R
import com.lop.app.data.TierMath
import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyHow
import com.lop.app.data.model.PenaltyPresets
import com.lop.app.data.model.PenaltyWhat
import com.lop.app.data.model.PenaltyWho
import com.lop.app.data.model.TreatAgree
import com.lop.app.data.model.TreatKinds
import com.lop.app.ui.theme.AccentInk
import com.lop.app.ui.theme.AccentSoft
import com.lop.app.ui.theme.Ink
import com.lop.app.ui.theme.Ink2
import com.lop.app.ui.theme.Line
import com.lop.app.ui.theme.Muted
import com.lop.app.util.Formats

/**
 * 2단 벌칙 편집기 — 약속 만들기와 [✏️ 수정] 시트가 함께 씁니다.
 *
 * ① 누구에게 (벌칙 대상) → ② 무엇을 (벌칙 내용)
 *
 * - 분배/정산 방식(1/N · 순위별 차등 · 1명 추첨)은 **정산 화면에서 실제 걸린 인원을 보고** 고릅니다.
 * - 예외: `한턱 쏘기` 는 만들 때 **「사전 합의 · 분배/정산 방식」** 을 미리 정해 둡니다.
 *   (`① 누구에게`가 `꼴찌만`이면 대상 1명이라 선택지를 숨깁니다)
 * - `직접 입력` 은 금액 없이 **제목 + 상세 규칙(글자)** 만 씁니다.
 */
@Composable
fun PenaltyEditor(
    penalty: Penalty,
    memberCount: Int,
    onChange: (Penalty) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // ---------- ① 누구에게 ----------
        StepCard(1, stringResource(R.string.penalty_step_who), stringResource(R.string.penalty_step_who_desc)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OptionChip("🥈", stringResource(R.string.penalty_who_all_except_first), penalty.who == PenaltyWho.ALL_EXCEPT_FIRST, Modifier.weight(1f)) {
                    onChange(switchWho(penalty, PenaltyWho.ALL_EXCEPT_FIRST))
                }
                OptionChip("⏰", stringResource(R.string.penalty_who_late_only), penalty.who == PenaltyWho.LATE_ONLY, Modifier.weight(1f)) {
                    onChange(switchWho(penalty, PenaltyWho.LATE_ONLY))
                }
                OptionChip("🐢", stringResource(R.string.penalty_who_last_only), penalty.who == PenaltyWho.LAST_ONLY, Modifier.weight(1f)) {
                    onChange(switchWho(penalty, PenaltyWho.LAST_ONLY))
                }
            }
            if (penalty.isSoloWho) {
                Spacer(Modifier.height(8.dp))
                SoloNote(
                    title = stringResource(R.string.penalty_solo_title),
                    body = stringResource(R.string.penalty_solo_body)
                )
            } else {
                Hint(whoHint(penalty.who))
            }
        }

        // ---------- ② 무엇을 ----------
        StepCard(2, stringResource(R.string.penalty_step_what), stringResource(R.string.penalty_step_what_desc)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OptionChip("💸", stringResource(R.string.penalty_what_fine), penalty.what == PenaltyWhat.FINE, Modifier.weight(1f)) {
                    onChange(switchWhat(penalty, PenaltyWhat.FINE))
                }
                OptionChip("🍱", stringResource(R.string.penalty_what_treat), penalty.what == PenaltyWhat.TREAT, Modifier.weight(1f)) {
                    onChange(switchWhat(penalty, PenaltyWhat.TREAT))
                }
                OptionChip("🎉", stringResource(R.string.penalty_what_preset), penalty.what == PenaltyWhat.PRESET, Modifier.weight(1f)) {
                    onChange(switchWhat(penalty, PenaltyWhat.PRESET))
                }
                OptionChip("✏️", stringResource(R.string.penalty_what_custom), penalty.what == PenaltyWhat.CUSTOM, Modifier.weight(1f)) {
                    onChange(switchWhat(penalty, PenaltyWhat.CUSTOM))
                }
            }
            Spacer(Modifier.height(10.dp))
            when (penalty.what) {
                PenaltyWhat.FINE -> FineFields(penalty, onChange)
                PenaltyWhat.TREAT -> TreatFields(penalty, memberCount, onChange)
                PenaltyWhat.PRESET -> PresetFields(penalty, onChange)
                PenaltyWhat.CUSTOM -> CustomFields(penalty, onChange)
            }
        }

        PreviewCard(penalty, memberCount)
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        Hint(
            if (penalty.what == PenaltyWhat.TREAT) {
                if (isKo) "한턱 쏘기는 위에서 합의한 분배 방식이 정산 화면에 그대로 적용됩니다. 총액만 입력하면 바로 계산돼요."
                else "Treat penalties use the pre-agreed split method automatically on settlement."
            } else {
                if (isKo) "정산 방식(1/N 나누기 · 순위별 차등 · 1명 추첨)은 정산 화면에서 실제 걸린 인원을 보고 고릅니다."
                else "Split method (1/N, Rank tiers, Random draw) is selected on settlement based on actual attendees."
            }
        )
    }
}

/** ① 누구에게 변경 — 한턱 쏘기의 사전 합의(how)를 다시 맞춥니다. */
private fun switchWho(penalty: Penalty, who: PenaltyWho): Penalty =
    penalty.copy(who = who).syncedTreatHow()

/** ② 무엇을 변경 — 한턱 쏘기에서 벗어나면 분배 합의는 초기화합니다. */
private fun switchWhat(penalty: Penalty, what: PenaltyWhat): Penalty {
    val next = penalty.copy(what = what)
    return when {
        what == PenaltyWhat.TREAT -> next.syncedTreatHow()
        // 한턱 합의는 한턱에만 — 다른 벌칙으로 바꾸면 정산 때 다시 고릅니다.
        else -> next.copy(how = PenaltyHow.SPLIT)
    }
}

@Composable
private fun StepCard(number: Int, title: String, trailing: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.66f))
            .border(1.dp, Line, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Ink),
                contentAlignment = Alignment.Center
            ) {
                Text("$number", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(7.dp))
            Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Spacer(Modifier.weight(1f))
            Text(trailing, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Muted)
        }
        Spacer(Modifier.height(9.dp))
        content()
    }
}

@Composable
private fun OptionChip(
    emoji: String,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Ink else Color.White)
            .border(1.dp, if (selected) Ink else Line, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 9.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 15.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else Ink2,
            maxLines = 1
        )
    }
}

@Composable
private fun SmallChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Ink else Color.White)
            .border(1.dp, if (selected) Ink else Line, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else Ink2,
            maxLines = 1
        )
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        fontSize = 10.5.sp,
        color = Muted,
        lineHeight = 15.sp,
        modifier = Modifier.padding(top = 8.dp, start = 2.dp)
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        color = Muted,
        modifier = Modifier.padding(top = 10.dp, bottom = 5.dp, start = 2.dp)
    )
}

/** 꼴찌만 안내 카드. */
@Composable
private fun SoloNote(title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFFFF3E0))
            .border(1.dp, Color(0xFFF3D9A8), RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🐢", fontSize = 15.sp)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Text(body, fontSize = 10.sp, color = Muted, lineHeight = 14.sp)
        }
    }
}

/** 숫자 입력 — 0 이면 빈칸으로 보여 줍니다. */
@Composable
private fun NumField(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    prefix: String? = null,
    maxDigits: Int = 8,
    onChange: (Int) -> Unit
) {
    val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
    val actualSuffix = suffix ?: if (isKo) "원" else ""
    val actualPrefix = prefix ?: if (!isKo) "$" else ""
    var text by remember { mutableStateOf(if (value == 0) "" else value.toString()) }
    LaunchedEffect(value) {
        if ((text.toIntOrNull() ?: 0) != value) text = if (value == 0) "" else value.toString()
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(maxDigits)
            text = digits
            onChange(digits.toIntOrNull() ?: 0)
        },
        label = { Text(label, fontSize = 11.sp) },
        prefix = if (actualPrefix.isNotEmpty()) { { Text(actualPrefix, fontSize = 11.sp) } } else null,
        suffix = if (actualSuffix.isNotEmpty()) { { Text(actualSuffix, fontSize = 11.sp) } } else null,
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun FineFields(penalty: Penalty, onChange: (Penalty) -> Unit) {
    val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)

    LaunchedEffect(isKo) {
        if (!isKo && penalty.finePer10Min == 1000 && penalty.fineCapWon == 10000) {
            onChange(penalty.copy(finePer10Min = 1, fineCapWon = 10))
        } else if (isKo && penalty.finePer10Min == 1 && penalty.fineCapWon == 10) {
            onChange(penalty.copy(finePer10Min = 1000, fineCapWon = 10000))
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField(stringResource(R.string.fine_per_10min), penalty.finePer10Min, Modifier.weight(1f)) {
            onChange(penalty.copy(finePer10Min = it))
        }
        NumField(stringResource(R.string.fine_cap), penalty.fineCapWon, Modifier.weight(1f)) {
            onChange(penalty.copy(fineCapWon = it))
        }
    }
    Spacer(Modifier.height(4.dp))
    Hint(stringResource(R.string.fine_hint))
}

/**
 * 한턱 쏘기 — 종류 + 항목 이름만 정하고, 금액은 정산 화면에서 입력합니다.
 * 꼴찌만이 아니면 「사전 합의 · 분배/정산 방식」을 여기서 미리 정해 둡니다.
 */
@Composable
private fun TreatFields(penalty: Penalty, memberCount: Int, onChange: (Penalty) -> Unit) {
    val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
    LaunchedEffect(isKo) {
        if (penalty.treatLabel == "커피" || penalty.treatLabel == "Coffee") {
            onChange(penalty.copy(treatLabel = if (isKo) "커피" else "Coffee"))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TreatKinds.all.forEach { kind ->
            SmallChip("${kind.emoji} ${kind.label}", penalty.treatKind == kind.id, Modifier.weight(1f)) {
                onChange(
                    penalty.copy(
                        treatKind = kind.id,
                        treatLabel = if (kind.id == "custom") "" else kind.label
                    )
                )
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = penalty.treatLabel,
        onValueChange = { onChange(penalty.copy(treatLabel = it.take(14))) },
        label = { Text(if (isKo) "항목 이름" else "Item Name", fontSize = 11.sp) },
        placeholder = { Text(if (isKo) "예) 술, 떡볶이, 삼겹살" else "e.g. Coffee, Pizza, Drinks", fontSize = 12.sp) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
    TreatAgreeFields(penalty, memberCount, onChange)
    Hint(if (isKo) "실제 결제 금액은 약속이 끝난 뒤 정산 화면에서 입력하고, 위에서 합의한 방식대로 바로 계산돼요." else "Enter actual payment amount on settlement screen after the plan ends.")
}

/** 한턱 쏘기 카드 안 — 「사전 합의 · 분배/정산 방식」. 꼴찌만이면 안내만 남깁니다. */
@Composable
private fun TreatAgreeFields(penalty: Penalty, memberCount: Int, onChange: (Penalty) -> Unit) {
    val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
    if (penalty.isSoloWho) {
        Spacer(Modifier.height(10.dp))
        SoloNote(
            title = if (isKo) "꼴찌 1명 전액 부담 · 비율 설정 없음" else "Last place pays all · No split",
            body = if (isKo) "대상이 1명이라 나눌 필요가 없어요 · 정산 때 총액만 입력하면 그 1명이 전액 부담" else "Only 1 target, no need to split · Enter total on settlement"
        )
        return
    }

    val agree = penalty.treatAgreeOf()
    val n = penalty.tierTargetCount(memberCount)

    Spacer(Modifier.height(10.dp))
    Text(if (isKo) "사전 합의 · 분배/정산 방식" else "Agreement · Split Method", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Muted)
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SmallChip(if (isKo) "🍰 1/N" else "🍰 1/N Split", agree == TreatAgree.SPLIT, Modifier.weight(1f)) {
            onChange(penalty.copy(treatAgree = TreatAgree.SPLIT).syncedTreatHow())
        }
        SmallChip(if (isKo) "📊 순위별 차등" else "📊 Rank Tiers", agree == TreatAgree.RANK, Modifier.weight(1f)) {
            onChange(penalty.copy(treatAgree = TreatAgree.RANK).syncedTreatHow())
        }
        SmallChip(if (isKo) "🎲 1명 추첨" else "🎲 Draw 1", agree == TreatAgree.DRAW, Modifier.weight(1f)) {
            onChange(penalty.copy(treatAgree = TreatAgree.DRAW).syncedTreatHow())
        }
    }
    Spacer(Modifier.height(8.dp))
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(AccentSoft)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            "🤝 " + penalty.treatAgreeSummary(n),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = AccentInk
        )
    }

    when (agree) {
        TreatAgree.RANK -> TierFields(penalty, n, onChange)
        TreatAgree.DRAW -> Hint(if (isKo) "룰렛 · 주사위 · 사다리 중 무엇으로 뽑을지는 정산 화면에서 고르고 실행해요." else "Choose roulette/dice/ladder draw on settlement screen.")
        TreatAgree.SPLIT -> Hint(if (isKo) "총액을 대상 인원수로 똑같이 나눠요 · 정산 때 대상이 확정되면 자동 계산." else "Split total amount evenly among targets.")
    }
}

/** 순위별 차등 — 프리셋 2종 + 순위별 비율(%) 직접 입력 + 합계 배지. */
@Composable
private fun TierFields(penalty: Penalty, n: Int, onChange: (Penalty) -> Unit) {
    val custom = penalty.tierPercent.isNotEmpty()
    val shown = TierMath.editorValues(penalty.tierPreset, penalty.tierPercent, n)

    SectionLabel("차등 프리셋")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TierMath.presets.forEach { preset ->
            val selected = penalty.tierPreset == preset.id && !custom
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) Ink else Color.White)
                    .border(1.dp, if (selected) Ink else Line, RoundedCornerShape(12.dp))
                    .clickable {
                        onChange(penalty.copy(tierPreset = preset.id, tierPercent = emptyList()))
                    }
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "${preset.emoji} ${preset.label}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White else Ink2,
                    maxLines = 1
                )
                Text(
                    TierMath.presetSub(preset.id, n),
                    fontSize = 9.5.sp,
                    color = if (selected) Color.White.copy(alpha = 0.75f) else Muted,
                    maxLines = 1
                )
            }
        }
    }

    SectionLabel("순위별 비율(%) · 지금 ${n}명 기준")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        shown.forEachIndexed { index, pct ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    TierMath.editorRankLabel(penalty.who, index, n),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Muted,
                    maxLines = 1
                )
                Spacer(Modifier.height(3.dp))
                NumField(
                    label = "%",
                    value = pct,
                    suffix = "",
                    maxDigits = 3
                ) { next ->
                    val list = shown.toMutableList()
                    list[index] = next.coerceIn(0, 100)
                    onChange(
                        penalty.copy(
                            tierPreset = TierMath.PRESET_CUSTOM,
                            tierPercent = list
                        )
                    )
                }
            }
        }
    }

    val (badgeText, ok) = TierMath.badge(
        if (custom) TierMath.badgeValues(penalty.tierPreset, penalty.tierPercent, n) else shown
    )
    Spacer(Modifier.height(6.dp))
    Text(
        badgeText,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = if (ok) Color(0xFF0F9D63) else Color(0xFFC05A00)
    )
    Hint("지각생만처럼 대상 인원이 아직 미정이어도 지금 참여자 기준으로 비율을 미리 정해 둘 수 있어요. 정산 때 실제 걸린 인원수에 맞춰 자동 적용·정규화돼요.")
}

@Composable
private fun PresetFields(penalty: Penalty, onChange: (Penalty) -> Unit) {
    val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
    LaunchedEffect(isKo) {
        val currentPreset = PenaltyPresets.all.find { it.titleKo == penalty.presetTitle || it.titleEn == penalty.presetTitle }
        if (currentPreset != null) {
            onChange(penalty.copy(presetTitle = currentPreset.title, presetRule = currentPreset.rule))
        } else if (penalty.presetTitle == "가게 직원분께 칭찬 한마디 하기" || penalty.presetTitle == "Compliment store staff warmly") {
            val preset = PenaltyPresets.byId(penalty.presetId)
            onChange(penalty.copy(presetTitle = preset.title, presetRule = preset.rule))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PenaltyPresets.all.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { preset ->
                    val selected = penalty.presetId == preset.id
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Ink else Color.White)
                            .border(1.dp, if (selected) Ink else Line, RoundedCornerShape(12.dp))
                            .clickable {
                                val p = PenaltyPresets.byId(preset.id)
                                onChange(
                                    penalty.copy(
                                        presetId = p.id,
                                        presetTitle = p.title,
                                        presetRule = p.rule
                                    )
                                )
                            }
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(preset.emoji, fontSize = 13.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            preset.title,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else Ink2,
                            maxLines = 2,
                            lineHeight = 13.sp
                        )
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = penalty.presetTitle,
        onValueChange = { onChange(penalty.copy(presetTitle = it.take(40))) },
        label = { Text(if (isKo) "제목 (수정 가능)" else "Title (Editable)", fontSize = 11.sp) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = penalty.presetRule,
        onValueChange = { onChange(penalty.copy(presetRule = it.take(80))) },
        label = { Text(if (isKo) "규칙 (수정 가능)" else "Rule (Editable)", fontSize = 11.sp) },
        minLines = 2,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

/** 직접 입력 — 금액 없이 제목 + 상세 규칙(글자)만. */
@Composable
private fun CustomFields(penalty: Penalty, onChange: (Penalty) -> Unit) {
    val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
    OutlinedTextField(
        value = penalty.customTitle,
        onValueChange = { onChange(penalty.copy(customTitle = it.take(30))) },
        label = { Text(if (isKo) "벌칙 제목" else "Penalty Title", fontSize = 11.sp) },
        placeholder = { Text(if (isKo) "예) 다음 모임 회식비 내기" else "e.g. Pay for next meetup", fontSize = 12.sp) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = penalty.customRule,
        onValueChange = { onChange(penalty.copy(customRule = it.take(120))) },
        label = { Text(if (isKo) "상세 규칙 · 내용" else "Detailed Rule · Content", fontSize = 11.sp) },
        placeholder = { Text(if (isKo) "예) 10분 넘게 늦으면 회식 자리에서 3행시를 외웁니다." else "e.g. If late over 10 min, do something special.", fontSize = 12.sp) },
        minLines = 2,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Hint(if (isKo) "직접 작성은 금액 없이 글자로만 정합니다. 정산 화면에도 벌칙 내용만 표시돼요." else "Custom penalties are text-only without amounts.")
}

@Composable
private fun PreviewCard(penalty: Penalty, memberCount: Int) {
    val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AccentSoft)
            .padding(horizontal = 11.dp, vertical = 9.dp)
    ) {
        if (penalty.what == PenaltyWhat.TREAT) {
            Text(
                "${penalty.whoLabel()} · ${if (isKo) "한턱 쏘기" else "Treat"} (${penalty.treatKindLabel()})",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AccentInk
            )
            Text(
                penalty.treatAgreeSummary(penalty.tierTargetCount(memberCount)),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AccentInk,
                lineHeight = 15.sp
            )
            Text(
                if (isKo) "실제 결제 금액은 정산 화면에서 입력해요." else "Actual amount is entered on settlement screen.",
                fontSize = 10.5.sp,
                color = AccentInk.copy(alpha = 0.8f),
                lineHeight = 14.sp
            )
        } else {
            Text(
                penalty.whoLabel(),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AccentInk
            )
            Text(
                penalty.summary(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AccentInk,
                lineHeight = 15.sp
            )
            val detail = when (penalty.what) {
                PenaltyWhat.FINE ->
                    if (isKo) "10분 지각 → ${Formats.money(penalty.fineFor(10))} · 25분 지각 → ${Formats.money(penalty.fineFor(25))}"
                    else "10 min late → ${Formats.money(penalty.fineFor(10))} · 25 min late → ${Formats.money(penalty.fineFor(25))}"
                PenaltyWhat.PRESET -> penalty.presetRule
                PenaltyWhat.CUSTOM -> penalty.customRule
                PenaltyWhat.TREAT -> ""
            }
            if (detail.isNotBlank()) {
                Text(detail, fontSize = 10.5.sp, color = AccentInk.copy(alpha = 0.8f), lineHeight = 14.sp)
            }
        }
    }
}

private fun whoHint(who: PenaltyWho): String {
    val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
    return when (who) {
        PenaltyWho.ALL_EXCEPT_FIRST -> if (isKo) "정시에 모두 와도 1등만 빼고 전원이 벌칙 대상이에요." else "Even if everyone arrives on time, everyone except 1st place is targeted."
        PenaltyWho.LATE_ONLY -> if (isKo) "유예 시간을 넘긴 지각생만 벌칙 대상이에요." else "Only latecomers are targeted."
        PenaltyWho.LAST_ONLY -> if (isKo) "가장 늦게 도착한 꼴찌 1명만 벌칙 대상이에요." else "Only the last person to arrive is targeted."
    }
}
