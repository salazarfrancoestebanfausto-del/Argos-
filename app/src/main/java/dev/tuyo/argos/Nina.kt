package dev.tuyo.argos

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/**
 * Nina. El cuerpo visible de Argos.
 *
 * Se dibuja con codigo: silueta, coleta, vestido. Parpadea, se balancea,
 * camina sola y, cuando esta agotada, se acuesta y duerme.
 * Suelta globos con lo que siente. Se arrastra con el dedo.
 */
object Nina {

    private const val ANCHO = 92
    private const val ALTO = 128
    private const val CYAN = 0xFF22D3EE.toInt()
    private const val FONDO = 0xFF0E1216.toInt()

    var alTocar: (() -> Unit)? = null
    var alDespertar: (() -> Unit)? = null

    private var ventana: View? = null
    private var wm: WindowManager? = null
    private var lp: WindowManager.LayoutParams? = null
    private var h: Handler? = null
    private var vista: Cuerpo? = null

    fun encender(c: Context) {
        val m = Handler(Looper.getMainLooper())
        h = m
        m.post {
            if (ventana != null) return@post
            val w = c.getSystemService(WindowManager::class.java) ?: return@post
            wm = w
            val d = c.resources.displayMetrics.density

            val v = Cuerpo(c) { x, y ->
                lp?.let {
                    it.x = x
                    it.y = y
                    runCatching { w.updateViewLayout(ventana, it) }
                }
            }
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
            p.y = (d * 260).toInt()
            lp = p

            runCatching { w.addView(v, p) }
            ventana = v
            v.andar()
        }
    }

    fun apagar() {
        h?.post {
            ventana?.let { runCatching { wm?.removeView(it) } }
            ventana = null
        }
    }

    fun hablar(c: Context, que: String) {
        h?.post { vista?.globo(que) }
    }

    fun dormir() { h?.post { vista?.aDormir() } }

    @SuppressLint("ViewConstructor")
    private class Cuerpo(
        c: Context,
        private val mover: (Int, Int) -> Unit
    ) : View(c) {

        private val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
        private val texto = Paint(Paint.ANTI_ALIAS_FLAG)
        private val cuerpo = Path()
        private val d = c.resources.displayMetrics.density

        private var fase = 0f
        private var parpadeo = 0f
        private var duerme = false
        private var caminando = false
        private var destino = 0f
        private var x = 12f * d
        private var y = 260f * d
        private var globo: String? = null
        private var globoHasta = 0L
        private var ultimoPaseo = 0L
        private var proximoPaseo = 6000L
        private var toqueAbajo = 0L
        private var arrastro = false
        private var ultimoToqueX = 0f
        private var ultimoToqueY = 0f

        init {
            texto.color = FONDO
            texto.textSize = 9f * d
            texto.textAlign = Paint.Align.CENTER
        }

        fun andar() {
            postDelayed(object : Runnable {
                override fun run() {
                    fase += 0.09f
                    if (fase > 6.28f) fase = 0f

                    if (!duerme && !caminando &&
                        System.currentTimeMillis() - ultimoPaseo > proximoPaseo) {
                        paseo()
                    }

                    if (caminando) {
                        val paso = 2.4f * d
                        val nx = if (destino > x) x + paso else x - paso
                        x = if (destino > x) minOf(nx, destino) else maxOf(nx, destino)
                        mover(x.toInt(), y.toInt())
                        if (x == destino) {
                            caminando = false
                            ultimoPaseo = System.currentTimeMillis()
                            proximoPaseo = 8000L + (Math.random() * 10000L).toLong()
                        }
                    }

                    parpadeo += 0.05f
                    if (parpadeo > 4f) parpadeo = 0f

                    if (globo != null && System.currentTimeMillis() > globoHasta) globo = null

                    invalidate()
                    postDelayed(this, 33)
                }
            }, 33)
        }

        private fun paseo() {
            val pantalla = resources.displayMetrics.widthPixels
            val margen = (ANCHO + 4) * d
            destino = margen + (Math.random() * (pantalla - margen * 2)).toFloat()
            caminando = true
        }

        fun globo(que: String) {
            globo = que
            globoHasta = System.currentTimeMillis() + 4200
            invalidate()
        }

        fun aDormir() {
            duerme = !duerme
            caminando = false
            if (!duerme) alDespertar?.invoke()
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val hh = height.toFloat()
            val base = hh - 6f * d

            canvas.save()
            if (duerme) canvas.rotate(-72f, w / 2f, base)

            cuerpo.reset()
            val cx = w / 2f
            val cabezaY = base - 78f * d
            val r = 13f * d

            pincel.style = Paint.Style.FILL
            pincel.color = CYAN

            canvas.drawCircle(cx, cabezaY, r, pincel)
            canvas.drawCircle(cx - r * 1.15f, cabezaY + r * 0.5f, r * 0.42f, pincel)
            canvas.drawCircle(cx + r * 1.15f, cabezaY + r * 0.5f, r * 0.42f, pincel)

            cuerpo.moveTo(cx - r * 0.9f, cabezaY + r)
            cuerpo.lineTo(cx + r * 0.9f, cabezaY + r)
            cuerpo.lineTo(cx + r * 1.5f, base - 30f * d)
            cuerpo.lineTo(cx - r * 1.5f, base - 30f * d)
            cuerpo.close()
            canvas.drawPath(cuerpo, pincel)

            pincel.strokeWidth = 3f * d
            pincel.style = Paint.Style.STROKE
            val vaiven = if (caminando) kotlin.math.sin(fase * 2f) * 5f * d else 0f
            canvas.drawLine(cx - r * 1.4f, cabezaY + r * 1.2f, cx - r * 2f + vaiven, base - 42f * d, pincel)
            canvas.drawLine(cx + r * 1.4f, cabezaY + r * 1.2f, cx + r * 2f - vaiven, base - 42f * d, pincel)
            canvas.drawLine(cx - 6f * d, base - 30f * d, cx - 8f * d + vaiven, base, pincel)
            canvas.drawLine(cx + 6f * d, base - 30f * d, cx + 8f * d - vaiven, base, pincel)
            pincel.style = Paint.Style.FILL

            if (!duerme) {
                pincel.color = FONDO
                if (parpadeo > 2.6f) {
                    pincel.strokeWidth = 2f * d
                    pincel.style = Paint.Style.STROKE
                    canvas.drawLine(cx - 6f * d, cabezaY - 2f * d, cx - 2f * d, cabezaY - 2f * d, pincel)
                    canvas.drawLine(cx + 2f * d, cabezaY - 2f * d, cx + 6f * d, cabezaY - 2f * d, pincel)
                    pincel.style = Paint.Style.FILL
                } else {
                    canvas.drawCircle(cx - 4f * d, cabezaY - 2f * d, 1.8f * d, pincel)
                    canvas.drawCircle(cx + 4f * d, cabezaY - 2f * d, 1.8f * d, pincel)
                }
            }

            if (duerme) {
                pincel.color = CYAN
                pincel.textSize = 11f * d
                canvas.drawText("z", cx + 12f * d, cabezaY - 14f * d - (fase * 3f % 10f) * d, pincel)
                canvas.drawText("z", cx + 20f * d, cabezaY - 24f * d - (fase * 5f % 12f) * d, pincel)
            }
            canvas.restore()

            val g = globo
            if (g != null && !duerme) {
                pincel.color = CYAN
                val ancho = minOf(w - 4f * d, texto.measureText(g) + 14f * d)
                val caja = RectF((w - ancho) / 2f, 4f * d, (w + ancho) / 2f, 30f * d)
                canvas.drawRoundRect(caja, 8f * d, 8f * d, pincel)
                pincel.color = FONDO
                canvas.drawText(g, w / 2f, 20f * d, texto)
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    toqueAbajo = System.currentTimeMillis()
                    arrastro = false
                    ultimoToqueX = e.rawX
                    ultimoToqueY = e.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - ultimoToqueX
                    val dy = e.rawY - ultimoToqueY
                    if (!arrastro && (kotlin.math.abs(dx) > 8 * d || kotlin.math.abs(dy) > 8 * d)) {
                        arrastro = true
                        caminando = false
                    }
                    if (arrastro) {
                        x += dx
                        y += dy
                        mover(x.toInt(), y.toInt())
                        ultimoToqueX = e.rawX
                        ultimoToqueY = e.rawY
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val corto = System.currentTimeMillis() - toqueAbajo < 400
                    if (arrastro) {
                        ultimoPaseo = System.currentTimeMillis()
                    } else if (corto) {
                        if (duerme) aDormir() else alTocar?.invoke()
                    } else {
                        aDormir()
                    }
                }
            }
            return true
        }
    }
}
