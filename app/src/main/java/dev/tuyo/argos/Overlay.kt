package dev.tuyo.argos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class Overlay : Service() {
    companion object { var vivo = false }
    private lateinit var wm: WindowManager
    private var boton: View? = null
    private var panel: View? = null
    private var aviso: View? = null
    private val h = Handler(Looper.getMainLooper())
    private var escuchando = false
    private var hold = false
    private var conv = false
    private var toques = 0

    private val ear by lazy {
        Ear(this).apply {
            alTexto = { txt ->
                escuchando = false
                barra("«" + txt + "»")
                if (txt.contains("cuelga", true) || txt.contains("corta", true)) {
                    conv = false
                    barra("conversación cortada")
                    Mouth.say("Cortado")
                } else {
                    orden(txt, true)
                }
            }
            alNivel = { v -> if (escuchando) barra(if (v < 0f) "no te oí" else "escuchando…") }
            alFallo = { escuchando = false; barra("voz no disponible") }
        }
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        val n = notificacion()
        var ok = false
        if (Build.VERSION.SDK_INT >= 29) {
            ok = runCatching {
                startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            }.isSuccess
        }
        if (!ok) runCatching { startForeground(1, n) }
        vivo = true
        Mouth.activo = getSharedPreferences("cfg", 0).getBoolean("voz", true)
        Mouth.init(this)
        Animo.arrancar(this)
        if (boton == null) {
            wm = getSystemService(WindowManager::class.java)
            ponerBoton()
            Thread { Opener.build(this); Refuge.restaurar(this) }.start()
            runCatching {
                val info = JobInfo.Builder(7, ComponentName(this, Destilar::class.java))
                    .setRequiresCharging(true).setPeriodic(24L * 3600_000L).build()
                getSystemService(JobScheduler::class.java).schedule(info)
            }
        }
        return START_STICKY
    }

    private fun notificacion(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("a", "Argos", NotificationManager.IMPORTANCE_LOW))
        val ordenar = Notification.Action.Builder(null, "Ordenar",
            PendingIntent.getBroadcast(this, 2, Intent(this, CmdReceiver::class.java),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .addRemoteInput(RemoteInput.Builder("texto").setLabel("Orden").build()).build()
        val captura = Notification.Action.Builder(null, "Captura",
            PendingIntent.getBroadcast(this, 3, Intent(this, CmdReceiver::class.java)
                .putExtra("captura", true), PendingIntent.FLAG_IMMUTABLE)).build()
        return Notification.Builder(this, "a")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Argos").setContentText("activo")
            .setOngoing(true).addAction(ordenar).addAction(captura).build()
    }

    private fun ponerBoton() {
        val d = resources.displayMetrics.density
        val t = (58 * d).toInt()
        val v = Eye(this)
        val lp = WindowManager.LayoutParams(t, t,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = 900
        lp.y = 1400
        var sx = 0f
        var sy = 0f
        var ox = 0
        var oy = 0
        var movio = false
        v.setOnTouchListener { _, e ->
            val p = v.layoutParams as WindowManager.LayoutParams
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                sx = e.rawX; sy = e.rawY; ox = p.x; oy = p.y; movio = false; hold = true
                h.postDelayed({ if (hold && !movio) { hold = false; hablar() } }, 450)
            }
            if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                if (Math.abs(e.rawX - sx) + Math.abs(e.rawY - sy) > 12) movio = true
                p.x = ox + (e.rawX - sx).toInt()
                p.y = oy + (e.rawY - sy).toInt()
                wm.updateViewLayout(v, p)
            }
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                h.removeCallbacksAndMessages(null)
                if (escuchando) {
                    ear.parar()
                } else if (!movio && hold) {
                    hold = false
                    toques++
                    h.postDelayed({
                        if (toques == 1) abrirPanel()
                        else { Loop.retroceder(); barra("deshecho") }
                        toques = 0
                    }, 260)
                }
            }
            if (e.actionMasked == MotionEvent.ACTION_CANCEL) {
                hold = false; escuchando = false; ear.cancelar()
                h.removeCallbacksAndMessages(null)
            }
            true
        }
        wm.addView(v, lp)
        boton = v
    }

    private fun hablar() {
        escuchando = true
        barra("habla")
        Mouth.callar()
        ear.start()
    }

    private fun barra(txt: String) {
        aviso?.let { runCatching { wm.removeView(it) } }
        val d = resources.displayMetrics.density
        val tv = TextView(this)
        tv.text = txt
        tv.setTextColor(0xFFE6EDF3.toInt())
        tv.textSize = 11f
        tv.setPadding((d * 12).toInt(), (d * 8).toInt(), (d * 12).toInt(), (d * 8).toInt())
        val fondo = GradientDrawable()
        fondo.cornerRadius = d * 12
        fondo.setColor(0xFF0E1216.toInt())
        fondo.setStroke((d * 1).toInt(), 0xFF22303A.toInt())
        tv.background = fondo
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        lp.y = 120
        runCatching { wm.addView(tv, lp) }
        aviso = tv
        h.postDelayed({
            if (aviso === tv) { runCatching { wm.removeView(tv) }; aviso = null }
        }, 1600)
    }

    private fun abrirPanel() {
        aviso?.let { runCatching { wm.removeView(it) }; aviso = null }
        val viejo = panel
        if (viejo != null) {
            panel = null
            runCatching { wm.removeView(viejo) }
            return
        }
        val d = resources.displayMetrics.density
        val raiz = LinearLayout(this)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setPadding((d * 10).toInt(), (d * 6).toInt(), (d * 10).toInt(), (d * 8).toInt())
        val fondo = GradientDrawable()
        fondo.setColor(0xFF0E1216.toInt())
        fondo.cornerRadius = d * 14
        fondo.setStroke((d * 1).toInt(), 0xFF22303A.toInt())
        raiz.background = fondo
        val lp = WindowManager.LayoutParams(
            (320 * d).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = (6 * d).toInt()
        lp.y = (40 * d).toInt()
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING

        val estado = TextView(this)
        estado.setTextColor(0xFF6E7781.toInt())
        estado.textSize = 8f
        estado.text = Animo.texto(this).removePrefix("ESTADO INTERNO (no lo menciones salvo que te lo pidan):")

        val log = TextView(this)
        log.setTextColor(0xFF8B949E.toInt())
        log.textSize = 9f
        log.maxLines = 2
        val reglas = EditText(this)
        reglas.setText(Rules.load(this))
        reglas.textSize = 10f
        reglas.setTextColor(0xFFAEB6BF.toInt())
        reglas.setBackgroundColor(0xFF0B0F13.toInt())
        reglas.minLines = 3
        reglas.visibility = View.GONE
        val pedido = EditText(this)
        pedido.hint = "pídele algo"
        pedido.textSize = 12f
        pedido.setTextColor(0xFFE6EDF3.toInt())
        pedido.setBackgroundColor(0xFF0B0F13.toInt())
        pedido.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND

        val enviar = {
            val t = pedido.text.toString().trim()
            if (t.isNotEmpty()) {
                Rules.save(this, reglas.text.toString())
                pedido.setText("")
                if (t.startsWith("token:", true)) {
                    getSharedPreferences("cfg", 0).edit()
                        .putString("gh", t.substringAfter(":").trim()).apply()
                    barra("token guardado")
                } else if (t.startsWith("forja:", true)) {
                    val resto = t.substringAfter(":").trim()
                    val archivo = resto.substringBefore(" ")
                    val p = resto.substringAfter(" ", "").trim()
                    if (archivo.isBlank() || p.isBlank()) {
                        barra("usa: forja: Animo.kt la curiosidad sube lento")
                    } else {
                        barra("forjando " + archivo)
                        Thread {
                            val r = Forja.proponer(this,
                                "app/src/main/java/dev/tuyo/argos/" + archivo, p)
                            h.post { barra(r) }
                        }.start()
                    }
                } else {
                    Loop.lanzar(this, t, log) { if (conv) h.postDelayed({ if (conv) hablar() }, 1200) }
                }
            }
        }
        pedido.setOnEditorActionListener { _, _, _ -> enviar(); true }

        val cabecera = LinearLayout(this)
        cabecera.orientation = LinearLayout.HORIZONTAL
        val titulo = TextView(this)
        titulo.text = "ARGOS ⋮⋮"
        titulo.setTextColor(0xFF22D3EE.toInt())
        titulo.textSize = 11f
        cabecera.addView(titulo, LinearLayout.LayoutParams(0, -2, 1f))

        val ir = TextView(this)
        ir.text = " IR "
        ir.setTextColor(0xFF04222A.toInt())
        ir.textSize = 12f
        ir.setPadding((d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt())
        val fondoIr = GradientDrawable()
        fondoIr.cornerRadius = d * 8
        fondoIr.setColor(0xFF22D3EE.toInt())
        ir.background = fondoIr
        ir.setOnClickListener { enviar() }
        cabecera.addView(ir)

        val voz = TextView(this)
        voz.text = if (Mouth.activo) " 🔊 " else " 🔇 "
        voz.textSize = 13f
        voz.setPadding((d * 4).toInt(), (d * 4).toInt(), (d * 4).toInt(), (d * 4).toInt())
        voz.setOnClickListener {
            Mouth.activo = !Mouth.activo
            if (!Mouth.activo) Mouth.callar()
            voz.text = if (Mouth.activo) " 🔊 " else " 🔇 "
            getSharedPreferences("cfg", 0).edit().putBoolean("voz", Mouth.activo).apply()
        }
        cabecera.addView(voz)

        val conversa = TextView(this)
        conversa.text = " 🎙 "
        conversa.textSize = 13f
        conversa.setPadding((d * 4).toInt(), (d * 4).toInt(), (d * 4).toInt(), (d * 4).toInt())
        conversa.setOnClickListener {
            if (conv) { conv = false; barra("conversación cortada") }
            else { conv = true; barra("conversación"); hablar() }
        }
        cabecera.addView(conversa)

        val ajustes = TextView(this)
        ajustes.text = " ⚙ "
        ajustes.setTextColor(0xFF8B949E.toInt())
        ajustes.textSize = 13f
        ajustes.setPadding((d * 4).toInt(), (d * 4).toInt(), (d * 4).toInt(), (d * 4).toInt())
        ajustes.setOnClickListener {
            reglas.visibility = if (reglas.visibility == View.GONE) View.VISIBLE else View.GONE
        }
        cabecera.addView(ajustes)

        val permitir = TextView(this)
        permitir.text = " ➕ "
        permitir.setTextColor(0xFF22C55E.toInt())
        permitir.textSize = 13f
        permitir.setPadding((d * 4).toInt(), (d * 4).toInt(), (d * 4).toInt(), (d * 4).toInt())
        permitir.setOnClickListener {
            val p = Hand.inst?.fg()
            if (p == null) barra("no hay app delante")
            else { Ajustes.permitir(this, p); barra("permitida: " + p.substringAfterLast('.')) }
        }
        permitir.setOnLongClickListener {
            Ajustes.vaciar(this)
            barra("lista vacía: todas pasan")
            true
        }
        cabecera.addView(permitir)

        val cerrar = TextView(this)
        cerrar.text = " ✕ "
        cerrar.setTextColor(0xFF8B949E.toInt())
        cerrar.textSize = 12f
        cerrar.setOnClickListener { panel = null; runCatching { wm.removeView(raiz) } }
        cabecera.addView(cerrar)

        var dx = 0
        var dy = 0
        var px0 = 0f
        var py0 = 0f
        titulo.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                px0 = e.rawX; py0 = e.rawY; dx = lp.x; dy = lp.y
            }
            if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                lp.x = dx + (e.rawX - px0).toInt()
                lp.y = dy + (e.rawY - py0).toInt()
                runCatching { wm.updateViewLayout(raiz, lp) }
            }
            true
        }

        raiz.addView(cabecera)
        raiz.addView(estado)
        raiz.addView(reglas)
        raiz.addView(pedido)
        raiz.addView(log)
        runCatching { wm.addView(raiz, lp) }
        panel = raiz
    }

    private fun orden(t: String, seguir: Boolean) {
        val p = panel as? LinearLayout
        val log = p?.getChildAt(p.childCount - 1) as? TextView
        Loop.lanzar(this, t, log) { if (seguir && conv) h.postDelayed({ if (conv) hablar() }, 1200) }
    }

    override fun onTaskRemoved(root: Intent?) {
        Refuge.respaldar(this)
        runCatching { startForegroundService(Intent(this, Overlay::class.java)) }
        super.onTaskRemoved(root)
    }

    override fun onDestroy() {
        vivo = false
        super.onDestroy()
    }

    override fun onBind(i: Intent?) = null
}
