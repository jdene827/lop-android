package com.lop.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lop.app.ads.AdMobHelper
import com.lop.app.data.DrawEngine
import com.lop.app.data.LadderLayout
import com.lop.app.data.PenaltyCalculator
import com.lop.app.data.ResultRow
import com.lop.app.data.Settlement
import com.lop.app.data.TierMath
import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyDraw
import com.lop.app.data.model.PenaltyHow
import com.lop.app.data.model.PenaltyWhat
import com.lop.app.data.model.Room
import com.lop.app.data.model.SettleTab
import com.lop.app.data.model.drawMethodOf
import com.lop.app.data.model.howForTab
import com.lop.app.ui.components.Pill
import com.lop.app.ui.components.TopBar
import com.lop.app.ui.theme.Accent
import com.lop.app.ui.theme.AccentInk
import com.lop.app.ui.theme.AccentSoft
import com.lop.app.ui.theme.CardWhite
import com.lop.app.ui.theme.Ink
import com.lop.app.ui.theme.LineSoft
import com.lop.app.ui.theme.MemberPalette
import com.lop.app.ui.theme.Muted
import com.lop.app.util.Formats
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 정산 화면 — v0.0.06.
 *
 * - 한턱 쏘기이고 대상이 1명 이상이면 맨 위에 **「실제 얼마 나왔나요?」** 총 결제 금액 입력칸(+빠른 버튼).
 *   방 만들 때 합의한 방식/비율이 기본 적용된 상태로 실시간 계산됩니다.
 * - 대상 0명 → `🎉 전원 면제`, 대상 1명(꼴찌만 포함) → 방식 선택 없이 **단독 확정**.
 * - 대상 2명 이상 → **「어떻게 정산할까요?」** 3택(`1/N` · `순위별 차등` · `1명 추첨`).
 *   `순위별 차등`에서는 룰렛·주사위·사다리를 보여 주지 않고, `1명 추첨`에서만 3개 게임이 나옵니다.
 */
@Composable
fun SettlementScreen(
    room: Room,
    nowMillis: Long,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onNew: () -> Unit,
    onDraw: (PenaltyDraw) -> Unit,
    onUpdatePenalty: (Penalty) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scroll = rememberScrollState()

    val settlement = PenaltyCalculator.calculate(room, room.settledAtMillis ?: nowMillis)

    var copied by remember { mutableStateOf(false) }
    var adShown by rememberSaveable(room.id) { mutableStateOf(false) }

    LaunchedEffect(room.id) {
        if (!adShown) {
            delay(600)
            AdMobHelper.showInterstitial(context)
            adShown = true
        }
    }

    val headline = when {
        settlement.lateCount > 0 -> "${settlement.lateCount}명이 늦었어요"
        settlement.noShowCount > 0 -> "아직 ${settlement.noShowCount}명이 안 왔어요"
        else -> "오늘은 전원 정시 🎉"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .navigationBarsPadding()
            .padding(bottom = 32.dp)
    ) {
        TopBar(title = "정산 결과", onBack = onBack)

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Pill(
                if (room.settled) "정산 완료" else "정산 미리보기",
                AccentSoft,
                Accent,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(headline, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.9).sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "${Formats.dateTime(room.atMillis)} · ${room.place.name}",
                fontSize = 12.5.sp,
                color = Muted
            )
            Spacer(Modifier.height(18.dp))
        }

        // 실제 결제 금액 — 한턱 쏘기이고 대상이 1명 이상일 때만
        TreatTotalBox(room = room, settlement = settlement, onUpdatePenalty = onUpdatePenalty)

        EnforcementCard(room = room, settlement = settlement, onDraw = onDraw, onUpdatePenalty = onUpdatePenalty)
        Spacer(Modifier.height(14.dp))

        ShareCard(room = room, settlement = settlement)

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .padding(horizontal = 18.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(CardWhite)
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            settlement.rows.forEach { row ->
                ResultLine(row = row, settlement = settlement)
            }
        }

        Spacer(Modifier.height(18.dp))
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
            Button(
                onClick = {
                    clipboard.setText(AnnotatedString(PenaltyCalculator.shareText(room, settlement)))
                    copied = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) {
                Text(
                    if (copied) (if (isKo) "복사했어요 · 카톡에 붙여넣기" else "Copied to clipboard!")
                    else (if (isKo) "📋 카톡 공유용 결과 복사" else "📋 Copy Results"),
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedButton(
                    onClick = onNew,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text(if (isKo) "＋ 새 약속" else "＋ New Plan", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = onHome,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text(if (isKo) "홈으로" else "Home", fontWeight = FontWeight.Bold) }
            }
        }

        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .padding(horizontal = 18.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(LineSoft)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "AdMob 전면 광고 지면 · 결과 공개 직후 1회 노출",
                fontSize = 10.5.sp,
                color = Muted
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "복사한 텍스트를 카카오톡 단톡방에 붙여넣으면 결과 카드가 완성됩니다.",
            fontSize = 10.5.sp,
            color = Muted,
            modifier = Modifier.padding(horizontal = 22.dp)
        )
    }
}

/* =========================================================
   실제 결제 금액 입력 — 한턱 쏘기 전용
========================================================= */

@Composable
private fun TreatTotalBox(room: Room, settlement: Settlement, onUpdatePenalty: (Penalty) -> Unit) {
    if (room.penalty.what != PenaltyWhat.TREAT || settlement.targetRows.isEmpty()) return

    val total = room.penalty.treatTotal()
    var text by remember(room.id) { mutableStateOf(if (total == 0) "" else total.toString()) }

    // 빠른 버튼·초기화로 저장 값이 바뀌면 입력칸도 따라갑니다.
    LaunchedEffect(total) {
        val typed = text.filter { it.isDigit() }.toIntOrNull() ?: 0
        if (typed != total) text = if (total == 0) "" else total.toString()
    }

    fun push(next: Int) {
        val safe = next.coerceIn(0, 100_000_000)
        onUpdatePenalty(room.penalty.copy(treatActual = safe))
    }

    Column(
        modifier = Modifier
            .padding(horizontal = 18.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardWhite)
            .border(1.dp, Accent.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
            .padding(15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("실제 얼마 나왔나요?", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Text("🍱 ${room.penalty.treatKindLabel()}", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AccentInk)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "🤝 사전 합의 · ${settlement.agreeLabel ?: room.penalty.treatAgreeSummary(settlement.targetRows.size)}",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Accent
        )
        Spacer(Modifier.height(9.dp))
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(9)
                text = digits
                push(digits.toIntOrNull() ?: 0)
            },
            prefix = if (!isKo) { { Text("$", fontSize = 12.sp) } } else null,
            suffix = if (isKo) { { Text("원", fontSize = 12.sp) } } else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(10_000, 30_000, 50_000).forEach { amount ->
                QuickAmountChip(
                    text = "+${amount / 10_000}만",
                    modifier = Modifier.weight(1f)
                ) { push(total + amount) }
            }
            QuickAmountChip(text = "초기화", modifier = Modifier.weight(1f), reset = true) { push(0) }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            settleTotalHint(settlement),
            fontSize = 10.5.sp,
            color = Muted,
            lineHeight = 15.sp
        )
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun QuickAmountChip(
    text: String,
    modifier: Modifier = Modifier,
    reset: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (reset) LineSoft else AccentSoft)
            .clickable { onClick() }
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (reset) Muted else AccentInk
        )
    }
}

/** 총액칸 아래 안내 — 지금 적용 중인 방식에 맞춰 씁니다. */
private fun settleTotalHint(settlement: Settlement): String = when {
    settlement.winnerNickname != null -> "추첨이 끝났어요 · 총액을 바꾸면 당첨자 부담액이 바로 바뀝니다."
    settlement.how == PenaltyHow.SOLO -> "대상이 1명이라 입력한 총액을 그 1명이 전액 부담해요."
    settlement.how == PenaltyHow.RANK -> "총액만 입력하면 합의한 순위별 비율대로 바로 계산돼요."
    settlement.how.isDraw -> "총액을 입력한 뒤 아래에서 ${settlement.howLabel}로 1명을 뽑아요."
    else -> "총액만 입력하면 대상 인원수대로 1/N 나누기가 바로 계산돼요."
}

/* =========================================================
   집행 카드 — 방식 선택 + 분배/추첨
========================================================= */

@Composable
private fun EnforcementCard(
    room: Room,
    settlement: Settlement,
    onDraw: (PenaltyDraw) -> Unit,
    onUpdatePenalty: (Penalty) -> Unit
) {
    val penalty = room.penalty
    val hasTargets = settlement.targetRows.isNotEmpty()
    val picking = settlement.picking && settlement.targetRows.size >= 2
    val isDraw = settlement.how.isDraw

    val heading = when {
        !hasTargets -> "🎉 전원 면제"
        picking -> if (settlement.agreeLabel != null) "🤝 합의한 방식대로 정산" else "어떻게 정산할까요?"
        settlement.how == PenaltyHow.SOLO ->
            if (settlement.soloReason == "last") "🐢 꼴찌 1명 단독 확정" else "👤 1명 단독 확정"
        else -> "${howEmoji(settlement.how)} ${settlement.howLabel}"
    }
    val sub = if (picking) {
        "대상 ${settlement.targetRows.size}명" +
            (if (settlement.totalWon > 0) " · 총 ${Formats.money(settlement.totalWon)}" else "") +
            if (settlement.agreeLabel != null) " · 미리 정한 방식이 기본 적용돼 있어요" else " · 방식을 바꾸면 바로 다시 계산돼요"
    } else {
        settlement.detail
    }

    Column(
        modifier = Modifier
            .padding(horizontal = 18.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AccentSoft)
            .padding(17.dp)
    ) {
        Text(heading, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Text(sub, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AccentInk, lineHeight = 16.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            TagChip("🎯 ${penalty.whoLabel()}")
            TagChip("✏️ ${shortWhat(penalty)}")
            if (settlement.totalWon > 0) TagChip("💰 ${Formats.money(settlement.totalWon)}")
            if (penalty.what == PenaltyWhat.FINE) TagChip("⏱ 유예 ${room.graceMinutes}분")
        }
        if (settlement.agreeLabel != null) {
            Spacer(Modifier.height(5.dp))
            AgreementTag(settlement)
        }
        Spacer(Modifier.height(12.dp))

        if (!hasTargets) {
            Text(
                "벌칙 대상이 없어요 · 오늘은 면제 🎉",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = AccentInk
            )
            return@Column
        }

        if (picking) {
            SettlePicker(room = room, settlement = settlement, onUpdatePenalty = onUpdatePenalty)
            Spacer(Modifier.height(12.dp))
        } else if (settlement.drawLocked()) {
            DrawLockedRow(settlement)
            Spacer(Modifier.height(12.dp))
        }

        when {
            isDraw -> DrawStage(room = room, settlement = settlement, onDraw = onDraw)
            settlement.how == PenaltyHow.RANK -> TierList(settlement)
            else -> ShareList(settlement)
        }
    }
}

/** 사전 합의 배지 — 정산 화면에서 방식을 바꿨으면 `(바꿈)`. */
@Composable
private fun AgreementTag(settlement: Settlement) {
    val label = settlement.agreeLabel ?: return
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            "🤝 사전 합의 · $label" + if (settlement.agreeChanged) " (바꿈)" else "",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = AccentInk,
            maxLines = 1
        )
    }
}

private fun Settlement.drawLocked(): Boolean = winnerNickname != null && how.isDraw

@Composable
private fun TagChip(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AccentInk, maxLines = 1)
    }
}

private fun shortWhat(p: Penalty): String = when (p.what) {
    PenaltyWhat.FINE -> "10분당 ${Formats.money(p.finePer10Min)}" +
        if (p.fineCapWon > 0) " · 최대 ${Formats.money(p.fineCapWon)}" else ""
    PenaltyWhat.TREAT -> "한턱 쏘기 · ${p.treatKindLabel()}"
    PenaltyWhat.PRESET -> "프리셋"
    PenaltyWhat.CUSTOM -> "직접 작성"
}

private fun howEmoji(how: PenaltyHow): String = when (how) {
    PenaltyHow.SPLIT -> "🍰"
    PenaltyHow.RANK -> "📊"
    PenaltyHow.ROULETTE -> "🎰"
    PenaltyHow.DICE -> "🎲"
    PenaltyHow.LADDER -> "🪜"
    PenaltyHow.SOLO -> "🐢"
}

/* ---------- 방식 선택 (1/N · 순위별 차등 · 1명 추첨) ---------- */

@Composable
private fun SettlePicker(room: Room, settlement: Settlement, onUpdatePenalty: (Penalty) -> Unit) {
    val tab = settlement.settleTab
    val base = room.penalty
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TabChip("🍰 1/N 나누기", tab == SettleTab.SPLIT, Modifier.weight(1f)) {
                onUpdatePenalty(base.copy(how = howForTab(SettleTab.SPLIT, settlement.how)))
            }
            TabChip("📊 순위별 차등", tab == SettleTab.RANK, Modifier.weight(1f)) {
                onUpdatePenalty(base.copy(how = howForTab(SettleTab.RANK, settlement.how)))
            }
            TabChip("🎲 1명 추첨", tab == SettleTab.DRAW, Modifier.weight(1f)) {
                onUpdatePenalty(base.copy(how = howForTab(SettleTab.DRAW, settlement.how)))
            }
        }
        when (tab) {
            SettleTab.DRAW -> {
                val method = drawMethodOf(settlement.how)
                Spacer(Modifier.height(8.dp))
                Text("추첨 방법", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Muted)
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        PenaltyHow.ROULETTE to "🎰 룰렛",
                        PenaltyHow.DICE to "🎲 주사위",
                        PenaltyHow.LADDER to "🪜 사다리"
                    ).forEach { (how, label) ->
                        TabChip(label, method == how, Modifier.weight(1f)) {
                            onUpdatePenalty(base.copy(how = how))
                        }
                    }
                }
                PickerHint(howHint(method))
            }
            SettleTab.RANK -> {
                PickerHint(howHint(PenaltyHow.RANK))
                Spacer(Modifier.height(6.dp))
                TierEditor(room = room, settlement = settlement, onUpdatePenalty = onUpdatePenalty)
            }
            SettleTab.SPLIT -> PickerHint(howHint(PenaltyHow.SPLIT))
        }
    }
}

@Composable
private fun PickerHint(text: String) {
    Text(
        text,
        fontSize = 10.5.sp,
        color = AccentInk.copy(alpha = 0.85f),
        lineHeight = 15.sp,
        modifier = Modifier.padding(top = 7.dp, start = 2.dp)
    )
}

private fun howHint(how: PenaltyHow): String = when (how) {
    PenaltyHow.SPLIT -> "벌칙 총액을 대상 전원이 똑같이 1/N로 나누어 냅니다."
    PenaltyHow.RANK -> "대상 순위에 따라 부담 비율을 다르게 나눕니다. 뒤 순위일수록 무겁게."
    PenaltyHow.ROULETTE -> "정산 화면에서 룰렛을 돌려 대상 중 1명을 뽑습니다."
    PenaltyHow.DICE -> "대상 전원이 주사위를 굴려 가장 낮은 눈이 당첨됩니다."
    PenaltyHow.LADDER -> "사다리타기 경로로 대상 중 1명이 당첨됩니다."
    PenaltyHow.SOLO -> "대상이 1명이라 자동으로 단독 확정됩니다."
}

@Composable
private fun TabChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Ink else Color.White)
            .border(1.dp, if (selected) Ink else AccentSoft, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 9.dp, horizontal = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else AccentInk,
            maxLines = 1
        )
    }
}

/** 순위별 차등 — 실제 확정된 대상 인원·순위에 맞춘 프리셋 + 비율 입력 + 합계 배지. */
@Composable
private fun TierEditor(room: Room, settlement: Settlement, onUpdatePenalty: (Penalty) -> Unit) {
    val n = settlement.targetRows.size
    val preset = room.penalty.tierPreset
    val custom = room.penalty.tierPercent
    val shown = TierMath.editorValues(preset, custom, n)
    val base = room.penalty

    Column {
        Text("기본 배분 프리셋", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Muted)
        Spacer(Modifier.height(5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TierMath.presets.forEach { item ->
                val selected = preset == item.id && custom.isEmpty()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) Ink else Color.White)
                        .border(1.dp, if (selected) Ink else AccentSoft, RoundedCornerShape(12.dp))
                        .clickable {
                            onUpdatePenalty(base.copy(tierPreset = item.id, tierPercent = emptyList()))
                        }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "${item.emoji} ${item.label}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else AccentInk,
                        maxLines = 1
                    )
                    Text(
                        TierMath.presetSub(item.id, n),
                        fontSize = 9.5.sp,
                        color = if (selected) Color.White.copy(alpha = 0.75f) else Muted,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("순위별 비율(%) 직접 수정 · 확정 대상 ${n}명 기준", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Muted)
        Spacer(Modifier.height(5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            settlement.targetRows.forEachIndexed { index, row ->
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        row.tierRankLabel.ifBlank { "${index + 1}등" },
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Muted,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(3.dp))
                    PctField(value = shown[index]) { next ->
                        val list = shown.toMutableList()
                        list[index] = next.coerceIn(0, 100)
                        onUpdatePenalty(
                            base.copy(tierPreset = TierMath.PRESET_CUSTOM, tierPercent = list)
                        )
                    }
                }
            }
        }
        val badgeSource = TierMath.badgeValues(preset, custom, n)
        val (badgeText, ok) = TierMath.badge(badgeSource)
        Spacer(Modifier.height(6.dp))
        Text(
            badgeText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (ok) Color(0xFF0F9D63) else Color(0xFFC05A00)
        )
    }
}

@Composable
private fun PctField(value: Int, onChange: (Int) -> Unit) {
    var text by remember { mutableStateOf(value.toString()) }
    LaunchedEffect(value) {
        if ((text.toIntOrNull() ?: 0) != value) text = value.toString()
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(3)
            text = digits
            onChange(digits.toIntOrNull() ?: 0)
        },
        suffix = { Text("%", fontSize = 10.sp) },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

/** 추첨 확정 후 — 쓴 게임을 3개 선택지 안에서 잠금 표시. */
@Composable
private fun DrawLockedRow(settlement: Settlement) {
    Column {
        Text("추첨 확정 · 방법 바꾸기 잠김", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Muted)
        Spacer(Modifier.height(5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                PenaltyHow.ROULETTE to "🎰 룰렛",
                PenaltyHow.DICE to "🎲 주사위",
                PenaltyHow.LADDER to "🪜 사다리"
            ).forEach { (how, label) ->
                TabChip(label, settlement.how == how, Modifier.weight(1f)) { }
            }
        }
    }
}

/* ---------- 분배 · 추첨 목록 ---------- */

@Composable
private fun ShareList(settlement: Settlement) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        settlement.targetRows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MemberPalette[settlement.rows.indexOf(row).mod(MemberPalette.size)]),
                    contentAlignment = Alignment.Center
                ) {
                    Text(row.member.nickname.take(1), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    row.member.nickname + " · " + if (row.noShow) "미도착" else Formats.lateLabel(row.lateMinutes),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    when {
                        row.amountWon > 0 -> Formats.money(row.amountWon)
                        settlement.how == PenaltyHow.SOLO -> "단독 수행"
                        else -> settlement.treatWaitText
                    },
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AccentInk
                )
            }
        }
    }
}

@Composable
private fun TierList(settlement: Settlement) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        settlement.tiers.forEach { tier ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(AccentSoft)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(tier.rankLabel, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = AccentInk)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    tier.nickname + " · " + if (tier.noShow) "미도착" else Formats.lateLabel(tier.lateMinutes),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${tier.percent}%",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Muted
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (tier.amountWon > 0 && settlement.totalWon > 0) Formats.money(tier.amountWon) else tier.weightLabel,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AccentInk
                )
            }
        }
    }
}

/* =========================================================
   추첨 무대 — 룰렛 · 주사위 · 사다리
========================================================= */

@Composable
private fun DrawStage(room: Room, settlement: Settlement, onDraw: (PenaltyDraw) -> Unit) {
    val draw = room.draw?.takeIf { it.method == settlement.how.name }
    when (settlement.how) {
        PenaltyHow.ROULETTE -> RoulettePanel(settlement = settlement, draw = draw) { winner ->
            onDraw(
                PenaltyDraw(
                    method = PenaltyHow.ROULETTE.name,
                    winnerId = winner.member.id,
                    winnerNickname = winner.member.nickname,
                    doneAtMillis = System.currentTimeMillis()
                )
            )
        }
        PenaltyHow.DICE -> DicePanel(settlement = settlement, draw = draw, onDraw = onDraw)
        PenaltyHow.LADDER -> LadderPanel(settlement = settlement, draw = draw, onDone = onDraw)
        else -> Unit
    }
}

@Composable
private fun RoulettePanel(settlement: Settlement, draw: PenaltyDraw?, onDone: (ResultRow) -> Unit) {
    val scope = rememberCoroutineScope()
    var slot by remember(draw) { mutableStateOf(draw?.winnerNickname ?: "?") }
    var spinning by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                slot,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (spinning) Accent else Ink
            )
        }
        Spacer(Modifier.height(8.dp))
        when {
            draw != null -> Text(
                "당첨! ${draw.winnerNickname} 님, 각오하세요 😈",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = AccentInk
            )
            spinning -> Text("룰렛 도는 중…", fontSize = 11.5.sp, color = Accent)
            else -> Button(
                onClick = {
                    val targets = settlement.targetRows
                    if (targets.isEmpty()) return@Button
                    spinning = true
                    scope.launch {
                        repeat(20) { i ->
                            slot = targets[i % targets.size].member.nickname
                            delay(80)
                        }
                        val winner = targets[Random.nextInt(targets.size)]
                        slot = winner.member.nickname
                        spinning = false
                        onDone(winner)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink)
            ) { Text("룰렛 돌리기", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun DicePanel(settlement: Settlement, draw: PenaltyDraw?, onDraw: (PenaltyDraw) -> Unit) {
    val scope = rememberCoroutineScope()
    var faces by remember(draw) {
        mutableStateOf(
            settlement.targetRows.associate { row ->
                row.member.id to (draw?.diceRounds?.let { rounds -> finalRollOf(rounds, row.member.id) } ?: 1)
            }
        )
    }
    var rolling by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            settlement.targetRows.chunked(4).forEach { lineRows ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    lineRows.forEach { row ->
                        val isWinner = draw?.winnerId == row.member.id
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
                            Text(
                                row.member.nickname,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isWinner) AccentInk else Ink,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Die(value = faces[row.member.id] ?: 1, highlight = isWinner)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                when {
                                    isWinner -> "당첨"
                                    draw != null -> "${faces[row.member.id] ?: 1} 눈"
                                    else -> "?"
                                },
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Muted
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        when {
            draw != null -> {
                val w = settlement.targetRows.firstOrNull { it.member.id == draw.winnerId }
                Text(
                    "가장 낮은 눈 ${w?.let { faces[it.member.id] ?: 1 } ?: 1}눈 · ${draw.winnerNickname} 당첨 🎲",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentInk
                )
            }
            rolling -> Text("주사위 굴리는 중…", fontSize = 11.5.sp, color = Accent)
            else -> Button(
                onClick = {
                    if (settlement.targetRows.isEmpty()) return@Button
                    val ids = settlement.targetRows.map { it.member.id }
                    val outcome = DrawEngine.rollDice(ids)
                    val winner = settlement.targetRows.firstOrNull { it.member.id == outcome.winnerId }
                        ?: return@Button
                    rolling = true
                    scope.launch {
                        repeat(14) {
                            faces = ids.associateWith { Random.nextInt(6) + 1 }
                            delay(95)
                        }
                        faces = ids.associateWith { outcome.finalRoll(it) }
                        delay(450)
                        rolling = false
                        onDraw(
                            PenaltyDraw(
                                method = PenaltyHow.DICE.name,
                                winnerId = winner.member.id,
                                winnerNickname = winner.member.nickname,
                                diceRounds = outcome.rounds,
                                doneAtMillis = System.currentTimeMillis()
                            )
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink)
            ) { Text("🎲 주사위 굴리기", fontWeight = FontWeight.Bold) }
        }
    }
}

private fun finalRollOf(rounds: List<Map<String, Int>>, id: String): Int {
    for (i in rounds.indices.reversed()) rounds[i][id]?.let { return it }
    return 1
}

@Composable
private fun Die(value: Int, highlight: Boolean) {
    val dots = when (value) {
        1 -> listOf(4)
        2 -> listOf(0, 8)
        3 -> listOf(0, 4, 8)
        4 -> listOf(0, 2, 6, 8)
        5 -> listOf(0, 2, 4, 6, 8)
        6 -> listOf(0, 2, 3, 5, 6, 8)
        else -> emptyList()
    }
    Canvas(Modifier.size(38.dp)) {
        drawRoundRect(color = Color.White, cornerRadius = CornerRadius(9.dp.toPx()))
        val cell = size.width / 3f
        dots.forEach { index ->
            val cx = (index % 3 + 0.5f) * cell
            val cy = (index / 3 + 0.5f) * cell
            drawCircle(
                color = if (highlight) Accent else Ink,
                radius = cell * 0.15f,
                center = Offset(cx, cy)
            )
        }
    }
}

/* ---------- 사다리타기 ---------- */

@Composable
private fun LadderPanel(settlement: Settlement, draw: PenaltyDraw?, onDone: (PenaltyDraw) -> Unit) {
    val targets = settlement.targetRows
    val scope = rememberCoroutineScope()
    val seed = remember(draw) { Random.nextLong() }
    val layout = remember(targets.size, draw) {
        if (draw != null && draw.ladderRows > 0) {
            LadderLayout(
                rows = draw.ladderRows,
                rungs = draw.ladderRungs,
                bottom = draw.ladderBottom,
                winLane = draw.ladderWinLane
            )
        } else {
            DrawEngine.buildLadder(maxOf(1, targets.size), seed)
        }
    }
    val progress = remember(targets.size, draw) {
        mutableStateListOf<Float>().apply {
            repeat(targets.size) { add(if (draw != null) 1f else 0f) }
        }
    }
    var running by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            drawLadder(
                targets = targets,
                layout = layout,
                progress = progress.toList(),
                done = draw != null
            )
        }
        Spacer(Modifier.height(8.dp))
        when {
            draw != null -> Text(
                "🪜 ${draw.winnerNickname} 당첨!",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AccentInk
            )
            running -> Text("사다리 내려가는 중…", fontSize = 11.5.sp, color = Accent)
            else -> Button(
                onClick = {
                    if (targets.isEmpty()) return@Button
                    running = true
                    scope.launch {
                        for (i in targets.indices) {
                            for (step in 0..10) {
                                progress[i] = step / 10f
                                delay(28)
                            }
                        }
                        val winner = targets.getOrNull(layout.winnerStart) ?: targets.first()
                        delay(400)
                        onDone(
                            PenaltyDraw(
                                method = PenaltyHow.LADDER.name,
                                winnerId = winner.member.id,
                                winnerNickname = winner.member.nickname,
                                ladderRows = layout.rows,
                                ladderRungs = layout.rungs,
                                ladderBottom = layout.bottom,
                                ladderWinLane = layout.winLane,
                                doneAtMillis = System.currentTimeMillis()
                            )
                        )
                        running = false
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink)
            ) { Text("🪜 사다리타기 시작", fontWeight = FontWeight.Bold) }
        }
    }
}

private fun DrawScope.drawLadder(
    targets: List<ResultRow>,
    layout: LadderLayout,
    progress: List<Float>,
    done: Boolean
) {
    val n = targets.size
    if (n == 0) return
    val marginX = 22.dp.toPx()
    val yTop = 30.dp.toPx()
    val yBottom = size.height - 22.dp.toPx()
    val xs = FloatArray(n) { i ->
        if (n == 1) size.width / 2f else marginX + i * (size.width - marginX * 2) / (n - 1)
    }
    fun yRow(r: Int): Float = yTop + (r + 1) * (yBottom - yTop) / (layout.rows + 1)

    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        textSize = 10.sp.toPx()
        textAlign = android.graphics.Paint.Align.CENTER
    }

    for (i in 0 until n) {
        drawLine(Color(0xFFE2DDD1), Offset(xs[i], yTop), Offset(xs[i], yBottom), strokeWidth = 2.dp.toPx())
    }
    layout.rungs.forEach { rung ->
        val y = yRow(rung[0])
        drawLine(
            Color(0xFFD6CFC0),
            Offset(xs[rung[1]], y),
            Offset(xs[rung[1] + 1], y),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
    targets.forEachIndexed { i, row ->
        paint.color = android.graphics.Color.parseColor("#3B3A32")
        drawContext.canvas.nativeCanvas.drawText(row.member.nickname, xs[i], 16.dp.toPx(), paint)
        val isWin = done && i == layout.winnerStart
        paint.color = android.graphics.Color.parseColor(
            when {
                isWin -> "#FF4B23"
                done -> "#A9A294"
                else -> "#C9C3B7"
            }
        )
        val label = when {
            !done -> "?"
            layout.bottom[i] == layout.winLane -> "당첨"
            else -> "면제"
        }
        drawContext.canvas.nativeCanvas.drawText(label, xs[i], size.height - 6.dp.toPx(), paint)
    }
    targets.forEachIndexed { i, _ ->
        val p = progress.getOrElse(i) { 0f }
        if (p <= 0f) return@forEachIndexed
        val pts = mutableListOf(Offset(xs[i], yTop))
        var cur = i
        for (r in 0 until layout.rows) {
            val rung = layout.rungs.firstOrNull { it[0] == r && (it[1] == cur || it[1] == cur - 1) } ?: continue
            val next = if (rung[1] == cur) cur + 1 else cur - 1
            pts.add(Offset(xs[cur], yRow(r)))
            pts.add(Offset(xs[next], yRow(r)))
            cur = next
        }
        pts.add(Offset(xs[cur], yBottom))
        val win = done && i == layout.winnerStart
        drawPolyline(
            points = pts,
            progress = p,
            color = if (win) Accent else Color(0xFFCFC8B9),
            width = if (win) 3.5.dp.toPx() else 2.5.dp.toPx()
        )
    }
}

private fun DrawScope.drawPolyline(points: List<Offset>, progress: Float, color: Color, width: Float) {
    var total = 0f
    for (i in 1 until points.size) total += (points[i] - points[i - 1]).getDistance()
    if (total <= 0f) return
    var remaining = total * progress.coerceIn(0f, 1f)
    for (i in 1 until points.size) {
        if (remaining <= 0f) break
        val a = points[i - 1]
        val b = points[i]
        val seg = (b - a).getDistance()
        if (seg <= 0f) continue
        val t = (remaining / seg).coerceAtMost(1f)
        drawLine(color, a, a + (b - a) * t, strokeWidth = width, cap = StrokeCap.Round)
        remaining -= seg
    }
}

/* =========================================================
   공유 카드 — 단톡방에 캡처해 보내는 결과 카드
========================================================= */

@Composable
private fun ShareCard(room: Room, settlement: Settlement) {
    val penaltyValue: String
    val penaltySub: String
    when {
        settlement.targetRows.isEmpty() -> {
            penaltyValue = "벌칙 면제 🎉"
            penaltySub = "대상이 없어요"
        }
        settlement.how == PenaltyHow.SOLO -> {
            penaltyValue = settlement.targetRows[0].member.nickname + " 단독 확정"
            penaltySub = if (settlement.soloReason == "last") "꼴찌 1명 단독 확정 · 추첨/분배 없음" else "대상 1명 · 자동 단독 확정"
        }
        settlement.how == PenaltyHow.SPLIT -> {
            penaltyValue = when {
                settlement.totalWon > 0 -> Formats.money(settlement.totalWon)
                settlement.what == PenaltyWhat.TREAT -> "총액 입력 대기"
                else -> "${settlement.targetRows.size}명 함께 수행"
            }
            penaltySub = "1/N 나누기 · " + settlement.targetRows.joinToString(", ") { it.member.nickname }
        }
        settlement.how == PenaltyHow.RANK -> {
            penaltyValue = when {
                settlement.totalWon > 0 -> "총 ${Formats.money(settlement.totalWon)}"
                settlement.what == PenaltyWhat.TREAT -> "총액 입력 대기"
                else -> "순위별 수행"
            }
            penaltySub = "순위별 차등 · " + settlement.tiers.joinToString(" · ") { "${it.rankLabel} ${it.percent}%" }
        }
        settlement.winnerNickname != null -> {
            penaltyValue = settlement.winnerNickname + " 당첨"
            penaltySub = if (settlement.totalWon > 0) "${Formats.money(settlement.totalWon)} 부담" else "벌칙 확정"
        }
        else -> {
            penaltyValue = "${settlement.howLabel} 대기"
            penaltySub = "대상 ${settlement.targetRows.size}명 · 아래에서 게임을 골라 추첨하세요"
        }
    }

    Box(
        modifier = Modifier
            .padding(horizontal = 18.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Ink)
            .padding(20.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(7.dp)
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Accent)
                )
                Spacer(Modifier.width(6.dp))
                Text("선착순", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.weight(1f))
                Text(
                    "${Formats.date(room.atMillis)} ${Formats.time(room.atMillis)}",
                    fontSize = 10.5.sp,
                    color = Color.White.copy(alpha = 0.45f)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                room.title,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp,
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text("📍 ${room.place.name}", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.5f))

            Spacer(Modifier.height(14.dp))
            settlement.rows.forEachIndexed { index, row ->
                val label = when {
                    row.noShow -> "미도착"
                    row.lateMinutes <= 0 -> "${-row.lateMinutes}분 일찍"
                    else -> "${row.lateMinutes}분 지각"
                }
                val labelColor = when {
                    row.noShow || row.lateMinutes > 0 -> Color(0xFFFF7A55)
                    index == 0 -> Color(0xFFB7E77F)
                    else -> Color.White.copy(alpha = 0.55f)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.medal.ifEmpty { if (row.noShow) "–" else "${index + 1}" },
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.width(26.dp)
                    )
                    Text(
                        row.member.nickname,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = labelColor)
                }
            }

            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .padding(13.dp)
            ) {
                Text(
                    settlement.headline,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.5f)
                )
                Spacer(Modifier.height(4.dp))
                Text(penaltyValue, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text(penaltySub, fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f), lineHeight = 16.sp)
                if (settlement.what == PenaltyWhat.CUSTOM && room.penalty.customRule.isNotBlank()) {
                    Text(
                        room.penalty.customRule,
                        fontSize = 10.5.sp,
                        color = Color.White.copy(alpha = 0.55f),
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                if (settlement.how == PenaltyHow.RANK && settlement.tiers.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    settlement.tiers.forEach { tier ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(tier.rankLabel, fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.5f), modifier = Modifier.width(38.dp))
                            Text(tier.nickname, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                            Text("${tier.percent}%", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.6f))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (tier.amountWon > 0 && settlement.totalWon > 0) Formats.money(tier.amountWon) else tier.weightLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row {
                Text("lop.app", fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.3f))
                Spacer(Modifier.weight(1f))
                Text("v0.0.06 (0006) · 먼저 오면 이기는 약속", fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.3f))
            }
        }
    }
}

/* =========================================================
   결과 목록
========================================================= */

@Composable
private fun ResultLine(row: ResultRow, settlement: Settlement) {
    val amountText = when {
        row.amountWon > 0 -> Formats.money(row.amountWon) +
            if (settlement.how == PenaltyHow.RANK) " · ${row.tierPercent}%" else ""
        settlement.how == PenaltyHow.RANK && row.isTarget -> row.weightLabel
        settlement.how.isShare && row.isTarget &&
            (settlement.what == PenaltyWhat.PRESET || settlement.what == PenaltyWhat.CUSTOM) -> "수행"
        settlement.how.isDraw && row.isWinner -> "당첨"
        settlement.how.isDraw && row.isTarget -> if (settlement.winnerNickname == null) "추첨 대기" else "면제"
        else -> "-"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${row.rank}",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = Muted,
            modifier = Modifier.width(24.dp)
        )
        Text(row.member.nickname, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(
            if (row.noShow) "미도착" else Formats.lateLabel(row.lateMinutes),
            fontSize = 11.5.sp,
            color = Muted,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(12.dp))
        Text(amountText, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Accent)
    }
}
