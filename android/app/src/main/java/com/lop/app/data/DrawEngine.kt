package com.lop.app.data

import kotlin.random.Random

data class DiceOutcome(
    val winnerId: String,
    /** 라운드별 { 참가자 id: 눈 }. 동률이면 그 인원만 다시 굴립니다. */
    val rounds: List<Map<String, Int>>
) {
    fun finalRoll(id: String): Int {
        for (i in rounds.indices.reversed()) rounds[i][id]?.let { return it }
        return 1
    }
}

data class LadderLayout(
    val rows: Int,
    /** 발판 [row, col] — col 과 col+1 기둥을 잇습니다. */
    val rungs: List<List<Int>>,
    /** bottom[start] = 도착한 바닥 레인 */
    val bottom: List<Int>,
    /** 당첨 레인(바닥 기준) */
    val winLane: Int
) {
    /** 당첨 레인에 도착하는 시작 위치(참가자 index) */
    val winnerStart: Int get() = bottom.indexOf(winLane).coerceAtLeast(0)
}

/**
 * 룰렛 · 주사위 · 사다리타기 추첨 엔진.
 * 프로토타입(prototype.html)과 같은 규칙:
 * - 주사위: 대상 전원이 굴려 가장 낮은 눈이 당첨. 동률이면 동률 인원만 다시 굴립니다.
 * - 사다리: 발판을 무작위로 놓고, 당첨 레인에 도착하는 사람이 당첨.
 */
object DrawEngine {

    fun rouletteWinner(targetIds: List<String>, random: Random = Random.Default): String? =
        if (targetIds.isEmpty()) null else targetIds[random.nextInt(targetIds.size)]

    fun rollDice(targetIds: List<String>, random: Random = Random.Default): DiceOutcome {
        var contenders = targetIds.toList()
        val rounds = mutableListOf<Map<String, Int>>()
        var guard = 0
        while (contenders.size > 1 && guard < 20) {
            guard++
            val map = contenders.associateWith { 1 + random.nextInt(6) }
            rounds.add(map)
            val min = map.values.minOrNull() ?: 1
            contenders = contenders.filter { map[it] == min }
        }
        return DiceOutcome(winnerId = contenders.firstOrNull() ?: targetIds.firstOrNull().orEmpty(), rounds = rounds)
    }

    fun buildLadder(n: Int, seed: Long): LadderLayout {
        val rows = maxOf(4, n + 3)
        val rnd = java.util.Random(seed)
        val rungs = mutableListOf<List<Int>>()
        val lane = IntArray(n) { it }
        for (r in 0 until rows) {
            val used = BooleanArray(n)
            for (c in 0 until n - 1) {
                if (used[c]) continue
                if (rnd.nextDouble() < 0.55) {
                    rungs.add(listOf(r, c))
                    used[c] = true
                    used[c + 1] = true
                }
            }
            rungs.filter { it[0] == r }.forEach { g ->
                val c = g[1]
                val tmp = lane[c]; lane[c] = lane[c + 1]; lane[c + 1] = tmp
            }
        }
        // lane[position] = 시작 index → bottom[start] = position
        val bottom = IntArray(n)
        for (pos in 0 until n) bottom[lane[pos]] = pos
        val winLane = rnd.nextInt(n)
        return LadderLayout(
            rows = rows,
            rungs = rungs,
            bottom = bottom.toList(),
            winLane = winLane
        )
    }

    /** 사다리 경로의 세로/가로 좌표(칸 단위) — UI 에서 그립니다. */
    fun path(start: Int, layout: LadderLayout): List<Pair<Int, Int>> {
        val pts = mutableListOf(start to -1) // (lane, row) — row -1 = 맨 위
        var cur = start
        for (r in 0 until layout.rows) {
            val rung = layout.rungs.firstOrNull { it[0] == r && (it[1] == cur || it[1] == cur - 1) } ?: continue
            val next = if (rung[1] == cur) cur + 1 else cur - 1
            pts.add(cur to r)
            pts.add(next to r)
            cur = next
        }
        pts.add(cur to layout.rows)
        return pts
    }
}
