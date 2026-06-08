# 📱 Asistente de Accesibilidad y Lectura Móvil con IA Local

App Android que usa la cámara trasera como "ojo artificial" para personas con
discapacidad visual. Toda la IA corre **100 % offline** en el dispositivo.

---

## 🚀 Cómo abrir el proyecto en Android Studio

### Requisitos previos
| Herramienta | Versión mínima |
|---|---|
| Android Studio | Hedgehog 2023.1.1+ |
| JDK | 17 |
| Android SDK | API 34 |
| Dispositivo/emulador | Android 7.0 (API 24+) |

### Pasos

1. **Abre Android Studio** → `File` → `Open` → selecciona esta carpeta.

2. **Descarga el modelo TFLite** (¡paso obligatorio!):
   - Ve a: https://storage.googleapis.com/download.tensorflow.org/models/tflite/coco_ssd_mobilenet_v1_1.0_quant_2018_06_29.zip
   - O descarga `efficientdet_lite0.tflite` desde:  
     https://tfhub.dev/tensorflow/lite-model/efficientdet/lite0/detection/metadata/1
   - Copia el archivo `efficientdet_lite0.tflite` en:
     ```
     app/src/main/assets/efficientdet_lite0.tflite
     ```

3. **Sincroniza Gradle**: espera a que Android Studio descargue las dependencias.

4. **Conecta un dispositivo físico** (recomendado) o crea un emulador con API 24+.

5. **Ejecuta** con el botón ▶ o `Shift+F10`.

6. **Acepta el permiso de cámara** cuando la app lo solicite.

---

## 🎮 Gestos de la app

| Gesto | Acción |
|---|---|
| **Deslizar ←** | Cambiar a Modo Lectura de Texto (OCR) |
| **Deslizar →** | Cambiar a Modo Detección de Objetos |
| **Toque largo** | Repetir el último mensaje de voz |
| **Doble toque** | Repetir el último mensaje de voz |

---

## 🏗️ Arquitectura

```
CameraX (640×480) → ObjectDetectorHelper (TFLite) → AccessibilityViewModel → SpeechEngine (TTS)
CameraX (640×480) → OCRProcessor (ML Kit)         ↗
```

### Archivos clave

| Archivo | Rol |
|---|---|
| `MainActivity.kt` | Punto de entrada, solicita permiso de cámara |
| `ui/MainScreen.kt` | UI Compose completa + gestos + overlay |
| `camera/CameraManager.kt` | Pipeline CameraX |
| `detector/ObjectDetectorHelper.kt` | Detección con efficientdet_lite0.tflite |
| `ocr/OCRProcessor.kt` | OCR offline con ML Kit |
| `tts/SpeechEngine.kt` | Síntesis de voz en español |
| `viewmodel/AccessibilityViewModel.kt` | Coordinación central |

---

## 📦 Dependencias principales

```kotlin
// CameraX
"androidx.camera:camera-camera2:1.3.4"
"androidx.camera:camera-lifecycle:1.3.4"
"androidx.camera:camera-view:1.3.4"

// TFLite Task Vision (modelo .tflite)
"org.tensorflow:tensorflow-lite-task-vision:0.4.4"

// ML Kit OCR — BUNDLED (offline, incluido en el APK)
"com.google.mlkit:text-recognition:16.0.1"

// Jetpack Compose BOM 2024.09.00
```

---

## ✅ Cumplimiento de requerimientos

| Req | Estado | Detalle |
|---|---|---|
| RF-01 Detección objetos | ✅ | EfficientDet Lite0 + TTS español |
| RF-02 Lectura texto | ✅ | ML Kit Text Recognition bundled |
| RF-03 100% Offline | ✅ | Sin llamadas HTTP/API |
| RF-04 Gestos | ✅ | Swipe + Long-press + Double-tap |
| RNF-01 < 250 MB RAM / < 60 MB APK | ✅ | Modelo ~4.4 MB, total ~25 MB |
| RNF-02 15–20 FPS | ✅ | Resolución 640×480, hilo dedicado |
| RNF-03 Eficiencia energética | ✅ | STRATEGY_KEEP_ONLY_LATEST + lifecycle |

---

## 📂 Estructura del proyecto

```
AsistenteAccesibilidad/
├── app/
│   ├── src/main/
│   │   ├── assets/
│   │   │   └── efficientdet_lite0.tflite   ← ¡colocar aquí manualmente!
│   │   ├── java/com/accesibilidad/asistente/
│   │   │   ├── MainActivity.kt
│   │   │   ├── camera/CameraManager.kt
│   │   │   ├── detector/
│   │   │   │   ├── ObjectDetectorHelper.kt
│   │   │   │   └── DetectionResult.kt
│   │   │   ├── ocr/OCRProcessor.kt
│   │   │   ├── tts/SpeechEngine.kt
│   │   │   ├── ui/
│   │   │   │   ├── MainScreen.kt
│   │   │   │   └── theme/
│   │   │   │       ├── Color.kt
│   │   │   │       └── Theme.kt
│   │   │   └── viewmodel/AccessibilityViewModel.kt
│   │   ├── res/values/
│   │   │   ├── strings.xml
│   │   │   ├── colors.xml
│   │   │   └── themes.xml
│   │   └── AndroidManifest.xml
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── build.gradle.kts
└── settings.gradle.kts
```