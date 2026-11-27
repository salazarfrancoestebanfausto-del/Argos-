package dev.tuyo.argos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class Salud : AppCompatActivity() {

    private val filas = mutableListOf<Triple<TextView, () -> Boolean, () -> Unit>>()
    private lateinit var empezar: Button

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 80, 44, 44)
            setBackgroundColor(0xFF0B0D10.toInt())
        }
        l.addView(TextView(this).apply {
            text = "Comprobación"; setTextColor(0xFF22D3EE.toInt()); textSize = 20f
        })

        fila(l, "Superponer sobre apps", { Settings.canDrawOverlays(this) },
            { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"))) })
        fila(l, "Pulsar por mí", { Hand.inst != null },
            { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        fila(l, "Micrófono",
            { checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED },
            { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) })
        fila(l, "Fuera de restricción de batería",
            { getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName) },
            { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName"))) })
        fila(l, "Refugio elegido", { Refuge.hay(this) }, { Refuge.elegir(this, 5) })

        val ping = TextView(this).apply {
            text = "Modelo: sin probar"; setTextColor(0xFF8B949E.toInt()); textSize = 11f
            setPadding(0, 24, 0, 8)
        }
        l.addView(ping)
        l.addView(Button(this).apply {
            text = "Probar modelo"; textAllCaps = false; textSize = 11f
            setOnClickListener {
                ping.text = "probando…"
                Thread {
                    val r = Model.ping(this@Salud)
                    runOnUiThread {
                        ping.text = r
                        ping.setTextColor(if (r.startsWith("conecta")) 0xFF22C55E.toInt()
                                          else 0xFFEF4444.toInt())
                    }
                }.start()
            }
        })

        empezar = Button(this).apply {
            text = "Empezar"; textAllCaps = false; textSize = 13f
            setOnClickListener { startActivity(Intent(this@Salud, MainActivity::class.java)) }
        }
        l.addView(empezar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 150).apply { topMargin = 30 })

        setContentView(l)
    }

    private fun fila(l: LinearLayout, t: String, ok: () -> Boolean, arreglar: () -> Unit) {
        val tv = TextView(this).apply { text = t; textSize = 12f; setPadding(0, 15, 0, 15) }
        tv.setOnClickListener { arreglar() }
        filas.add(Triple(tv, ok, arreglar))
        l.addView(tv)
    }

    override fun onResume() {
        super.onResume()
        var listo = true
        for ((tv, ok, _) in filas) {
            val bien = ok()
            if (!bien) listo = false
            tv.text = (if (bien) "✓  " else "✗  ") + tv.text.toString().drop(3)
            tv.setTextColor(if (bien) 0xFF22C55E.toInt() else 0xFFEF4444.toInt())
        }
        empezar.isEnabled = listo
        empezar.alpha = if (listo) 1f else .4f
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 5 && resultCode == RESULT_OK) data?.data?.let { Refuge.adoptar(this, it) }
    }
}
