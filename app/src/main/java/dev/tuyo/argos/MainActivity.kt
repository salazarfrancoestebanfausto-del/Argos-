package dev.tuyo.argos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var estado: TextView

    private val captura = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { r ->
        if (r.resultCode == RESULT_OK) {
            ScreenCapture.token = r.data
            startForegroundService(Intent(this, Overlay::class.java))
            finish()
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(48, 90, 48, 48)
        l.setBackgroundColor(0xFF0B0D10.toInt())

        val titulo = TextView(this)
        titulo.text = "ARGOS"
        titulo.setTextColor(0xFF22D3EE.toInt())
        titulo.textSize = 22f
        l.addView(titulo)

        estado = TextView(this)
        estado.setTextColor(0xFF8B949E.toInt())
        estado.textSize = 12f
        estado.setPadding(0, 24, 0, 24)
        l.addView(estado)

        l.addView(boton("Comprobación completa") {
            startActivity(Intent(this, Salud::class.java))
        })
        l.addView(boton("1 · Quedar encima") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + packageName)))
        })
        l.addView(boton("2 · Pulsar por mí") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        l.addView(boton("3 · Empezar") { seguir() })

        val fallo = java.io.File(filesDir, "crash.txt")
        if (fallo.exists()) {
            val tv = TextView(this)
            tv.text = "ÚLTIMO FALLO:\n" + fallo.readText().take(1200)
            tv.setTextColor(0xFFFF8888.toInt())
            tv.textSize = 9f
            tv.setTextIsSelectable(true)
            tv.setPadding(0, 30, 0, 0)
            l.addView(tv)
        }

        setContentView(l)

        if (intent?.getBooleanExtra("captura", false) == true) {
            l.postDelayed({ seguir() }, 400)
        }
    }

    override fun onResume() {
        super.onResume()
        val a = if (Settings.canDrawOverlays(this)) "✓" else "✗"
        val b = if (Hand.inst != null) "✓" else "✗"
        estado.text = a + " encima   " + b + " accesibilidad"
    }

    private fun seguir() {
        if (!Settings.canDrawOverlays(this)) return
        if (Hand.inst == null) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        captura.launch(mpm.createScreenCaptureIntent())
    }

    private fun boton(t: String, f: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.textSize = 12f
        b.isAllCaps = false
        b.setOnClickListener { f() }
        b.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 130)
        return b
    }
}

class Boot : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED ||
            i.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            runCatching { c.startForegroundService(Intent(c, Overlay::class.java)) }
        }
    }
}
