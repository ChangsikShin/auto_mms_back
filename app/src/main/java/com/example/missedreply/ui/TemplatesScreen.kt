package com.example.missedreply.ui

import android.graphics.BitmapFactory
import android.telephony.SmsMessage
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.missedreply.data.SendMode
import com.example.missedreply.data.Template
import com.example.missedreply.data.TemplateRenderer
import java.io.File

/** 편집 중인 문구 */
data class TemplateDraft(
    val id: String,
    val isNew: Boolean,
    val name: String,
    val body: String,
    val imagePath: String?
)

@Composable
fun TemplatesScreen(
    vm: AppViewModel,
    padding: PaddingValues,
    onEdit: (TemplateDraft) -> Unit
) {
    val templates by vm.templates.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (templates.isEmpty()) {
            item {
                Text(
                    "문구가 없어요. 아래 '문구 추가' 버튼으로 만들어 보세요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(templates, key = { it.id }) { t ->
            val usedBy = settings.rules
                .filter { it.enabled && it.templateId == t.id }
                .joinToString(", ") { "SIM ${it.slotIndex + 1}" }
            val shape = RoundedCornerShape(20.dp)
            Card(
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .clickable {
                        onEdit(TemplateDraft(t.id, false, t.name, t.body, t.imagePath))
                    }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            t.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (usedBy.isNotEmpty() || t.imagePath != null) {
                            Spacer(Modifier.height(8.dp))
                            val tags = listOfNotNull(
                                if (usedBy.isNotEmpty()) "사용 중: $usedBy" else null,
                                if (t.imagePath != null) "이미지 첨부" else null
                            ).joinToString(" · ")
                            Text(tags, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Filled.Edit, contentDescription = "수정", tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateEditorScreen(
    vm: AppViewModel,
    draft: TemplateDraft,
    onClose: () -> Unit
) {
    val settings by vm.settings.collectAsStateWithLifecycle()

    var name by remember { mutableStateOf(draft.name) }
    var tfv by remember { mutableStateOf(TextFieldValue(draft.body)) }
    var imagePath by remember { mutableStateOf(draft.imagePath) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun discardNewImage() {
        val p = imagePath
        if (p != null && p != draft.imagePath) runCatching { File(p).delete() }
    }

    fun cancel() {
        discardNewImage()
        onClose()
    }

    fun save() {
        val n = name.trim()
        val b = tfv.text.trim()
        if (n.isEmpty()) {
            error = "문구 이름을 입력해 주세요"
            return
        }
        if (b.isEmpty()) {
            error = "보낼 내용을 입력해 주세요"
            return
        }
        val old = draft.imagePath
        if (old != null && old != imagePath) runCatching { File(old).delete() }
        vm.saveTemplate(Template(draft.id, n, b, imagePath))
        onClose()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            vm.importImage(uri, draft.id) { path ->
                if (path == null) {
                    error = "이미지를 불러오지 못했어요"
                } else {
                    discardNewImage()
                    imagePath = path
                    error = null
                }
            }
        }
    }

    BackHandler { cancel() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (draft.isNew) "문구 추가" else "문구 수정") },
                navigationIcon = {
                    IconButton(onClick = { cancel() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
                actions = {
                    if (!draft.isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "삭제")
                        }
                    }
                    TextButton(onClick = { save() }) { Text("저장") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("문구 이름 (목록에 표시돼요)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = tfv,
                onValueChange = { tfv = it },
                label = { Text("보낼 내용") },
                minLines = 5,
                supportingText = { Text(lengthInfo(tfv.text, settings.sendMode)) },
                modifier = Modifier.fillMaxWidth()
            )

            Text("변수 넣기", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TemplateRenderer.VARIABLES.forEach { v ->
                    AssistChip(
                        onClick = {
                            val s = tfv.selection.min
                            val e = tfv.selection.max
                            val text = tfv.text.replaceRange(s, e, v)
                            tfv = TextFieldValue(text, TextRange(s + v.length))
                        },
                        label = { Text(v) }
                    )
                }
            }
            Text(
                "{이름}은 연락처에 저장된 번호일 때만 채워지고, 저장되지 않은 번호는 비어요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 미리보기
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "미리보기 (홍길동 · 010-1234-5678 로 받았다면)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        TemplateRenderer.render(tfv.text, "홍길동", "01012345678", System.currentTimeMillis())
                            .ifBlank { "(내용을 입력하면 여기에 보여요)" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // 이미지 첨부 (MMS)
            Text("이미지 첨부 (선택)", style = MaterialTheme.typography.labelLarge)
            Text(
                "이미지는 '설정 → 전송 방식'을 MMS로 했을 때만 함께 보내져요. 명함·약도 같은 안내 이미지에 쓰기 좋아요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val path = imagePath
            if (path != null) {
                val bmp = remember(path) {
                    runCatching {
                        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })
                    }.getOrNull()
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "첨부 이미지",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("바꾸기") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        discardNewImage()
                        imagePath = null
                    }) { Text("제거") }
                }
            } else {
                OutlinedButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Filled.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("이미지 선택")
                }
            }

            if (error != null) {
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) { Text("저장") }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("이 문구를 삭제할까요?") },
            text = { Text("'${draft.name}' 문구를 사용하던 번호는 다른 문구로 자동 변경돼요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteTemplate(draft.id)
                    onClose()
                }) { Text("삭제") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } }
        )
    }
}

/** 글자 수와 문자 건수 안내 */
private fun lengthInfo(text: String, mode: SendMode): String {
    if (text.isEmpty()) return "0자"
    if (mode == SendMode.MMS) return "${text.length}자 · MMS는 길이 제한이 거의 없어요"
    val count = try {
        SmsMessage.calculateLength(text, false)[0]
    } catch (e: Exception) {
        1
    }
    return if (count <= 1) {
        "${text.length}자 · 문자 1건"
    } else {
        "${text.length}자 · 문자 ${count}건 분량 (길어서 자동으로 나눠 보내요)"
    }
}
