package com.nova.assistant.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

const val DEFAULT_SYSTEM_PROMPT =
    "You are NOVA, a friendly, concise voice assistant on an Android phone. Reply in the user's language."

data class NovaSettings(
    val lang: String = "fa",
    val wakeEnabled: Boolean = true,
    val wakePhrases: List<String> = listOf("سلام نوا", "hey nova"),
    val sensitivity: Float = 0.7f,
    val offlineOnlyWake: Boolean = true,
    val ttsRate: Float = 1f,
    val ttsPitch: Float = 1f,
    val eyeColor: String = "cyan",
    val animIntensity: Float = 1f,
    val aiEnabled: Boolean = false,
    val baseUrl: String = "https://api.openai.com/v1",
    val model: String = "gpt-4o-mini",
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val smsDirect: Boolean = true,
    val alarmSkipUi: Boolean = true,
    val simEnabled: Boolean = true,
    val robotLinkEnabled: Boolean = false,
    val robotUrl: String = "ws://192.168.4.1:81",
)

private val Context.store by preferencesDataStore("nova_settings")

class SettingsRepo(private val ctx: Context) {
    private object K {
        val lang = stringPreferencesKey("lang")
        val wakeEnabled = booleanPreferencesKey("wake_enabled")
        val wakePhrases = stringPreferencesKey("wake_phrases")
        val sensitivity = floatPreferencesKey("sensitivity")
        val offlineOnlyWake = booleanPreferencesKey("offline_wake")
        val ttsRate = floatPreferencesKey("tts_rate")
        val ttsPitch = floatPreferencesKey("tts_pitch")
        val eyeColor = stringPreferencesKey("eye_color")
        val anim = floatPreferencesKey("anim")
        val aiEnabled = booleanPreferencesKey("ai_enabled")
        val baseUrl = stringPreferencesKey("base_url")
        val model = stringPreferencesKey("model")
        val systemPrompt = stringPreferencesKey("system_prompt")
        val smsDirect = booleanPreferencesKey("sms_direct")
        val alarmSkipUi = booleanPreferencesKey("alarm_skip_ui")
        val simEnabled = booleanPreferencesKey("sim_enabled")
        val robotLink = booleanPreferencesKey("robot_link")
        val robotUrl = stringPreferencesKey("robot_url")
    }

    val flow: Flow<NovaSettings> = ctx.store.data.map { p ->
        val d = NovaSettings()
        NovaSettings(
            lang = p[K.lang] ?: d.lang,
            wakeEnabled = p[K.wakeEnabled] ?: d.wakeEnabled,
            wakePhrases = p[K.wakePhrases]?.split("|")?.filter { it.isNotBlank() } ?: d.wakePhrases,
            sensitivity = p[K.sensitivity] ?: d.sensitivity,
            offlineOnlyWake = p[K.offlineOnlyWake] ?: d.offlineOnlyWake,
            ttsRate = p[K.ttsRate] ?: d.ttsRate,
            ttsPitch = p[K.ttsPitch] ?: d.ttsPitch,
            eyeColor = p[K.eyeColor] ?: d.eyeColor,
            animIntensity = p[K.anim] ?: d.animIntensity,
            aiEnabled = p[K.aiEnabled] ?: d.aiEnabled,
            baseUrl = p[K.baseUrl] ?: d.baseUrl,
            model = p[K.model] ?: d.model,
            systemPrompt = p[K.systemPrompt] ?: d.systemPrompt,
            smsDirect = p[K.smsDirect] ?: d.smsDirect,
            alarmSkipUi = p[K.alarmSkipUi] ?: d.alarmSkipUi,
            simEnabled = p[K.simEnabled] ?: d.simEnabled,
            robotLinkEnabled = p[K.robotLink] ?: d.robotLinkEnabled,
            robotUrl = p[K.robotUrl] ?: d.robotUrl,
        )
    }

    suspend fun current(): NovaSettings = flow.first()

    suspend fun save(s: NovaSettings) {
        ctx.store.edit { p ->
            p[K.lang] = s.lang
            p[K.wakeEnabled] = s.wakeEnabled
            p[K.wakePhrases] = s.wakePhrases.joinToString("|")
            p[K.sensitivity] = s.sensitivity
            p[K.offlineOnlyWake] = s.offlineOnlyWake
            p[K.ttsRate] = s.ttsRate
            p[K.ttsPitch] = s.ttsPitch
            p[K.eyeColor] = s.eyeColor
            p[K.anim] = s.animIntensity
            p[K.aiEnabled] = s.aiEnabled
            p[K.baseUrl] = s.baseUrl
            p[K.model] = s.model
            p[K.systemPrompt] = s.systemPrompt
            p[K.smsDirect] = s.smsDirect
            p[K.alarmSkipUi] = s.alarmSkipUi
            p[K.simEnabled] = s.simEnabled
            p[K.robotLink] = s.robotLinkEnabled
            p[K.robotUrl] = s.robotUrl
        }
    }
}
