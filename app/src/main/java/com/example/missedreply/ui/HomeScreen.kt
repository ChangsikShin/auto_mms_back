package com.example.missedreply.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneMissed
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.missedreply.core.SimInfo
import com.example.missedreply.data.NumberUtil
import com.example.missedreply.data.Schedule
import com.example.missedreply.data.SimRule
import com.example.missedreply.data.Template

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onRequestPermissions: () -> Unit,
    padding: PaddingValues
) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val templates by vm.templates.collectAsStateWithLifecycle()
    val env by vm.env.collectAsStateWithLifecycle()

    var scheduleSlot by remember { mutableStateOf<Int?>(null) }
    var showTest by remember { mutableStateOf(false) }

    // SIM 정보를 읽을 수 없으면(권한 전) 두 칸을 모두 보여 줌
    val slots = if (env.sims.isEmpty()) listOf(0, 1) else env.sims.map { it.slotIndex }
    val activeCount = slots.count { settings.ruleFor(it).enabled }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MasterCard(
                enabled = settings.masterEnabled,
                activeCount = activeCount,
                onToggle = { on ->
                    if (on && !env.coreGranted) onRequestPermissions()
                    vm.setMaster(on)
                }
            )
        }

        if (!env.coreGranted) {
            item {
                NoticeCard(
                    icon = Icons.Filled.Warning,
                    isWarning = true,
                    title = "권한이 필요해요",
                    text = "전화 상태·통화기록·문자 발송 권한을 허용해야 동작해요. " +
                        "허용 버튼이 눌리지 않으면 '앱 정보 → 오른쪽 위 ⋮ → 제한된 설정 허용'을 먼저 해 주세요.",
                    primaryLabel = "권한 허용",
                    onPrimary = onRequestPermissions,
                    secondaryLabel = "앱 정보 열기",
                    onSecondary = { openAppInfo(ctx) }
                )
            }
        }
        if (!env.ignoringBattery) {
            item {
                NoticeCard(
                    icon = Icons.Filled.BatteryAlert,
                    isWarning = false,
                    title = "백그라운드에서 꺼지지 않게 하기",
                    text = "배터리 최적화에서 이 앱을 제외하면 항상 켜진 상태로 부재중 전화를 놓치지 않아요.",
                    primaryLabel = "제외 설정",
                    onPrimary = { requestIgnoreBattery(ctx) }
                )
            }
        }

        item { SectionTitle("번호별 설정") }

        items(slots) { slot ->
            SimCard(
                slot = slot,
                sim = env.sims.firstOrNull { it.slotIndex == slot },
                rule = settings.ruleFor(slot),
                templates = templates,
                onChange = { vm.updateRule(it) },
                onEditSchedule = { scheduleSlot = slot }
            )
        }

        item {
            OutlinedButton(
                onClick = { showTest = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("테스트 문자 보내 보기")
            }
        }

        item { TipCard() }
    }

    scheduleSlot?.let { slot ->
        ScheduleDialog(
            rule = settings.ruleFor(slot),
            onDismiss = { scheduleSlot = null },
            onSave = {
                vm.updateRule(it)
                scheduleSlot = null
            }
        )
    }

    if (showTest) {
        TestSendDialog(
            vm = vm,
            slots = slots,
            templates = templates,
            defaultTemplateId = templates.firstOrNull()?.id,
            onDismiss = { showTest = false },
            onSent = {
                showTest = false
                Toast.makeText(ctx, "테스트 문자를 보냈어요. '기록' 탭에서 결과를 확인하세요.", Toast.LENGTH_LONG).show()
            }
        )
    }
}

@Composable
private fun MasterCard(enabled: Boolean, activeCount: Int, onToggle: (Boolean) -> Unit) {
    val container = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val content = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.PhoneMissed, contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (enabled) "자동 답장 켜짐" else "자동 답장 꺼짐",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        !enabled -> "스위치를 켜면 시작돼요"
                        activeCount > 0 -> "부재중 전화에 문자를 보내요 · 켜진 번호 ${activeCount}개"
                        else -> "아래에서 답장할 번호를 켜 주세요"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.primary,
                    checkedTrackColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@Composable
private fun NoticeCard(
    icon: ImageVector,
    isWarning: Boolean,
    title: String,
    text: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    val container = if (isWarning) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
    val content = if (isWarning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onPrimary) { Text(primaryLabel) }
                if (secondaryLabel != null && onSecondary != null) {
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = onSecondary) { Text(secondaryLabel) }
                }
            }
        }
    }
}

@Composable
private fun SimCard(
    slot: Int,
    sim: SimInfo?,
    rule: SimRule,
    templates: List<Template>,
    onChange: (SimRule) -> Unit,
    onEditSchedule: () -> Unit
) {
    val numberText = sim?.number?.let { NumberUtil.display(NumberUtil.normalize(it)) }
    val subtitle = listOfNotNull(sim?.carrier?.takeIf { it.isNotBlank() }, numberText)
        .joinToString(" · ")
        .ifBlank { "번호 정보 없음" }
    val current = templates.firstOrNull { it.id == rule.templateId }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.SimCard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("SIM ${slot + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { on ->
                        onChange(
                            rule.copy(
                                enabled = on,
                                templateId = rule.templateId ?: templates.firstOrNull()?.id
                            )
                        )
                    }
                )
            }

            if (rule.enabled) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(Modifier.height(14.dp))

                Text("보낼 문구", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                TemplatePicker(
                    templates = templates,
                    selectedId = rule.templateId,
                    onSelect = { onChange(rule.copy(templateId = it)) }
                )
                if (current != null) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            current.body,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("답장 시간", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Schedule.describe(rule), style = MaterialTheme.typography.bodyLarge)
                    }
                    TextButton(onClick = onEditSchedule) { Text("변경") }
                }
            }
        }
    }
}

@Composable
private fun TemplatePicker(
    templates: List<Template>,
    selectedId: String?,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val current = templates.firstOrNull { it.id == selectedId }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(current?.name ?: "문구를 선택하세요", modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            templates.forEach { t ->
                DropdownMenuItem(
                    text = { Text(t.name) },
                    onClick = {
                        onSelect(t.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TipCard() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(
                "답장은 부재중 전화가 걸려 온 번호(SIM)로 그대로 발송돼요. " +
                    "일반전화·대표번호·발신번호 표시제한 전화에는 보내지 않고, 같은 번호에는 설정한 시간 동안 한 번만 보내요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ───────────────────────── 시간 설정 ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleDialog(
    rule: SimRule,
    onDismiss: () -> Unit,
    onSave: (SimRule) -> Unit
) {
    var enabled by remember { mutableStateOf(rule.scheduleEnabled) }
    var start by remember { mutableIntStateOf(rule.startMin) }
    var end by remember { mutableIntStateOf(rule.endMin) }
    var days by remember { mutableStateOf(rule.days) }
    var picking by remember { mutableStateOf<Int?>(null) } // 0 = 시작, 1 = 종료

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(16.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text("SIM ${rule.slotIndex + 1} 답장 시간") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SwitchRow(
                    title = "시간 지정 사용",
                    subtitle = "끄면 24시간 언제든 답장해요",
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )
                if (enabled) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(onClick = { picking = 0 }, modifier = Modifier.weight(1f)) {
                            Text("시작 ${Schedule.formatMinutes(start)}")
                        }
                        OutlinedButton(onClick = { picking = 1 }, modifier = Modifier.weight(1f)) {
                            Text("종료 ${Schedule.formatMinutes(end)}")
                        }
                    }
                    if (start > end) {
                        Text(
                            "종료가 시작보다 빠르면 다음 날 ${Schedule.formatMinutes(end)}까지로 계산해요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (start == end) {
                        Text(
                            "시작과 종료가 같으면 하루 종일로 계산해요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (d in 1..7) {
                            DayCircle(
                                label = Schedule.dayName(d),
                                selected = d in days,
                                onClick = { days = if (d in days) days - d else days + d }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = {
                                start = 9 * 60; end = 18 * 60; days = setOf(1, 2, 3, 4, 5)
                            },
                            label = { Text("평일 근무시간") }
                        )
                        AssistChip(
                            onClick = {
                                start = 22 * 60; end = 7 * 60; days = setOf(1, 2, 3, 4, 5, 6, 7)
                            },
                            label = { Text("야간") }
                        )
                        AssistChip(
                            onClick = {
                                start = 0; end = 0; days = setOf(1, 2, 3, 4, 5, 6, 7)
                            },
                            label = { Text("종일") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    rule.copy(
                        scheduleEnabled = enabled,
                        startMin = start,
                        endMin = end,
                        days = days
                    )
                )
            }) { Text("저장") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )

    picking?.let { which ->
        TimePickDialog(
            initial = if (which == 0) start else end,
            onDismiss = { picking = null },
            onConfirm = { minutes ->
                if (which == 0) start = minutes else end = minutes
                picking = null
            }
        )
    }
}

@Composable
private fun DayCircle(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = (initial / 60) % 24,
        initialMinute = initial % 60,
        is24Hour = true
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TimePicker(state = state)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("취소") }
                    TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text("확인") }
                }
            }
        }
    }
}

// ───────────────────────── 테스트 발송 ─────────────────────────

@Composable
private fun TestSendDialog(
    vm: AppViewModel,
    slots: List<Int>,
    templates: List<Template>,
    defaultTemplateId: String?,
    onDismiss: () -> Unit,
    onSent: () -> Unit
) {
    var number by remember { mutableStateOf("") }
    var slot by remember { mutableIntStateOf(slots.firstOrNull() ?: 0) }
    var templateId by remember { mutableStateOf(defaultTemplateId) }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("테스트 문자 보내기") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "선택한 SIM과 문구로 실제 문자를 한 통 보내요. 본인의 다른 번호로 시험해 보세요. " +
                        "{이름} 자리에는 '홍길동'이 들어가요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("받는 번호") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    slots.forEach { s ->
                        FilterChip(
                            selected = slot == s,
                            onClick = { slot = s },
                            label = { Text("SIM ${s + 1}") }
                        )
                    }
                }
                TemplatePicker(
                    templates = templates,
                    selectedId = templateId,
                    onSelect = { templateId = it }
                )
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !sending,
                onClick = {
                    sending = true
                    error = null
                    vm.sendTest(number, slot, templateId) { err ->
                        sending = false
                        if (err == null) onSent() else error = err
                    }
                }
            ) { Text("보내기") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}
