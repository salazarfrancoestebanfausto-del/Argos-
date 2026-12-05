package dev.tuyo.argos

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Relato. Cuenta en primera persona lo que hizo, con sus palabras.
 * Sin adornos y sin excusas: lo que toco, donde y como salio.
 */
object Informe {

    private const val HORAS = 6L * 3600L * 1000L
    private var ventana: View? = null

    fun siToca(c: Context) {
        val u = c.getSharedPreferences("inf", 0).getLong("ultima", 0L)
        if (System.currentTimeMillis() - u < HORAS) return
        c.getSharedPreferences("inf", 0).edit()
            .putLong("ultima", System.currentTimeMillis()).apply()
        val h = Handler(Looper.getMainLooper())
        Thread {
            val t = relato(c, System.currentTimeMillis() - 12L * 3600L * 1000L)
            if (t != null) h.post { tarjeta(c, t) }
        }.start()
    }

    fun recien(c: Context, tarea: Long) {
        val h = Handler(Looper.getMainLooper())
        Thread {
            val t = relato(c, 0L, listOf(tarea))
            if (t != null) h.post { tarjeta(c, t) }
        }.start()
    }

    private fun relato(c: Context, desde: Long, fijas: List<Long>? = null): String? {
        val tareas = fijas ?: Diario.tareas(c, desde)
        if (tareas.isEmpty()) return null

        val sb = StringBuilder()
        var buenos = 0
        var malos = 0

        for (t in tareas.take(6)) {
            val pkg = Diario.paquete(c, t) ?: continue
            val app = nombre(c, pkg)
            val pasos = Diario.pasos(c, t)
            val (ok, mal) = Diario.cuenta(c, t)
            buenos += ok
            malos += mal
            if (ok == 0 && mal == 0) continue

            val hechos = pasos.map { it.split("|")[1] }
                .filter { it.isNotBlank() && it != "campo" }
                .distinct()
                .take(3)

            sb.append("En ").append(app)
            if (hechos.isNotEmpty()) {
                sb.append(" toqué ").append(hechos.joinToString(", ") { "«" + it + "»" })
            }
            sb.append(". ")
            if (ok > 0) sb.append(ok).append(if (ok == 1) " salió" else " salieron").append(". ")
            if (mal > 0) sb.append(mal).append(if (mal == 1) " no salió" else " no salieron").append(". ")
            sb.append("\n")
        }

        if (sb.isBlank()) return null
        val total = buenos + malos
        sb.append("\nDe ").append(total).append(" intentos, ").append(buenos).append(" sirvieron.")
        return sb.toString().take(700)
    }

    private fun nombre(c: Context, pkg: String): String = runCatching {
        val pm = c.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg.substringAfterLast('.'))

    private fun tarjeta(c: Context, texto: String) {
        val wm = c.getSystemService(WindowManager::class.java)
        val d = c.resources.displayMetrics.density

        val raiz = LinearLayout(c)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setPadding((d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt())
        val fondo = GradientDrawable()
        fondo.cornerRadius = d * 14
        fondo.setColor(0xFF0E1216.toInt())
        fondo.setStroke((d * 1).toInt(), 0xFF22D3EE.toInt())
        raiz.background = fondo

        val titulo = TextView(c)
        titulo.text = "ESTO HICE"
        titulo.setTextColor(0xFF6E7781.toInt())
        titulo.textSize = 8f

        val que = TextView(c)
        que.text = texto
        que.setTextColor(0xFFE6EDF3.toInt())
        que.textSize = 11f
        que.setPadding(0, (d * 6).toInt(), 0, (d * 8).toInt())

        val cerrar = TextView(c)
        cerrar.text = "  Vale  "
        cerrar.setTextColor(0xFF04222A.toInt())
        cerrar.textSize = 11f
        cerrar.gravity = Gravity.CENTER
        cerrar.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        val fondoSi = GradientDrawable()
        fondoSi.cornerRadius = d * 8
        fondoSi.setColor(0xFF22D3EE.toInt())
        cerrar.background = fondoSi
        cerrar.setOnClickListener { quitar(wm) }

        raiz.addView(titulo)
        raiz.addView(que)
        raiz.addView(cerrar)

        val lp = WindowManager.LayoutParams(
            (d * 265).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.y = (d * 90).toInt()

        runCatching { wm.addView(raiz, lp) }
        ventana = raiz
        Mouth.say(texto.replace("\n", " "))
    }

    private fun quitar(wm: WindowManager) {
        ventana?.let { runCatching { wm.removeView(it) } }
        ventana = null
    }
}
