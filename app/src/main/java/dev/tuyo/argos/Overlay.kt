package dev.tuyo.argos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class Overlay : Service() {

    companion object { var vivo = false }

    private lateinit var wm: WindowManager
    private var boton: View? = null
    private var panel: View? = null
    private var estado: View? = null
    private val h = Handler(Looper.getMainLooper())

    @Volatile private var corriendo = false
    private var escuchando = false
    private var hold = false

    private val ear by lazy {
        Ear(this).apply {
            alTexto = { txt -> escuchando = false; barra("«" + txt + "»"); orden(txt) }
            alNivel = { v ->
                if (escuchando) barra(if (v < 0f) "no te oí" else "escuchando…")
            }
            alFallo = { f ->
                escuchando = false
                barra(when (f) {
                    Ear.Fallo.SIN_RECONOCEDOR -> "sin reconocedor de voz"
                    Ear.Fallo.MIC_OCUPADO -> "micrófono ocupado"
                    Ear.Fallo.SIN_PERMISO -> "falta permiso de micrófono"
                    Ear.Fallo.SIN_IDIOMA -> "falta el paquete de idioma"
                    Ear.Fallo.RED -> "sin red para reconocer"
                })
            }
        }
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        startForeground(1, notificacion("activo"))
        vivo = true
        if (boton == null) {
            wm = getSystemService(WindowManager::class.java)
            ponerBoton()
            Thread { Opener.build(this); Refuge.restaurar(this) }.start()
            programarDestilado()
        }
        return START_STICKY
    }

    private fun notificacion(txt: String): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("a", "Argos", NotificationManager.IMPORTANCE_LOW))
        }
        return Notification.Builder(this, "a")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Argos").setContentText(txt)
            .setOngoing(true).build()
    }

    private fun programarDestilado() {
        runCatching {
            val info = JobInfo.Builder(7, ComponentName(this, Destilar::class.java))
                .setRequiresCharging(true)
                .setPeriodic(24L * 3600_000L).build()
            getSystemService(JobScheduler::class.java).schedule(info)
        }
    }

    private fun ponerBoton() {
        val d = resources.displayMetrics.density
        val t = (58 * d).toInt()
        val v = Eye(this)
        val lp = WindowManager.LayoutParams(t, t,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 900; y = 1400 }

        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var movio = false

        v.setOnTouchListener { _, e ->
            val p = v.layoutParams as WindowManager.LayoutParams
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY; ox = p.x; oy = p.y
                    movio = false; hold = true
                    h.postDelayed({ if (hold && !movio) { hold = false; hablar() } }, 450)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (Math.abs(e.rawX - sx) + Math.abs(e.rawY - sy) > 12) movio = true
                    p.x = ox + (e.rawX - sx).toInt()
                    p.y = oy + (e.rawY - sy).toInt()
                    wm.updateViewLayout(v, p)
                }
                MotionEvent.ACTION_UP -> {
                    h.removeCallbacksAndMessages(null)
                    if (escuchando) { ear.parar(); return@setOnTouchListener true }
                    if (!movio && hold) { hold = false; abrirPanel() }
                }
                MotionEvent.ACTION_CANCEL -> {
                    hold = false; escuchando = false; ear.cancelar()
                    h.removeCallbacksAndMessages(null)
                }
            }
            true
        }
        wm.addView(v, lp)
        boton = v
    }

    private fun hablar() {
        escuchando = true
        barra("habla")
        ear.start()
    }

    private fun barra(txt: String) {
        estado?.let { runCatching { wm.removeView(it) } }
        val d = resources.displayMetrics.density
        val tv = TextView(this).apply {
            text = txt
            setTextColor(0xFFE6EDF3.toInt())
            textSize = 11f
            setPadding((d * 12).toInt(), (d * 8).toInt(), (d * 12).toInt(), (d * 8).toInt())
            background = GradientDrawable().apply {
                cornerRadius = d * 12
                setColor(0xFF0E1216.toInt())
                setStroke((d * 1).toInt(), 0xFF22303A.toInt())
            }
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 120 }

        runCatching { wm.addView(tv, lp) }
        estado = tv
        h.postDelayed({
            if (estado === tv) { runCatching { wm.removeView(tv) }; estado = null }
        }, 1600)
    }

    private fun abrirPanel() {
        panel?.let { runCatching { wm.removeView(it) }; panel = null; return }
        val d = resources.displayMetrics.density
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((d * 14).toInt(), (d * 12).toInt(), (d * 14).toInt(), (d * 18).toInt())
            background = GradientDrawable().apply {
                setColor(0xFF0E1216.toInt())
                cornerRadius = d * 20
                setStroke((d * 1).toInt(), 0xFF22303A.toInt())
            }
        }

        raiz.addView(TextView(this).apply {
            text = "ARGOS"; setTextColor(0xFF22D3EE.toInt()); textSize = 11f
        })

        val reglas = EditText(this).apply {
            setText(Rules.load(this@Overlay))
            textSize = 10f
            setTextColor(0xFFAEB6BF.toInt())
            setBackgroundColor(0xFF0B0F13.toInt())
            minLines = 4
        }
        val pedido = EditText(this).apply {
            hint = "pídele algo"
            textSize = 11f
            setTextColor(0xFFE6EDF3.toInt())
            setBackgroundColor(0xFF0B0F13.toInt())
        }
        val log = TextView(this).apply {
            setTextColor(0xFF8B949E.toInt())
            textSize = 10f
            minLines = 3
        }

        raiz.addView(reglas)
        raiz.addView(pedido)

        val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fila.addView(Button(this).apply {
            text = "IR"; textSize = 11f
            setOnClickListener {
                Rules.save(this@Overlay, reglas.text.toString())
                val t = pedido.text.toString().trim()
                if (t.isNotEmpty()) { pedido.setText(""); orden(t, log) }
            }
        }, LinearLayout.LayoutParams(0, (d * 44).toInt(), 1f))
        fila.addView(Button(this).apply {
            text = "PARAR"; textSize = 11f
            setOnClickListener { corriendo = false; log.text = "detenido" }
        }, LinearLayout.LayoutParams(0, (d * 44).toInt(), 1f))
        raiz.addView(fila)
        raiz.addView(log)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        runCatching { wm.addView(raiz, lp) }
        panel = raiz
    }

    private fun orden(t: String) {
        val p = panel
        val log = p?.let { (it as LinearLayout).getChildAt(it.childCount - 1) as? TextView }
        orden(t, log)
    }

    private fun orden(t: String, log: TextView?) {
        if (corriendo) return
        val decir = { s: String -> h.post { log?.text = s } }

        Router.rapido(this, t)?.let { decir("› $it (rápido)"); return }

        if (!ScreenCapture.init(this)) { decir("falta permiso de captura"); return }

        corriendo = true
        val reglas = Rules.load(this)
        Thread {
            var paso = 0
            val hecho = StringBuilder()
            while (corriendo && paso < 12) {
                paso++
                val bmp = ScreenCapture.grab()
                if (bmp == null) { decir("sin captura"); break }

                val raw = Model.call(this, ScreenCapture.b64(bmp), reglas, t, hecho.toString())
                if (raw == null) { decir("modelo no responde"); break }
                val a = Action.parse(raw)
                if (a == null) { decir("JSON raro: " + raw.take(70)); break }

                decir("› " + a.describe())
                if (a.type == "done" || a.type == "ask") { decir("✓ " + a.text); break }

                var ok = false
                val latch = CountDownLatch(1)
                h.post { Consentimiento.pedir(this, a) { r -> ok = r; latch.countDown() } }
                latch.await(14, TimeUnit.SECONDS)
                if (!ok) { decir("negado"); break }

                val m = resources.displayMetrics
                when (a.type) {
                    "tap" -> Hand.inst?.tap(a.px(m.widthPixels).toFloat(),
                        a.py(m.heightPixels).toFloat()) {}
                    "swipe" -> {
                        val pr = a.text.split(",").mapNotNull { it.trim().toIntOrNull() }
                        if (pr.size == 2) Hand.inst?.swipe(
                            a.px(m.widthPixels).toFloat(), a.py(m.heightPixels).toFloat(),
                            pr[0] * m.widthPixels / 1000f, pr[1] * m.heightPixels / 1000f) {}
                    }
                    "type" -> Hand.inst?.type(a.text)
                    "back" -> Hand.inst?.back()
                    "open" -> Opener.resolve(a.text)?.let { Opener.fire(this, it) }
                }
                Memoria.ver(this, Hand.inst?.fg(), a.type)
                hecho.append(a.type).append(' ')
                Thread.sleep(900)
            }
            corriendo = false
        }.start()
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
