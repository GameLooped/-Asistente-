package com.accesibilidad.asistente.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.accesibilidad.asistente.detector.DetectionResult
import com.accesibilidad.asistente.tts.SpeechEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Modos de operación de la app. */
enum class AppMode {
    /** Detecta objetos en el entorno y los vocaliza. */
    OBJETOS,
    /** Lee texto visible en la cámara y lo vocaliza. */
    OCR
}

/**
 * ViewModel central que coordina:
 * - El modo activo ([AppMode]).
 * - Los resultados de detección de objetos.
 * - El texto reconocido por OCR.
 * - El motor de voz [SpeechEngine].
 *
 * Sigue el patrón AndroidViewModel para acceder al contexto de la aplicación.
 */
class AccessibilityViewModel(application: Application) : AndroidViewModel(application) {

    // Motor de voz (creado aquí para atarlo al ciclo de vida del ViewModel)
    val speechEngine = SpeechEngine(application)

    // ── Estado observable ─────────────────────────────────────────────────────

    private val _mode = MutableStateFlow(AppMode.OBJETOS)
    val mode: StateFlow<AppMode> = _mode.asStateFlow()

    private val _detections = MutableStateFlow<List<DetectionResult>>(emptyList())
    val detections: StateFlow<List<DetectionResult>> = _detections.asStateFlow()

    private val _ocrText = MutableStateFlow("")
    val ocrText: StateFlow<String> = _ocrText.asStateFlow()

    private val _isActive = MutableStateFlow(true)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    // ── Control de locución anti-spam ─────────────────────────────────────────
    private var lastSpokenLabel = ""
    private var lastSpokenTime  = 0L
    private val MIN_SPEAK_INTERVAL_MS = 2_000L

    // Buffer de votación: guarda los últimos 5 resultados para estabilizar
    private val detectionBuffer = ArrayDeque<String>(5)
    private val BUFFER_SIZE = 5

    // ── Acciones públicas ─────────────────────────────────────────────────────

    /** Cambia al modo indicado y lo anuncia por voz. */
    fun setMode(newMode: AppMode) {
        if (_mode.value == newMode) return
        _mode.value = newMode
        _detections.value = emptyList()
        _ocrText.value    = ""
        lastSpokenLabel   = ""
        detectionBuffer.clear()
        val announcement  = if (newMode == AppMode.OBJETOS)
            "Modo detección de objetos activado"
        else
            "Modo lectura de texto activado"
        speechEngine.speak(announcement)
    }

    /** Recibe los resultados del detector y vocaliza el objeto más estable y prominente. */
    fun onDetectionsReceived(results: List<DetectionResult>) {
        _detections.value = results
        if (_mode.value != AppMode.OBJETOS || results.isEmpty()) return

        val top = results.first()

        // ── Voting buffer: acumula los últimos N labels ────────────────────────
        if (detectionBuffer.size >= BUFFER_SIZE) detectionBuffer.removeFirst()
        detectionBuffer.addLast(top.label)

        // El label "ganador" es el más frecuente en el buffer
        val winner = detectionBuffer
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: top.label

        val now  = System.currentTimeMillis()
        val diff = now - lastSpokenTime

        // Solo hablar si el ganador cambió O si pasó el intervalo mínimo
        if (winner != lastSpokenLabel || diff >= MIN_SPEAK_INTERVAL_MS) {
            lastSpokenLabel = winner
            lastSpokenTime  = now
            speechEngine.speak(winner)
        }
    }

    /** Recibe el texto reconocido por OCR y lo vocaliza. */
    fun onOcrResult(text: String) {
        if (text == _ocrText.value) return   // evitar re-leer el mismo texto
        _ocrText.value = text
        if (_mode.value == AppMode.OCR && text.isNotBlank()) {
            speechEngine.speak(text)
        }
    }

    /** Repite el último mensaje de voz. */
    fun repeatLastMessage() {
        speechEngine.repeatLast()
    }

    /** Pausa/reanuda el procesamiento (ej. al ir a segundo plano). */
    fun setActive(active: Boolean) {
        _isActive.value = active
        if (!active) speechEngine.stop()
    }

    // ── Limpieza ─────────────────────────────────────────────────────────────

    override fun onCleared() {
        super.onCleared()
        speechEngine.shutdown()
    }
}
