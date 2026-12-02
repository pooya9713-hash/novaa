package com.nova.assistant.core

enum class FaceState {
    IDLE, SLEEP, WAKE, LISTENING, THINKING, SPEAKING,
    HAPPY, SAD, SURPRISED, CONFUSED, WORKING, SUCCESS, ERROR, DISCONNECTED
}

/** The ONLY operations NOVA is allowed to perform. AI output is mapped onto this whitelist. */
sealed class Action {
    data class SendSms(val contact: String, val text: String?) : Action()
    data class Call(val contact: String) : Action()
    data class SetAlarm(val hour: Int, val minute: Int, val label: String = "NOVA") : Action()
    data class Reminder(val title: String) : Action()
    data class OpenApp(val app: String) : Action()
    data object ShowTime : Action()
    data class Chat(val reply: String) : Action()

    val needsConfirmation: Boolean get() = this is SendSms || this is Call
}

data class ExecResult(val ok: Boolean, val message: String)

object CommandValidator {
    /** Returns null when valid, otherwise a short reason. */
    fun validate(a: Action): String? = when (a) {
        is Action.SendSms -> when {
            a.contact.isBlank() || a.contact.length > 40 -> "invalid_contact"
            (a.text?.length ?: 0) > 500 -> "text_too_long"
            else -> null
        }
        is Action.Call -> if (a.contact.isBlank() || a.contact.length > 40) "invalid_contact" else null
        is Action.SetAlarm -> if (a.hour !in 0..23 || a.minute !in 0..59) "invalid_time" else null
        is Action.Reminder -> if (a.title.isBlank() || a.title.length > 200) "invalid_title" else null
        is Action.OpenApp -> if (a.app.isBlank() || a.app.length > 40) "invalid_app" else null
        is Action.ShowTime -> null
        is Action.Chat -> null
    }
}
