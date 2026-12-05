package dev.tuyo.argos

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/**
 * Castigo. Boton visible solo mientras trabaja.
 * Un toque corrige la ultima accion y la aparta del resto de la tarea.
 */
object Castigo {

    private var v: View? = null

    fun mostrar(c: Context) {
        Handler(Looper.getMainLooper()).post {
            if (v != null) return@post
            val wm = c.getSystemService(WindowManager::class.java) ?: return@post
            val d = c.resources.displayMetrics.density

            val b = TextView(c)
            b.text = "  Castigo  "
            b.setTextColor(0xFF241300.toInt())
            b.textSize = 11f
            b.setPadding((d * 8).toInt(), (d * 8).toInt(), (d * 8).toInt(), (d * 8).toInt())
            val f = GradientDrawable()
            f.cornerRadius = d * 10
            f.setColor(0xFFF5A524.toInt())
            b.background = f
            b.setOnClickListener { Loop.castigar() }

            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT)
            lp.gravity = Gravity.BOTTOM or Gravity.END
            lp.x = (d * 12).toInt()
            lp.y = (d * 130).toInt()

            runCatching { wm.addView(b, lp) }
            v = b
        }
    }

    fun ocultar() {
        Handler(Looper.getMainLooper()).post {
            val x = v ?: return@post
            runCatching { (x.parent as? WindowManager)?.removeView(x) }
            v = null
        }
    }
}
