package dev.tuyo.argos

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class Hand : AccessibilityService() {

    companion object { var inst: Hand? = null }

    var alTocar: (() -> Unit)? = null
    var ultimoToque = 0L

    override fun onServiceConnected() { inst = this }
    override fun onDestroy() { inst = null; super.onDestroy() }

    fun fg(): String? = rootInActiveWindow?.packageName?.toString()

    fun tap(x: Float, y: Float, cb: (Boolean) -> Unit) =
        g(Path().apply { moveTo(x, y) }, 60, cb)

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, cb: (Boolean) -> Unit) =
        g(Path().apply { moveTo(x1, y1); lineTo(x2, y2) }, 320, cb)

    private fun g(p: Path, dur: Long, cb: (Boolean) -> Unit) {
        runCatching {
            val gd = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p, 0, dur)).build()
            cb(dispatchGesture(gd, null, null))
        }.onFailure { cb(false) }
    }

    fun type(t: String): Boolean {
        val n = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (n != null) {
            val b = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t)
            }
            if (n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) return true
        }
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("argos", t))
        return true
    }

    fun back() = performGlobalAction(GLOBAL_ACTION_BACK)

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        when (e?.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                ultimoToque = SystemClock.elapsedRealtime()
                alTocar?.invoke()
            }
        }
    }

    override fun onInterrupt() {}
}

object Consentimiento {

    private val SIEMPRE = setOf("borrar", "pagar")
    private const val UMBRAL = 6
    private var barra: View? = null

    fun pedir(c: Context, a: Action, r: (Boolean) -> Unit) {
        val k = a.type + "|" + a.pkg
        val n = Memoria.contar(c, k)
        if (a.type !in SIEMPRE && n >= UMBRAL) { mostrar(c, a, 2) { r(it) }; return }
        mostrar(c, a, if (n == 0) 5 else 3) { ok ->
            if (ok) Memoria.aprobar(c, k)
            r(ok)
        }
    }

    private fun mostrar(c: Context, a: Action, seg: Int, r: (Boolean) -> Unit) {
        val wm = c.getSystemService(WindowManager::class.java)
        val h = Handler(Looper.getMainLooper())
        val d = c.resources.displayMetrics.density

        val raiz = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((d * 10).toInt(), (d * 10).toInt(), (d * 10).toInt(), (d * 10).toInt())
            background = GradientDrawable().apply {
                cornerRadius = d * 14
                setColor(0xFF0E1216.toInt())
                setStroke((d * 1).toInt(), 0xFF22303A.toInt())
            }
        }

        val que = TextView(c).apply {
            text = a.describe()
            setTextColor(0xFFE6EDF3.toInt())
            textSize = 10f
        }
        val porque = TextView(c).apply {
            text = if (a.pkg.isNotBlank()) a.pkg else "orden del dueño"
            setTextColor(0xFF6E7781.toInt())
            textSize = 8f
        }
        val cuenta = TextView(c).apply {
            setTextColor(0xFF22D3EE.toInt())
            textSize = 9f
        }

        val fila = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        val no = Button(c).apply {
            text = "No"; textSize = 10f
            setOnClickListener { cerrar(wm); r(false) }
        }
        val si = Button(c).apply {
            text = "Sí"; textSize = 10f
            setOnClickListener { cerrar(wm); r(true) }
        }
        fila.addView(no, LinearLayout.LayoutParams(0, (d * 34).toInt(), 1f))
        fila.addView(si, LinearLayout.LayoutParams(0, (d * 34).toInt(), 1.4f))

        raiz.addView(que)
        raiz.addView(porque)
        raiz.addView(cuenta)
        raiz.addView(fila)

        porque.setOnLongClickListener {
            cerrar(wm); Memoria.olvidar(c, a.type + "|" + a.pkg); r(true); true
        }

        val lp = WindowManager.LayoutParams(
            (d * 210).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM or Gravity.START; x = (d * 12).toInt(); y = (d * 12).toInt() }

        runCatching { wm.addView(raiz, lp) }.onFailure { r(true); return }
        barra = raiz

        var resto = seg
        cuenta.text = "se aprueba en ${resto}s"
        val tic = object : Runnable {
            override fun run() {
                resto--
                if (resto <= 0) { cerrar(wm); r(true); return }
                cuenta.text = "se aprueba en ${resto}s"
                h.postDelayed(this, 1000)
            }
        }
        h.postDelayed(tic, 1000)
    }

    private fun cerrar(wm: WindowManager) {
        barra?.let { runCatching { wm.removeView(it) } }
        barra = null
    }
}
