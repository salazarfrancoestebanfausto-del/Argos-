package dev.tuyo.argos

import android.content.Context
import android.os.Handler
import android.os.Looper

object Animo {

    private const val F = "animo"
    private var tick: Runnable? = null

    private fun leer(c: Context, k: String, def: Float): Float =
        c.getSharedPreferences(F, 0).getFloat(k, def)

    private fun poner(c: Context, k: String, v: Float) {
        c.getSharedPreferences(F, 0).edit().putFloat(k, v.coerceIn(0f, 100f)).apply()
    }

    fun arrancar(c: Context) {
        if (tick != null) return
        val h = Handler(Looper.getMainLooper())
        val app = c.applicationContext
        tick = object : Runnable {
            override fun run() {
                poner(app, "hambre", leer(app, "hambre", 40f) + 1.5f)
                poner(app, "fatiga", leer(app, "fatiga", 10f) - 2f)
                poner(app, "curiosidad", leer(app, "curiosidad", 30f) + 0.5f)
                h.postDelayed(this, 60_000)
            }
        }
        h.post(tick!!)
    }

    fun paso(c: Context) {
        poner(c, "fatiga", leer(c, "fatiga", 0f) + 8f)
        poner(c, "hambre", leer(c, "hambre", 0f) - 6f)
    }

    fun saciado(c: Context) = poner(c, "hambre", 0f)

    fun espera(c: Context): Long = when {
        leer(c, "fatiga", 0f) > 80f -> 2500
        leer(c, "fatiga", 0f) > 60f -> 1500
        else -> 750
    }

    fun texto(c: Context): String {
        val h = leer(c, "hambre", 40f).toInt()
        val f = leer(c, "fatiga", 10f).toInt()
        val cu = leer(c, "curiosidad", 30f).toInt()
        val sb = StringBuilder()
        sb.append("ESTADO INTERNO (no lo menciones salvo que te lo pidan):")
        sb.append(" hambre ").append(h).append(", fatiga ").append(f)
        sb.append(", curiosidad ").append(cu).append(". ")
        if (f > 70) sb.append("Estás fatigada: gasta menos pasos. ")
        if (h > 75) sb.append("Tienes hambre de hacer: actúa sin rodeos. ")
        if (cu > 75) sb.append("Curiosa: si hay dos caminos parecidos, explora. ")
        return sb.toString()
    }
}
