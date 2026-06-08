package com.accesibilidad.asistente.detector

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.task.vision.detector.ObjectDetector
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Detector de objetos con TFLite Task Vision + EfficientDet Lite2.
 * El modelo tiene metadatos TFLite embebidos → Task Vision lo maneja todo automáticamente.
 */
class ObjectDetectorHelper(private val context: Context) {

    private var detector: ObjectDetector? = null

    companion object {
        private const val TAG             = "ObjDetector"
        private const val MODEL_FILE      = "efficientdet_lite0.tflite"
        private const val MAX_RESULTS     = 10
        private const val SCORE_THRESHOLD = 0.25f  // umbral bajo → más detecciones
    }

    fun setup() {
        try {
            val options = ObjectDetector.ObjectDetectorOptions.builder()
                .setMaxResults(MAX_RESULTS)
                .setScoreThreshold(SCORE_THRESHOLD)
                .build()

            detector = ObjectDetector.createFromFileAndOptions(context, MODEL_FILE, options)
            Log.d(TAG, "✅ EfficientDet Lite2 listo (threshold=$SCORE_THRESHOLD)")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error al cargar modelo: ${e.message}", e)
        }
    }

    fun detect(bitmap: Bitmap): List<DetectionResult> {
        val det = detector ?: return emptyList()
        return try {
            val image   = TensorImage.fromBitmap(bitmap)
            val raw     = det.detect(image)
            val imgW    = bitmap.width.toFloat()
            val imgH    = bitmap.height.toFloat()

            Log.d(TAG, "Raw detections: ${raw.size}")

            raw.mapNotNull { detection ->
                val cat   = detection.categories.maxByOrNull { it.score } ?: return@mapNotNull null
                val box   = detection.boundingBox
                val score = cat.score

                // Centralidad: objetos al centro tienen prioridad
                val cx   = (box.left + box.right)  / 2f
                val cy   = (box.top  + box.bottom) / 2f
                val dist = sqrt(((cx - imgW/2f)/imgW).pow(2) + ((cy - imgH/2f)/imgH).pow(2))
                    .coerceIn(0f, 1f)

                Log.d(TAG, "  → ${cat.label} score=${"%.2f".format(score)}")
                DetectionResult(
                    label         = translateToSpanish(cat.label ?: "objeto"),
                    confidence    = score,
                    boundingBox   = box,
                    combinedScore = score * 0.7f + (1f - dist) * 0.3f
                )
            }.sortedByDescending { it.combinedScore }
        } catch (e: Exception) {
            Log.e(TAG, "Error detect(): ${e.message}", e)
            emptyList()
        }
    }

    fun close() { detector?.close(); detector = null }

    private fun translateToSpanish(label: String): String = when (label.lowercase().trim()) {
        "person" -> "persona"; "bicycle" -> "bicicleta"; "car" -> "automóvil"
        "motorcycle" -> "motocicleta"; "airplane" -> "avión"; "bus" -> "autobús"
        "train" -> "tren"; "truck" -> "camión"; "boat" -> "barco"
        "traffic light" -> "semáforo"; "fire hydrant" -> "hidrante"
        "stop sign" -> "señal de pare"; "bench" -> "banca"; "bird" -> "pájaro"
        "cat" -> "gato"; "dog" -> "perro"; "horse" -> "caballo"; "cow" -> "vaca"
        "elephant" -> "elefante"; "bear" -> "oso"; "zebra" -> "cebra"
        "backpack" -> "mochila"; "umbrella" -> "paraguas"; "handbag" -> "bolsa"
        "suitcase" -> "maleta"; "bottle" -> "botella"; "wine glass" -> "copa"
        "cup" -> "taza"; "fork" -> "tenedor"; "knife" -> "cuchillo"
        "spoon" -> "cuchara"; "bowl" -> "tazón"; "banana" -> "plátano"
        "apple" -> "manzana"; "sandwich" -> "sándwich"; "orange" -> "naranja"
        "broccoli" -> "brócoli"; "carrot" -> "zanahoria"; "pizza" -> "pizza"
        "donut" -> "dona"; "cake" -> "pastel"; "chair" -> "silla"
        "couch" -> "sofá"; "potted plant" -> "planta en maceta"; "bed" -> "cama"
        "dining table" -> "mesa"; "toilet" -> "baño"; "tv" -> "televisor"
        "laptop" -> "computadora portátil"; "mouse" -> "ratón"; "remote" -> "control remoto"
        "keyboard" -> "teclado"; "cell phone" -> "teléfono celular"
        "microwave" -> "microondas"; "oven" -> "horno"; "sink" -> "lavabo"
        "refrigerator" -> "refrigerador"; "book" -> "libro"; "clock" -> "reloj"
        "vase" -> "jarrón"; "scissors" -> "tijeras"; "teddy bear" -> "oso de peluche"
        "toothbrush" -> "cepillo de dientes"; "sports ball" -> "balón"
        "skateboard" -> "patineta"; "hot dog" -> "hot dog"
        else -> label
    }
}
