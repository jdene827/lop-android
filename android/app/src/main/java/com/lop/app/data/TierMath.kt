package com.lop.app.data

import com.lop.app.data.model.PenaltyWho
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 📊 순위별 차등 배분 계산 — 웹 프로토타입 `tierPercents() · tierAmounts() · tierWeightLabel()` 과 같은 규칙.
 *
 * - 대상 순위(2등 · 3등 · … · 꼴찌)에 따라 부담 비율(%)을 나눕니다.
 * - 기본 프리셋 2종: `뒤로 갈수록 가중 1:2:3` · `꼴찌 몰빵형 10·20·70` + 직접 수정.
 * - 비율 합계가 100%가 아니면 비율대로 자동 정규화하고, 표시는 합계 100%의 정수 %로 맞춥니다.
 * - 원 단위 끝수는 가장 늦은 순위가 떠안아 총액과 정확히 일치시킵니다.
 */
object TierMath {

    const val PRESET_RAMP = "ramp"
    const val PRESET_LAST = "last"
    const val PRESET_CUSTOM = "custom"

    data class Preset(val id: String, val emoji: String, val label: String, val sub: String)

    val presets: List<Preset> = listOf(
        Preset(PRESET_RAMP, "📈", "뒤로 갈수록 가중", "1:2:3"),
        Preset(PRESET_LAST, "🐢", "꼴찌 몰빵형", "10·20·70")
    )

    /** 비율 배열을 다른 인원수로 리샘플합니다. (예: 3명용 10·20·70 → 2명 13·87) */
    fun resample(values: List<Int>, n: Int): List<Double> {
        val m = values.size
        if (m == 0) return emptyList()
        if (m == n) return values.map { it.toDouble() }
        if (n == 1) return listOf(100.0)
        val out = ArrayList<Double>(n)
        for (i in 0 until n) {
            val pos = i * (m - 1).toDouble() / (n - 1)
            val lo = floor(pos).toInt()
            val hi = min(m - 1, ceil(pos).toInt())
            val f = pos - lo
            out.add(values[lo] * (1 - f) + values[hi] * f)
        }
        return out
    }

    /** 정규화 전 비율(합계 100이 아닐 수 있음). */
    fun rawPercents(preset: String, custom: List<Int>, n0: Int): List<Double> {
        val n = max(1, n0)
        val id = preset.ifBlank { PRESET_RAMP }
        var base: List<Double> = when {
            custom.isNotEmpty() -> resample(custom.map { max(0, it) }, n)
            id == PRESET_LAST -> {
                if (n == 1) listOf(100.0)
                else {
                    val out = ArrayList<Double>(n)
                    // 앞 순위는 30% 를 1:2:3.. 비율로 나누고, 꼴찌가 70%
                    val wsum = (n - 1) * n / 2.0
                    for (i in 1 until n) out.add(30.0 * i / wsum)
                    out.add(70.0)
                    out
                }
            }
            else -> {
                val out = ArrayList<Double>(n)
                val ws = n * (n + 1) / 2.0
                for (i in 1..n) out.add(100.0 * i / ws)
                out
            }
        }
        val sum = base.sum()
        if (sum <= 0.0) return base.map { 100.0 / n }
        if (abs(sum - 100.0) > 0.0001) base = base.map { it * 100.0 / sum }
        return base
    }

    /** 표시·계산용 정수 % (합계 정확히 100). */
    fun percents(preset: String, custom: List<Int>, n: Int): List<Int> {
        val exact = rawPercents(preset, custom, n)
        val ints = exact.map { floor(it).toInt() }.toMutableList()
        var rest = 100 - ints.sum()
        val order = exact.mapIndexed { i, v -> i to (v - floor(v)) }
            .sortedByDescending { it.second }
        var k = 0
        while (k < order.size && rest > 0) {
            ints[order[k].first] += 1
            rest -= 1
            k += 1
        }
        return ints
    }

    /** 원 단위 끝수는 가장 늦은 순위가 떠안아 총액과 정확히 맞춥니다. */
    fun amounts(total: Int, pcts: List<Int>): List<Int> {
        val n = pcts.size
        if (n == 0) return emptyList()
        val out = ArrayList<Int>(n)
        var used = 0
        for (i in 0 until n) {
            if (i == n - 1) {
                out.add(max(0, total - used))
                break
            }
            var a = (total * pcts[i] / 100.0).roundToInt()
            if (used + a > total) a = max(0, total - used)
            out.add(a)
            used += a
        }
        return out
    }

    /** 금액이 없는 벌칙은 비율을 강도 배지로 바꿔 보여 줍니다. */
    fun weightLabel(pct: Int): String = when {
        pct >= 45 -> "풀수행"
        pct >= 25 -> "보통"
        pct > 0 -> "가볍게"
        else -> "면제"
    }

    /** 프리셋 부제 — 대상 인원에 맞춰 2명이면 `1:2` / `30·70` 처럼 표시. */
    fun presetSub(preset: String, n: Int): String {
        if (n <= 1) return "100"
        if (preset == PRESET_RAMP) return (1..n).joinToString(":")
        return percents(preset, emptyList(), n).joinToString("·")
    }

    /** 편집기·정산 화면 입력칸에 보여 줄 값 (정규화된 정수 %). */
    fun displayPercents(preset: String, custom: List<Int>, n: Int): List<Int> =
        percents(preset, custom, n)

    /**
     * 직접 입력 중인 비율은 **정규화하지 않고 입력한 값 그대로** 보여 줍니다.
     * (합계가 100%가 아니어도 배지로 알려 주고, 계산할 때만 자동 정규화)
     * 저장된 비율의 인원수가 지금 인원과 다르면 정규화·리샘플한 값을 씁니다.
     */
    fun editorValues(preset: String, custom: List<Int>, n: Int): List<Int> =
        if (custom.size == n) custom else percents(preset, custom, n)

    /** 합계 배지에 쓸 값 — 직접 입력이면 입력한 그대로의 합계. */
    fun badgeValues(preset: String, custom: List<Int>, n: Int): List<Int> =
        if (custom.size == n) custom else editorValues(preset, custom, n)

    /** 합계 배지 — `✓ 합계 100%` 또는 `합계 105% · 자동 정규화`. */
    fun badge(pcts: List<Int>): Pair<String, Boolean> {
        val sum = pcts.sum()
        return if (sum == 100) "✓ 합계 100%" to true else "합계 ${sum}% · 자동 정규화" to false
    }

    /** 대상 순위 라벨 — 1등이면 "1등", 마지막이면 "꼴찌". */
    fun rankLabel(rank: Int, totalMembers: Int): String {
        if (rank <= 0) return ""
        if (totalMembers > 0 && rank == 1) return "1등"
        if (totalMembers > 1 && rank == totalMembers) return "꼴찌"
        return "${rank}등"
    }

    /** 편집기 입력칸 순위 라벨 (대상 순위 기준) — 마지막 칸은 "꼴찌". */
    fun editorRankLabel(who: PenaltyWho, index: Int, n: Int): String {
        if (index == n - 1) return "꼴찌"
        val offset = if (who == PenaltyWho.ALL_EXCEPT_FIRST) 1 else 0
        return "${index + 1 + offset}등"
    }
}
