package com.example.missedreply.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.missedreply.core.ImageUtil
import com.example.missedreply.core.MissedCallProcessor
import com.example.missedreply.core.Perms
import com.example.missedreply.core.SimHelper
import com.example.missedreply.core.SimInfo
import com.example.missedreply.data.AppSettings
import com.example.missedreply.data.HistoryEntry
import com.example.missedreply.data.SimRule
import com.example.missedreply.data.Store
import com.example.missedreply.data.Template
import com.example.missedreply.service.AutoReplyService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 권한·배터리·SIM 등 기기 환경 상태 */
data class EnvState(
    val coreGranted: Boolean = false,
    val notificationGranted: Boolean = true,
    val ignoringBattery: Boolean = false,
    val sims: List<SimInfo> = emptyList()
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store.get(app)

    val settings: StateFlow<AppSettings> = store.settings
    val templates: StateFlow<List<Template>> = store.templates
    val history: StateFlow<List<HistoryEntry>> = store.history

    private val _env = MutableStateFlow(EnvState())
    val env: StateFlow<EnvState> = _env.asStateFlow()

    init {
        refreshEnvironment()
    }

    fun refreshEnvironment() {
        val ctx = getApplication<Application>()
        val state = EnvState(
            coreGranted = Perms.hasCore(ctx),
            notificationGranted = Perms.hasNotification(ctx),
            ignoringBattery = Perms.isIgnoringBatteryOptimizations(ctx),
            sims = SimHelper.activeSims(ctx)
        )
        _env.value = state
        // 자동 답장이 켜져 있고 권한도 있으면 서비스가 살아 있도록 보장
        if (store.settings.value.masterEnabled && state.coreGranted) {
            AutoReplyService.start(ctx)
        }
    }

    fun setMaster(on: Boolean) {
        val ctx = getApplication<Application>()
        if (on) {
            store.lastCallLogId = -1L // 켠 시점을 새 기준점으로: 이전 부재중에는 답장하지 않음
            store.updateSettings { it.copy(masterEnabled = true) }
            if (Perms.hasCore(ctx)) AutoReplyService.start(ctx)
        } else {
            store.updateSettings { it.copy(masterEnabled = false) }
            AutoReplyService.stop(ctx)
        }
    }

    fun updateSettings(block: (AppSettings) -> AppSettings) = store.updateSettings(block)

    fun updateRule(rule: SimRule) = store.updateRule(rule)

    fun newTemplateId(): String = store.newTemplateId()

    fun saveTemplate(t: Template) = store.upsertTemplate(t)

    fun deleteTemplate(id: String) = store.deleteTemplate(id)

    fun clearHistory() = store.clearHistory()

    /** 갤러리에서 고른 이미지를 MMS 용으로 줄여서 앱 내부에 저장. 실패하면 null */
    fun importImage(uri: Uri, templateId: String, onDone: (String?) -> Unit) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val dest = File(ctx.filesDir, "images/${templateId}_${System.currentTimeMillis()}.jpg")
            val ok = withContext(Dispatchers.IO) { ImageUtil.importAsJpeg(ctx, uri, dest) }
            onDone(if (ok) dest.absolutePath else null)
        }
    }

    /** 테스트 발송. 결과(오류 메시지 또는 null)를 콜백으로 돌려줌 */
    fun sendTest(to: String, slot: Int, templateId: String?, onResult: (String?) -> Unit) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val err = withContext(Dispatchers.IO) {
                MissedCallProcessor.sendTest(ctx, to, slot, templateId)
            }
            onResult(err)
        }
    }
}
