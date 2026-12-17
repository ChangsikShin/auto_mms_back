package com.example.missedreply.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.missedreply.BuildConfig
import androidx.compose.ui.text.font.FontWeight
import com.example.missedreply.core.Perms

private data class NavItem(val label: String, val icon: ImageVector)

private val NAV_ITEMS = listOf(
    NavItem("홈", Icons.Filled.Home),
    NavItem("문구", Icons.Filled.Edit),
    NavItem("기록", Icons.Filled.History),
    NavItem("설정", Icons.Filled.Settings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(vm: AppViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf<TemplateDraft?>(null) }
    val ctx = LocalContext.current
    val version = remember { appVersionName(ctx) }

    var disclosureAccepted by remember { mutableStateOf(vm.disclosureAccepted()) }
    var showPolicy by rememberSaveable { mutableStateOf(false) }
    // 권한 팝업이 끝나면 할 일: 자동 답장 켜기 / 첫 실행이면 배터리 최적화 제외 안내
    var enableAfterGrant by rememberSaveable { mutableStateOf(false) }
    var firstRunFlow by rememberSaveable { mutableStateOf(false) }
    var askedThisLaunch by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.refreshEnvironment()
        val granted = Perms.hasCore(ctx)
        if (enableAfterGrant && granted) vm.setMaster(true)
        if (enableAfterGrant && !granted) {
            Toast.makeText(ctx, "권한을 허용해야 자동 답장을 켤 수 있어요", Toast.LENGTH_LONG).show()
        }
        if (firstRunFlow && granted && !Perms.isIgnoringBatteryOptimizations(ctx)) {
            requestIgnoreBattery(ctx)
        }
        enableAfterGrant = false
        firstRunFlow = false
    }
    val requestPermissions: () -> Unit = { permissionLauncher.launch(Perms.requestList()) }
    val requestEnable: () -> Unit = {
        enableAfterGrant = true
        permissionLauncher.launch(Perms.requestList())
    }

    // 앱을 열었을 때 필수 권한이 없으면 시스템 권한 팝업을 자동으로 띄움(실행당 1회)
    LaunchedEffect(disclosureAccepted) {
        if (disclosureAccepted && !askedThisLaunch && !Perms.hasCore(ctx)) {
            askedThisLaunch = true
            permissionLauncher.launch(Perms.requestList())
        }
    }

    if (showPolicy) {
        PrivacyPolicyScreen(onClose = { showPolicy = false })
        return
    }
    if (!disclosureAccepted) {
        DisclosureScreen(
            onAccept = {
                vm.acceptDisclosure()
                firstRunFlow = true
                askedThisLaunch = true
                disclosureAccepted = true
                permissionLauncher.launch(Perms.requestList())
            },
            onDecline = { (ctx as? Activity)?.finish() },
            onOpenPolicy = { showPolicy = true }
        )
        return
    }

    val editing = draft
    if (editing != null) {
        TemplateEditorScreen(vm = vm, draft = editing, onClose = { draft = null })
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "부재중 알리미",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (version.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "v$version",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        NAV_ITEMS.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = tab == index,
                                onClick = { tab = index },
                                icon = { Icon(item.icon, contentDescription = null) },
                                label = { Text(item.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (tab == 1) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            draft = TemplateDraft(
                                id = vm.newTemplateId(),
                                isNew = true,
                                name = "",
                                body = "",
                                imagePath = null
                            )
                        },
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text("문구 추가") }
                    )
                }
            }
        ) { padding ->
            when (tab) {
                0 -> HomeScreen(
                    vm = vm,
                    onRequestPermissions = requestPermissions,
                    padding = padding,
                    onRequestEnable = requestEnable
                )
                1 -> TemplatesScreen(vm = vm, padding = padding, onEdit = { draft = it })
                2 -> HistoryScreen(vm = vm, padding = padding)
                else -> SettingsScreen(
                    vm = vm,
                    onRequestPermissions = requestPermissions,
                    padding = padding,
                    onOpenPolicy = { showPolicy = true }
                )
            }
        }
    }
}
