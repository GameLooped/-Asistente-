package com.accesibilidad.asistente.detector

import android.graphics.RectF

/**
 * Representa un objeto detectado.
 *
 * @param label         Nombre en español.
 * @param confidence    Confianza bruta del modelo (0-1).
 * @param boundingBox   Rectángulo en coordenadas del frame de entrada.
 * @param combinedScore Puntuación combinada: 70% confianza + 30% proximidad al centro.
 *                      Usada para ordenar los resultados (el más central y seguro va primero).
 */
data class DetectionResult(
    val label: String,
    val confidence: Float,
    val boundingBox: RectF,
    val combinedScore: Float = confidence   // por defecto = confianza si no se especifica
)
