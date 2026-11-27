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
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 90, 48, 48)
            setBackgroundColor(0xFF0B0D10.toInt())
        }
        l.addView(TextView(this).apply {
            text = "ARGOS"; setTextColor(0xFF22D3EE.toInt()); textSize = 22f
        })
        estado = TextView(this).apply {
            setTextColor(0xFF8B949E.toInt()); textSize = 12f; setPadding(0, 24, 0, 24)
        }
        l.addView(estado)

        l.addView(boton("Comprobación completa") {
            startActivity(Intent(this, Salud::class.java))
        })
        l.addView(boton("1 · Quedar encima") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")))
        })
        l.addView(boton("2 · Pulsar por mí") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        l.addView(boton("3 · Empezar") { seguir() })

        setContentView(l)
    }

    override fun onResume() {
        super.onResume()
        estado.text = (if (Settings.canDrawOverlays(this)) "✓" else "✗") +
            " encima   " + (if (Hand.inst != null) "✓" else "✗") + " accesibilidad"
    }

    private fun seguir() {
        if (!Settings.canDrawOverlays(this)) return
        if (Hand.inst == null) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        captura.launch(getSystemService(MediaProjectionManager::class.java)
            .createScreenCaptureIntent())
    }

    private fun boton(t: String, f: () -> Unit) = Button(this).apply {
        text = t
        textSize = 12f
        textAllCaps = false
        setOnClickListener { f() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 130)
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
