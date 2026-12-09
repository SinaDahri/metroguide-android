package com.metroguide.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Persian TTS announcements with graceful degradation: if the engine or the
 * Farsi language data is unavailable, [speak] silently no-ops and the UI
 * keeps its visual feedback (never a crash / hang). Identical consecutive
 * announcements are suppressed, and the user can turn voice guidance off.
 */
class VoiceGuide(context: Context) {

    /** Master switch wired to the UI toggle; persisted in JourneyPersistence. */
    @Volatile
    var enabled: Boolean = true

    private var tts: TextToSpeech? = null
    private var ready = false
    private var persianSupported = false
    private var lastSpoken: String? = null

    private val listener = TextToSpeech.OnInitListener { status ->
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            val result = tts?.setLanguage(Locale("fa"))
            persianSupported = result == TextToSpeech.LANG_AVAILABLE ||
                result == TextToSpeech.LANG_COUNTRY_AVAILABLE
            // No Persian voice: staying silent beats announcing Persian text
            // with an English voice (unintelligible). UI stays fully usable.
        }
    }

    init {
        try {
            tts = TextToSpeech(context.applicationContext, listener)
        } catch (_: Exception) {
            ready = false
        }
    }

    fun speak(text: String) {
        if (!enabled || !ready || !persianSupported) return
        if (text == lastSpoken) return
        lastSpoken = text
        tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "metroguide-${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun isReady(): Boolean = ready

    fun isPersianSupported(): Boolean = persianSupported

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
    }
}
