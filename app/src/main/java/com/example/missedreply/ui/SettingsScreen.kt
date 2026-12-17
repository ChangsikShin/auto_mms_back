package com.example.missedreply.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.missedreply.BuildConfig
import com.example.missedreply.data.SendMode
import com.example.missedreply.data.TargetFilter

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    onRequestPermissions: () -> Unit,
    padding: PaddingValues,
    onOpenPolicy: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val env by vm.env.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { SectionTitle("전송 방식") }
        item {
            SettingsCard {
                ChoiceChips(
                    options = listOf("문자 (SMS)" to SendMode.SMS, "MMS" to SendMode.MMS),
                    selected = s.sendMode,
                    onSelect = { m -> vm.updateSettings { it.copy(sendMode = m) } }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (s.sendMode == SendMode.SMS) {
                        "긴 내용은 자동으로 나눠서 보내요. 가장 안정적이고 모바일 데이터가 필요 없어요."
                    } else {
                        "MMS로 보내요. 이미지 첨부가 가능하고 길이 제한이 거의 없지만, 모바일 데이터가 켜져 있어야 하고 통신사 요금제에 따라 요금이 다를 수 있어요."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (s.sendMode == SendMode.MMS) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    SwitchRow(
                        title = "MMS가 실패하면 문자로 다시 보내기",
                        subtitle = "MMS 전송이 안 되는 상황에서도 답장이 꼭 나가게 해요",
                        checked = s.mmsFallback,
                        onCheckedChange = { v -> vm.updateSettings { it.copy(mmsFallback = v) } }
                    )
                }
            }
        }

        item { SectionTitle("답장 대상") }
        item {
            SettingsCard {
                SwitchRow(
                    title = "휴대폰 번호에만 보내기",
                    subtitle = "일반전화·1588 같은 대표번호는 문자를 받을 수 없어 건너뛰어요",
                    checked = s.mobileOnly,
                    onCheckedChange = { v -> vm.updateSettings { it.copy(mobileOnly = v) } }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                SwitchRow(
                    title = "거절한 전화에도 보내기",
                    subtitle = "직접 '거절'한 전화에도 같은 문구를 보내요",
                    checked = s.includeRejected,
                    onCheckedChange = { v -> vm.updateSettings { it.copy(includeRejected = v) } }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Spacer(Modifier.height(6.dp))
                Text("누구에게 보낼까요?", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChoiceChips(
                    options = listOf(
                        "모두" to TargetFilter.ALL,
                        "저장된 연락처만" to TargetFilter.SAVED_ONLY,
                        "모르는 번호만" to TargetFilter.UNSAVED_ONLY
                    ),
                    selected = s.targetFilter,
                    onSelect = { f -> vm.updateSettings { it.copy(targetFilter = f) } }
                )
                Spacer(Modifier.height(14.dp))
                Text("같은 번호에 다시 보내지 않는 시간", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "같은 사람이 계속 전화해도 문자가 여러 번 가지 않게 해요",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                ChoiceChips(
                    options = listOf(
                        "제한 없음" to 0,
                        "30분" to 30,
                        "1시간" to 60,
                        "3시간" to 180,
                        "24시간" to 1440
                    ),
                    selected = s.cooldownMinutes,
                    onSelect = { m -> vm.updateSettings { it.copy(cooldownMinutes = m) } }
                )
            }
        }

        item { SectionTitle("권한 · 백그라운드") }
        item {
            SettingsCard {
                StatusRow(
                    title = "필수 권한 (전화·통화기록·문자)",
                    ok = env.coreGranted,
                    actionLabel = "허용",
                    onAction = onRequestPermissions
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                StatusRow(
                    title = "알림 표시",
                    ok = env.notificationGranted,
                    actionLabel = "허용",
                    onAction = onRequestPermissions
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                StatusRow(
                    title = "배터리 최적화 제외",
                    ok = env.ignoringBattery,
                    actionLabel = "설정",
                    onAction = { requestIgnoreBattery(ctx) }
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { openAppInfo(ctx) }) { Text("앱 정보 열기") }
            }
        }
        item {
            SettingsCard {
                Text("꺼지지 않게 하려면", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    "• 허용 버튼이 눌리지 않으면: 앱 정보 → 오른쪽 위 ⋮ → '제한된 설정 허용' 후 다시 시도해 주세요.\n" +
                        "• 삼성: 설정 → 배터리 → 백그라운드 사용 제한 → '절전 예외 앱'에 이 앱 추가, " +
                        "앱 정보 → 배터리 → '제한 없음'.\n" +
                        "• 최근 앱 화면에서 이 앱을 위로 밀어 종료하지 마세요(일부 기기는 서비스까지 꺼져요).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { SectionTitle("정보") }
        item {
            SettingsCard {
                Text("부재중 알리미 v${appVersionName(ctx)}", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "문자는 부재중 전화가 온 SIM에서 직접 발송되며, 모든 설정과 기록은 이 폰 안에만 저장돼요. " +
                        "개발자나 다른 회사로 전송되는 정보는 없어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onOpenPolicy) { Text("개인정보처리방침") }
                if (PrivacyPolicy.URL.isNotBlank()) {
                    TextButton(onClick = {
                        try {
                            ctx.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(PrivacyPolicy.URL)
                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (e: Exception) {
                        }
                    }) { Text("개인정보처리방침 (웹에서 보기)") }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    AppCard {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun StatusRow(title: String, ok: Boolean, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (!ok) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}
