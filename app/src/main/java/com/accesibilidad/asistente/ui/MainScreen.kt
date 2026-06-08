package com.accesibilidad.asistente.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.accesibilidad.asistente.camera.CameraManager
import com.accesibilidad.asistente.detector.DetectionResult
import com.accesibilidad.asistente.detector.ObjectDetectorHelper
import com.accesibilidad.asistente.ocr.OCRProcessor
import com.accesibilidad.asistente.ui.theme.*
import com.accesibilidad.asistente.viewmodel.AppMode
import com.accesibilidad.asistente.viewmodel.AccessibilityViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════════════════════
//  PANTALLA PRINCIPAL
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
fun MainScreen(viewModel: AccessibilityViewModel = viewModel()) {

    val context       = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope         = rememberCoroutineScope()

    // ── Estado del ViewModel ──────────────────────────────────────────────────
    val mode       by viewModel.mode.collectAsState()
    val detections by viewModel.detections.collectAsState()
    val ocrText    by viewModel.ocrText.collectAsState()

    // ── Estado local ──────────────────────────────────────────────────────────
    var cameraManager   by remember { mutableStateOf<CameraManager?>(null) }
    var objectDetector  by remember { mutableStateOf<ObjectDetectorHelper?>(null) }
    var ocrProcessor    by remember { mutableStateOf<OCRProcessor?>(null) }
    var previewViewRef  by remember { mutableStateOf<PreviewView?>(null) }
    var frameWidth      by remember { mutableFloatStateOf(640f) }
    var frameHeight     by remember { mutableFloatStateOf(480f) }
    var isPressing      by remember { mutableStateOf(false) }

    val hasCamera = ContextCompat.checkSelfPermission(
        context, Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    // ── Inicialización de módulos IA ──────────────────────────────────────────
    LaunchedEffect(Unit) {
        objectDetector = ObjectDetectorHelper(context).also { it.setup() }
        ocrProcessor   = OCRProcessor()
        cameraManager  = CameraManager(context)
    }

    // ── Arranque de la cámara cuando la PreviewView esté lista ────────────────
    LaunchedEffect(previewViewRef, cameraManager, hasCamera) {
        val pv = previewViewRef ?: return@LaunchedEffect
        val cm = cameraManager  ?: return@LaunchedEffect
        if (!hasCamera) return@LaunchedEffect

        cm.startCamera(lifecycleOwner, pv) { bitmap ->
            frameWidth  = bitmap.width.toFloat()
            frameHeight = bitmap.height.toFloat()

            // ⚠️ IMPORTANTE: leer el modo desde viewModel.mode.value (StateFlow, thread-safe)
            // NO usar la variable `mode` de Compose State desde un hilo de fondo.
            when (viewModel.mode.value) {
                AppMode.OBJETOS -> {
                    val results = objectDetector?.detect(bitmap) ?: emptyList()
                    viewModel.onDetectionsReceived(results)
                }
                AppMode.OCR -> {
                    ocrProcessor?.processImage(bitmap) { text ->
                        viewModel.onOcrResult(text)
                    }
                }
            }
        }
    }

    // ── Liberación de recursos ────────────────────────────────────────────────
    DisposableEffect(Unit) {
        onDispose {
            cameraManager?.shutdown()
            objectDetector?.close()
            ocrProcessor?.close()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  LAYOUT
    // ═══════════════════════════════════════════════════════════════════════════

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PrimaryDark)

            // ── Gesto: toque largo → repetir último mensaje ───────────────────
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = {
                        isPressing = true
                        viewModel.repeatLastMessage()
                        scope.launch {
                            delay(400)
                            isPressing = false
                        }
                    },
                    onDoubleTap = {
                        viewModel.repeatLastMessage()
                    }
                )
            }

            // ── Gesto: deslizar horizontal → cambiar modo ────────────────────
            .pointerInput(mode) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart  = { totalDrag = 0f },
                    onDragEnd    = {
                        if (totalDrag < -120f && mode == AppMode.OBJETOS) {
                            viewModel.setMode(AppMode.OCR)
                        } else if (totalDrag > 120f && mode == AppMode.OCR) {
                            viewModel.setMode(AppMode.OBJETOS)
                        }
                    },
                    onHorizontalDrag = { _, delta -> totalDrag += delta }
                )
            }
    ) {

        // ── 1. Preview de cámara ──────────────────────────────────────────────
        if (hasCamera) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).also { pv ->
                        pv.scaleType = PreviewView.ScaleType.FILL_CENTER
                        previewViewRef = pv
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            NoCameraPermissionMessage(modifier = Modifier.fillMaxSize())
        }

        // ── 2. Overlay de detección (solo en modo objetos) ────────────────────
        AnimatedVisibility(
            visible = mode == AppMode.OBJETOS && detections.isNotEmpty(),
            enter = fadeIn(),
            exit  = fadeOut()
        ) {
            DetectionOverlay(
                detections  = detections,
                frameWidth  = frameWidth,
                frameHeight = frameHeight,
                modifier    = Modifier.fillMaxSize()
            )
        }

        // ── 3. Indicador de modo (parte superior) ─────────────────────────────
        ModeChip(
            mode = mode,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
        )

        // ── 4. Indicador de toque largo activo ───────────────────────────────
        AnimatedVisibility(
            visible = isPressing,
            enter = fadeIn(),
            exit  = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            PulseIndicator()
        }

        // ── 5. Panel inferior de información ─────────────────────────────────
        BottomPanel(
            mode       = mode,
            detections = detections,
            ocrText    = ocrText,
            modifier   = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  COMPONENTES
// ═══════════════════════════════════════════════════════════════════════════════

/** Chip superior que indica el modo activo. */
@Composable
private fun ModeChip(mode: AppMode, modifier: Modifier = Modifier) {
    val isObjMode  = mode == AppMode.OBJETOS
    val modeLabel  = if (isObjMode) "🎯  Detectar Objetos" else "📄  Leer Texto"
    val accentColor = if (isObjMode) AccentCyan else AccentOrange

    Surface(
        modifier = modifier.semantics {
            contentDescription = "Modo actual: $modeLabel"
        },
        shape  = RoundedCornerShape(50),
        color  = ChipBg,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(accentColor, CircleShape)
            )
            Text(
                text       = modeLabel,
                color      = TextPrimary,
                fontSize   = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Círculo pulsante que aparece al mantener pulsado. */
@Composable
private fun PulseIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue  = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .size((80 * scale).dp)
            .background(AccentCyan.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text("🔊", fontSize = 32.sp)
    }
}

/** Panel inferior con el resultado principal y las pistas de gestos. */
@Composable
private fun BottomPanel(
    mode: AppMode,
    detections: List<DetectionResult>,
    ocrText: String,
    modifier: Modifier = Modifier
) {
    val accentColor = if (mode == AppMode.OBJETOS) AccentCyan else AccentOrange

    Column(
        modifier = modifier
            .background(OverlayBg)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        // ── Resultado principal ────────────────────────────────────────────
        when (mode) {
            AppMode.OBJETOS -> {
                if (detections.isNotEmpty()) {
                    val top = detections.first()
                    Text(
                        text       = top.label,
                        color      = accentColor,
                        fontSize   = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign  = TextAlign.Center,
                        modifier   = Modifier.semantics {
                            contentDescription = "Objeto detectado: ${top.label}, ${(top.confidence * 100).toInt()} por ciento de certeza"
                        }
                    )
                    Text(
                        text     = "${(top.confidence * 100).toInt()}% de certeza",
                        color    = TextSecondary,
                        fontSize = 14.sp
                    )

                    // Objetos secundarios
                    if (detections.size > 1) {
                        val others = detections.drop(1).take(2).joinToString("  •  ") { it.label }
                        Text(
                            text     = others,
                            color    = TextHint,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    EmptyStateText("Apunta la cámara hacia un objeto")
                }
            }

            AppMode.OCR -> {
                if (ocrText.isNotBlank()) {
                    Text(
                        text     = ocrText,
                        color    = accentColor,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics {
                            contentDescription = "Texto leído: $ocrText"
                        }
                    )
                } else {
                    EmptyStateText("Apunta la cámara hacia un texto")
                }
            }
        }

        HorizontalDivider(color = TextHint.copy(alpha = 0.2f))

        // ── Pistas de gestos ───────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            GestureHint(emoji = "←",  gesture = "Deslizar", action = "Leer texto")
            GestureHint(emoji = "👆", gesture = "Toque largo", action = "Repetir voz")
            GestureHint(emoji = "→",  gesture = "Deslizar", action = "Objetos")
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun EmptyStateText(text: String) {
    Text(
        text      = text,
        color     = TextHint,
        fontSize  = 17.sp,
        textAlign = TextAlign.Center,
        modifier  = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun GestureHint(emoji: String, gesture: String, action: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji,   fontSize = 18.sp)
        Text(gesture, color = TextHint,      fontSize = 11.sp)
        Text(action,  color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun NoCameraPermissionMessage(modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(PrimaryDark), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("📷", fontSize = 64.sp)
            Text(
                text      = "Se requiere permiso de cámara\npara usar el asistente.",
                color     = TextPrimary,
                fontSize  = 20.sp,
                textAlign = TextAlign.Center,
                lineHeight = 30.sp
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  OVERLAY DE DETECCIÓN
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Canvas superpuesto al preview que dibuja los bounding boxes de los objetos
 * detectados, escalados al tamaño de pantalla real.
 */
@Composable
fun DetectionOverlay(
    detections: List<DetectionResult>,
    frameWidth: Float,
    frameHeight: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (frameWidth <= 0f || frameHeight <= 0f) return@Canvas

        val scaleX = size.width  / frameWidth
        val scaleY = size.height / frameHeight

        detections.take(3).forEachIndexed { index, det ->
            val boxColor = when (index) {
                0    -> android.graphics.Color.parseColor("#FF00D2FF")  // cyan
                1    -> android.graphics.Color.parseColor("#FFFF6B35")  // orange
                else -> android.graphics.Color.parseColor("#FF00E676")  // green
            }
            val composeColor = Color(boxColor)

            val left   = det.boundingBox.left   * scaleX
            val top    = det.boundingBox.top    * scaleY
            val right  = det.boundingBox.right  * scaleX
            val bottom = det.boundingBox.bottom * scaleY
            val w      = right - left
            val h      = bottom - top

            // Rectángulo principal
            drawRect(
                color     = composeColor,
                topLeft   = Offset(left, top),
                size      = Size(w, h),
                style     = Stroke(width = 3.dp.toPx())
            )

            // Esquinas decorativas (estilo moderno)
            val cs = 18.dp.toPx()   // tamaño de la esquina
            val sw = 5.dp.toPx()    // grosor
            listOf(
                Offset(left, top) to Offset(left + cs, top),
                Offset(left, top) to Offset(left, top + cs),
                Offset(right, top) to Offset(right - cs, top),
                Offset(right, top) to Offset(right, top + cs),
                Offset(left, bottom) to Offset(left + cs, bottom),
                Offset(left, bottom) to Offset(left, bottom - cs),
                Offset(right, bottom) to Offset(right - cs, bottom),
                Offset(right, bottom) to Offset(right, bottom - cs),
            ).forEach { (start, end) ->
                drawLine(composeColor, start, end, strokeWidth = sw)
            }

            // Etiqueta con fondo semitransparente
            val labelBgPaint = android.graphics.Paint().apply {
                color = boxColor and 0x00FFFFFF or 0xCC000000.toInt()
                style = android.graphics.Paint.Style.FILL
            }
            val labelText = "${det.label}  ${(det.confidence * 100).toInt()}%"
            val textPaint = android.graphics.Paint().apply {
                color     = android.graphics.Color.WHITE
                textSize  = 38f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val labelH = 52f
            drawContext.canvas.nativeCanvas.apply {
                drawRect(left, top - labelH, left + w.coerceAtLeast(260f), top, labelBgPaint)
                drawText(labelText, left + 8f, top - 12f, textPaint)
            }
        }
    }
}
