package com.accesibilidad.asistente.camera

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.util.Size
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Pipeline de cámara mejorado:
 * - Preview HD (1280×720) para visualización fluida.
 * - Análisis en 640×480 (óptimo para EfficientDet Lite0).
 * - STRATEGY_KEEP_ONLY_LATEST evita acumulación de frames en RAM.
 * - Auto-foco continuo activado para mayor nitidez.
 */
class CameraManager(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    companion object {
        private const val TAG          = "CameraManager"
        private val PREVIEW_SIZE       = Size(1280, 720)   // HD para buena visualización
        private val ANALYSIS_SIZE      = Size(640, 480)    // Óptimo para EfficientDet
    }

    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onFrame: (Bitmap) -> Unit
    ) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                cameraProvider = future.get()
                bindUseCases(lifecycleOwner, previewView, onFrame)
            } catch (e: Exception) {
                Log.e(TAG, "Error al obtener CameraProvider: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindUseCases(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onFrame: (Bitmap) -> Unit
    ) {
        val provider = cameraProvider ?: return

        // ── Preview: calidad HD ───────────────────────────────────────────────
        val preview = Preview.Builder()
            .setTargetResolution(PREVIEW_SIZE)
            .build()
            .also {
                previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

        // ── Análisis: resolución optimizada para el modelo ────────────────────
        val imageAnalysis = ImageAnalysis.Builder()
            .setTargetResolution(ANALYSIS_SIZE)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()

        imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
            try {
                val bitmap = imageProxy.toBitmap()
                onFrame(bitmap)
            } catch (e: Exception) {
                Log.e(TAG, "Error procesando frame: ${e.message}")
            } finally {
                imageProxy.close()
            }
        }

        try {
            provider.unbindAll()
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                imageAnalysis
            )

            // ── Auto-foco continuo ────────────────────────────────────────────
            camera?.cameraControl?.apply {
                cancelFocusAndMetering()
                val factory = SurfaceOrientedMeteringPointFactory(1f, 1f)
                val point   = factory.createPoint(0.5f, 0.5f) // foco al centro
                val action  = FocusMeteringAction.Builder(point)
                    .setAutoCancelDuration(3, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
                startFocusAndMetering(action)
            }

            Log.d(TAG, "Cámara iniciada — preview $PREVIEW_SIZE, análisis $ANALYSIS_SIZE")
        } catch (e: Exception) {
            Log.e(TAG, "Error al vincular casos de uso: ${e.message}")
        }
    }

    fun shutdown() {
        cameraProvider?.unbindAll()
        analysisExecutor.shutdown()
    }
}
