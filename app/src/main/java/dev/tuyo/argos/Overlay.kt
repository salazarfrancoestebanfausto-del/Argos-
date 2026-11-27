package dev.tuyo.argos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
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
    private var aviso: View? = null
    private val h = Handler(Looper.getMainLooper())

    @Volatile private var corriendo = false
    private var escuchando = false
    private var hold = false

    private val ear by lazy {
        Ear(this).apply {
            alTexto = { txt -> escuchando = false; barra("«" + txt + "»"); orden(txt) }
            alNivel = { v -> if (escuchando) barra(if (v < 0f) "no te oí" else "escuchando…") }
            alFallo = { f ->
                escuchando = false
                barra(
                    if (f == Ear.Fallo.MIC_OCUPADO) "micrófono ocupado"
                    else if (f == Ear.Fallo.SIN_PERMISO) "falta permiso de micrófono"
                    else if (f == Ear.Fallo.RED) "sin red"
                    else "voz no disponible")
            }
        }
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        startForeground(1, notificacion())
        vivo = true
        if (boton == null) {
            wm = getSystemService(WindowManager::class.java)
            ponerBoton()
            Thread { Opener.build(this); Refuge.restaurar(this) }.start()
            runCatching {
                val info = JobInfo.Builder(7, ComponentName
