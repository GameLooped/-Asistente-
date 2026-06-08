package com.accesibilidad.asistente

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.accesibilidad.asistente.ui.MainScreen
import com.accesibilidad.asistente.ui.theme.AsistenteTheme

/**
 * Actividad principal. Solicita permiso de cámara y lanza la UI de Compose.
 */
class MainActivity : ComponentActivity() {

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* El estado se re-evalúa en el Composable */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Solicitar permiso si aún no fue otorgado
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }

        setContent {
            AsistenteTheme {
                MainScreen()
            }
        }
    }
}
