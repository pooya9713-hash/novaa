package com.nova.assistant.voice

import com.nova.assistant.core.TextUtil
import com.nova.assistant.data.NovaSettings

/**
 * Wake word detection.
 *
 * Current implementation: continuous low-level listening with Android's SpeechRecognizer (offline model preferred),
 * matching partial transcripts against the configured phrases with fuzzy matching. No audio is stored or sent by NOVA;
 * whether the *recognizer service* itself uses the network depends on the device's speech service (see docs).
 * A dedicated on-device keyword-spotting model (e.g. Vosk / Porcupine) can replace [awaitWake] without touching callers.
 */
class WakeWordEngine(private val voice: VoiceEngine) {

    suspend fun awaitWake(st: NovaSettings): Boolean {
        val heard = voice.listen(st.lang, st.offlineOnlyWake) { matches(it, st.wakePhrases, st.sensitivity) }
        return heard != null && matches(heard, st.wakePhrases, st.sensitivity)
    }

    companion object {
        /** Higher sensitivity -> lower similarity threshold -> triggers more easily. */
        fun matches(heard: String, phrases: List<String>, sensitivity: Float): Boolean {
            val h = TextUtil.norm(heard)
            if (h.isBlank()) return false
            val thr = 0.95f - 0.3f * sensitivity.coerceIn(0f, 1f)
            val words = h.split(" ")
            for (p in phrases) {
                val pn = TextUtil.norm(p)
                if (pn.isBlank()) continue
                if (h.contains(pn)) return true
                val n = pn.split(" ").size
                if (words.size >= n) {
                    for (i in 0..words.size - n) {
                        val w = words.subList(i, i + n).joinToString(" ")
                        if (TextUtil.similarity(w, pn) >= thr) return true
                    }
                }
            }
            return false
        }
    }
}
