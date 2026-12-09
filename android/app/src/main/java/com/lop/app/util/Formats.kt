package com.lop.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formats {
    private val zone: ZoneId = ZoneId.systemDefault()
    private val dateFmt = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.KOREAN)
    private val dateTimeFmt = DateTimeFormatter.ofPattern("M월 d일 (E) HH:mm", Locale.KOREAN)

    private fun localDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun time(millis: Long): String = Instant.ofEpochMilli(millis).atZone(zone).format(timeFmt)

    fun date(millis: Long): String = localDate(millis).format(dateFmt)

    fun dateTime(millis: Long): String = Instant.ofEpochMilli(millis).atZone(zone).format(dateTimeFmt)

    /** 오늘 19:30 / 내일 19:30 / 11월 28일 (토) 19:30 */
    fun dayLabel(millis: Long): String {
        val target = localDate(millis)
        val today = LocalDate.now(zone)
        val time = time(millis)
        return when (target) {
            today -> "오늘 $time"
            today.plusDays(1) -> "내일 $time"
            today.minusDays(1) -> "어제 $time"
            else -> "${target.format(dateFmt)} $time"
        }
    }

    /** 남은/지난 시간을 mm:ss 또는 h:mm:ss 로. */
    fun countdown(millis: Long): String {
        val total = kotlin.math.abs(millis) / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "$h:${pad(m)}:${pad(s)}" else "${pad(m)}:${pad(s)}"
    }

    /** "방금 전" / "3분 전" / "1시간 전" — 마지막 위치 갱신 시각 표시용. */
    fun relative(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = (nowMillis - millis).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        return when {
            minutes < 1 -> "방금 전"
            minutes < 60 -> "${minutes}분 전"
            minutes < 60 * 24 -> "${minutes / 60}시간 전"
            else -> "${minutes / (60 * 24)}일 전"
        }
    }

    fun money(won: Int): String {
        val locale = Locale.getDefault()
        return if (locale.language.equals("ko", ignoreCase = true)) {
            String.format(Locale.KOREA, "%,d원", won)
        } else {
            String.format(Locale.US, "$%,d", won)
        }
    }

    fun lateLabel(minutes: Int): String = when {
        minutes < 0 -> "${-minutes}분 일찍"
        minutes == 0 -> "정시 도착"
        else -> "${minutes}분 지각"
    }

    private fun pad(v: Long): String = if (v < 10) "0$v" else v.toString()
}
