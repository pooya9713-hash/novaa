package com.nova.assistant.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nova.assistant.NovaApp
import com.nova.assistant.data.CustomCommand
import com.nova.assistant.phone.ContactInfo
import com.nova.assistant.phone.PhoneActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PhoneAssistantScreen(vm: MainViewModel, onBack: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val titles = listOf(tr("دسترسی‌ها", "Access"), tr("مخاطبین", "Contacts"), tr("تاریخچه", "History"), tr("فرمان‌ها", "Commands"), tr("ربات", "Robot"))
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Phone Assistant", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(onBack) { Text(tr("بازگشت", "Back")) }
        }
        ScrollableTabRow(tab, edgePadding = 0.dp, containerColor = androidx.compose.ui.graphics.Color.Transparent) {
            titles.forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            0 -> PermissionsTab()
            1 -> ContactsTab()
            2 -> HistoryTab(vm)
            3 -> CommandsTab(vm)
            else -> RobotTab(vm)
        }
    }
}

@Composable
private fun PermissionsTab() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val perms = buildList {
        add(Manifest.permission.RECORD_AUDIO to tr("میکروفون (شنیدن فرمان)", "Microphone (voice commands)"))
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS to tr("اعلان‌ها", "Notifications"))
        add(Manifest.permission.SEND_SMS to tr("ارسال پیامک", "Send SMS"))
        add(Manifest.permission.CALL_PHONE to tr("برقراری تماس", "Phone calls"))
        add(Manifest.permission.READ_CONTACTS to tr("مخاطبین", "Contacts"))
    }
    LazyColumn {
        items(perms) { (p, label) ->
            val ok = remember(tick) { ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label)
                    Text(if (ok) tr("✓ داده شده", "✓ granted") else tr("✗ داده نشده", "✗ not granted"), color = if (ok) NovaColors.NeonCyan else NovaColors.Muted)
                }
                if (!ok) Button({ launcher.launch(p) }) { Text(tr("اجازه", "Grant")) }
            }
        }
        item {
            Text(
                tr("پیامک، تماس و عملیات حساس فقط پس از تأیید صریح تو انجام می‌شوند.", "SMS, calls and other sensitive actions run only after your explicit confirmation."),
                color = NovaColors.Muted, modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun ContactsTab() {
    val ctx = LocalContext.current
    val pa = remember { PhoneActions(ctx) }
    var contacts by remember { mutableStateOf<List<ContactInfo>>(emptyList()) }
    var q by remember { mutableStateOf("") }
    val granted = pa.has(Manifest.permission.READ_CONTACTS)
    LaunchedEffect(granted) { contacts = withContext(Dispatchers.IO) { pa.listContacts(1000) } }
    if (!granted) { Text(tr("ابتدا در تب «دسترسی‌ها» اجازه مخاطبین را بده.", "Grant contacts access in the Access tab first.")); return }
    OutlinedTextField(q, { q = it }, label = { Text(tr("جستجو", "Search")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    LazyColumn {
        items(contacts.filter { q.isBlank() || it.name.contains(q, true) || it.number.contains(q) }) { c ->
            Column(Modifier.padding(vertical = 6.dp)) { Text(c.name); Text(c.number, color = NovaColors.Muted) }
        }
    }
}

@Composable
private fun HistoryTab(vm: MainViewModel) {
    val h by vm.history.collectAsState()
    TextButton({ vm.clearHistory() }) { Text(tr("پاک کردن تاریخچه", "Clear history")) }
    if (h.isEmpty()) Text(tr("هنوز عملیاتی ثبت نشده.", "No actions yet."), color = NovaColors.Muted)
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    LazyColumn {
        items(h) { e ->
            Column(Modifier.padding(vertical = 6.dp)) {
                Text("${e.kind} · ${fmt.format(Date(e.time))}", color = NovaColors.Muted)
                Text(e.detail)
            }
        }
    }
}

@Composable
private fun CommandsTab(vm: MainViewModel) {
    val cmds by vm.commands.collectAsState()
    var editing by remember { mutableStateOf<CustomCommand?>(null) }
    Button({ editing = CustomCommand(phrase = "", type = "SMS") }) { Text(tr("افزودن فرمان", "Add command")) }
    LazyColumn {
        items(cmds, key = { it.id }) { c ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("«${c.phrase}»")
                    Text("${c.type} → ${c.contact}${if (c.text.isNotBlank()) ": " + c.text else ""}", color = NovaColors.Muted)
                }
                Switch(c.enabled, { vm.upsert(c.copy(enabled = it)) })
                TextButton({ editing = c }) { Text(tr("ویرایش", "Edit")) }
                TextButton({ vm.delete(c) }) { Text(tr("حذف", "Delete")) }
            }
        }
    }
    editing?.let { c ->
        var phrase by remember(c) { mutableStateOf(c.phrase) }
        var type by remember(c) { mutableStateOf(c.type) }
        var contact by remember(c) { mutableStateOf(c.contact) }
        var text by remember(c) { mutableStateOf(c.text) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(tr("فرمان اختصاصی", "Custom command")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(phrase, { phrase = it }, label = { Text(tr("عبارت فعال‌سازی", "Trigger phrase")) })
                    ChipRow(listOf("SMS" to "SMS", "CALL" to "Call", "OPEN_APP" to "App"), type) { type = it }
                    OutlinedTextField(contact, { contact = it }, label = { Text(if (type == "OPEN_APP") tr("نام برنامه", "App name") else tr("مخاطب", "Contact")) })
                    if (type == "SMS") OutlinedTextField(text, { text = it }, label = { Text(tr("متن پیام", "Message text")) })
                }
            },
            confirmButton = {
                TextButton({
                    if (phrase.isNotBlank() && contact.isNotBlank()) {
                        vm.upsert(c.copy(phrase = phrase.trim(), type = type, contact = contact.trim(), text = text.trim())); editing = null
                    }
                }) { Text(tr("ذخیره", "Save")) }
            },
            dismissButton = { TextButton({ editing = null }) { Text(tr("انصراف", "Cancel")) } },
        )
    }
}

@Composable
private fun RobotTab(vm: MainViewModel) {
    val app = LocalContext.current.applicationContext as NovaApp
    val sim = app.sim
    val st by sim.state.collectAsState()
    val s by vm.settings.collectAsState()
    val linked by app.link.connected.collectAsState()
    if (!s.simEnabled) { Text(tr("شبیه‌ساز در تنظیمات خاموش است.", "Simulator is off in Settings.")); return }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(tr("باتری: %.1f%%  ·  فاصله: %.0f cm  ·  دما: %.1f°C", "Battery: %.1f%%  ·  Distance: %.0f cm  ·  Temp: %.1f°C").format(st.battery, st.distanceCm, st.tempC))
        Text("x=%.1f y=%.1f heading=%.0f°  wheels L=%.0f R=%.0f".format(st.x, st.y, st.heading, st.leftWheel, st.rightWheel), color = NovaColors.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button({ sim.forward() }) { Text("▲") }
            Button({ sim.backward() }) { Text("▼") }
            Button({ sim.turnLeft() }) { Text("◀") }
            Button({ sim.turnRight() }) { Text("▶") }
            OutlinedButton({ sim.stop() }) { Text("■") }
        }
        SliderRow(tr("سرعت", "Speed"), st.speed, 0f..1f) { sim.setSpeed(it) }
        SliderRow("PAN", st.pan, -90f..90f) { sim.setHead(it, st.tilt) }
        SliderRow("TILT", st.tilt, -45f..45f) { sim.setHead(st.pan, it) }
        st.arm.forEachIndexed { i, v -> SliderRow("ARM J${i + 1}", v, -90f..90f) { sim.setJoint(i, it) } }
        SliderRow("Gripper", st.gripper, 0f..1f) { sim.setGripper(it) }
        OutlinedButton({ sim.recharge() }) { Text(tr("شارژ باتری", "Recharge")) }
        if (s.robotLinkEnabled) {
            Spacer(Modifier.height(8.dp))
            app.link.enabled = true
            Text(if (linked) tr("ESP32 متصل است", "ESP32 connected") else tr("ESP32 متصل نیست", "ESP32 not connected"))
            Row {
                Button({ app.link.connect(s.robotUrl) }) { Text(tr("اتصال", "Connect")) }
                Spacer(Modifier.width(8.dp))
                OutlinedButton({ app.link.disconnect() }) { Text(tr("قطع", "Disconnect")) }
            }
        } else app.link.enabled = false
    }
}
