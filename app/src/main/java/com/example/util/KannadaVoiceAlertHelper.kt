package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

object KannadaVoiceAlertHelper {
    private var tts: TextToSpeech? = null
    private var isInitialized = false

    fun init(context: Context) {
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = tts?.setLanguage(Locale("kn", "IN"))
                    isInitialized = (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED)
                    if (!isInitialized) {
                        tts?.setLanguage(Locale.getDefault())
                    }
                }
            }
        }
    }

    fun playReadinessAlert(context: Context, customText: String = "ನಿಮ್ಮ ಸರದಿ ಬಂದಿದೆ, ದಯವಿಟ್ಟು ಸಿದ್ಧರಾಗಿ.") {
        try {
            if (tts == null) {
                init(context)
            }
            // Delay slightly to ensure TTS engine is ready if freshly initialized
            android.os.Handler(context.mainLooper).postDelayed({
                tts?.speak(customText, TextToSpeech.QUEUE_FLUSH, null, "next_patient_readiness_alert")
            }, 100L)
        } catch (e: Exception) {
            Log.e("KannadaVoiceAlert", "Error playing Kannada voice alert", e)
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
            isInitialized = false
        } catch (_: Exception) {}
    }
}
