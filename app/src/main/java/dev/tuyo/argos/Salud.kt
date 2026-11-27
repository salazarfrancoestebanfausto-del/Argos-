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
            text = "Comprobación"
            setTextColor(0xFF22D3EE.toInt())
            textSize = 20f
        })

        fila(l, "Superponer sobre apps",
            { Settings.canDrawOverlays(this) },
            { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"))) })

        fila(l, "Pulsar por mí",
            { Hand.inst != null },
            { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })

        fila(l, "Micrófono",
            { checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED },
            { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) })

        fila(l, "Fuera de restricción de batería",
            { getSystemService
