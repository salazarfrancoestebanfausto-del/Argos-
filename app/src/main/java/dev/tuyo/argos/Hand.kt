package dev.tuyo.argos

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import android.widget.LinearLayout
import android.widget.TextView

class Hand : AccessibilityService() {

    companion object { var inst: Hand? = null }

    var alTocar: (() -> Unit)? = null
    var ultimoToque = 0L

    override fun onServiceConnected() {
        inst = this
        Nutricion.siToca(this) { }
        Preguntas.siToca(this)
        Informe.siToca(this)
    }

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

    /** Toca por texto del nodo. Mas fiable que la coordenada. */
    fun tocarTexto(buscado: String): Boolean {
        val raiz = rootInActiveWindow ?: return false
        val cola = ArrayDeque<AccessibilityNodeInfo>()
        cola.add(raiz)
        var vistos = 0
        val b = buscado.lowercase().trim()
        if (b.isBlank()) return false
        while (cola.isNotEmpty() && vistos < 150) {
            val n = cola.removeFirst() ?: continue
            vistos++
            val t = (n.text ?: n.contentDescription)?.toString()?.lowercase()?.trim()
            if (!t.isNullOrBlank() && (t == b || t.contains(b) || b.contains(t))) {
                if (n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                val p = n.parent
                if (p != null && p.isClickable &&
                    p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { cola.add(it) }
        }
        return false
    }

    fun back() = performGlobalAction(GLOBAL_ACTION_BACK)

    fun pantalla(): String {
        val raiz = rootInActiveWindow ?: return ""
        val m = resources.displayMetrics
        val sb = StringBuilder()
        var n = 0
        fun recorrer(nodo: AccessibilityNodeInfo?, prof: Int) {
            if (nodo == null || n >= 40 || prof > 14) return
            val r = android.graphics.Rect()
            nodo.getBoundsInScreen(r)
            val txt = (nodo.text ?: nodo.contentDescription)?.toString()?.trim()
            val acc = nodo.isClickable || nodo.isEditable
            if (!txt.isNullOrEmpty() || acc) {
                sb.append(n++).append(if (acc) " [accion] " else " [texto] ")
                    .append("\"").append(txt ?: "").append("\" (")
                    .append(r.centerX() * 1000 / m.widthPixels).append(",")
                    .append(r.centerY() * 1000 / m.heightPixels).append(")\n")
            }
            for (i in 0 until nodo.childCount) recorrer(nodo.getChild(i), prof + 1)
        }
        recorrer(raiz, 0)
        return sb.toString().take(1800)
    }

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

    private const val UMBRAL = 6

    private val SIEMPRE = listOf(
        "borrar", "eliminar", "pagar", "comprar", "enviar", "llamar",
        "publicar", "bloquear", "archivar", "compartir"
    )
    private val PERSONALES = listOf(
        "whatsapp", "telegram", "gmail", "mail", "correo", "instagram",
        "facebook", "messenger", "banco", "bank", "nequi", "daviplata",
        "sms", "telefono", "contacto", "galeria", "fotos"
    )

    private var barra: View? = null

    fun personalApp(pkg: String?): Boolean {
        val p = (pkg ?: "").lowercase()
        return PERSONALES.any { p.contains(it) }
    }

    fun personal(a: Action): Boolean {
        val t = a.text.lowercase()
        val p = a.pkg.lowercase()
        return SIEMPRE.any { t.contains(it) } ||
            PERSONALES.any { p.contains(it) || t.contains(it) }
    }

    private fun dice(a: Action): String {
        val t = a.text.trim()
        return when (a.type) {
            "tap" -> if (t.isNotBlank()) "pulsar «" + t + "»" else "pulsar ahí"
            "type" -> "escribir «" + t + "»"
            "open" -> "abrir «" + t + "»"
            "back" -> "volver atrás"
            "swipe" -> "deslizar"
            else -> a.type
        }
    }

    fun pedir(c: Context, a: Action, r: (Boolean) -> Unit) {
        val k = a.type + "|" + a.pkg
        val n = Memoria.contar(c, k)
        val per = personal(a)
        val app = a.pkg.substringAfterLast('.')
        val donde = if (app.isNotBlank()) " en " + app else ""
        val dicho = "Voy a " + dice(a) + donde + ". ¿Sí?"
        Decir.say(c, if (per) "Es personal. " + dicho else dicho)

        if (!per && n >= UMBRAL) { mostrar(c, a, 2) { r(it) }; return }
        mostrar(c, a, if (per || n == 0) 5 else 3) { ok ->
            if (ok) Memoria.aprobar(c, k)
            r(ok)
        }
    }

    private fun mostrar(c: Context, a: Action, seg: Int, r: (Boolean) -> Unit) {
        val wm = c.getSystemService(WindowManager::class.java)
        val h = Handler(Looper.getMainLooper())
        val d = c.resources.displayMetrics.density

        val raiz = LinearLayout(c)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setPadding((d * 10).toInt(), (d * 10).toInt(), (d * 10).toInt(), (d * 10).toInt())
        val fondo = GradientDrawable()
        fondo.cornerRadius = d * 18
        fondo.setColor(0xFF0E1216.toInt())
        fondo.setStroke((d * 1).toInt(), 0xFF22303A.toInt())
        raiz.background = fondo

        val que = TextView(c)
        que.text = a.describe()
        que.setTextColor(0xFFE6EDF3.toInt())
        que.textSize = 10f

        val porque = TextView(c)
        porque.text = if (personal(a)) "personal · " + a.pkg else a.pkg
        porque.setTextColor(if (personal(a)) 0xFFFF8AD0.toInt() else 0xFF6E7781.toInt())
        porque.textSize = 8f

        val cuenta = TextView(c)
        cuenta.setTextColor(0xFF22D3EE.toInt())
        cuenta.textSize = 9f

        val fila = LinearLayout(c)
        fila.orientation = LinearLayout.HORIZONTAL

        val no = TextView(c)
        no.text = "  No  "
        no.setTextColor(0xFF8B949E.toInt())
        no.textSize = 11f
        no.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        no.setOnClickListener { cerrar(wm); r(false) }

        val si = TextView(c)
        si.text = "  Sí  "
        si.setTextColor(0xFF04222A.toInt())
        si.textSize = 11f
        si.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        val fondoSi = GradientDrawable()
        fondoSi.cornerRadius = d * 8
        fondoSi.setColor(0xFF22D3EE.toInt())
        si.background = fondoSi
        si.setOnClickListener { cerrar(wm); r(true) }

        fila.addView(no, LinearLayout.LayoutParams(0, -2, 1f))
        fila.addView(si, LinearLayout.LayoutParams(0, -2, 1.4f))

        raiz.addView(que)
        raiz.addView(porque)
        raiz.addView(cuenta)
        raiz.addView(fila)

        porque.setOnLongClickListener {
            cerrar(wm)
            Memoria.olvidar(c, a.type + "|" + a.pkg)
            r(true)
            true
        }

        val lp = WindowManager.LayoutParams(
            (d * 215).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.BOTTOM or Gravity.START
        lp.x = (d * 12).toInt()
        lp.y = (d * 12).toInt()

        runCatching { wm.addView(raiz, lp) }.onFailure { r(true); return }
        barra = raiz

        var resto = seg
        cuenta.text = "se aprueba en " + resto + "s"
        val tic = object : Runnable {
            override fun run() {
                resto--
                if (resto <= 0) { cerrar(wm); r(true); return }
                cuenta.text = "se aprueba en " + resto + "s"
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