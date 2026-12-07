package com.example.missedreply.data

/** 전송 방식: SMS(장문은 자동 분할) 또는 MMS(이미지 첨부 가능) */
enum class SendMode { SMS, MMS }

/** 답장 대상 필터 */
enum class TargetFilter { ALL, SAVED_ONLY, UNSAVED_ONLY }

/** 발송 기록 상태 */
enum class Status { SENDING, SENT, FAILED, SKIPPED }

/** 자동 답장 문구 */
data class Template(
    val id: String,
    val name: String,
    val body: String,
    /** MMS로 보낼 때 첨부할 이미지(앱 내부 파일 경로). 없으면 null */
    val imagePath: String? = null
)

/**
 * SIM(번호) 하나에 대한 자동 답장 규칙.
 * slotIndex: 0 = SIM 1, 1 = SIM 2
 * days: ISO 요일 (1=월 … 7=일)
 */
data class SimRule(
    val slotIndex: Int,
    val enabled: Boolean = false,
    val templateId: String? = null,
    val scheduleEnabled: Boolean = false,
    val startMin: Int = 9 * 60,
    val endMin: Int = 18 * 60,
    val days: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
)

data class AppSettings(
    val masterEnabled: Boolean = false,
    val sendMode: SendMode = SendMode.SMS,
    val mmsFallback: Boolean = true,
    val includeRejected: Boolean = false,
    val mobileOnly: Boolean = true,
    val targetFilter: TargetFilter = TargetFilter.ALL,
    val cooldownMinutes: Int = 60,
    val rules: List<SimRule> = listOf(SimRule(0), SimRule(1))
) {
    fun ruleFor(slot: Int): SimRule = rules.firstOrNull { it.slotIndex == slot } ?: SimRule(slot)
}

data class HistoryEntry(
    val id: Long,
    val time: Long,
    val number: String,
    val name: String?,
    /** SIM 슬롯 번호. 판별 실패 시 -1 */
    val slotIndex: Int,
    val status: Status,
    val detail: String,
    /** 실제로 보낸(보내려던) 문구 */
    val preview: String
)
