package com.nova.assistant.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nova.assistant.data.DEFAULT_SYSTEM_PROMPT
import com.nova.assistant.data.NovaSettings

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsState()
    var phrases by remember { mutableStateOf(s.wakePhrases.joinToString(", ")) }
    var baseUrl by remember { mutableStateOf(s.baseUrl) }
    var model by remember { mutableStateOf(s.model) }
    var prompt by remember { mutableStateOf(s.systemPrompt) }
    var robotUrl by remember { mutableStateOf(s.robotUrl) }
    var apiKey by remember { mutableStateOf("") }
    var keySaved by remember { mutableStateOf(vm.hasApiKey()) }
    fun upd(n: NovaSettings) = vm.save(n)

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row { Text(tr("تنظیمات", "Settings"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f)); TextButton(onBack) { Text(tr("بازگشت", "Back")) } }

        SectionTitle(tr("زبان", "Language"))
        ChipRow(listOf("fa" to "فارسی", "en" to "English"), s.lang) { upd(s.copy(lang = it)) }

        SectionTitle(tr("ظاهر و انیمیشن", "Appearance & animation"))
        ChipRow(listOf("cyan" to "Cyan", "blue" to "Blue", "white" to "White"), s.eyeColor) { upd(s.copy(eyeColor = it)) }
        SliderRow(tr("شدت انیمیشن (۰ = خاموش)", "Animation intensity (0 = off)"), s.animIntensity, 0f..1f) { upd(s.copy(animIntensity = it)) }

        SectionTitle(tr("کلمه بیدارباش", "Wake word"))
        SwitchRow(tr("فعال بودن شنود بیدارباش", "Wake word enabled"), s.wakeEnabled) { upd(s.copy(wakeEnabled = it)) }
        OutlinedTextField(
            phrases, { phrases = it; upd(s.copy(wakePhrases = it.split(",", "،").map { p -> p.trim() }.filter { p -> p.isNotEmpty() })) },
            label = { Text(tr("عبارت‌ها (با کاما جدا کن)", "Phrases (comma separated)")) }, modifier = Modifier.fillMaxWidth(),
        )
        SliderRow(tr("حساسیت تشخیص", "Detection sensitivity"), s.sensitivity, 0.1f..1f) { upd(s.copy(sensitivity = it)) }
        SwitchRow(tr("ترجیح تشخیص آفلاین", "Prefer offline recognition"), s.offlineOnlyWake) { upd(s.copy(offlineOnlyWake = it)) }

        SectionTitle(tr("صدا (TTS)", "Voice (TTS)"))
        SliderRow(tr("سرعت گفتار", "Speech rate"), s.ttsRate, 0.5f..2f) { upd(s.copy(ttsRate = it)) }
        SliderRow(tr("زیر و بمی", "Pitch"), s.ttsPitch, 0.5f..2f) { upd(s.copy(ttsPitch = it)) }

        SectionTitle(tr("هوش مصنوعی آنلاین", "Online AI"))
        SwitchRow(tr("فعال‌سازی هوش مصنوعی آنلاین", "Enable online AI"), s.aiEnabled) { upd(s.copy(aiEnabled = it)) }
        OutlinedTextField(baseUrl, { baseUrl = it; upd(s.copy(baseUrl = it.trim())) }, label = { Text("Base URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(model, { model = it; upd(s.copy(model = it.trim())) }, label = { Text("Model") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(prompt, { prompt = it; upd(s.copy(systemPrompt = it)) }, label = { Text("System prompt") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        TextButton({ prompt = DEFAULT_SYSTEM_PROMPT; upd(s.copy(systemPrompt = DEFAULT_SYSTEM_PROMPT)) }) { Text(tr("بازنشانی پرامپت", "Reset prompt")) }
        OutlinedTextField(
            apiKey, { apiKey = it }, label = { Text("API Key" + if (keySaved) " ✓" else "") },
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Row {
            Button({ vm.setApiKey(apiKey); keySaved = apiKey.isNotBlank(); apiKey = "" }) { Text(tr("ذخیره امن کلید", "Save key securely")) }
            Spacer(Modifier.width(8.dp))
            OutlinedButton({ vm.setApiKey(""); keySaved = false }) { Text(tr("حذف کلید", "Delete key")) }
        }
        Text(tr("کلید فقط روی همین گوشی و رمزگذاری‌شده با Android Keystore ذخیره می‌شود.", "The key stays on this phone, encrypted with the Android Keystore."), color = NovaColors.Muted)

        SectionTitle(tr("گوشی", "Phone"))
        SwitchRow(tr("ارسال مستقیم پیامک (بعد از تأیید)", "Send SMS directly (after confirmation)"), s.smsDirect) { upd(s.copy(smsDirect = it)) }
        SwitchRow(tr("آلارم بدون باز شدن برنامه ساعت", "Set alarms without opening the clock app"), s.alarmSkipUi) { upd(s.copy(alarmSkipUi = it)) }

        SectionTitle(tr("ربات", "Robot"))
        SwitchRow(tr("شبیه‌ساز ربات", "Robot simulator"), s.simEnabled) { upd(s.copy(simEnabled = it)) }
        SwitchRow(tr("اتصال واقعی ESP32 (آزمایشی)", "Real ESP32 link (experimental)"), s.robotLinkEnabled) { upd(s.copy(robotLinkEnabled = it)) }
        OutlinedTextField(robotUrl, { robotUrl = it; upd(s.copy(robotUrl = it.trim())) }, label = { Text("WebSocket URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(32.dp))
    }
}
