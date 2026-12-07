package com.example.missedreply

import com.example.missedreply.data.Schedule
import com.example.missedreply.data.SimRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleTest {

    private val zone = ZoneId.of("Asia/Seoul")

    // 2026-12-07 은 월요일
    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private val weekdays = setOf(1, 2, 3, 4, 5)
    private val everyDay = setOf(1, 2, 3, 4, 5, 6, 7)

    @Test
    fun disabledScheduleIsAlwaysActive() {
        assertTrue(Schedule.isActive(false, 9 * 60, 18 * 60, emptySet(), at(7, 3), zone))
    }

    @Test
    fun daytimeWindowOnWeekdays() {
        // 월요일 10:00 → 포함
        assertTrue(Schedule.isActive(true, 9 * 60, 18 * 60, weekdays, at(7, 10), zone))
        // 월요일 08:59 → 제외, 18:00 정각 → 제외(종료 시각 미포함)
        assertFalse(Schedule.isActive(true, 9 * 60, 18 * 60, weekdays, at(7, 8, 59), zone))
        assertTrue(Schedule.isActive(true, 9 * 60, 18 * 60, weekdays, at(7, 17, 59), zone))
        assertFalse(Schedule.isActive(true, 9 * 60, 18 * 60, weekdays, at(7, 18), zone))
        // 토요일(12/12) 10:00 → 요일 제외
        assertFalse(Schedule.isActive(true, 9 * 60, 18 * 60, weekdays, at(12, 10), zone))
    }

    @Test
    fun overnightWindowBelongsToTheDayItStarted() {
        val start = 22 * 60
        val end = 7 * 60
        // 월요일만 선택: 월 23:00 → 포함, 화 03:00 → 월요일에 시작된 구간이므로 포함
        val mondayOnly = setOf(1)
        assertTrue(Schedule.isActive(true, start, end, mondayOnly, at(7, 23), zone))
        assertTrue(Schedule.isActive(true, start, end, mondayOnly, at(8, 3), zone))
        // 월 03:00 → 일요일에 시작된 구간이라 제외, 화 23:00 → 제외
        assertFalse(Schedule.isActive(true, start, end, mondayOnly, at(7, 3), zone))
        assertFalse(Schedule.isActive(true, start, end, mondayOnly, at(8, 23), zone))
        // 낮 시간은 제외
        assertFalse(Schedule.isActive(true, start, end, everyDay, at(7, 12), zone))
    }

    @Test
    fun overnightWindowWrapsFromSundayToMonday() {
        // 일요일(12/13)만 선택한 22:00~07:00 → 월요일(12/14) 새벽 03:00 포함
        assertTrue(Schedule.isActive(true, 22 * 60, 7 * 60, setOf(7), at(14, 3), zone))
    }

    @Test
    fun sameStartAndEndMeansAllDay() {
        assertTrue(Schedule.isActive(true, 0, 0, weekdays, at(7, 3), zone))
        assertFalse(Schedule.isActive(true, 0, 0, weekdays, at(12, 3), zone))
    }

    @Test
    fun describeText() {
        assertEquals("항상 (24시간)", Schedule.describe(SimRule(0)))
        assertEquals(
            "평일 09:00–18:00",
            Schedule.describe(SimRule(0, scheduleEnabled = true, startMin = 540, endMin = 1080, days = weekdays))
        )
        assertEquals(
            "월·수·금 22:00–07:00",
            Schedule.describe(SimRule(0, scheduleEnabled = true, startMin = 1320, endMin = 420, days = setOf(1, 3, 5)))
        )
        assertEquals(
            "매일 종일",
            Schedule.describe(SimRule(0, scheduleEnabled = true, startMin = 0, endMin = 0, days = everyDay))
        )
    }
}
