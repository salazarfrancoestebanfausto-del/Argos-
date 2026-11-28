package dev.tuyo.argos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
    private varonversa.textSize = 12f
        conversa.setPadding((d * 5).toInt(), (d * 4).toInt(), (d * 5).toInt(), (d * 4).toInt())
        conversa.setOnClickListener {
            if (conv) { conv = false; barra("conversación cortada") }
            else { conv = true; barra("conversación"); hablar() }
        }
        cabecera.addView(conversa)

        val parar = TextView(this)
        parar.text = " ■ "
        parar.setTextColor(0xFFEF4444.toInt())
        parar.textSize = 11f
        parar.setPadding((d * 5).toInt(), (d * 5).toInt(), (d * 5).toInt(), (d * 5).toInt())
        parar.setOnClickListener {
            conv = false
            Loop.corriendo = false
            ear.cancelar()
            log.text = "detenido"
        }
        cabecera.addView(parar)

        val cerrar = TextView(this)
        cerrar.text = " ✕ "
        cerrar.setTextColor(0xFF8B949E.toInt())
        cerrar.textSize = 11f
        cerrar.setOnClickListener { runCatching { wm.removeView(raiz) }; panel = null }
        cabecera.addView(cerrar)

        var dx = 0
        var dy = 0
        var px0 = 0f
        var py0 = 0f
        titulo.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                px0 = e.rawX
                py0 = e.rawY
                dx = lp.x
                dy = lp.y
            }
            if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                lp.x = dx + (e.rawX - px0).toInt()
                lp.y = dy + (e.rawY - py0).toInt()
                runCatching { wm.updateViewLayout(raiz, lp) }
            }
            true
        }

        raiz.addView(cabecera)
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
