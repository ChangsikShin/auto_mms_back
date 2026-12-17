package com.example.missedreply.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * 설정·문구·발송기록을 SharedPreferences(JSON)에 저장하는 저장소.
 * 서비스/리시버/화면이 같은 인스턴스를 공유합니다.
 */
class Store private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("missedreply_store", Context.MODE_PRIVATE)
    private val lock = Any()
    private var lastHistoryId = 0L

    private val _templates = MutableStateFlow(loadTemplates())
    val templates: StateFlow<List<Template>> = _templates.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    init {
        ensureDefaults()
    }

    // ───────────────────────── 설정 ─────────────────────────

    fun updateSettings(block: (AppSettings) -> AppSettings) {
        synchronized(lock) {
            val next = block(_settings.value)
            _settings.value = next
            prefs.edit().putString(KEY_SETTINGS, settingsToJson(next).toString()).apply()
        }
    }

    fun updateRule(rule: SimRule) {
        updateSettings { s ->
            val others = s.rules.filter { it.slotIndex != rule.slotIndex }
            s.copy(rules = (others + rule).sortedBy { it.slotIndex })
        }
    }

    // ───────────────────────── 문구 ─────────────────────────

    fun newTemplateId(): String = UUID.randomUUID().toString().take(8)

    fun upsertTemplate(t: Template) {
        synchronized(lock) {
            val list = _templates.value.toMutableList()
            val idx = list.indexOfFirst { it.id == t.id }
            if (idx >= 0) list[idx] = t else list.add(t)
            _templates.value = list
            prefs.edit().putString(KEY_TEMPLATES, templatesToJson(list).toString()).apply()
        }
    }

    fun deleteTemplate(id: String) {
        synchronized(lock) {
            val removed = _templates.value.firstOrNull { it.id == id }
            val list = _templates.value.filter { it.id != id }
            _templates.value = list
            prefs.edit().putString(KEY_TEMPLATES, templatesToJson(list).toString()).apply()
            removed?.imagePath?.let { runCatching { File(it).delete() } }
            val fallback = list.firstOrNull()?.id
            updateSettings { s ->
                s.copy(rules = s.rules.map { if (it.templateId == id) it.copy(templateId = fallback) else it })
            }
        }
    }

    // ───────────────────────── 기록 ─────────────────────────

    fun newHistoryId(): Long = synchronized(lock) {
        val t = maxOf(System.currentTimeMillis(), lastHistoryId + 1)
        lastHistoryId = t
        t
    }

    fun addHistory(entry: HistoryEntry) {
        synchronized(lock) {
            saveHistory((listOf(entry) + _history.value).take(MAX_HISTORY))
        }
    }

    fun updateHistory(id: Long, block: (HistoryEntry) -> HistoryEntry) {
        synchronized(lock) {
            saveHistory(_history.value.map { if (it.id == id) block(it) else it })
        }
    }

    fun clearHistory() {
        synchronized(lock) { saveHistory(emptyList()) }
    }

    private fun saveHistory(list: List<HistoryEntry>) {
        _history.value = list
        prefs.edit().putString(KEY_HISTORY, historyToJson(list).toString()).apply()
    }

    // ───────────────────────── 처리 상태 ─────────────────────────

    /** 마지막으로 처리한 통화기록 _ID. -1 이면 아직 기준점이 없음 */
    var lastCallLogId: Long
        get() = prefs.getLong(KEY_LAST_CALL_ID, -1L)
        set(value) {
            prefs.edit().putLong(KEY_LAST_CALL_ID, value).apply()
        }

    /** 첫 실행 안내(개인정보 이용 명시적 공개)에 동의했는지. 동의 전에는 권한을 요청하지 않음 */
    var disclosureAccepted: Boolean
        get() = prefs.getBoolean(KEY_DISCLOSURE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DISCLOSURE, value).apply()
        }

    /** 서비스가 마지막으로 살아 있음을 기록한 시각(진단용) */
    var serviceAliveAt: Long
        get() = prefs.getLong(KEY_SERVICE_ALIVE, 0L)
        set(value) {
            prefs.edit().putLong(KEY_SERVICE_ALIVE, value).apply()
        }

    fun lastSentAt(number: String): Long = synchronized(lock) {
        runCatching { JSONObject(prefs.getString(KEY_COOLDOWN, "{}") ?: "{}").optLong(number, 0L) }
            .getOrDefault(0L)
    }

    fun markSent(number: String, time: Long) {
        synchronized(lock) {
            val obj = runCatching { JSONObject(prefs.getString(KEY_COOLDOWN, "{}") ?: "{}") }
                .getOrDefault(JSONObject())
            val cutoff = time - 3L * 24 * 60 * 60 * 1000
            val keys = obj.keys().asSequence().toList()
            for (k in keys) if (obj.optLong(k, 0L) < cutoff) obj.remove(k)
            obj.put(number, time)
            prefs.edit().putString(KEY_COOLDOWN, obj.toString()).apply()
        }
    }

    /** 발송에 실패하면 재발송 제한을 풀어 다음 부재중 전화에는 다시 답장하게 함 */
    fun clearSent(number: String) {
        synchronized(lock) {
            val obj = runCatching { JSONObject(prefs.getString(KEY_COOLDOWN, "{}") ?: "{}") }
                .getOrDefault(JSONObject())
            if (obj.has(number)) {
                obj.remove(number)
                prefs.edit().putString(KEY_COOLDOWN, obj.toString()).apply()
            }
        }
    }

    /** 벨이 울릴 때 시스템이 알려주는 SIM 힌트(통화기록으로 SIM을 못 찾을 때 보조로 사용) */
    fun saveRingHint(subId: Int, slot: Int, at: Long) {
        prefs.edit().putInt(KEY_HINT_SUB, subId).putInt(KEY_HINT_SLOT, slot).putLong(KEY_HINT_AT, at).apply()
    }

    fun ringHintSubId(): Int = prefs.getInt(KEY_HINT_SUB, -1)
    fun ringHintSlot(): Int = prefs.getInt(KEY_HINT_SLOT, -1)
    fun ringHintAt(): Long = prefs.getLong(KEY_HINT_AT, 0L)

    // ───────────────────────── 직렬화 ─────────────────────────

    private fun ensureDefaults() {
        synchronized(lock) {
            val first = _templates.value.firstOrNull()?.id ?: return
            if (_settings.value.rules.any { it.templateId == null }) {
                updateSettings { s ->
                    s.copy(rules = s.rules.map { if (it.templateId == null) it.copy(templateId = first) else it })
                }
            }
        }
    }

    private fun defaultTemplates(): List<Template> = listOf(
        Template(
            newTemplateId(), "기본 안내",
            "안녕하세요. 지금 전화를 받지 못했습니다. 확인하는 대로 연락드리겠습니다."
        ),
        Template(
            newTemplateId(), "회의·업무 중",
            "지금 회의(업무) 중이라 전화를 받지 못했습니다. 용건을 문자로 남겨 주시면 확인 후 연락드리겠습니다."
        ),
        Template(
            newTemplateId(), "운전 중",
            "운전 중이라 전화를 받지 못했습니다. 도착하는 대로 바로 연락드리겠습니다."
        )
    )

    private fun templatesToJson(list: List<Template>): JSONArray {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("body", it.body)
                    .put("image", it.imagePath ?: JSONObject.NULL)
            )
        }
        return arr
    }

    private fun loadTemplates(): List<Template> {
        val raw = prefs.getString(KEY_TEMPLATES, null)
        if (raw == null) {
            val defaults = defaultTemplates()
            prefs.edit().putString(KEY_TEMPLATES, templatesToJson(defaults).toString()).apply()
            return defaults
        }
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Template(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    body = o.getString("body"),
                    imagePath = if (o.isNull("image")) null else o.getString("image")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun settingsToJson(s: AppSettings): JSONObject {
        val rules = JSONArray()
        s.rules.forEach { r ->
            rules.put(
                JSONObject()
                    .put("slot", r.slotIndex)
                    .put("enabled", r.enabled)
                    .put("template", r.templateId ?: JSONObject.NULL)
                    .put("scheduleEnabled", r.scheduleEnabled)
                    .put("start", r.startMin)
                    .put("end", r.endMin)
                    .put("days", JSONArray(r.days.sorted()))
            )
        }
        return JSONObject()
            .put("master", s.masterEnabled)
            .put("mode", s.sendMode.name)
            .put("mmsFallback", s.mmsFallback)
            .put("includeRejected", s.includeRejected)
            .put("mobileOnly", s.mobileOnly)
            .put("filter", s.targetFilter.name)
            .put("cooldown", s.cooldownMinutes)
            .put("rules", rules)
    }

    private fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching {
            val o = JSONObject(raw)
            val rulesArr = o.optJSONArray("rules") ?: JSONArray()
            val rules = (0 until rulesArr.length()).map { i ->
                val r = rulesArr.getJSONObject(i)
                val daysArr = r.optJSONArray("days") ?: JSONArray()
                SimRule(
                    slotIndex = r.getInt("slot"),
                    enabled = r.optBoolean("enabled", false),
                    templateId = if (r.isNull("template")) null else r.getString("template"),
                    scheduleEnabled = r.optBoolean("scheduleEnabled", false),
                    startMin = r.optInt("start", 9 * 60),
                    endMin = r.optInt("end", 18 * 60),
                    days = (0 until daysArr.length()).map { daysArr.getInt(it) }.toSet()
                )
            }
            AppSettings(
                masterEnabled = o.optBoolean("master", false),
                sendMode = runCatching { SendMode.valueOf(o.optString("mode", "SMS")) }.getOrDefault(SendMode.SMS),
                mmsFallback = o.optBoolean("mmsFallback", true),
                includeRejected = o.optBoolean("includeRejected", false),
                mobileOnly = o.optBoolean("mobileOnly", true),
                targetFilter = runCatching { TargetFilter.valueOf(o.optString("filter", "ALL")) }
                    .getOrDefault(TargetFilter.ALL),
                cooldownMinutes = o.optInt("cooldown", 60),
                rules = rules.ifEmpty { listOf(SimRule(0), SimRule(1)) }
            )
        }.getOrDefault(AppSettings())
    }

    private fun historyToJson(list: List<HistoryEntry>): JSONArray {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("time", it.time)
                    .put("number", it.number)
                    .put("name", it.name ?: JSONObject.NULL)
                    .put("slot", it.slotIndex)
                    .put("status", it.status.name)
                    .put("detail", it.detail)
                    .put("preview", it.preview)
            )
        }
        return arr
    }

    private fun loadHistory(): List<HistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HistoryEntry(
                    id = o.getLong("id"),
                    time = o.getLong("time"),
                    number = o.getString("number"),
                    name = if (o.isNull("name")) null else o.getString("name"),
                    slotIndex = o.getInt("slot"),
                    status = runCatching { Status.valueOf(o.getString("status")) }.getOrDefault(Status.FAILED),
                    detail = o.optString("detail", ""),
                    preview = o.optString("preview", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val KEY_TEMPLATES = "templates"
        private const val KEY_SETTINGS = "settings"
        private const val KEY_HISTORY = "history"
        private const val KEY_LAST_CALL_ID = "last_call_id"
        private const val KEY_COOLDOWN = "cooldown"
        private const val KEY_HINT_SUB = "hint_sub"
        private const val KEY_HINT_SLOT = "hint_slot"
        private const val KEY_HINT_AT = "hint_at"
        private const val KEY_DISCLOSURE = "disclosure_accepted_v1"
        private const val KEY_SERVICE_ALIVE = "service_alive_at"
        private const val MAX_HISTORY = 200

        @Volatile
        private var instance: Store? = null

        fun get(context: Context): Store =
            instance ?: synchronized(this) {
                instance ?: Store(context.applicationContext).also { instance = it }
            }
    }
}
