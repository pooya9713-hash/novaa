package com.nova.assistant.phone

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.nova.assistant.core.Action
import com.nova.assistant.core.ExecResult
import com.nova.assistant.core.TextUtil
import com.nova.assistant.data.NovaSettings
import java.util.Date
import java.util.Locale

data class ContactInfo(val name: String, val number: String)

/** Executes whitelisted actions with official Android APIs. Sensitive ones are confirmed by the caller first. */
class PhoneActions(private val ctx: Context) {

    fun has(permission: String) =
        ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED

    fun listContacts(limit: Int = 500): List<ContactInfo> {
        if (!has(Manifest.permission.READ_CONTACTS)) return emptyList()
        val out = ArrayList<ContactInfo>()
        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )?.use { c ->
            while (c.moveToNext() && out.size < limit) out.add(ContactInfo(c.getString(0) ?: "", c.getString(1) ?: ""))
        }
        return out
    }

    fun findContact(spoken: String): ContactInfo? {
        val digits = spoken.filter { it.isDigit() || it == '+' }
        if (digits.length >= 6) return ContactInfo(spoken, digits)
        val q = TextUtil.norm(spoken)
        var best: ContactInfo? = null
        var bestScore = 0.7f
        for (c in listContacts()) {
            val n = TextUtil.norm(c.name)
            val score = if (n == q) 1f else if (n.contains(q) || q.contains(n) && n.isNotEmpty()) 0.9f else TextUtil.similarity(n, q)
            if (score > bestScore) { bestScore = score; best = c }
        }
        return best
    }

    private fun smsManager(): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java)
        else @Suppress("DEPRECATION") SmsManager.getDefault()

    private fun launch(i: Intent): Boolean = try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }

    fun execute(a: Action, st: NovaSettings): ExecResult {
        val fa = st.lang != "en"
        fun t(f: String, e: String) = if (fa) f else e
        return when (a) {
            is Action.SendSms -> {
                val text = a.text ?: return ExecResult(false, t("متن پیام خالی است.", "The message is empty."))
                val c = findContact(a.contact)
                    ?: return ExecResult(false, t("مخاطب «${a.contact}» پیدا نشد.", "I couldn't find contact ${a.contact}."))
                if (st.smsDirect && has(Manifest.permission.SEND_SMS)) {
                    try {
                        val sm = smsManager()
                        val parts = sm.divideMessage(text)
                        if (parts.size > 1) sm.sendMultipartTextMessage(c.number, null, parts, null, null)
                        else sm.sendTextMessage(c.number, null, text, null, null)
                        ExecResult(true, t("پیام برای ${c.name} ارسال شد.", "Message sent to ${c.name}."))
                    } catch (e: Exception) {
                        ExecResult(false, t("ارسال مستقیم ناموفق بود.", "Direct sending failed."))
                    }
                } else {
                    val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(c.number))).putExtra("sms_body", text)
                    if (launch(i)) ExecResult(true, t("برنامه پیامک با متن آماده باز شد.", "Opened the SMS app with your text."))
                    else ExecResult(false, t("برنامه پیامک پیدا نشد.", "No SMS app found."))
                }
            }
            is Action.Call -> {
                val c = findContact(a.contact)
                    ?: return ExecResult(false, t("مخاطب «${a.contact}» پیدا نشد.", "I couldn't find contact ${a.contact}."))
                val action = if (has(Manifest.permission.CALL_PHONE)) Intent.ACTION_CALL else Intent.ACTION_DIAL
                if (launch(Intent(action, Uri.parse("tel:" + Uri.encode(c.number)))))
                    ExecResult(true, t("در حال تماس با ${c.name}.", "Calling ${c.name}."))
                else ExecResult(false, t("امکان برقراری تماس نبود.", "Couldn't start the call."))
            }
            is Action.SetAlarm -> {
                val i = Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, a.hour).putExtra(AlarmClock.EXTRA_MINUTES, a.minute)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, a.label).putExtra(AlarmClock.EXTRA_SKIP_UI, st.alarmSkipUi)
                if (launch(i)) ExecResult(true, t("آلارم برای %02d:%02d تنظیم شد.".format(a.hour, a.minute), "Alarm set for %02d:%02d.".format(a.hour, a.minute)))
                else ExecResult(false, t("برنامه ساعت پیدا نشد.", "No clock app found."))
            }
            is Action.Reminder -> {
                val i = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.Events.TITLE, a.title)
                if (launch(i)) ExecResult(true, t("صفحه یادآوری باز شد؛ ذخیره‌اش کن.", "Reminder screen opened; please save it."))
                else ExecResult(false, t("برنامه تقویم پیدا نشد.", "No calendar app found."))
            }
            is Action.OpenApp -> openApp(a.app, fa)
            is Action.ShowTime -> {
                val now = Date()
                val time = java.text.SimpleDateFormat("HH:mm", Locale.US).format(now)
                val date = if (fa) android.icu.text.SimpleDateFormat("EEEE d MMMM y", android.icu.util.ULocale("fa_IR@calendar=persian")).format(now)
                else java.text.SimpleDateFormat("EEEE, MMMM d, y", Locale.US).format(now)
                ExecResult(true, t("ساعت $time است. $date", "It's $time. $date"))
            }
            is Action.Chat -> ExecResult(true, a.reply)
        }
    }

    private fun openApp(name: String, fa: Boolean): ExecResult {
        val pm = ctx.packageManager
        val q = TextUtil.norm(name)
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        var best: String? = null
        var bestScore = 0.7f
        for (ri in apps) {
            val label = TextUtil.norm(ri.loadLabel(pm).toString())
            val s = if (label == q) 1f else if (label.contains(q) && q.length >= 3) 0.9f else TextUtil.similarity(label, q)
            if (s > bestScore) { bestScore = s; best = ri.activityInfo.packageName }
        }
        val pkg = best ?: return ExecResult(false, if (fa) "برنامه «$name» پیدا نشد." else "I couldn't find the app $name.")
        val i = pm.getLaunchIntentForPackage(pkg) ?: return ExecResult(false, if (fa) "امکان باز کردن نبود." else "Couldn't open it.")
        return if (launch(i)) ExecResult(true, if (fa) "$name باز شد." else "Opened $name.")
        else ExecResult(false, if (fa) "امکان باز کردن نبود." else "Couldn't open it.")
    }
}
