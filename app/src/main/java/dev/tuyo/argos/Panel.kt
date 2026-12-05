package dev.tuyo.argos

import android.content.Context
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
 * Panel. Muestra lo que sabe de la pantalla actual: que probo, cuanto
 * vale y como le fue. Sirve para ver y para borrar.
 */
object Panel {

    private var v: View? = null

    fun mostrar(c: Context) {
        Handler(Looper.getMainLooper()).post {
            val wm = c.getSystemService(WindowManager::class.java) ?: return@post
            v?.let { runCatching { wm.removeView(it) } }
            val d = c.resources.displayMetrics.density

            val pkg = Hand.inst?.fg()
            val sig = Diario.firma(Hand.inst?.pantalla() ?: "")
            val ctx = Diario.contexto(pkg, sig)

            val raiz = LinearLayout(c)
            raiz.orientation = LinearLayout.VERTICAL
            raiz.setPadding((d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt())
            val fondo = GradientDrawable()
            fondo.cornerRadius = d * 14
            fondo.setColor(0xFF0E1216.toInt())
            fondo.setStroke((d * 1).toInt(), 0xFF22D3EE.toInt())
            raiz.background = fondo

            val t = TextView(c)
            t.text = "LO QUE SÉ DE AQUÍ"
            t.setTextColor(0xFF6E7781.toInt())
            t.textSize = 8f
            raiz.addView(t)

            val app = TextView(c)
            app.text = pkg ?: "sin app"
            app.setTextColor(0xFF22D3EE.toInt())
            app.textSize = 10f
            raiz.addView(app)

            val acierto = Diario.acierto(c, sig)
            val tasa = TextView(c)
            tasa.text = if (acierto < 0) "sin datos" else "acierto: " + (acierto * 100).toInt() + "%"
            tasa.setTextColor(0xFF8B949E.toInt())
            tasa.textSize = 9f
            tasa.setPadding(0, (d * 2).toInt(), 0, (d * 6).toInt())
            raiz.addView(tasa)

            val mejores = Valor.mejores(c, ctx, 6)
            if (mejores.isEmpty()) {
                val nada = TextView(c)
                nada.text = "no he tocado nada aquí"
                nada.setTextColor(0xFF8B949E.toInt())
                nada.textSize = 10f
                raiz.addView(nada)
            } else {
                for (k in mejores) {
                    val fila = TextView(c)
                    fila.text = k + "   " + String.format("%.2f", Valor.valor(c, ctx, k)) +
                        "  (" + Valor.veces(c, ctx, k) + ")"
                    fila.setTextColor(0xFFE6EDF3.toInt())
                    fila.textSize = 10f
                    raiz.addView(fila)
                }
            }

            val fila = LinearLayout(c)
            fila.orientation = LinearLayout.HORIZONTAL
            fila.setPadding(0, (d * 8).toInt(), 0, 0)

            val olvidar = TextView(c)
            olvidar.text = "  Olvidar  "
            olvidar.setTextColor(0xFF8B949E.toInt())
            olvidar.textSize = 10f
            olvidar.setPadding((d * 6).toInt(), (d * 6).toInt(), (d * 6).toInt(), (d * 6).toInt())
            olvidar.setOnClickListener {
                Valor.olvidar(c, ctx)
                Mouth.say("Olvidado.")
                runCatching { wm.removeView(raiz) }
                v = null
            }

            val cerrar = TextView(c)
            cerrar.text = "  Cerrar  "
            cerrar.setTextColor(0xFF04222A.toInt())
            cerrar.textSize = 10f
            cerrar.setPadding((d * 6).toInt(), (d * 6).toInt(), (d * 6).toInt(), (d * 6).toInt())
            val fi = GradientDrawable()
            fi.cornerRadius = d * 8
            fi.setColor(0xFF22D3EE.toInt())
            cerrar.background = fi
            cerrar.setOnClickListener {
                runCatching { wm.removeView(raiz) }
                v = null
            }

            fila.addView(olvidar, LinearLayout.LayoutParams(0, -2, 1f))
            fila.addView(cerrar, LinearLayout.LayoutParams(0, -2, 1f))
            raiz.addView(fila)

            val lp = WindowManager.LayoutParams(
                (d * 250).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT)
            lp.gravity = Gravity.CENTER

            runCatching { wm.addView(raiz, lp) }
            v = raiz
        }
    }
}
