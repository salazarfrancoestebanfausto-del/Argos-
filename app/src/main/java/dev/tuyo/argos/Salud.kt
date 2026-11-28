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

    private val filas = ArrayList<TextView>()
    private lateinit var empezar: Button
    private lateinit var aprendido: LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(44, 80, 44, 44)
        l.setBackgroundColor(0xFF0B0D10.toInt())

        val t = TextView(this)
        t.text = "Comprobación"
        t.setTextColor(0xFF22D3EE.toInt())
        t.textSize = 20f
        l.addView(t)

        fila(l, "Superponer sobre apps") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + packageName)))
        }
        fila(l, "Pulsar por mí") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        fila(l, "Micrófono") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
        fila(l, "Fuera de restricción de batería") {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + packageName)))
        }
        fila(l, "Refugio elegido") { Refuge.elegir(this, 5) }

        val ping = TextView(this)
        ping.text = "Modelo: sin probar"
        ping.setTextColor(0xFF8B949E.toInt())
        ping.textSize = 11f
        ping.setPadding(0, 24, 0, 8)
        l.addView(ping)

        val probar = Button(this)
        probar.text = "Probar modelo"
        probar.isAllCaps = false
        probar.textSize = 11f
        probar.setOnClickListener {
            ping.text = "probando…"
            Thread {
                val r = Model.ping(this)
                runOnUiThread {
                    ping.text = r
                    ping.setTextColor(
                        if (r.startsWith("conecta")) 0xFF22C55E.toInt()
                        else 0xFFEF4444.toInt())
                }
            }.start()
        }
        l.addView(probar)

        val tituloAprende = TextView(this)
        tituloAprende.text = "Lo que ha aprendido"
        tituloAprende.setTextColor(0xFF22D3EE.toInt())
        tituloAprende.textSize = 13f
        tituloAprende.setPadding(0, 30, 0, 4)
        l.addView(tituloAprende)

        aprendido = LinearLayout(this)
        aprendido.orientation = LinearLayout.VERTICAL
        l.addView(aprendido)

        empezar = Button(this)
        empezar.text = "Empezar"
        empezar.isAllCaps = false
        empezar.textSize = 13f
        empezar.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
        }
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 150)
        lp.topMargin = 24
        l.addView(empezar, lp)

        setContentView(l)
    }

    private fun fila(l: LinearLayout, texto: String, arreglar: () -> Unit) {
        val tv = TextView(this)
        tv.text = "·  " + texto
        tv.textSize = 12f
        tv.setPadding(0, 15, 0, 15)
        tv.setOnClickListener { arreglar() }
        filas.add(tv)
        l.addView(tv)
    }

    private fun pintarAprendido() {
        aprendido.removeAllViews()
        val lista = Aprender.lista(this)
        if (lista.isEmpty()) {
            val v = TextView(this)
            v.text = "nada aún"
            v.setTextColor(0xFF6E7781.toInt())
            v.textSize = 10f
            aprendido.addView(v)
            return
        }
        for ((k, v, f) in lista) {
            val fila = LinearLayout(this)
            fila.orientation = LinearLayout.HORIZONTAL
            val tv = TextView(this)
            tv.text = k + " → " + v + "  (" + f + ")"
            tv.setTextColor(0xFFAEB6BF.toInt())
            tv.textSize = 10f
            tv.setPadding(0, 6, 0, 6)
            tv.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            val x = TextView(this)
            x.text = " ✕ "
            x.setTextColor(0xFFEF4444.toInt())
            x.textSize = 11f
            x.setOnClickListener {
                Aprender.borrar(this, k, v)
                pintarAprendido()
            }
            fila.addView(tv)
            fila.addView(x)
            aprendido.addView(fila)
        }
    }

    override fun onResume() {
        super.onResume()
        var listo = true
        for (tv in filas) {
            val nombre = tv.text.toString().drop(3)
            val bien = when (nombre) {
                "Superponer sobre apps" -> Settings.canDrawOverlays(this)
                "Pulsar por mí" -> Hand.inst != null
                "Micrófono" ->
                    checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                "Fuera de restricción de batería" ->
                    getSystemService(PowerManager::class.java)
                        .isIgnoringBatteryOptimizations(packageName)
                else -> Refuge.hay(this)
            }
            if (!bien) listo = false
            tv.text = (if (bien) "✓  " else "✗  ") + nombre
            tv.setTextColor(if (bien) 0xFF22C55E.toInt() else 0xFFEF4444.toInt())
        }
        empezar.isEnabled = listo
        empezar.alpha = if (listo) 1f else 0.4f
        pintarAprendido()
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 5 && res == RESULT_OK) data?.data?.let { Refuge.adoptar(this, it) }
    }
}
