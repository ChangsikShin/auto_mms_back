package com.example.missedreply.data

import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** 답장 시간대·요일 판단 (순수 로직, 안드로이드 의존 없음) */
object Schedule {

    private val DAY_NAMES = listOf("월", "화", "수", "목", "금", "토", "일")

    fun dayName(isoDay: Int): String = DAY_NAMES[(isoDay - 1).coerceIn(0, 6)]

    fun isActive(rule: SimRule, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        isActive(rule.scheduleEnabled, rule.startMin, rule.endMin, rule.days, nowMillis, zone)

    /**
     * @param enabled false 이면 항상 true (시간 제한 없음)
     * 시작 == 종료 이면 "종일" 로 보고 요일만 검사합니다.
     * 시작 > 종료 이면 자정을 넘기는 구간(예: 22:00~07:00)이며,
     * 새벽 시간대는 "전날 시작된 구간"으로 간주해 전날 요일을 검사합니다.
     */
    fun isActive(
        enabled: Boolean,
        startMin: Int,
        endMin: Int,
        days: Set<Int>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (!enabled) return true
        val t = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val minute = t.hour * 60 + t.minute
        val dow = t.dayOfWeek.value
        return when {
            startMin == endMin -> dow in days
            startMin < endMin -> dow in days && minute >= startMin && minute < endMin
            else -> (minute >= startMin && dow in days) ||
                (minute < endMin && previousDay(dow) in days)
        }
    }

    private fun previousDay(d: Int): Int = if (d == 1) 7 else d - 1

    fun formatMinutes(m: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", (m / 60) % 24, m % 60)

    fun describeDays(days: Set<Int>): String = when {
        days.isEmpty() -> "요일 없음"
        days.size == 7 -> "매일"
        days == setOf(1, 2, 3, 4, 5) -> "평일"
        days == setOf(6, 7) -> "주말"
        else -> days.sorted().joinToString("·") { dayName(it) }
    }

    fun describe(rule: SimRule): String {
        if (!rule.scheduleEnabled) return "항상 (24시간)"
        val time = if (rule.startMin == rule.endMin) {
            "종일"
        } else {
            "${formatMinutes(rule.startMin)}–${formatMinutes(rule.endMin)}"
        }
        return "${describeDays(rule.days)} $time"
    }
}
