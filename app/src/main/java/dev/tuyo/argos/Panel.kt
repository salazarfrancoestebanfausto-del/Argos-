package dev.tuyo.argos

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Panel. La cocina de Argos.
 *
 * Cada apartado guarda lo suyo. Al cambiar de pestana y al salir se guarda
 * todo, para no perder nada escrito.
 */
class Panel : Activity() {

    private val fondo = 0xFF0E1216.toInt()
    private val cian = 0xFF22D3EE.toInt()
    private val rosa = 0xFFFF8AD0.toInt()
    private val gris = 0xFF232B36.toInt()

    private val CAMPOS = listOf(
        "programacion kotlin", "inteligencia artificial", "aritmetica",
        "psicologia", "historia de la humanidad", "telefonos moviles",
        "computadoras", "automoviles", "construccion de casas",
        "electricidad", "redes", "bases de datos"
    )

    private lateinit var caja: LinearLayout
    private var ser: EditText? = null
    private var barras = HashMap<String, Int>()

    companion object {
        fun mostrar(c: Context) {
            val i = Intent(c, Panel::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { c.startActivity(i) }
        }
    }

    private fun p(n: String) = getSharedPreferences(n, 0)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = fondo

        val raiz = LinearLayout(this)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setBackgroundColor(fondo)
        raiz.setPadding(28, 40, 28, 28)

        val titulo = TextView(this)
        titulo.text = "ARGOS"
        titulo.setTextColor(cian)
        titulo.textSize = 15f
        titulo.setPadding(0, 0, 0, 20)
        raiz.addView(titulo)

        val fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.addView(boton("Diario") { guardaTodo(); pintaDiario() })
        fila.addView(boton("Ánimo") { guardaTodo(); pintaAnimo() })
        fila.addView(boton("Mente") { guardaTodo(); pintaMente() })
        fila.addView(boton("Guardar") { guardaTodo(); pintaGuardar() })
        raiz.addView(fila)

        val scroll = ScrollView(this)
        caja = LinearLayout(this)
        caja.orientation = LinearLayout.VERTICAL
        caja.setPadding(0, 24, 0, 24)
        scroll.addView(caja)
        raiz.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(raiz)
        pintaDiario()
    }

    override fun onPause() {
        guardaTodo()
        super.onPause()
    }

    private fun guardaTodo() {
        guardaDiario()
        guardaAnimo()
    }

    private fun guardaDiario() {
        val v = ser ?: return
        p("ser").edit().putString("texto", v.text.toString()).apply()
    }

    private fun guardaAnimo() {
        if (barras.isEmpty()) return
        val e = p("ser").edit()
        for ((k, v) in barras) e.putInt(k, v)
        e.apply()
    }

    private fun boton(t: String, accion: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.textSize = 12f
        b.setTextColor(cian)
        b.background = cajaDe(gris, 18)
        b.setOnClickListener { accion() }
        b.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        return b
    }

    private fun cajaDe(color: Int, radio: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radio.toFloat()
        }

    private fun etiqueta(t: String, color: Int = Color.WHITE, tam: Float = 13f): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(color)
        v.textSize = tam
        v.setPadding(0, 14, 0, 8)
        return v
    }

    private fun pintaDiario() {
        caja.removeAllViews()
        caja.addView(etiqueta("Quién es ella. Escribe y guarda.", cian))
        val e = EditText(this)
        e.setText(p("ser").getString("texto", ""))
        e.setTextColor(Color.WHITE)
        e.textSize = 13f
        e.minLines = 8
        e.background = cajaDe(gris, 16)
        e.setPadding(18, 18, 18, 18)
        caja.addView(e, LinearLayout.LayoutParams(-1, -2))
        ser = e

        caja.addView(boton("Guardar diario") {
            guardaDiario()
            Toast.makeText(this, "Diario guardado.", Toast.LENGTH_SHORT).show()
        })

        caja.addView(etiqueta("Aprendizaje: adjuntos", cian))
        val adj = p("ser").getStringSet("adj", emptySet()) ?: emptySet()
        caja.addView(etiqueta(
            if (adj.isEmpty()) "Nada adjunto." else adj.joinToString("\n"), Color.LTGRAY, 12f))

        caja.addView(boton("Adjuntar archivo") { elige() })
        caja.addView(boton("Borrar adjuntos") {
            File(filesDir, "ser").deleteRecursively()
            p("ser").edit().putStringSet("adj", emptySet()).apply()
            pintaDiario()
        })
    }

    private fun elige() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        startActivityForResult(i, 7)
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req != 7 || res != RESULT_OK) return
        val u = data?.data ?: return
        runCatching {
            val dir = File(filesDir, "ser")
            dir.mkdirs()
            val f = File(dir, "adj-" + System.currentTimeMillis() + ".bin")
            contentResolver.openInputStream(u)!!.use { x -> f.outputStream().use { x.copyTo(it) } }
            val set = HashSet(p("ser").getStringSet("adj", emptySet()) ?: emptySet<String>())
            set.add(f.name + " · " + (u.lastPathSegment ?: "archivo"))
            p("ser").edit().putStringSet("adj", set).apply()
        }
        pintaDiario()
    }

    private fun pintaAnimo() {
        caja.removeAllViews()
        barras = HashMap()
        caja.addView(etiqueta("Cómo está. Mueve y guarda.", cian))
        barra("Cansancio", "animo_cans", 60)
        barra("Curiosidad", "animo_curio", 50)
        barra("Hambre", "animo_hambre", 30)
        barra("Genio", "animo_genio", 50)
        caja.addView(boton("Guardar ánimo") {
            guardaAnimo()
            Toast.makeText(this, "Ánimo guardado.", Toast.LENGTH_SHORT).show()
        })
    }

    private fun barra(t: String, clave: String, porDefecto: Int) {
        caja.addView(etiqueta(t, Color.WHITE, 12f))
        val s = SeekBar(this)
        s.max = 100
        val inicial = p("ser").getInt(clave, porDefecto)
        s.progress = inicial
        barras[clave] = inicial
        val v = etiqueta(inicial.toString(), rosa, 12f)
        s.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, pr: Int, u: Boolean) {
                v.text = pr.toString()
                barras[clave] = pr
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) { guardaAnimo() }
        })
        caja.addView(s)
        caja.addView(v)
    }

    private fun pintaMente() {
        caja.removeAllViews()
        caja.addView(etiqueta("En qué aprende. Marca los campos que sí.", cian))
        val leidos = p("escuela").getStringSet("leido", emptySet())?.size ?: 0
        caja.addView(etiqueta("Temas aprendidos: $leidos", rosa, 12f))
        caja.addView(etiqueta(Escuela.hoy(this), Color.LTGRAY, 12f))

        val off = p("escuela").getStringSet("off", emptySet()) ?: emptySet()
        for (campo in CAMPOS) {
            val c = CheckBox(this)
            c.text = campo
            c.setTextColor(Color.WHITE)
            c.isChecked = !off.contains(campo)
            c.setOnCheckedChangeListener { _, marcado ->
                val s = HashSet(p("escuela").getStringSet("off", emptySet()) ?: emptySet<String>())
                if (marcado) s.remove(campo) else s.add(campo)
                p("escuela").edit().putStringSet("off", s).apply()
            }
            caja.addView(c)
        }
        caja.addView(etiqueta("Los campos se guardan solos al marcarlos.",
            Color.LTGRAY, 12f))
    }

    private fun pintaGuardar() {
        caja.removeAllViews()
        caja.addView(etiqueta("Guardar", cian))
        caja.addView(etiqueta("Escribe el diario y el ánimo en la app.", Color.LTGRAY, 12f))
        caja.addView(boton("Guardar todo") {
            guardaTodo()
            p("nina").edit()
                .putInt("cansancio", p("ser").getInt("animo_cans", 60)).apply()
            Toast.makeText(this, "Guardado.", Toast.LENGTH_SHORT).show()
        })
        caja.addView(etiqueta("Se guarda también al cambiar de pestaña y al salir.",
            Color.LTGRAY, 12f))
    }
}