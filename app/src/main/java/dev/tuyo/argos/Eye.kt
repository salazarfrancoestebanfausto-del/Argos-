package dev.tuyo.argos

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.View

class Eye(c: Context) : View(c) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF22D3EE.toInt()
    }
    private var alpha = 255
    private val h = Handler(Looper.getMainLooper())
    private val parpadeo = object : Runnable {
        override fun run() {
            alpha = if (alpha == 255) 110 else 255
            invalidate()
            h.postDelayed(this, 850)
        }
    }

    init {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF0F1418.toInt())
            setStroke(4, 0x9922D3EE.toInt())
        }
        h.post(parpadeo)
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val hh = height.toFloat()
        val cx = w / 2f
        val cy = hh / 2f
        val s = Math.min(w, hh) / 40f

        p.alpha = alpha / 2
        for (a in listOf(-60f, -30f, 0f, 30f, 60f)) {
            val r = Math.toRadians((a - 90).toDouble())
            cv.drawLine(
                cx + Math.cos(r).toFloat() * 15 * s, cy + Math.sin(r).toFloat() * 15 * s,
                cx + Math.cos(r).toFloat() * 19 * s, cy + Math.sin(r).toFloat() * 19 * s, p
            )
        }
        p.alpha = alpha
        val ojo = Path().apply {
            moveTo(cx - 15 * s, cy)
            quadTo(cx, cy - 11 * s, cx + 15 * s, cy)
            quadTo(cx, cy + 11 * s, cx - 15 * s, cy)
            close()
        }
        cv.drawPath(ojo, p)
        cv.drawCircle(cx, cy, 4.5f * s, p)
        p.style = Paint.Style.FILL
        cv.drawCircle(cx, cy, 1.6f * s, p)
        p.style = Paint.Style.STROKE
    }
}
