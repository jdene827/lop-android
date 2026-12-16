package com.lop.app.data.model

import com.lop.app.data.TierMath
import com.lop.app.util.Formats

/**
 * LOP (Last One Pays / 선착순) — 약속방 데이터 모델.
 * Firestore 에 그대로 저장할 수 있도록 모든 필드에 기본값을 둡니다.
 */

/**
 * 약속방 참가자(Participant).
 *
 * 위치는 "마지막으로 공유한 위치"만 남깁니다.
 * - 앱을 열었거나 [📍 내 위치 공유/갱신] 을 누른 순간에만 갱신됩니다.
 * - 24시간 백그라운드 추적(ACCESS_BACKGROUND_LOCATION)은 사용하지 않습니다.
 */
data class Participant(
    val id: String = "",
    val nickname: String = "",
    val isMe: Boolean = false,
    /** 데모용: 약속 시각 대비 도착 예정(분). 음수면 일찍 도착. */
    val plannedOffsetMin: Int = 0,
    /** 데모용: 출발 시점의 목적지까지 거리(m). */
    val baseDistanceMeters: Int = 2000,
    val arrivedAtMillis: Long? = null,
    val lastDistanceMeters: Int? = null,
    /** 마지막으로 공유한 위치(위도/경도). 아직 공유 전이면 null. */
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    /** 마지막 위치가 갱신된 시각(밀리초). 지도에 "3분 전" 처럼 표시합니다. */
    val lastLocationUpdatedAtMillis: Long? = null,
    /** 이 약속의 벌칙에 OK 한 시각. null 이면 아직 대기 중. */
    val agreedAtMillis: Long? = null
) {
    val hasAgreed: Boolean get() = agreedAtMillis != null
}

data class Place(
    val name: String = "",
    val address: String = "",
    val lat: Double? = null,
    val lng: Double? = null
)

/* =========================================================
   2단 벌칙 엔진 — 누구에게(who) / 무엇을(what)
   · 분배·정산 방식(how)은 정산 화면에서 고릅니다.
   · 한턱 쏘기만 만들 때 「사전 합의(treatAgree)」로 미리 정해 둡니다.
========================================================= */

/** ② 무엇을 · 벌칙 내용 */
enum class PenaltyWhat {
    /** 벌금 — 10분당 금액 + 최대 한도 */
    FINE,
    /** 한턱 쏘기 — 커피 / 밥 / 술 / 직접 입력 (금액은 정산 화면에서) */
    TREAT,
    /** 재밌는 벌칙 프리셋 (8종, 제목·규칙 수정 가능) */
    PRESET,
    /** 직접 입력 — 제목 + 상세 규칙(글자 전용, 금액 없음) */
    CUSTOM
}

/**
 * 분배/정산 방식.
 * 저장되는 값은 SPLIT · RANK · ROULETTE · DICE · LADDER 이고,
 * [SOLO] 는 대상이 1명(또는 꼴찌만)일 때 계산에서만 쓰는 값입니다.
 */
enum class PenaltyHow {
    /** 1/N 나누기 — 대상 전원이 총액을 똑같이 나눠 부담 */
    SPLIT,
    /** 순위별 차등 — 대상 순위별 비율(%)로 부담 */
    RANK,
    /** 룰렛 — 대상 중 1명 추첨 */
    ROULETTE,
    /** 주사위 — 가장 낮은 눈이 당첨 */
    DICE,
    /** 사다리타기 — 경로로 1명 추첨 */
    LADDER,
    /** 계산 전용: 대상 1명 단독 확정 (저장하지 않음) */
    SOLO;

    /** 룰렛 · 주사위 · 사다리 (1명 추첨 계열) */
    val isDraw: Boolean get() = this == ROULETTE || this == DICE || this == LADDER

    /** 금액을 비율로 나누는 방식 (1/N · 단독) */
    val isShare: Boolean get() = this == SPLIT || this == SOLO
}

/** ① 누구에게 · 벌칙 대상 */
enum class PenaltyWho {
    /** 1등만 빼고 전원 (정시에 모두 와도 2등~꼴찌까지 대상) */
    ALL_EXCEPT_FIRST,
    /** 유예를 넘긴 지각생만 */
    LATE_ONLY,
    /** 가장 늦게 온 꼴찌 1명만 — 단독 확정 */
    LAST_ONLY
}

/** 정산 화면의 1차 선택지 3개 (1/N · 순위별 차등 · 1명 추첨). */
enum class SettleTab { SPLIT, RANK, DRAW }

/** 정산 화면 1차 탭 → 실제 저장 값. 추첨은 기본 룰렛을 잡아 둡니다. */
fun settleTabOf(how: PenaltyHow): SettleTab = when {
    how.isDraw -> SettleTab.DRAW
    how == PenaltyHow.RANK -> SettleTab.RANK
    else -> SettleTab.SPLIT
}

/** 1명 추첨 탭에서 고른 게임 — 추첨 계열이 아니면 기본 룰렛. */
fun drawMethodOf(how: PenaltyHow): PenaltyHow =
    if (how.isDraw) how else PenaltyHow.ROULETTE

/** 탭 → 저장할 how 값 (추첨은 현재 고른 게임을 유지). */
fun howForTab(tab: SettleTab, current: PenaltyHow): PenaltyHow = when (tab) {
    SettleTab.SPLIT -> PenaltyHow.SPLIT
    SettleTab.RANK -> PenaltyHow.RANK
    SettleTab.DRAW -> drawMethodOf(current)
}

/**
 * 한턱 쏘기의 「사전 합의 · 분배/정산 방식」.
 * 꼴찌만(대상 1명)이면 나눌 필요가 없어 선택지 자체를 쓰지 않습니다.
 */
enum class TreatAgree { SPLIT, RANK, DRAW }

data class PenaltyPreset(
    val id: String,
    val emoji: String,
    val titleKo: String,
    val titleEn: String,
    val ruleKo: String,
    val ruleEn: String
) {
    val title: String get() = if (java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)) titleKo else titleEn
    val rule: String get() = if (java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)) ruleKo else ruleEn
}

/** 재밌는 벌칙 프리셋 8종. */
object PenaltyPresets {
    val all: List<PenaltyPreset> = listOf(
        PenaltyPreset("praise", "💬", "가게 직원분께 칭찬 한마디 하기", "Compliment store staff warmly", "주문이나 계산할 때 직원분께 진심 어린 칭찬을 한마디 크게 합니다.", "Give a warm, sincere compliment to the staff when ordering or paying."),
        PenaltyPreset("exphoto", "🤣", "카톡 프사 24시간 엽사(친구가 고른 사진)", "Funny profile picture for 24h", "친구가 골라 준 엽사로 24시간 동안 프사를 바꿉니다.", "Change profile picture to a funny photo chosen by a friend for 24 hours."),
        PenaltyPreset("heart", "💖", "거울 앞 하트 셀카 단톡방 인증", "Heart selfie in front of mirror", "거울 앞에서 하트 포즈 셀카를 찍어 단톡방에 올립니다.", "Take a heart-pose selfie in front of a mirror and share it in chat."),
        PenaltyPreset("dance", "🕺", "10초 릴스/쇼츠 댄스 찍히기", "10-second dance video", "10초짜리 댄스 영상을 찍어 단톡방에 공유합니다.", "Record and share a 10-second dance video in chat."),
        PenaltyPreset("shuttle", "🥄", "물·수저·잔 심부름 셔틀 전담", "Water & utensils errand runner", "모임이 끝날 때까지 물·수저·잔 심부름을 전담합니다.", "Take charge of fetching water, utensils, and glasses until the meeting ends."),
        PenaltyPreset("matzip", "🍱", "다음 모임 맛집 3곳 찾아 투표 올리기", "Find 3 restaurants for next meetup", "다음 모임 후보 맛집 3곳을 찾아 단톡방에 투표를 올립니다.", "Find 3 candidate restaurants for the next meeting and create a poll."),
        PenaltyPreset("toast", "🥂", "즉석 3행시 건배사 하기", "Impromptu 3-line acrostic toast", "그 자리에서 3행시 건배사를 지어 외칩니다.", "Make up and deliver an impromptu 3-line acrostic toast on the spot."),
        PenaltyPreset("senior", "🎩", "오늘 하루 1등에게 \"선배님/주인님\" 호칭 쓰기", "Call 1st place \"Senior/Master\"", "오늘 하루 동안 1등을 선배님 또는 주인님으로 부릅니다.", "Call the 1st place winner \"Senior\" or \"Master\" all day long.")
    )

    fun byId(id: String): PenaltyPreset = all.firstOrNull { it.id == id } ?: all.first()
}

/** 한턱 쏘기 종류 — 금액은 정하지 않고 종류·이름만 고릅니다. */
data class TreatKind(val id: String, val labelKo: String, val labelEn: String, val emoji: String) {
    val label: String get() = if (java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)) labelKo else labelEn
}

object TreatKinds {
    val all: List<TreatKind> = listOf(
        TreatKind("coffee", "커피", "Coffee", "☕"),
        TreatKind("meal", "밥", "Meal", "🍚"),
        TreatKind("drinks", "술", "Drinks", "🍶"),
        TreatKind("custom", "직접 입력", "Custom", "✏️")
    )

    fun byId(id: String): TreatKind = all.firstOrNull { it.id == id } ?: all.first()
}

data class Penalty(
    /** ② 무엇을 */
    val what: PenaltyWhat = PenaltyWhat.FINE,
    /**
     * 분배/정산 방식.
     * 만들 때는 한턱 쏘기의 사전 합의([treatAgree])만 반영되고,
     * 실제 값은 정산 화면에서 고릅니다. (대상 1명이면 계산에서 SOLO)
     */
    val how: PenaltyHow = PenaltyHow.SPLIT,
    /** ① 누구에게 */
    val who: PenaltyWho = PenaltyWho.LATE_ONLY,

    /** 벌금: 10분당 금액(원) */
    val finePer10Min: Int = 1000,
    /** 벌금: 최대 한도(원). 0 이면 한도 없음 */
    val fineCapWon: Int = 10000,

    /** 한턱 쏘기: coffee / meal / drinks / custom */
    val treatKind: String = "coffee",
    /** 한턱 쏘기: 항목 이름(글자). 예) 술, 떡볶이, 삼겹살 */
    val treatLabel: String = if (java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)) "커피" else "Coffee",
    /** 한턱 쏘기: 정산 화면에서 입력한 실제 결제 총액(원). 데모 기본 60,000원 */
    val treatActual: Int = DEFAULT_TREAT_ACTUAL,
    /** 한턱 쏘기: 만들 때 미리 합의한 분배/정산 방식 */
    val treatAgree: TreatAgree = TreatAgree.SPLIT,

    /** 순위별 차등: ramp(뒤로 갈수록 가중) / last(꼴찌 몰빵형) / custom(직접 입력) */
    val tierPreset: String = "ramp",
    /** 순위별 차등: 직접 입력한 비율(%). 비어 있으면 프리셋을 씁니다. */
    val tierPercent: List<Int> = emptyList(),

    /** 직접 입력: 제목 + 상세 규칙 (글자 전용) */
    val customTitle: String = "",
    val customRule: String = "",

    /** 재밌는 프리셋: 선택한 프리셋 id + 수정 가능한 제목/규칙 */
    val presetId: String = "praise",
    val presetTitle: String = PenaltyPresets.all.first().title,
    val presetRule: String = PenaltyPresets.all.first().rule,
) {
    companion object {
        /** 한턱 쏘기 총액 입력칸의 데모 기본값 (프로토타입 TREAT_DEMO_TOTAL 과 동일) */
        const val DEFAULT_TREAT_ACTUAL = 60_000
    }

    val preset: PenaltyPreset get() = PenaltyPresets.byId(presetId)

    /** 꼴찌만 — 대상이 1명으로 확정되므로 분배·추첨이 필요 없습니다. */
    val isSoloWho: Boolean get() = who == PenaltyWho.LAST_ONLY

    /** 실제 계산 방식 — 꼴찌만이면 저장된 how 와 무관하게 단독 확정. */
    val effectiveHow: PenaltyHow get() = if (isSoloWho) PenaltyHow.SOLO else how

    fun whoLabel(): String {
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        return when (who) {
            PenaltyWho.ALL_EXCEPT_FIRST -> if (isKo) "1등 제외 전원" else "Everyone except 1st"
            PenaltyWho.LATE_ONLY -> if (isKo) "지각생만" else "Latecomers only"
            PenaltyWho.LAST_ONLY -> if (isKo) "꼴찌만" else "Last place only"
        }
    }

    fun howLabel(how: PenaltyHow = this.effectiveHow): String {
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        return when (how) {
            PenaltyHow.SPLIT -> if (isKo) "1/N 나누기" else "1/N Split"
            PenaltyHow.RANK -> if (isKo) "순위별 차등" else "Rank Tiers"
            PenaltyHow.ROULETTE -> if (isKo) "룰렛" else "Roulette"
            PenaltyHow.DICE -> if (isKo) "주사위" else "Dice"
            PenaltyHow.LADDER -> if (isKo) "사다리타기" else "Ladder Draw"
            PenaltyHow.SOLO -> if (isKo) "단독 확정" else "Solo Penalty"
        }
    }

    /** 카드에 쓰는 방식 한 줄 — ① 1명 추첨이면 고른 게임까지 붙입니다. */
    fun planHowLabel(): String {
        val how = effectiveHow
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        return if (how.isDraw) {
            if (isKo) "1명 추첨(${howLabel(how)})" else "Random Draw (${howLabel(how)})"
        } else howLabel(how)
    }

    /** 한턱 쏘기 항목 이름 — 종류만 골랐으면 그 종류 이름, 직접 입력이면 적어 둔 이름. */
    fun treatKindLabel(): String {
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        val label = treatLabel.trim()
        if (label.isNotEmpty()) return label
        return if (treatKind == "custom") (if (isKo) "직접 입력" else "Custom") else TreatKinds.byId(treatKind).label
    }

    /**
     * 사전 합의 값.
     * 한턱 쏘기는 만들 때 [treatAgree] 를 저장하고 [howForAgree] 로 how 를 맞춰 둡니다.
     * 정산 화면에서 방식을 바꾸면 how 만 달라지고 사전 합의(treatAgree)는 그대로 남습니다.
     * (v0.0.05 이전 방은 이 필드가 없어 기본값 SPLIT 으로 열립니다)
     */
    fun treatAgreeOf(): TreatAgree = treatAgree

    /** 사전 합의 → 저장할 how 값. 추첨은 정산 때 게임을 고르므로 기본 룰렛. */
    fun howForAgree(agree: TreatAgree = treatAgreeOf()): PenaltyHow = when (agree) {
        TreatAgree.RANK -> PenaltyHow.RANK
        TreatAgree.DRAW -> drawMethodOf(how)
        TreatAgree.SPLIT -> PenaltyHow.SPLIT
    }

    /** 사전 합의를 how 에 반영합니다. (꼴찌만은 단독 확정이라 그대로) */
    fun syncedTreatHow(): Penalty =
        if (what != PenaltyWhat.TREAT || isSoloWho) this else copy(how = howForAgree())

    /** 한턱 쏘기의 대상 인원 — 지각생만처럼 아직 미정이면 지금 참여자 기준. */
    fun tierTargetCount(memberCount: Int): Int {
        val n = maxOf(1, memberCount)
        return if (who == PenaltyWho.LAST_ONLY) 1 else maxOf(1, n - 1)
    }

    /**
     * 사전 합의 한 줄 요약.
     * 순위별 차등 1:2:3 · 순위별 차등 20/30/50% · 1/N 나누기 · 정산 때 1명 추첨(룰렛·주사위·사다리)
     */
    fun treatAgreeSummary(memberCount: Int = 4): String {
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        val n = maxOf(1, memberCount)
        if (isSoloWho) return if (isKo) "꼴찌 1명 전액 부담 · 비율 설정 없음" else "Last place pays all · No split"
        return when (treatAgreeOf()) {
            TreatAgree.RANK -> {
                val prefix = if (isKo) "순위별 차등 " else "Rank Tiers "
                if (tierPercent.isNotEmpty()) {
                    prefix + TierMath.percents(tierPreset, tierPercent, n).joinToString("/") + "%"
                } else {
                    val id = tierPreset.ifBlank { TierMath.PRESET_RAMP }
                    prefix + TierMath.presetSub(id, n) + (if (id == TierMath.PRESET_RAMP) "" else "%")
                }
            }
            TreatAgree.DRAW -> if (isKo) "정산 때 1명 추첨(룰렛·주사위·사다리)" else "Random draw on settlement"
            TreatAgree.SPLIT -> if (isKo) "1/N 나누기" else "1/N Even Split"
        }
    }

    /** 벌칙 한 줄 요약. */
    fun summary(): String {
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        return when (what) {
            PenaltyWhat.FINE ->
                (if (isKo) "벌금 · 10분당 ${Formats.money(finePer10Min)}" else "Fine · ${Formats.money(finePer10Min)} per 10m") +
                if (fineCapWon > 0) (if (isKo) " (최대 ${Formats.money(fineCapWon)})" else " (Max ${Formats.money(fineCapWon)})") else ""
            PenaltyWhat.TREAT ->
                if (isKo) "한턱 쏘기 · ${treatKindLabel()}" else "Treat · ${treatKindLabel()}"
            PenaltyWhat.PRESET -> presetTitle.ifBlank { preset.title }
            PenaltyWhat.CUSTOM -> customTitle.ifBlank { if (isKo) "직접 작성한 벌칙" else "Custom Penalty" }
        }
    }

    /** 카드 아래에 붙는 규칙 설명. */
    fun ruleText(): String {
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        return when (what) {
            PenaltyWhat.FINE ->
                if (isKo)
                    "10분 단위로 올림 계산하고 " + (if (fineCapWon > 0) "최대 ${Formats.money(fineCapWon)}을 넘지 않아요." else "별도 한도는 없어요.")
                else
                    "Rounded to 10-min increments. " + (if (fineCapWon > 0) "Capped at ${Formats.money(fineCapWon)}." else "No cap limit.")
            PenaltyWhat.TREAT ->
                if (isKo) "대상이 나머지 인원 전원에게 ${treatKindLabel()}을 쏩니다." else "Target pays for ${treatKindLabel()} for everyone else."
            PenaltyWhat.PRESET -> presetRule
            PenaltyWhat.CUSTOM -> customRule
        }
    }

    /**
     * 방·벌칙 카드·초대장에 반복해서 나오는 "대상 + 방식" 한 줄.
     * 한턱 쏘기는 만들 때 합의한 방식/비율을 함께 보여 줍니다.
     */
    fun planLine(memberCount: Int = 4): String {
        val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
        if (what == PenaltyWhat.TREAT) {
            if (isSoloWho) return if (isKo) "꼴찌 1명 전액 부담 · 비율 설정 없음" else "Last place pays all · No split"
            return whoLabel() + (if (isKo) " · 사전 합의 " else " · Agreed ") + treatAgreeSummary(tierTargetCount(memberCount))
        }
        return whoLabel() + (if (isKo) " · 정산 때 방식을 골라요" else " · Select split method on settlement")
    }

    /** 10분 단위 올림 + 최대 한도. 대상이면 최소 1단위(10분분). */
    fun fineFor(paidMinutes: Int): Int {
        val units = maxOf(1, ((paidMinutes.coerceAtLeast(0)) + 9) / 10)
        val raw = units * finePer10Min
        return if (fineCapWon > 0) minOf(raw, fineCapWon) else raw
    }

    /** 한턱 쏘기 실제 결제 총액 — 정산 화면에서 입력한 값. */
    fun treatTotal(): Int = treatActual.coerceAtLeast(0)
}

/**
 * 정산 화면에서 실행한 추첨 결과. 한 번 정해지면 다시 뽑지 않습니다.
 * - method: ROULETTE / DICE / LADDER
 * - diceRounds: 라운드별 { 참가자id: 눈 }
 * - ladder*: 사다리 구조(행 수, 발판 [row, col], 바닥 위치, 당첨 레인)
 */
data class PenaltyDraw(
    val method: String = "",
    val winnerId: String = "",
    val winnerNickname: String = "",
    val diceRounds: List<Map<String, Int>> = emptyList(),
    val ladderRows: Int = 0,
    val ladderRungs: List<List<Int>> = emptyList(),
    val ladderBottom: List<Int> = emptyList(),
    val ladderWinLane: Int = 0,
    val doneAtMillis: Long? = null
)

/**
 * 약속방 상태.
 * - PENDING_AGREEMENT: 벌칙 합의 대기. 참가자 전원이 OK 해야 시작됩니다.
 * - ACTIVE: 전원 OK 완료. 카운트다운·위치 체크인·정산이 시작됩니다.
 * - SETTLED: 정산 완료.
 */
enum class RoomStatus { PENDING_AGREEMENT, ACTIVE, SETTLED }

data class Room(
    val id: String = "",
    val code: String = "",
    val title: String = "",
    val atMillis: Long = 0L,
    val createdAtMillis: Long = 0L,
    val place: Place = Place(),
    val penalty: Penalty = Penalty(),
    /** 이 시간까지는 지각으로 보지 않습니다. */
    val graceMinutes: Int = 3,
    val members: List<Participant> = emptyList(),
    val settled: Boolean = false,
    val settledAtMillis: Long? = null,
    /** 룰렛/주사위/사다리타기 결과. 아직 돌리지 않았으면 null. */
    val draw: PenaltyDraw? = null,
    /** 벌칙 합의 대기(PENDING_AGREEMENT) → 전원 OK 시 ACTIVE. */
    val status: RoomStatus = RoomStatus.PENDING_AGREEMENT,
    /** 벌칙을 마지막으로 만든/수정한 시각. 수정하면 기존 OK 가 초기화됩니다. */
    val penaltyUpdatedAtMillis: Long? = null,
    val memberIds: List<String> = emptyList(),   // 참가자 uid 목록 (보안 규칙·조회용)
    val ownerUid: String = "",                   // 방장 uid
    val demoSimulation: Boolean = false          // 데모 도착 시뮬레이션 여부
) {
    fun inviteLink(): String = "https://lop.app/r/$code"

    fun me(): Participant? = members.firstOrNull { it.isMe }

    fun memberById(memberId: String): Participant? = members.firstOrNull { it.id == memberId }

    val agreedCount: Int get() = members.count { it.hasAgreed }

    val allAgreed: Boolean get() = members.isNotEmpty() && members.all { it.hasAgreed }

    val isPendingAgreement: Boolean get() = !settled && status == RoomStatus.PENDING_AGREEMENT

    val isActive: Boolean get() = !settled && status == RoomStatus.ACTIVE

    /** 지금 상태를 한 줄로. */
    fun statusLabel(): String = when {
        settled -> "정산 완료"
        status == RoomStatus.PENDING_AGREEMENT -> "벌칙 합의 대기 ${agreedCount}/${members.size}"
        else -> "진행 중"
    }

    /** 서버에서 읽은 방에 "나" 표시를 다시 계산합니다. (isMe 는 저장하지 않습니다) */
    fun withMe(uid: String): Room = copy(
        members = members.map {
            when {
                it.id == uid -> it.copy(isMe = true)
                it.isMe -> it.copy(isMe = false)
                else -> it
            }
        }
    )

    /** 저장 직전에 "나" 표시를 지웁니다. */
    fun forWrite(): Room = copy(members = members.map { if (it.isMe) it.copy(isMe = false) else it })
}
