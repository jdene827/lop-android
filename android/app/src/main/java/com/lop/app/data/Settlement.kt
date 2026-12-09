package com.lop.app.data

import com.lop.app.data.model.Participant
import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyHow
import com.lop.app.data.model.PenaltyWhat
import com.lop.app.data.model.PenaltyWho
import com.lop.app.data.model.Room
import com.lop.app.data.model.SettleTab
import com.lop.app.data.model.TreatAgree
import com.lop.app.data.model.settleTabOf
import com.lop.app.util.Formats

data class ResultRow(
    val member: Participant,
    val arrivedAtMillis: Long?,
    val lateMinutes: Int,
    val chargedMinutes: Int,
    val amountWon: Int,
    val rank: Int,
    val medal: String,
    val noShow: Boolean,
    val isTarget: Boolean = false,
    val isWinner: Boolean = false,
    /** 순위별 차등: 이 사람의 부담 비율(%) */
    val tierPercent: Int = 0,
    /** 순위별 차등: 이 사람의 순위 라벨 (2등 · 3등 · 꼴찌) */
    val tierRankLabel: String = ""
) {
    /** 순위별 차등에서 금액이 없을 때 보여 줄 강도 배지 */
    val weightLabel: String get() = TierMath.weightLabel(tierPercent)
}

/** 순위별 차등 한 줄 (정산 카드 · 공유 카드 · 결과 목록 공용). */
data class TierRow(
    val memberId: String,
    val nickname: String,
    val rankLabel: String,
    val percent: Int,
    val amountWon: Int,
    val weightLabel: String,
    val noShow: Boolean,
    val lateMinutes: Int
)

data class Settlement(
    val rows: List<ResultRow>,
    val lateCount: Int,
    val noShowCount: Int,
    val onTimeCount: Int,
    val totalWon: Int,
    val headline: String,
    val detail: String,
    val what: PenaltyWhat = PenaltyWhat.FINE,
    /** 실제 계산 방식 — 대상 1명(또는 꼴찌만)이면 [PenaltyHow.SOLO] */
    val how: PenaltyHow = PenaltyHow.SPLIT,
    val whoLabel: String = "",
    val howLabel: String = "",
    val targetRows: List<ResultRow> = emptyList(),
    /** 순위별 차등 내역 (how == RANK 일 때만) */
    val tiers: List<TierRow> = emptyList(),
    /** 아직 룰렛/주사위/사다리를 돌리지 않았으면 true */
    val pendingDraw: Boolean = false,
    val winnerNickname: String? = null,
    /** 대상이 1명이 된 이유 — last: 꼴찌만 / single: 그냥 1명 / null: 아님 */
    val soloReason: String? = null,
    /** 정산 화면에서 방식을 고를 수 있는 상태(추첨 전 · 대상 2명 이상) */
    val picking: Boolean = false,
    /** 정산 화면 1차 탭 (1/N · 순위별 차등 · 1명 추첨) */
    val settleTab: SettleTab = SettleTab.SPLIT,
    /** 한턱 쏘기 사전 합의 한 줄 (한턱이 아니면 null) */
    val agreeLabel: String? = null,
    /** 정산 화면에서 합의와 다른 방식을 골랐는지 */
    val agreeChanged: Boolean = false,
    /** 한턱 쏘기인데 총액이 0원이라 금액 입력을 기다리는 상태 */
    val needTreatAmount: Boolean = false
) {
    val hasLate: Boolean get() = lateCount > 0
    val hasTargets: Boolean get() = targetRows.isNotEmpty()
    val treatWaitText: String get() = if (what == PenaltyWhat.TREAT) "금액 입력 대기" else "함께 수행"
}

/**
 * 지각 판정 · 벌칙(누구에게 · 무엇을 · 어떻게) 계산.
 * 프로토타입(prototype.html v0.0.06)의 `buildResult()` 와 같은 규칙입니다.
 *
 * 순서
 *  1) 도착 순위·지각(유예 제외) 계산
 *  2) 누구에게(who) 로 대상 선정 — 대상 0명이면 면제
 *  3) 무엇을(what) 으로 총액 — 벌금은 지각 기반, 한턱은 정산 화면 입력 총액
 *  4) 어떻게(how) — 대상 1명(꼴찌만 포함)은 단독 확정(SOLO),
 *     2명 이상은 1/N · 순위별 차등 · 1명 추첨(룰렛·주사위·사다리)
 */
object PenaltyCalculator {

    private val medals = listOf("🥇", "🥈", "🥉")

    fun calculate(room: Room, nowMillis: Long): Settlement {
        val settledAt = room.settledAtMillis ?: nowMillis
        val grace = room.graceMinutes
        val penalty = room.penalty

        data class Raw(val member: Participant, val arrived: Long?, val late: Int)

        val raws = room.members.map { member ->
            val arrived = member.arrivedAtMillis
            val late = if (arrived != null) {
                ((arrived - room.atMillis) / 60_000L).toInt()
            } else {
                (((settledAt - room.atMillis) / 60_000L).toInt()).coerceAtLeast(0)
            }
            Raw(member, arrived, late)
        }

        val arrivedRows = raws.filter { it.arrived != null }.sortedBy { it.arrived ?: Long.MAX_VALUE }
        val missingRows = raws.filter { it.arrived == null }.map { it.copy(late = it.late.coerceAtLeast(0)) }
        val ordered = arrivedRows + missingRows

        val baseRows = ordered.mapIndexed { index, raw ->
            val noShow = raw.arrived == null
            val charged = if (noShow) 0 else (raw.late - grace).coerceAtLeast(0)
            ResultRow(
                member = raw.member,
                arrivedAtMillis = raw.arrived,
                lateMinutes = raw.late,
                chargedMinutes = charged,
                amountWon = 0,
                rank = index + 1,
                medal = if (!noShow && index < medals.size) medals[index] else "",
                noShow = noShow
            )
        }

        // ---- ① 누구에게 ----
        val targets: List<ResultRow> = when (penalty.who) {
            PenaltyWho.ALL_EXCEPT_FIRST -> baseRows.drop(1)
            PenaltyWho.LAST_ONLY -> baseRows.takeLast(1)
            PenaltyWho.LATE_ONLY -> baseRows.filter { it.chargedMinutes > 0 || it.noShow }
        }

        // ---- ② 무엇을 → 총액 ----
        val total = when (penalty.what) {
            PenaltyWhat.FINE -> targets.sumOf { penalty.fineFor(it.chargedMinutes) }
            PenaltyWhat.TREAT -> penalty.treatTotal()
            PenaltyWhat.CUSTOM -> 0
            PenaltyWhat.PRESET -> 0
        }

        // ---- 어떻게: 대상 1명이면 방식 선택 없이 단독 확정 ----
        val soloReason = when {
            penalty.isSoloWho -> "last"
            targets.size == 1 -> "single"
            else -> null
        }
        val how: PenaltyHow = if (soloReason != null) {
            PenaltyHow.SOLO
        } else {
            when {
                penalty.how == PenaltyHow.RANK -> PenaltyHow.RANK
                penalty.how.isDraw -> penalty.how
                else -> PenaltyHow.SPLIT
            }
        }

        val draw = room.draw?.takeIf { it.method == how.name }
        val winnerId = draw?.winnerId?.takeIf { it.isNotBlank() }
        val perPerson = mutableMapOf<String, Int>()
        var tierRows: List<TierRow> = emptyList()
        val percentById = mutableMapOf<String, Int>()
        val rankLabelById = mutableMapOf<String, String>()

        if (penalty.what == PenaltyWhat.FINE) {
            targets.forEach { row ->
                perPerson[row.member.id] = penalty.fineFor(row.chargedMinutes)
            }
        } else {
            when {
                how.isShare && targets.isNotEmpty() -> {
                    val share = total / targets.size
                    val remainder = total - share * targets.size
                    targets.forEachIndexed { index, row ->
                        perPerson[row.member.id] = share + if (index < remainder) 1 else 0
                    }
                }
                how == PenaltyHow.RANK -> {
                    val pcts = TierMath.percents(penalty.tierPreset, penalty.tierPercent, targets.size)
                    val amounts = TierMath.amounts(total, pcts)
                    tierRows = targets.mapIndexed { index, row ->
                        val label = TierMath.rankLabel(row.rank, ordered.size)
                        percentById[row.member.id] = pcts[index]
                        rankLabelById[row.member.id] = label
                        perPerson[row.member.id] = amounts[index]
                        TierRow(
                            memberId = row.member.id,
                            nickname = row.member.nickname,
                            rankLabel = label,
                            percent = pcts[index],
                            amountWon = amounts[index],
                            weightLabel = TierMath.weightLabel(pcts[index]),
                            noShow = row.noShow,
                            lateMinutes = row.lateMinutes
                        )
                    }
                }
                winnerId != null && total > 0 -> {
                    perPerson[winnerId] = total
                }
            }
        }

        val rows = baseRows.map { row ->
            val amount = perPerson[row.member.id] ?: 0
            row.copy(
                amountWon = amount,
                isTarget = targets.any { it.member.id == row.member.id },
                isWinner = row.member.id == winnerId,
                tierPercent = percentById[row.member.id] ?: 0,
                tierRankLabel = rankLabelById[row.member.id] ?: ""
            )
        }

        val targetRows = rows.filter { it.isTarget }
        val lateCount = rows.count { it.chargedMinutes > 0 }
        val noShowCount = rows.count { it.noShow }
        val onTimeCount = rows.count { !it.noShow && it.chargedMinutes == 0 }
        val moneyText = if (total > 0) Formats.money(total) else ""
        val needTreatAmount = penalty.what == PenaltyWhat.TREAT && total <= 0

        val detail = when {
            targets.isEmpty() -> "벌칙 대상이 없어요 · 오늘은 면제 🎉"
            how == PenaltyHow.SOLO ->
                (if (soloReason == "last") "꼴찌 " else "대상 1명 · ") + targets[0].member.nickname + " 단독 확정" +
                    if (moneyText.isNotEmpty()) " · $moneyText 부담" else " · 벌칙 수행"
            how == PenaltyHow.SPLIT ->
                if (needTreatAmount) {
                    "대상 ${targets.size}명 · 위에서 실제 결제 금액을 입력해 주세요"
                } else if (targets.size == 1) {
                    "대상 1명 · " + if (moneyText.isNotEmpty()) "$moneyText 부담" else "벌칙 수행"
                } else {
                    "대상 ${targets.size}명 · " + if (moneyText.isNotEmpty()) "${moneyText}을 1/N로 나눠 냅니다" else "이 함께 수행합니다"
                }
            how == PenaltyHow.RANK -> {
                val pctText = tierRows.joinToString(" · ") { "${it.percent}%" }
                if (moneyText.isNotEmpty()) {
                    "대상 ${targets.size}명 · 총 $moneyText" + "을 순위별($pctText)로 나눠 냅니다"
                } else {
                    "대상 ${targets.size}명 · 순위별 강도($pctText)로 수행합니다"
                }
            }
            draw != null -> "당첨 ${draw.winnerNickname}" + if (moneyText.isNotEmpty()) " · $moneyText 부담" else " · 벌칙 수행"
            else -> "대상 ${targets.size}명 · ${penalty.howLabel(how)}로 1명 추첨 대기"
        }

        val howLabelText = when (how) {
            PenaltyHow.SOLO -> if (soloReason == "last") "꼴찌 1명 단독 확정" else "1명 단독 확정"
            PenaltyHow.RANK -> "순위별 차등"
            PenaltyHow.SPLIT -> "1/N 나누기"
            else -> "1명 추첨(${penalty.howLabel(how)})"
        }

        // 한턱 쏘기 사전 합의 배지
        val agree = if (penalty.what == PenaltyWhat.TREAT && !penalty.isSoloWho) penalty.treatAgreeOf() else null
        val agreeLabel = if (penalty.what == PenaltyWhat.TREAT) {
            penalty.treatAgreeSummary(targetRows.size.coerceAtLeast(1))
        } else null
        val agreeChanged = agree != null && how != PenaltyHow.SOLO && settleTabOf(how) != settleTabOf(
            when (agree) {
                TreatAgree.RANK -> PenaltyHow.RANK
                TreatAgree.DRAW -> PenaltyHow.ROULETTE
                TreatAgree.SPLIT -> PenaltyHow.SPLIT
            }
        )

        return Settlement(
            rows = rows,
            lateCount = lateCount,
            noShowCount = noShowCount,
            onTimeCount = onTimeCount,
            totalWon = total,
            headline = penalty.summary(),
            detail = detail,
            what = penalty.what,
            how = how,
            whoLabel = penalty.whoLabel(),
            howLabel = howLabelText,
            targetRows = targetRows,
            tiers = tierRows,
            pendingDraw = how.isDraw && targets.isNotEmpty() && draw == null,
            winnerNickname = draw?.winnerNickname,
            soloReason = soloReason,
            picking = penalty.what != PenaltyWhat.FINE && draw == null && targets.size >= 2,
            settleTab = settleTabOf(how),
            agreeLabel = agreeLabel,
            agreeChanged = agreeChanged,
            needTreatAmount = needTreatAmount
        )
    }

    /** 대상자 순위별 한 줄 — 정산 화면 · 공유 카드 공용. */
    fun targetSummaryLine(row: ResultRow, settlement: Settlement): String {
        val late = if (row.noShow) "미도착" else Formats.lateLabel(row.lateMinutes)
        return row.member.nickname + " · " + late
    }

    /** 카카오톡 단톡방에 붙여넣을 결과 텍스트. */
    fun shareText(room: Room, settlement: Settlement): String {
        val sb = StringBuilder()
        sb.appendLine("🎯 선착순 결과 · ${room.title}")
        sb.appendLine("📅 ${Formats.dateTime(room.atMillis)} · ${room.place.name}")
        sb.appendLine()
        settlement.rows.forEach { row ->
            val medal = when {
                row.medal.isNotEmpty() -> row.medal
                row.noShow -> "–"
                else -> "${row.rank}."
            }
            val late = if (row.noShow) "미도착" else Formats.lateLabel(row.lateMinutes)
            val amount = when {
                row.amountWon <= 0 -> ""
                settlement.how == PenaltyHow.RANK -> " · ${Formats.money(row.amountWon)} (${row.tierPercent}%)"
                else -> " · ${Formats.money(row.amountWon)}"
            }
            sb.appendLine("$medal ${row.member.nickname} · $late$amount")
        }
        sb.appendLine()
        sb.appendLine("💰 ${settlement.headline}")
        sb.appendLine("🎯 ${settlement.whoLabel} · ${settlement.howLabel}")
        sb.appendLine(settlement.detail)
        if (settlement.targetRows.isNotEmpty()) {
            sb.appendLine("대상자: " + settlement.targetRows.joinToString(", ") { it.member.nickname })
            if (settlement.how == PenaltyHow.RANK && settlement.tiers.isNotEmpty()) {
                settlement.tiers.forEach { tier ->
                    val value = if (settlement.totalWon > 0) Formats.money(tier.amountWon) else tier.weightLabel
                    sb.appendLine("· ${tier.rankLabel} ${tier.nickname} (${tier.percent}% · $value)")
                }
            }
            if (settlement.what == PenaltyWhat.TREAT) {
                sb.appendLine(
                    "한턱 쏘기(${room.penalty.treatKindLabel()}) · 실제 결제 " +
                        if (settlement.totalWon > 0) Formats.money(settlement.totalWon) else "금액 입력 대기"
                )
            }
            if (settlement.what == PenaltyWhat.CUSTOM && room.penalty.customRule.isNotBlank()) {
                sb.appendLine(room.penalty.customRule)
            }
            if (settlement.what == PenaltyWhat.PRESET && room.penalty.presetRule.isNotBlank()) {
                sb.appendLine(room.penalty.presetRule)
            }
            settlement.winnerNickname?.let { sb.appendLine("추첨 결과: $it 당첨") }
        } else {
            sb.appendLine("지각자 없음 · 벌칙 면제 🎉")
        }
        sb.appendLine()
        sb.append("👉 나도 선착순 하기: ${room.inviteLink()}")
        return sb.toString()
    }
}
