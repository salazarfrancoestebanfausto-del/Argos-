package dev.tuyo.argos

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Nina. El cuerpo visible de Argos.
 *
 * Aqui vive la ventana y el mando. El dibujo y los gestos estan en
 * NinaCuerpo, para que ningun archivo se pase de largo.
 */
object Nina {

    internal const val ANCHO = 108
    internal const val ALTO = 156
    internal const val FONDO = 0xFF0E1216.toInt()

    var alTocar: (() -> Unit)? = null
    var alDoble: (() -> Unit)? = null
    var alMantener: (() -> Unit)? = null
    internal var toques = 0

    private var ventana: View? = null
    private var wm: WindowManager? = null
    private var lp: WindowManager.LayoutParams? = null
    private var h: Handler? = null
    private var vista: NinaCuerpo? = null

    fun encender(c: Context) {
        val m = Handler(Looper.getMainLooper())
        h = m
        m.post {
            ventana?.let { runCatching { wm?.removeView(it) } }
            ventana = null
            val w = c.getSystemService(WindowManager::class.java) ?: return@post
            wm = w
            val d = c.resources.displayMetrics.density

            val v = NinaCuerpo(c) { x, y ->
                lp?.let {
                    val m2 = c.resources.displayMetrics
                    it.x = x.coerceIn(0, m2.widthPixels - (d * ANCHO).toInt())
                    it.y = y.coerceIn((d * 30).toInt(), m2.heightPixels - (d * ALTO).toInt())
                    runCatching { w.updateViewLayout(ventana, it) }
                }
            }
            v.isClickable = true
            vista = v

            val p = WindowManager.LayoutParams(
                (d * ANCHO).toInt(), (d * ALTO).toInt(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT)
            p.gravity = Gravity.TOP or Gravity.START
            p.x = (d * 12).toInt()
            p.y = (d * 300).toInt()
            lp = p

            runCatching { w.addView(v, p) }
                .onSuccess { ventana = v }
                .onFailure { ventana = null }
            v.andar()
        }
    }

    fun apagar() {
        h?.post {
            ventana?.let { runCatching { wm?.removeView(it) } }
            ventana = null
        }
    }

    fun globo(que: String) { h?.post { vista?.globo(que) } }

    fun animo(n: Int) { h?.post { vista?.caracter = n } }

    fun dormir() { h?.post { vista?.acostar(true) } }

    fun despertar() { h?.post { vista?.acostar(false) } }

    fun trabajo(c: Context) {
        val p = c.getSharedPreferences("nina", 0)
        val n = p.getInt("cansancio", 0) + 12
        p.edit().putInt("cansancio", n.coerceAtMost(100)).apply()
        if (n >= 80) {
            dormir()
            globo("tengo sueño")
        }
    }
}