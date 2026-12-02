package com.nova.assistant.core

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.nova.assistant.NovaApp
import com.nova.assistant.ai.AIEngine
import com.nova.assistant.data.CustomCommand
import com.nova.assistant.data.HistoryEntry
import com.nova.assistant.data.NovaSettings
import com.nova.assistant.phone.IntentParser
import com.nova.assistant.phone.PhoneActions
import com.nova.assistant.voice.VoiceEngine
import com.nova.assistant.voice.WakeWordEngine
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.random.Random

/**
 * Orchestrates: wake word -> listening -> intent -> validation -> confirmation -> Android action -> spoken reply.
 * Runs on the main thread (SpeechRecognizer requirement); blocking work is moved to IO inside helpers.
 */
class NovaBrain(private val app: NovaApp) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    val voice = VoiceEngine(app)
    private val wake = WakeWordEngine(voice)
    private val phone = PhoneActions(app)
    private val ai = AIEngine()

    /** Conversation transcript shown on the home screen. */
    val transcript = MutableStateFlow<List<String>>(emptyList())

    private var loop: Job? = null
    private var convo: Job? = null
    private var pending: Pending? = null

    private sealed interface Pending {
        data class Confirm(val action: Action) : Pending
        data class SmsText(val contact: String) : Pending
    }

    private fun L(st: NovaSettings, fa: String, en: String) = if (st.lang == "en") en else fa
    private suspend fun settings() = app.settings.current()

    // ---------- lifecycle ----------
    val isListeningLoop: Boolean get() = loop?.isActive == true

    fun startWakeLoop() {
        if (loop?.isActive == true) return
        loop = scope.launch {
            RobotStateManager.micOn.value = true
            try {
                while (isActive) {
                    val st = settings()
                    if (!st.wakeEnabled) break
                    if (!voice.recognitionAvailable()) {
                        RobotStateManager.set(FaceState.ERROR, L(st, "تشخیص گفتار روی این گوشی در دسترس نیست.", "Speech recognition unavailable."))
                        break
                    }
                    RobotStateManager.set(FaceState.SLEEP, L(st, "آماده‌باش؛ بگو «سلام نوا»", "Standby — say “Hey NOVA”"))
                    if (wake.awaitWake(st)) {
                        convo = scope.launch { conversation() }
                        convo?.join()
                    } else delay(250)
                }
            } finally {
                RobotStateManager.micOn.value = false
                RobotStateManager.level.value = 0f
                RobotStateManager.set(FaceState.SLEEP, "—")
            }
        }
    }

    fun stopWakeLoop() {
        loop?.cancel(); loop = null
        interrupt()
    }

    /** Tap-to-talk. Works even when the wake loop is off. */
    fun manualWake() {
        if (convo?.isActive == true) { interrupt(); return }
        scope.launch {
            val was = loop?.isActive == true
            loop?.cancelAndJoin()
            convo = scope.launch { conversation() }
            convo?.join()
            if (was) startWakeLoop() else {
                RobotStateManager.set(FaceState.SLEEP, "—")
            }
        }
    }

    fun interrupt() {
        convo?.cancel()
        voice.stopSpeaking()
        pending = null
        RobotStateManager.level.value = 0f
    }

    // ---------- conversation ----------
    private suspend fun conversation() {
        val st = settings()
        var misses = 0
        var turns = 0
        try {
            RobotStateManager.set(FaceState.WAKE, L(st, "سلام! آماده‌ام.", "Hi! I'm ready."))
            say(st, L(st, "سلام! خوبی؟ چه کاری برات انجام بدم؟", "Hi! What can I do for you?"), FaceState.HAPPY)
            while (turns < 8) {
                turns++
                RobotStateManager.set(FaceState.LISTENING, L(st, "دارم گوش می‌دم...", "Listening..."))
                val text = voice.listen(st.lang, false)
                RobotStateManager.level.value = 0f
                if (text.isNullOrBlank()) {
                    misses++
                    if (misses >= 2) { say(st, L(st, "اگه کاری داشتی صدام کن.", "Call me if you need anything."), FaceState.IDLE); break }
                    continue
                }
                misses = 0
                log("🧑 $text")
                if (IntentParser.isStop(text)) { say(st, L(st, "باشه، خداحافظ!", "Okay, goodbye!"), FaceState.HAPPY); break }
                if (handle(text, st)) break
            }
        } finally {
            pending = null
            RobotStateManager.level.value = 0f
            RobotStateManager.set(FaceState.SLEEP, "—")
        }
    }

    /** @return true when the conversation is finished. */
    private suspend fun handle(text: String, st: NovaSettings): Boolean {
        pending?.let { return handlePending(it, text, st) }
        RobotStateManager.set(FaceState.THINKING, L(st, "دارم فکر می‌کنم...", "Thinking..."))
        val action = matchCustom(text) ?: IntentParser.parse(text) ?: aiInterpret(text, st)
            ?: Action.Chat(L(st, "متوجه نشدم. می‌شه دوباره بگی؟", "Sorry, I didn't get that."))
        return dispatch(action, st)
    }

    private suspend fun handlePending(p: Pending, text: String, st: NovaSettings): Boolean {
        if (p is Pending.Confirm) {
            if (IntentParser.isNo(text)) {
                pending = null
                RobotStateManager.set(FaceState.SAD, L(st, "لغو شد.", "Cancelled."))
                say(st, L(st, "باشه، لغو شد.", "Okay, cancelled."), FaceState.SAD)
                return true
            }
            if (IntentParser.isYes(text)) { pending = null; return execute(p.action, st) }
            say(st, L(st, "لطفاً بگو بله یا نه.", "Please say yes or no."), FaceState.CONFUSED)
            return false
        }
        if (p is Pending.SmsText) {
            if (IntentParser.isNo(text)) {
                pending = null
                say(st, L(st, "باشه، لغو شد.", "Okay, cancelled."), FaceState.SAD)
                return true
            }
            pending = null
            return dispatch(Action.SendSms(p.contact, text.trim()), st)
        }
        return false
    }

    private suspend fun dispatch(action: Action, st: NovaSettings): Boolean {
        CommandValidator.validate(action)?.let {
            say(st, L(st, "این فرمان معتبر نیست.", "That command isn't valid."), FaceState.CONFUSED)
            return false
        }
        when (action) {
            is Action.Chat -> { say(st, action.reply, FaceState.SPEAKING); return false }
            is Action.SendSms -> if (action.text == null) {
                pending = Pending.SmsText(action.contact)
                say(st, L(st, "حتماً، چی براش بنویسم؟", "Sure, what should I write?"), FaceState.HAPPY)
                return false
            }
            else -> {}
        }
        if (action.needsConfirmation) {
            pending = Pending.Confirm(action)
            RobotStateManager.set(FaceState.SURPRISED, L(st, "منتظر تأیید تو هستم...", "Waiting for your confirmation..."))
            val q = when (action) {
                is Action.SendSms -> L(st, "پیام برای ${action.contact} آماده شد: «${action.text}». ارسال کنم؟", "Message for ${action.contact} is ready: “${action.text}”. Send it?")
                is Action.Call -> L(st, "به ${action.contact} زنگ بزنم؟", "Call ${action.contact}?")
                else -> ""
            }
            say(st, q, FaceState.SURPRISED)
            return false
        }
        return execute(action, st)
    }

    private suspend fun execute(action: Action, st: NovaSettings): Boolean {
        RobotStateManager.set(FaceState.WORKING, L(st, "در حال انجام درخواست...", "Working on it..."))
        val res = withContext(Dispatchers.IO) { phone.execute(action, st) }
        record(action, res)
        RobotStateManager.set(
            if (res.ok) FaceState.SUCCESS else FaceState.ERROR,
            if (res.ok) L(st, "انجام شد.", "Done.") else L(st, "خطا در انجام کار.", "Something went wrong.")
        )
        say(st, res.message, if (res.ok) FaceState.SUCCESS else FaceState.ERROR)
        return true
    }

    // ---------- helpers ----------
    private suspend fun matchCustom(text: String): Action? {
        val n = TextUtil.norm(text)
        val cmd: CustomCommand = app.db.commands().enabled().firstOrNull {
            val p = TextUtil.norm(it.phrase)
            p.isNotBlank() && (p == n || TextUtil.similarity(p, n) >= 0.85f)
        } ?: return null
        return when (cmd.type) {
            "SMS" -> Action.SendSms(cmd.contact, cmd.text.ifBlank { null })
            "CALL" -> Action.Call(cmd.contact)
            "OPEN_APP" -> Action.OpenApp(cmd.contact)
            else -> null
        }
    }

    private suspend fun aiInterpret(text: String, st: NovaSettings): Action? {
        if (!st.aiEnabled) return null
        val key = app.secure.get("api_key") ?: return null
        if (!online()) {
            RobotStateManager.set(FaceState.DISCONNECTED, L(st, "ارتباط اینترنت قطع شده.", "Internet connection lost."))
            return Action.Chat(L(st, "اینترنت قطع است؛ فقط فرمان‌های آفلاین را انجام می‌دهم.", "I'm offline; only offline commands work."))
        }
        return ai.interpret(st, key, text).getOrElse {
            Log.w("NOVA", "AI error: " + it.javaClass.simpleName)
            RobotStateManager.set(FaceState.ERROR, L(st, "خطا در ارتباط با هوش مصنوعی.", "AI connection error."))
            Action.Chat(L(st, "ارتباط با هوش مصنوعی برقرار نشد.", "I couldn't reach the AI service."))
        }
    }

    private fun online(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun say(st: NovaSettings, text: String, face: FaceState) {
        if (text.isBlank()) return
        log("NOVA: $text")
        RobotStateManager.set(FaceState.SPEAKING, L(st, "در حال صحبت...", "Speaking..."))
        RobotStateManager.set(face)
        coroutineScope {
            val pulse = launch { while (isActive) { RobotStateManager.level.value = Random.nextFloat(); delay(90) } }
            try { voice.speak(text, st.lang, st.ttsRate, st.ttsPitch) } finally { pulse.cancel() }
        }
        RobotStateManager.level.value = 0f
    }

    private fun log(line: String) { transcript.value = (transcript.value + line).takeLast(30) }

    private suspend fun record(a: Action, r: ExecResult) {
        val kind = when (a) {
            is Action.SendSms -> "SMS"; is Action.Call -> "CALL"; is Action.SetAlarm -> "ALARM"
            is Action.Reminder -> "REMINDER"; is Action.OpenApp -> "OPEN_APP"; else -> "OTHER"
        }
        val detail = when (a) {
            is Action.SendSms -> "${a.contact}: ${a.text ?: ""}"
            is Action.Call -> a.contact
            is Action.OpenApp -> a.app
            is Action.Reminder -> a.title
            is Action.SetAlarm -> "%02d:%02d".format(a.hour, a.minute)
            else -> ""
        }
        app.db.history().insert(HistoryEntry(time = System.currentTimeMillis(), kind = kind, detail = (if (r.ok) "✓ " else "✗ ") + detail))
    }
}
