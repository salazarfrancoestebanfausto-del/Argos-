package dev.tuyo.argos

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

object Nina {

    private const val ANCHO = 108
    private const val ALTO = 156
    private const val FONDO = 0xFF0E1216.toInt()

    private val GRUNIDOS = listOf("¡ey!", "¿qué haces?", "así no", "despacio", "oye")
    private val DESPIERTA = listOf("ya voy", "¿qué?", "estoy", "mmm", "aquí")
    private val DUERME = listOf("a dormir", "hasta luego", "me acuesto", "ya")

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

    fun animo(n: Int) { h?.post { vista?.caracter = n } }

    fun dormir() { h?.post { vista?.acostar(true) } }

    fun despertar() { h?.post { vista?.acostar(false) } }

    fun trabajo(c: Context) {
        val p = c.getSharedPreferences("nina", 0)
        val n = p.getInt("cansancio", 0) + 12
        p.edit().putInt("cansancio", n.coerceAtMost(100)).apply()
        if (n >= 80) {
            dormir()
            globo(DUERME.random())
        }
    }

    @SuppressLint("ViewConstructor")
    private class Cuerpo(
        c: Context,
        private val mover: (Int, Int) -> Unit
    ) : View(c) {

        private val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
        private val texto = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pelo = Paint(Paint.ANTI_ALIAS_FLAG)
        private val camino = Path()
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
        private var proximoGlobo = 14000L
        private var ultimoDecaimiento = 0L
        private var ultimaVez = 0L
        private var aburrida = false
        private var abajo = 0L
        private var arrastro = false
        private var largo = false
        private var lx = 0f
        private var ly = 0f
        var caracter = 0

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
            ultimaVez = System.currentTimeMillis()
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
                        proximoGlobo = ahora + 22000L + (Math.random() * 20000L).toLong()
                        decirAlgo()
                    }

                    if (!duerme && !aburrida && ahora - ultimaVez > 900_000L) {
                        aburrida = true
                        globo("me aburro")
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
                caracter == 1 -> "ando perdida"
                else -> listOf(
                    "¿qué hacemos?", "aquí estoy", "esto es mi casa",
                    "te escucho", "¿me das algo?", "estoy en casa"
                ).random()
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
            globoHasta = System.currentTimeMillis() + 4600
            ultimaVez = System.currentTimeMillis()
            aburrida = false
            invalidate()
        }

        fun acostar(si: Boolean) {
            duerme = si
            caminando = false
            globo(if (si) DUERME.random() else DESPIERTA.random())
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val hh = height.toFloat()
            val base = hh - 8f * d

            canvas.save()
            if (duerme) canvas.rotate(-72f, w / 2f, base)

            val cx = w / 2f
            val cabezaY = base - 92f * d
            val r = 17f * d
            val vaiven = kotlin.math.sin(fase) * 3f * d
            val brazo = kotlin.math.sin(fase) * 2.5f * d

            val piel = 0xFFFBE3D6.toInt()
            val tela = 0xFF3E2E5C.toInt()
            val falda = 0xFF5B3E7A.toInt()
            val media = 0xFF241E33.toInt()
            val oro = 0xFFF2C94C.toInt()

            pelo.shader = LinearGradient(
                0f, cabezaY - 30f * d, 0f, base,
                intArrayOf(0xFFF8F8FD.toInt(), 0xFFFFC6EA.toInt(), 0xFFFF8AD0.toInt()),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)

            pincel.style = Paint.Style.FILL

            camino.reset()
            camino.addOval(
                RectF(cx - r * 1.6f, cabezaY - r * 1.2f, cx + r * 1.6f, base - 4f * d),
                Path.Direction.CW)
            canvas.drawPath(camino, pelo)

            camino.reset()
            camino.moveTo(cx - r * 1.4f, cabezaY)
            camino.quadTo(cx - r * 3f + vaiven, cabezaY + 40f * d, cx - r * 2f, base - 2f * d)
            camino.lineTo(cx - r * 0.8f, base - 10f * d)
            camino.close()
            canvas.drawPath(camino, pelo)

            camino.reset()
            camino.moveTo(cx + r * 1.4f, cabezaY)
            camino.quadTo(cx + r * 3f - vaiven, cabezaY + 40f * d, cx + r * 2f, base - 2f * d)
            camino.lineTo(cx + r * 0.8f, base - 10f * d)
            camino.close()
            canvas.drawPath(camino, pelo)

            pincel.color = media
            pincel.strokeWidth = 5.5f * d
            pincel.style = Paint.Style.STROKE
            canvas.drawLine(cx - 5f * d, base - 30f * d, cx - 6f * d + vaiven, base - 4f * d, pincel)
            canvas.drawLine(cx + 5f * d, base - 30f * d, cx + 6f * d - vaiven, base - 4f * d, pincel)
            pincel.style = Paint.Style.FILL
            pincel.color = 0xFF17121F.toInt()
            canvas.drawOval(RectF(cx - 9f * d, base - 6f * d, cx - 2f * d, base), pincel)
            canvas.drawOval(RectF(cx + 2f * d, base - 6f * d, cx + 9f * d, base), pincel)

            pincel.color = falda
            camino.reset()
            camino.moveTo(cx - 8f * d, base - 54f * d)
            camino.lineTo(cx + 8f * d, base - 54f * d)
            camino.quadTo(cx + 17f * d, base - 42f * d, cx + 19f * d, base - 30f * d)
            camino.quadTo(cx, base - 26f * d, cx - 19f * d, base - 30f * d)
            camino.quadTo(cx - 17f * d, base - 42f * d, cx - 8f * d, base - 54f * d)
            camino.close()
            canvas.drawPath(camino, pincel)

            pincel.color = 0xFF4A3265.toInt()
            pincel.strokeWidth = 1.2f * d
            pincel.style = Paint.Style.STROKE
            for (i in -1..1) {
                canvas.drawLine(cx + i * 6f * d, base - 52f * d, cx + i * 11f * d, base - 29f * d, pincel)
            }
            pincel.style = Paint.Style.FILL

            pincel.color = tela
            camino.reset()
            camino.moveTo(cx - 10f * d, base - 74f * d)
            camino.quadTo(cx - 12f * d, base - 62f * d, cx - 8f * d, base - 53f * d)
            camino.lineTo(cx + 8f * d, base - 53f * d)
            camino.quadTo(cx + 12f * d, base - 62f * d, cx + 10f * d, base - 74f * d)
            camino.quadTo(cx, base - 78f * d, cx - 10f * d, base - 74f * d)
            camino.close()
            canvas.drawPath(camino, pincel)

            pincel.color = 0xFF2E2244.toInt()
            camino.reset()
            camino.moveTo(cx - 10f * d, base - 74f * d)
            camino.lineTo(cx - 3f * d, base - 66f * d)
            camino.lineTo(cx - 1f * d, base - 70f * d)
            camino.close()
            camino.moveTo(cx + 10f * d, base - 74f * d)
            camino.lineTo(cx + 3f * d, base - 66f * d)
            camino.lineTo(cx + 1f * d, base - 70f * d)
            camino.close()
            canvas.drawPath(camino, pincel)

            pincel.color = piel
            pincel.strokeWidth = 4.2f * d
            pincel.style = Paint.Style.STROKE
            canvas.drawLine(cx - 9f * d, base - 73f * d, cx - 15f * d + brazo, base - 54f * d, pincel)
            canvas.drawLine(cx + 9f * d, base - 73f * d, cx + 15f * d - brazo, base - 54f * d, pincel)
            pincel.style = Paint.Style.FILL
            canvas.drawCircle(cx - 15.5f * d + brazo, base - 52f * d, 2.6f * d, pincel)
            canvas.drawCircle(cx + 15.5f * d - brazo, base - 52f * d, 2.6f * d, pincel)

            pincel.color = oro
            camino.reset()
            camino.moveTo(cx, base - 66f * d)
            camino.lineTo(cx - 5f * d, base - 70f * d)
            camino.lineTo(cx - 3f * d, base - 62f * d)
            camino.close()
            camino.moveTo(cx, base - 66f * d)
            camino.lineTo(cx + 5f * d, base - 70f * d)
            camino.lineTo(cx + 3f * d, base - 62f * d)
            camino.close()
            canvas.drawPath(camino, pincel)

            pincel.color = piel
            canvas.drawRect(cx - 3f * d, cabezaY + r * 0.8f, cx + 3f * d, base - 74f * d, pincel)
            canvas.drawCircle(cx, cabezaY, r, pincel)

            pincel.color = 0xFFF8F8FD.toInt()
            camino.reset()
            camino.addArc(
                RectF(cx - r * 1.1f, cabezaY - r * 1.3f, cx + r * 1.1f, cabezaY + r * 0.5f),
                180f, 180f)
            camino.close()
            canvas.drawPath(camino, pelo)

            pincel.color = oro
            camino.reset()
            val cw = r * 1.5f
            val cy = cabezaY - r * 1.1f
            camino.moveTo(cx - cw, cy)
            for (i in 0..4) {
                camino.lineTo(cx - cw + (cw * 2f / 4f) * i, if (i % 2 == 0) cy - 7f * d else cy)
            }
            camino.lineTo(cx + cw, cy)
            camino.lineTo(cx, cy + 6f * d)
            camino.close()
            canvas.drawPath(camino, pincel)

            if (!duerme) {
                pincel.color = 0xFF3B1E2A.toInt()
                pincel.strokeWidth = 1.8f * d
                pincel.style = Paint.Style.STROKE
                if (caracter == 1) {
                    canvas.drawLine(cx - 9f * d, cabezaY - 7f * d, cx - 3f * d, cabezaY - 4f * d, pincel)
                    canvas.drawLine(cx + 3f * d, cabezaY - 4f * d, cx + 9f * d, cabezaY - 7f * d, pincel)
                } else if (caracter == 2) {
                    canvas.drawLine(cx - 9f * d, cabezaY - 5f * d, cx - 3f * d, cabezaY - 5f * d, pincel)
                    canvas.drawLine(cx + 3f * d, cabezaY - 5f * d, cx + 9f * d, cabezaY - 5f * d, pincel)
                } else {
                    canvas.drawLine(cx - 9f * d, cabezaY - 6f * d, cx - 3f * d, cabezaY - 7f * d, pincel)
                    canvas.drawLine(cx + 3f * d, cabezaY - 7f * d, cx + 9f * d, cabezaY - 6f * d, pincel)
                }
                pincel.style = Paint.Style.FILL

                if (parpadeo > 2.7f) {
                    pincel.color = 0xFF3B1E2A.toInt()
                    pincel.strokeWidth = 2f * d
                    pincel.style = Paint.Style.STROKE
                    canvas.drawLine(cx - 8f * d, cabezaY + 2f * d, cx - 3f * d, cabezaY + 2f * d, pincel)
                    canvas.drawLine(cx + 3f * d, cabezaY + 2f * d, cx + 8f * d, cabezaY + 2f * d, pincel)
                    pincel.style = Paint.Style.FILL
                } else {
                    pincel.color = 0xFFFF4D6D.toInt()
                    canvas.drawOval(
                        RectF(cx - 8f * d, cabezaY - 3f * d, cx - 2f * d, cabezaY + 5f * d), pincel)
                    canvas.drawOval(
                        RectF(cx + 2f * d, cabezaY - 3f * d, cx + 8f * d, cabezaY + 5f * d), pincel)
                    pincel.color = 0xFFFFFFFF.toInt()
                    canvas.drawCircle(cx - 6.5f * d, cabezaY, 1.4f * d, pincel)
                    canvas.drawCircle(cx + 3.5f * d, cabezaY, 1.4f * d, pincel)
                }

                if (caracter == 1) {
                    pincel.color = 0x55FF8AD0
                    canvas.drawCircle(cx - 11f * d, cabezaY + 7f * d, 3f * d, pincel)
                    canvas.drawCircle(cx + 11f * d, cabezaY + 7f * d, 3f * d, pincel)
                }

                pincel.color = 0xFFB07A6A.toInt()
                pincel.strokeWidth = 1.2f * d
                pincel.style = Paint.Style.STROKE
                if (caracter == 1) {
                    camino.reset()
                    camino.moveTo(cx - 4f * d, cabezaY + 11f * d)
                    camino.quadTo(cx, cabezaY + 8f * d, cx + 4f * d, cabezaY + 11f * d)
                    canvas.drawPath(camino, pincel)
                } else if (caracter == 2) {
                    canvas.drawOval(
                        RectF(cx - 2.5f * d, cabezaY + 8f * d, cx + 2.5f * d, cabezaY + 14f * d), pincel)
                } else {
                    canvas.drawLine(cx - 2f * d, cabezaY + 10f * d, cx + 2f * d, cabezaY + 10f * d, pincel)
                }
                pincel.style = Paint.Style.FILL
            } else {
                pincel.color = 0xFFFF8AD0.toInt()
                pincel.textSize = 11f * d
                canvas.drawText("z", cx + 14f * d, cabezaY - 16f * d - (fase * 3f % 10f) * d, pincel)
                canvas.drawText("z", cx + 22f * d, cabezaY - 26f * d - (fase * 5f % 12f) * d, pincel)
            }
            canvas.restore()

            val g = globo
            if (g != null && !duerme) {
                pincel.color = 0xFFFF8AD0.toInt()
                val ancho = minOf(w - 4f * d, texto.measureText(g.take(40)) + 16f * d)
                val caja = RectF((w - ancho) / 2f, 4f * d, (w + ancho) / 2f, 34f * d)
                canvas.drawRoundRect(caja, 12f * d, 12f * d, pincel)
                pincel.color = FONDO
                canvas.drawText(g.take(40), w / 2f, 22f * d, texto)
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
                        globo(GRUNIDOS.random())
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