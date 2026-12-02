package com.nova.assistant.phone

import com.nova.assistant.core.Action
import com.nova.assistant.core.TextUtil

/** Rule-based (offline) Persian/English intent detection. Output is always a whitelisted [Action]. */
object IntentParser {
    private val prefix = Regex("^(?:hey nova|nova|سلام نوا|نوا)\\s+")
    private val smsFa1 = Regex("(?:^|\\s)(?:به|برای)\\s+(.+?)\\s+(?:یه\\s+)?(?:پیام|پیامک|اس ام اس|sms)\\s+(?:بده|بفرست|بزن|بدم|بفرستم)(?:\\s+(.+))?$")
    private val smsFa2 = Regex("(?:پیام|پیامک)\\s+(?:بده|بفرست)\\s+(?:به|برای)\\s+(.+?)(?:\\s+(?:که|با متن)\\s+(.+))?$")
    private val smsEn = Regex("(?:send\\s+(?:a\\s+)?(?:message|text|sms)\\s+to|message)\\s+(.+?)(?:\\s+(?:saying|that says|say)\\s+(.+))?$")
    private val callFa1 = Regex("(?:^|\\s)(?:به|با)\\s+(.+?)\\s+(?:زنگ بزن|زنگ بزنم|تماس بگیر|تماس بگیرم)$")
    private val callFa2 = Regex("(?:^|\\s)تماس با\\s+(.+)$")
    private val callEn = Regex("^call\\s+(.+)$")
    private val openFa = Regex("^(.+?)\\s+(?:رو\\s+|را\\s+)?(?:باز کن|اجرا کن)$")
    private val openEn = Regex("^open\\s+(.+)$")
    private val alarmWords = Regex("آلارم|الارم|alarm|زنگ ساعت|بیدارم کن")
    private val timeNum = Regex("(\\d{1,2})(?::(\\d{2}))?")
    private val pmWords = Regex("شب|عصر|بعد از ظهر|\\bpm\\b")
    private val remindWords = Regex("یادآوری|یادم بنداز|remind me to|remind me|یادآور")
    private val timeQuery = Regex("ساعت چنده|ساعت چند|چه ساعتی|تاریخ|امروز چندمه|what time|what's the time|what is the date|today's date|what day")
    private val yes = setOf("آره", "اره", "بله", "باشه", "اوکی", "ok", "okay", "yes", "yeah", "sure", "بفرست", "ارسال", "تایید", "تأیید", "confirm", "درسته")
    private val no = setOf("نه", "نکن", "لغو", "کنسل", "cancel", "no", "نمیخوام", "نمی")

    fun parse(raw: String): Action? {
        val t = prefix.replace(TextUtil.norm(raw), "")
        if (t.isBlank()) return null

        if (alarmWords.containsMatchIn(t)) {
            val m = timeNum.find(t) ?: return null
            var h = m.groupValues[1].toInt()
            val min = m.groupValues[2].ifEmpty { if (t.contains("و نیم")) "30" else "0" }.toInt()
            if (pmWords.containsMatchIn(t) && h < 12) h += 12
            if (h > 23 || min > 59) return null
            return Action.SetAlarm(h, min)
        }
        if (remindWords.containsMatchIn(t)) {
            val title = remindWords.replace(t, " ").replace(Regex("\\s+"), " ").trim()
            return if (title.isBlank()) null else Action.Reminder(title)
        }
        (smsFa1.find(t) ?: smsFa2.find(t) ?: smsEn.find(t))?.let { m ->
            val text = m.groupValues[2].removePrefix("که ").trim().ifEmpty { null }
            return Action.SendSms(m.groupValues[1].trim(), text)
        }
        (callFa1.find(t) ?: callFa2.find(t) ?: callEn.find(t))?.let { m ->
            return Action.Call(m.groupValues[1].trim())
        }
        if (timeQuery.containsMatchIn(t)) return Action.ShowTime
        (openFa.find(t) ?: openEn.find(t))?.let { m ->
            return Action.OpenApp(m.groupValues[1].removePrefix("برنامه ").trim())
        }
        return null
    }

    fun isYes(raw: String): Boolean {
        val w = TextUtil.norm(raw).split(" ")
        return !isNo(raw) && w.any { it in yes }
    }

    fun isNo(raw: String): Boolean {
        val n = TextUtil.norm(raw)
        return n.contains("نمی خوام") || n.contains("نمیخوام") || n.split(" ").any { it in no }
    }

    fun isStop(raw: String): Boolean {
        val n = TextUtil.norm(raw)
        return n.contains("خداحافظ") || n == "بسه" || n.contains("goodbye") || n == "bye" || n == "stop"
    }
}
