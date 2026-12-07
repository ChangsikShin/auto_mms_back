package com.example.missedreply.core

import android.content.Context
import android.provider.CallLog

data class CallRow(
    val id: Long,
    val number: String,
    val type: Int,
    val date: Long,
    /** 연락처에 저장된 이름(통화 당시 캐시). 저장되지 않은 번호면 null */
    val name: String?,
    val accountId: String?,
    val accountComponent: String?
)

/** 통화기록(CallLog) 조회 */
object CallLogReader {

    // CallLog.Calls.PHONE_ACCOUNT_ID / PHONE_ACCOUNT_COMPONENT_NAME 의 실제 컬럼명
    private const val COL_ACCOUNT_ID = "subscription_id"
    private const val COL_ACCOUNT_COMPONENT = "subscription_component_name"

    /** 현재 통화기록의 가장 큰 _ID. 권한이 없거나 오류면 -1 */
    fun maxId(ctx: Context): Long = try {
        ctx.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID),
            null,
            null,
            "${CallLog.Calls._ID} DESC"
        )?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L
    } catch (e: Exception) {
        -1L
    }

    /** afterId 보다 새로 생긴 기록을 오래된 순서로 반환 */
    fun readNewer(ctx: Context, afterId: Long): List<CallRow> {
        val selection = "${CallLog.Calls._ID} > ?"
        val args = arrayOf(afterId.toString())
        val order = "${CallLog.Calls._ID} ASC"
        return try {
            query(ctx, true, selection, args, order)
        } catch (e: IllegalArgumentException) {
            // 일부 기기에서 계정 컬럼이 없는 경우
            try {
                query(ctx, false, selection, args, order)
            } catch (e2: Exception) {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun query(
        ctx: Context,
        withAccount: Boolean,
        selection: String,
        args: Array<String>,
        order: String
    ): List<CallRow> {
        val cols = ArrayList<String>().apply {
            add(CallLog.Calls._ID)
            add(CallLog.Calls.NUMBER)
            add(CallLog.Calls.TYPE)
            add(CallLog.Calls.DATE)
            add(CallLog.Calls.CACHED_NAME)
            if (withAccount) {
                add(COL_ACCOUNT_ID)
                add(COL_ACCOUNT_COMPONENT)
            }
        }.toTypedArray()

        val cursor = ctx.contentResolver.query(CallLog.Calls.CONTENT_URI, cols, selection, args, order)
            ?: return emptyList()
        return cursor.use { c ->
            val out = ArrayList<CallRow>()
            while (c.moveToNext()) {
                out.add(
                    CallRow(
                        id = c.getLong(0),
                        number = c.getString(1).orEmpty(),
                        type = c.getInt(2),
                        date = c.getLong(3),
                        name = c.getString(4)?.takeIf { it.isNotBlank() },
                        accountId = if (withAccount) c.getString(5) else null,
                        accountComponent = if (withAccount) c.getString(6) else null
                    )
                )
            }
            out
        }
    }
}
