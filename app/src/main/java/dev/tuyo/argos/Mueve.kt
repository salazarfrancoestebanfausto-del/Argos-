package dev.tuyo.argos

import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/**
 * Mueve. Arrastre para una vista de overlay.
 *
 * Va sobre una parte concreta de la tarjeta, no sobre toda ella, para que
 * los botones de dentro sigan recibiendo sus toques.
 */
object Mueve {

    fun arrastrable(
        w: WindowManager,
        v: View,
        params: WindowManager.LayoutParams?,
        alSoltar: (() -> Unit)? = null
    ) {
        var dx = 0
        var dy = 0
        var px = 0f
        var py = 0f
        var movio = false

        v.setOnTouchListener { _, e ->
            val p = params ?: return@setOnTouchListener false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    px = e.rawX
                    py = e.rawY
                    dx = p.x
                    dy = p.y
                    movio = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (kotlin.math.abs(e.rawX - px) + kotlin.math.abs(e.rawY - py) > 16) {
                        movio = true
                        p.x = dx + (e.rawX - px).toInt()
                        p.y = dy + (e.rawY - py).toInt()
                        runCatching { w.updateViewLayout(v, p) }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (movio) alSoltar?.invoke()
                }
            }
            true
        }
    }
}
