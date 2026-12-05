package dev.tuyo.argos

import android.content.Context
import kotlin.math.exp

/**
 * Curiosidad. Impulso por lo desconocido.
 *
 * Sube cuando encuentra una pantalla nueva, baja con el uso y decae sola
 * con las horas. Con curiosidad alta explora mas y pregunta mas.
 */
object Curio {

    private const val F = "curio"
    private const val MEDIA = 8.0

    private fun base(c: Context): Double =
        c.getSharedPreferences(F, 0).getFloat("n", 0.8f).toDouble()

    private fun ts(c: Context): Long =
        c.getSharedPreferences(F, 0).getLong("t", System.currentTimeMillis())

    fun nivel(c: Context): Double {
        val h = (System.currentTimeMillis() - ts(c)) / 3_600_000.0
        return (base(c) * exp(-h / MEDIA)).coerceIn(0.0, 1.0)
    }

    private fun guarda(c: Context, v: Double) {
        c.getSharedPreferences(F, 0).edit()
            .putFloat("n", v.coerceIn(0.0, 1.0).toFloat())
            .putLong("t", System.currentTimeMillis()).apply()
    }

    fun asombro(c: Context) = guarda(c, nivel(c) + 0.25)

    fun aburrimiento(c: Context) = guarda(c, nivel(c) - 0.02)

    fun explora(c: Context): Boolean = Math.random() < 0.15 + nivel(c) * 0.4

    fun quiere(c: Context): Boolean = nivel(c) > 0.7
}
