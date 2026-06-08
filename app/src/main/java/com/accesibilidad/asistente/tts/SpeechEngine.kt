package com.accesibilidad.asistente.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale
import java.util.UUID

/**
 * Wrapper sobre la API nativa [TextToSpeech] de Android.
 *
 * - Idioma fijo: español (es-ES, con fallback a es genérico).
 * - Velocidad ligeramente reducida para mayor claridad.
 * - Mantiene el último mensaje para repetirlo a petición del usuario.
 */
class SpeechEngine(context: Context) : TextToSpeech.OnInitListener {

    private val tts: TextToSpeech = TextToSpeech(context, this)
    private var isReady = false
    private var lastMessage = ""

    companion object {
        private const val TAG = "SpeechEngine"
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale("es", "ES"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale("es"))
                Log.w(TAG, "es-ES no disponible, usando español genérico")
            }
            tts.setSpeechRate(0.88f)   // un poco más lento que la velocidad por defecto
            tts.setPitch(1.0f)
            isReady = true
            Log.d(TAG, "Motor de voz listo")
        } else {
            Log.e(TAG, "Error al inicializar TextToSpeech, status=$status")
        }
    }

    /**
     * Vocaliza [text] interrumpiendo cualquier locución en curso.
     */
    fun speak(text: String) {
        if (!isReady || text.isBlank()) return
        lastMessage = text
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    /**
     * Añade [text] a la cola de locución sin interrumpir la actual.
     */
    fun speakQueued(text: String) {
        if (!isReady || text.isBlank()) return
        lastMessage = text
        tts.speak(text, TextToSpeech.QUEUE_ADD, null, UUID.randomUUID().toString())
    }

    /** Repite el último mensaje vocalizado. */
    fun repeatLast() {
        if (lastMessage.isNotBlank()) speak(lastMessage)
    }

    /** Detiene la locución actual sin destruir el motor. */
    fun stop() {
        if (isReady) tts.stop()
    }

    /** Libera los recursos del motor de voz. Llamar desde onCleared(). */
    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
