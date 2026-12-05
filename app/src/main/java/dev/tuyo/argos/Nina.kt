package dev.tuyo.argos

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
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
 * Silueta dibujada con codigo: coleta, vestido, parpadeo, vaiven.
 * Camina sola, suelta globos con lo que siente y, agotada, se acuesta.
 *
 * Gestos: toque corto abre el panel, doble deshace, mantener pulsado
 * escucha. Arrastrar la mueve.
 */
object Nina {

    private const val ANCHO = 92
    private const val ALTO = 128
    private const val CYAN = 0xFF22D3EE.toInt()
    private const val FONDO = 0xFF0E1216.toInt()

    var alTocar: (() -> Unit)? = null
    var alDoble: (() -> Unit)? = null
    var alMantener: (() -> Unit)? = null

    private var ventana: View? = null
    private var wm: WindowManager? = null
    private var lp: WindowManager.LayoutParams? = null
    private var h: Handler? = null
    private var vista: Cuerpo? = null
    private var toques = 0

    fun encender(c: Context) {
        val m = Handler(Looper.getMainLooper())
        h = m
        m.post {
            ventana?.let { runCatching { wm?.removeView(it) } }
            ventana = null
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

    fun dormir() { h?.post { vista?.acostar(true) } }

    fun despertar() { h?.post { vista?.acostar(false) } }

    /** Cada tarea la cansa. Pasado el umbral se acuesta sola. */
    fun trabajo(c: Context) {
        val p = c.getSharedPreferences("nina", 0)
        val n = p.getInt("cansancio", 0) + 12
        p.edit().putInt("cansancio", n.coerceAtMost(100)).apply()
        if (n >= 80) {
            dormir()
            globo("tengo sueño")
        }
    }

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
        private var y = 300f * d
        private var globo: String? = null
        private var globoHasta = 0L
        private var ultimoPaseo = 0L
        private var proximoPaseo = 6000L
        private var proximoGlobo = 20000L
        private var ultimoDecaimiento = 0L
        private var abajo = 0L
        private var arrastro = false
        private var largo = false
        private var lx = 0f
        private var ly = 0f

        private val sostener = object : Runnable {
            override fun run() {
                if (!arrastro) {
                    largo = true
                    if (duerme) acostar(false) else Nina.alMantener?.invoke()
                }
            }
        }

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

                    val ahora = System.currentTimeMillis()
                    if (ahora - ultimoDecaimiento > 60000L) {
                        ultimoDecaimiento = ahora
                        val p = context.getSharedPreferences("nina", 0)
                        val n = p.getInt("cansancio", 0)
                        if (n > 0) p.edit().putInt("cansancio", n - 1).apply()
                        if (duerme && n <= 40) acostar(false)
                    }

                    if (!duerme && !caminando && ahora - ultimoPaseo > proximoPaseo) paseo()

                    if (!duerme && ahora > proximoGlobo) {
                        proximoGlobo = ahora + 35000L + (Math.random() * 30000L).toLong()
                        decirAlgo()
                    }

                    if (caminando) {
                        val paso = 2.4f * d
                        val nx = if (destino > x) x + paso else x - paso
                        x = if (destino > x) minOf(nx, destino) else maxOf(nx, destino)
                        mover(x.toInt(), y.toInt())
                        if (x == destino) {
                            caminando = false
                            ultimoPaseo = ahora
                            proximoPaseo = 9000L + (Math.random() * 12000L).toLong()
                        }
                    }

                    parpadeo += 0.05f
                    if (parpadeo > 4f) parpadeo = 0f
                    if (globo != null && ahora > globoHasta) globo = null

                    invalidate()
                    postDelayed(this, 33)
                }
            }, 33)
        }

        private fun decirAlgo() {
            val c = context
            val n = c.getSharedPreferences("nina", 0).getInt("cansancio", 0)
            val que = when {
                n >= 70 -> "tengo sueño"
                Curio.nivel(c) > 0.75 -> "tengo curiosidad"
                Fuentes.toca(c) -> "tengo hambre"
                else -> listOf("¿qué hacemos?", "aquí estoy", "te escucho").random()
            }
            globo(que)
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

        fun acostar(si: Boolean) {
            duerme = si
            caminando = false
            if (si) globo = null else globoHasta = 0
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
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    abajo = System.currentTimeMillis()
                    arrastro = false
                    largo = false
                    lx = e.rawX
                    ly = e.rawY
                    postDelayed(sostener, 450)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - lx
                    val dy = e.rawY - ly
                    if (!arrastro && (kotlin.math.abs(dx) > 8 * d || kotlin.math.abs(dy) > 8 * d)) {
                        arrastro = true
                        caminando = false
                        removeCallbacks(sostener)
                    }
                    if (arrastro) {
                        x += dx
                        y += dy
                        mover(x.toInt(), y.toInt())
                        lx = e.rawX
                        ly = e.rawY
                    }
                }
                MotionEvent.ACTION_UP -> {
                    removeCallbacks(sostener)
                    if (arrastro) {
                        ultimoPaseo = System.currentTimeMillis()
                    } else if (!largo) {
                        if (duerme) {
                            acostar(false)
                        } else {
                            val corto = System.currentTimeMillis() - abajo < 400
                            if (corto) {
                                toques++
                                postDelayed({
                                    if (toques == 1) alTocar?.invoke() else alDoble?.invoke()
                                    toques = 0
                                }, 260)
                            }
                        }
                    }
                }
                MotionEvent.ACTION_CANCEL -> removeCallbacks(sostener)
            }
            return true
        }
    }
}