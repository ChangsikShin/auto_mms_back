package com.example.missedreply.data

/** 전화번호 정규화·판별 (순수 로직) */
object NumberUtil {

    private val KR_MOBILE = Regex("^01[016789]\\d{7,8}$")

    /** 발신번호 표시 제한 / 알 수 없는 번호 */
    fun isHidden(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return true
        if (raw == "-1" || raw == "-2" || raw == "-3") return true
        return raw.none { it.isDigit() }
    }

    /** +82 10-1234-5678 → 01012345678, 해외 번호는 + 포함 그대로 */
    fun normalize(raw: String): String {
        var t = raw.filter { it.isDigit() || it == '+' }
        if (t.startsWith("0082")) t = "+" + t.removePrefix("00")
        if (t.startsWith("+82")) {
            val rest = t.removePrefix("+82").removePrefix("0")
            return "0$rest"
        }
        return t
    }

    fun isKoreanMobile(n: String): Boolean = KR_MOBILE.matches(n)

    /** 문자를 받을 수 있는 번호인가? (mobileOnly 이면 휴대폰 번호·해외번호만 허용) */
    fun canReceiveText(n: String, mobileOnly: Boolean): Boolean {
        if (n.isEmpty()) return false
        if (!mobileOnly) return n.count { it.isDigit() } >= 3
        if (n.startsWith("+")) return true
        return isKoreanMobile(n)
    }

    /** 발송에 쓸 번호: 숫자와 + 만 남김 */
    fun dialable(raw: String): String = raw.filter { it.isDigit() || it == '+' }

    fun display(n: String): String {
        if (n.startsWith("+")) return n
        val d = n.filter { it.isDigit() }
        return when (d.length) {
            11 -> "${d.substring(0, 3)}-${d.substring(3, 7)}-${d.substring(7)}"
            10 -> "${d.substring(0, 3)}-${d.substring(3, 6)}-${d.substring(6)}"
            else -> n
        }
    }
}
