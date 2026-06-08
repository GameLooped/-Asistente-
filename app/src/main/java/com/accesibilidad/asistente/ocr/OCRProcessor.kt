package com.accesibilidad.asistente.ocr

import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Procesador OCR usando ML Kit Text Recognition v2 en modo **bundled** (offline).
 *
 * El modelo de reconocimiento se incluye directamente en el APK a través de la
 * dependencia `com.google.mlkit:text-recognition:16.x`, por lo que no realiza
 * ninguna descarga ni llamada de red en tiempo de ejecución (RF-03 cumplido).
 */
class OCRProcessor {

    private val recognizer: TextRecognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    companion object {
        private const val TAG = "OCRProcessor"
    }

    /**
     * Procesa el [bitmap] dado y devuelve el texto reconocido mediante [onResult].
     * Si no se detecta texto o hay un error, se devuelve una cadena vacía.
     */
    fun processImage(bitmap: Bitmap, onResult: (String) -> Unit) {
        if (bitmap.isRecycled) {
            onResult("")
            return
        }
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val result = visionText.text.trim()
                    if (result.isNotBlank()) {
                        Log.d(TAG, "Texto reconocido (${result.length} chars)")
                    }
                    onResult(result)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Error en reconocimiento OCR: ${e.message}")
                    onResult("")
                }
        } catch (e: Exception) {
            Log.e(TAG, "Excepción al crear InputImage: ${e.message}")
            onResult("")
        }
    }

    /** Libera recursos del reconocedor. */
    fun close() {
        try {
            recognizer.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error al cerrar OCRProcessor: ${e.message}")
        }
    }
}
