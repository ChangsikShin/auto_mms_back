package com.example.missedreply

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.missedreply.ui.AppViewModel
import com.example.missedreply.ui.MainApp
import com.example.missedreply.ui.theme.AppTheme

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                MainApp(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 설정 앱에서 권한·배터리 설정을 바꾸고 돌아왔을 때 상태 갱신
        vm.refreshEnvironment()
    }
}
