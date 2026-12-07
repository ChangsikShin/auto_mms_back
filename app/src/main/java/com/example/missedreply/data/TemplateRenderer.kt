package com.example.missedreply.data

import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** 문구 안의 {이름} {번호} {시간} {날짜} 를 실제 값으로 바꿉니다. */
object TemplateRenderer {

    const val VAR_NAME = "{이름}"
    const val VAR_NUMBER = "{번호}"
    const val VAR_TIME = "{시간}"
    const val VAR_DATE = "{날짜}"

    val VARIABLES = listOf(VAR_NAME, VAR_NUMBER, VAR_TIME, VAR_DATE)

    private val MULTI_SPACE = Regex(" {2,}")

    fun render(
        body: String,
        name: String?,
        number: String,
        whenMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val t = Instant.ofEpochMilli(whenMillis).atZone(zone)
        val timeStr = String.format(Locale.ROOT, "%02d:%02d", t.hour, t.minute)
        val dateStr = "${t.monthValue}월 ${t.dayOfMonth}일"
        return body
            .replace(VAR_NAME, name.orEmpty())
            .replace(VAR_NUMBER, NumberUtil.display(number))
            .replace(VAR_TIME, timeStr)
            .replace(VAR_DATE, dateStr)
            .replace(MULTI_SPACE, " ")
            .trim()
    }
}
