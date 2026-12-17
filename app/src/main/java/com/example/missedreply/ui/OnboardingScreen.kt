package com.example.missedreply.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 첫 실행 안내 (Google Play "명시적 공개 및 동의" 요구사항).
 * 통화기록·문자 같은 민감한 권한을 요청하기 전에, 무엇을 왜 쓰는지 앱 안에서 먼저 보여 주고 동의를 받습니다.
 * 동의하면 곧바로 시스템 권한 허용 팝업이 이어서 뜹니다.
 */
@Composable
fun DisclosureScreen(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenPolicy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 24.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("시작하기 전에 확인해 주세요", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "부재중 알리미는 받지 못한 전화에 내가 정한 문구를 자동으로 문자로 보내 줍니다. " +
                    "이를 위해 아래 정보와 권한을 사용하며, 앱을 닫아 둔 상태(백그라운드)에서도 동작합니다.",
                style = MaterialTheme.typography.bodyMedium
            )
            DisclosureItem(
                Icons.Filled.Call, "통화기록 읽기",
                "부재중 전화의 번호·시각·연락처 이름·SIM을 확인해 누구에게 어느 번호로 답장할지 정합니다."
            )
            DisclosureItem(
                Icons.Filled.PhoneAndroid, "전화 상태·전화번호",
                "통화가 끝난 시점과 전화가 걸려 온 SIM(듀얼 SIM)을 알아내는 데 씁니다."
            )
            DisclosureItem(
                Icons.Filled.Sms, "문자 보내기",
                "내가 켠 규칙에 맞는 부재중 전화에 한해, 내가 작성한 문구를 상대방에게 보냅니다. 문자 요금은 통신사 요금제를 따릅니다."
            )
            DisclosureItem(
                Icons.Filled.Notifications, "알림",
                "자동 답장이 백그라운드에서 동작 중임을 상단 알림으로 보여 줍니다."
            )
            DisclosureItem(
                Icons.Filled.Lock, "이 폰 안에만 저장",
                "모든 정보는 이 기기 안에만 저장되고, 개발자나 다른 회사로 전송되지 않습니다. 광고·분석 도구도 없습니다."
            )
            TextButton(onClick = onOpenPolicy) { Text("개인정보처리방침 전체 보기") }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onDecline, modifier = Modifier.weight(1f)) { Text("동의 안 함") }
            Button(onClick = onAccept, modifier = Modifier.weight(1f)) { Text("동의하고 계속") }
        }
    }
}

@Composable
private fun DisclosureItem(icon: ImageVector, title: String, text: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** 개인정보처리방침 전체 화면 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("개인정보처리방침") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PrivacyPolicy.SECTIONS.forEach { (title, body) ->
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
