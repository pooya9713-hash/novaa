package com.nova.assistant.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nova.assistant.service.ListeningService

private enum class Screen { HOME, SETTINGS, PHONE }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val s by vm.settings.collectAsState()
            var screen by remember { mutableStateOf(Screen.HOME) }
            var tick by remember { mutableIntStateOf(0) }
            var showRationale by remember { mutableStateOf(false) }
            val running by ListeningService.running.collectAsState()

            fun micOk() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val launcher = rememberLauncherForActivityResultCompat { tick++; if (micOk() && s.wakeEnabled) ListeningService.start(this) }

            LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
            LaunchedEffect(Unit) { if (!micOk()) showRationale = true else if (s.wakeEnabled && !running) ListeningService.start(this@MainActivity) }

            NovaTheme(s.lang) {
                when (screen) {
                    Screen.HOME -> HomeScreen(
                        settings = s, micGranted = tick >= 0 && micOk(), serviceRunning = running,
                        onToggleListening = {
                            if (!micOk()) showRationale = true
                            else if (running) ListeningService.stop(this) else ListeningService.start(this)
                        },
                        onSettings = { screen = Screen.SETTINGS }, onPhone = { screen = Screen.PHONE },
                    )
                    Screen.SETTINGS -> SettingsScreen(vm) { screen = Screen.HOME }
                    Screen.PHONE -> PhoneAssistantScreen(vm) { screen = Screen.HOME }
                }
                if (showRationale) AlertDialog(
                    onDismissRequest = { showRationale = false },
                    title = { Text(tr("مجوز میکروفون", "Microphone permission")) },
                    text = {
                        Text(
                            tr(
                                "NOVA برای شنیدن «سلام نوا» و فرمان‌های تو به میکروفون نیاز دارد. وقتی شنود فعال است یک اعلان دائمی نشان داده می‌شود و هر وقت بخواهی می‌توانی آن را خاموش کنی. صدای محیط ذخیره نمی‌شود.",
                                "NOVA needs the microphone to hear “Hey NOVA” and your commands. A persistent notification is shown while listening and you can stop it any time. Ambient audio is not stored by NOVA."
                            )
                        )
                    },
                    confirmButton = {
                        TextButton({
                            showRationale = false
                            val p = buildList {
                                add(Manifest.permission.RECORD_AUDIO)
                                if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            launcher.launch(p.toTypedArray())
                        }) { Text(tr("ادامه", "Continue")) }
                    },
                    dismissButton = { TextButton({ showRationale = false }) { Text(tr("بعداً", "Later")) } },
                )
            }
        }
    }
}

@Composable
private fun rememberLauncherForActivityResultCompat(onResult: () -> Unit) =
    androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onResult() }
