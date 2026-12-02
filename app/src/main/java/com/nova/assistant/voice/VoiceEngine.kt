package com.nova.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.nova.assistant.core.RobotStateManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

fun localeFor(lang: String): Locale = if (lang == "en") Locale.US else Locale("fa", "IR")

/** Speech recognition (Android SpeechRecognizer) + text to speech. Must be used from the main thread. */
class VoiceEngine(private val ctx: Context) {
    private val ready = CompletableDeferred<Boolean>()
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(ctx) { status -> ready.complete(status == TextToSpeech.SUCCESS) }
    }

    fun recognitionAvailable() = SpeechRecognizer.isRecognitionAvailable(ctx)

    /**
     * Listens once. Returns the best transcript or null (no speech / error).
     * [earlyStop] receives partial results; returning true ends listening immediately (used by wake word).
     */
    suspend fun listen(lang: String, preferOffline: Boolean, earlyStop: ((String) -> Boolean)? = null): String? =
        suspendCancellableCoroutine { cont ->
            val r = SpeechRecognizer.createSpeechRecognizer(ctx)
            fun finish(t: String?) {
                if (cont.isActive) cont.resume(t)
                runCatching { r.destroy() }
            }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rms: Float) { RobotStateManager.level.value = ((rms + 2f) / 12f).coerceIn(0f, 1f) }
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { finish(null) }
                override fun onResults(b: Bundle?) {
                    finish(b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
                }
                override fun onPartialResults(b: Bundle?) {
                    val p = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (p != null && earlyStop != null && earlyStop(p)) finish(p)
                }
                override fun onEvent(t: Int, p: Bundle?) {}
            })
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeFor(lang).toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            }
            r.startListening(i)
            cont.invokeOnCancellation { runCatching { r.cancel(); r.destroy() } }
        }

    /** Speaks [text]; returns false when no TTS voice is available for the language. */
    suspend fun speak(text: String, lang: String, rate: Float, pitch: Float): Boolean {
        if (!ready.await()) return false
        val t = tts ?: return false
        val res = t.setLanguage(localeFor(lang))
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) return false
        t.setSpeechRate(rate)
        t.setPitch(pitch)
        return suspendCancellableCoroutine { cont ->
            val id = "nova_" + System.nanoTime()
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(u: String?) {}
                override fun onDone(u: String?) { if (u == id && cont.isActive) cont.resume(true) }
                @Deprecated("Deprecated in Java")
                override fun onError(u: String?) { if (u == id && cont.isActive) cont.resume(false) }
            })
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
            cont.invokeOnCancellation { t.stop() }
        }
    }

    fun stopSpeaking() { tts?.stop() }

    fun shutdown() { tts?.shutdown(); tts = null }
}
