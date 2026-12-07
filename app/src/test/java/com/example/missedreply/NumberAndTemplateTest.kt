package com.example.missedreply

import com.example.missedreply.data.NumberUtil
import com.example.missedreply.data.TemplateRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NumberAndTemplateTest {

    @Test
    fun normalizeKoreanNumbers() {
        assertEquals("01012345678", NumberUtil.normalize("+82 10-1234-5678"))
        assertEquals("01012345678", NumberUtil.normalize("+8201012345678"))
        assertEquals("01012345678", NumberUtil.normalize("010-1234-5678"))
        assertEquals("01012345678", NumberUtil.normalize("008210 1234 5678"))
        assertEquals("+14155550123", NumberUtil.normalize("+1 (415) 555-0123"))
    }

    @Test
    fun hiddenNumbers() {
        assertTrue(NumberUtil.isHidden(""))
        assertTrue(NumberUtil.isHidden(null))
        assertTrue(NumberUtil.isHidden("-1"))
        assertTrue(NumberUtil.isHidden("-2"))
        assertFalse(NumberUtil.isHidden("01012345678"))
    }

    @Test
    fun mobileOnlyFilter() {
        assertTrue(NumberUtil.canReceiveText("01012345678", true))
        assertTrue(NumberUtil.canReceiveText("0161234567", true))
        assertFalse(NumberUtil.canReceiveText("0212345678", true))
        assertFalse(NumberUtil.canReceiveText("15881234", true))
        assertFalse(NumberUtil.canReceiveText("07012345678", true))
        assertTrue(NumberUtil.canReceiveText("+14155550123", true))
        // 제한을 끄면 일반전화도 시도
        assertTrue(NumberUtil.canReceiveText("0212345678", false))
    }

    @Test
    fun displayFormat() {
        assertEquals("010-1234-5678", NumberUtil.display("01012345678"))
        assertEquals("011-123-4567", NumberUtil.display("0111234567"))
        assertEquals("+14155550123", NumberUtil.display("+14155550123"))
    }

    @Test
    fun renderTemplate() {
        val zone = ZoneId.of("Asia/Seoul")
        val t = ZonedDateTime.of(2026, 12, 7, 17, 5, 0, 0, zone).toInstant().toEpochMilli()
        val out = TemplateRenderer.render(
            "{이름}님 {날짜} {시간}에 전화 주셨네요. ({번호})",
            "홍길동", "01012345678", t, zone
        )
        assertEquals("홍길동님 12월 7일 17:05에 전화 주셨네요. (010-1234-5678)", out)
    }

    @Test
    fun renderTemplateWithoutName() {
        val zone = ZoneId.of("Asia/Seoul")
        val t = ZonedDateTime.of(2026, 12, 7, 9, 0, 0, 0, zone).toInstant().toEpochMilli()
        val out = TemplateRenderer.render("안녕하세요 {이름} 전화 받지 못했어요.", null, "01012345678", t, zone)
        assertEquals("안녕하세요 전화 받지 못했어요.", out)
    }
}
