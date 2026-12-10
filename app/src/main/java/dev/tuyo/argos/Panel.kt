package dev.tuyo.argos

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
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
 * Todo se guarda al escribir y al mover, sin botones de por medio. Las
 * pestañas marcan dónde estás y el botón de cerrar sale al inicio.
 */
class Panel : Activity() {

    private val fondo = 0xFF0B0F14.toInt()
    private val tarjeta = 0xFF161D27.toInt()
    private val cian = 0xFF22D3EE.toInt()
    private val rosa = 0xFFFF8AD0.toInt()
    private val gris = 0xFF232B36.toInt()
    private val tenue = 0xFF8A97A8.toInt()

    private val CAMPOS = listOf(
        "programacion kotlin", "inteligencia artificial", "aritmetica",
        "psicologia", "historia de la humanidad", "telefonos moviles",
        "computadoras", "automoviles", "construccion de casas",
        "electricidad", "redes", "bases de datos"
    )

    private lateinit var caja: LinearLayout
    private lateinit var fila: LinearLayout
    private var actual = "diario"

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
        raiz.setPadding(24, 36, 24, 20)

        val cabecera = LinearLayout(this)
        cabecera.orientation = LinearLayout.HORIZONTAL
        cabecera.gravity = Gravity.CENTER_VERTICAL

        val titulo = TextView(this)
        titulo.text = "ARGOS"
        titulo.setTextColor(rosa)
        titulo.textSize = 17f
        titulo.letterSpacing = 0.25f
        cabecera.addView(titulo, LinearLayout.LayoutParams(0, -2, 1f))

        val cerrar = TextView(this)
        cerrar.text = "Cerrar"
        cerrar.setTextColor(tenue)
        cerrar.textSize = 13f
        cerrar.setPadding(18, 10, 18, 10)
        cerrar.background = cajaDe(gris, 20)
        cerrar.setOnClickListener { finish() }
        cabecera.addView(cerrar)

        raiz.addView(cabecera)

        fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.setPadding(0, 20, 0, 6)
        fila.addView(pestana("Diario", "diario"))
        fila.addView(pestana("Ánimo", "animo"))
        fila.addView(pestana("Mente", "mente"))
        raiz.addView(fila)

        val scroll = ScrollView(this)
        caja = LinearLayout(this)
        caja.orientation = LinearLayout.VERTICAL
        caja.setPadding(0, 14, 0, 30)
        scroll.addView(caja)
        raiz.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(raiz)
        pinta()
    }

    private fun pestana(t: String, clave: String): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = 12f
        v.setPadding(0, 12, 0, 12)
        v.gravity = Gravity.CENTER
        v.setOnClickListener {
            actual = clave
            pinta()
        }
        v.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(3, 0, 3, 0) }
        v.tag = clave
        return v
    }

    private fun pinta() {
        for (i in 0 until fila.childCount) {
            val v = fila.getChildAt(i) as TextView
            val sel = v.tag == actual
            v.background = cajaDe(if (sel) rosa else gris, 20)
            v.setTextColor(if (sel) fondo else tenue)
        }
        caja.removeAllViews()
        when (actual) {
            "diario" -> pintaDiario()
            "animo" -> pintaAnimo()
            else -> pintaMente()
        }
    }

    private fun cajaDe(color: Int, radio: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radio.toFloat()
        }

    private fun tarjeta(): LinearLayout {
        val t = LinearLayout(this)
        t.orientation = LinearLayout.VERTICAL
        t.background = cajaDe(tarjeta, 22)
        t.setPadding(20, 18, 20, 18)
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(0, 10, 0, 10)
        t.layoutParams = lp
        return t
    }

    private fun titulo(t: String): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(cian)
        v.textSize = 12f
        v.letterSpacing = 0.15f
        v.setPadding(0, 0, 0, 10)
        return v
    }

    private fun nota(t: String): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(tenue)
        v.textSize = 12f
        v.setPadding(0, 6, 0, 0)
        return v
    }

    private fun pintaDiario() {
        val t1 = tarjeta()
        t1.addView(titulo("QUIÉN ES ELLA"))

        val e = EditText(this)
        e.setText(p("ser").getString("texto", ""))
        e.setTextColor(Color.WHITE)
        e.setHintTextColor(tenue)
        e.hint = "Escribe aquí cómo es, cómo habla y qué le gusta."
        e.textSize = 13f
        e.minLines = 7
        e.background = null
        e.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                p("ser").edit().putString("texto", s?.toString() ?: "").apply()
            }

            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        t1.addView(e, LinearLayout.LayoutParams(-1, -2))
        t1.addView(nota("Se guarda solo mientras escribes."))
        caja.addView(t1)

        val t2 = tarjeta()
        t2.addView(titulo("ADJUNTOS DE APRENDIZAJE"))
        val adj = p("ser").getStringSet("adj", emptySet()) ?: emptySet()
        t2.addView(nota(if (adj.isEmpty()) "Nada adjunto." else adj.joinToString("\n")))

        val bAdj = Button(this)
        bAdj.text = "Adjuntar archivo"
        bAdj.setTextColor(cian)
        bAdj.textSize = 12f
        bAdj.background = cajaDe(gris, 18)
        bAdj.setOnClickListener { elige() }
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(0, 12, 0, 6)
        t2.addView(bAdj, lp)

        val bBorrar = Button(this)
        bBorrar.text = "Borrar adjuntos"
        bBorrar.setTextColor(tenue)
        bBorrar.textSize = 12f
        bBorrar.background = cajaDe(gris, 18)
        bBorrar.setOnClickListener {
            File(filesDir, "ser").deleteRecursively()
            p("ser").edit().putStringSet("adj", emptySet()).apply()
            pinta()
        }
        t2.addView(bBorrar, LinearLayout.LayoutParams(-1, -2))
        caja.addView(t2)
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
        pinta()
    }

    private fun pintaAnimo() {
        val t = tarjeta()
        t.addView(titulo("CÓMO ESTÁ"))
        barra(t, "Cansancio", "animo_cans", 60)
        barra(t, "Curiosidad", "animo_curio", 50)
        barra(t, "Hambre", "animo_hambre", 30)
        barra(t, "Genio", "animo_genio", 50)
        t.addView(nota("Se guarda al soltar cada barra."))
        caja.addView(t)
    }

    private fun barra(padre: LinearLayout, t: String, clave: String, porDefecto: Int) {
        val filaT = LinearLayout(this)
        filaT.orientation = LinearLayout.HORIZONTAL
        filaT.setPadding(0, 12, 0, 0)

        val nombre = TextView(this)
        nombre.text = t
        nombre.setTextColor(Color.WHITE)
        nombre.textSize = 13f
        filaT.addView(nombre, LinearLayout.LayoutParams(0, -2, 1f))

        val valor = TextView(this)
        valor.setTextColor(rosa)
        valor.textSize = 13f
        filaT.addView(valor)

        val s = SeekBar(this)
        s.max = 100
        val inicial = p("ser").getInt(clave, porDefecto)
        s.progress = inicial
        valor.text = inicial.toString()
        s.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, pr: Int, u: Boolean) {
                valor.text = pr.toString()
                p("ser").edit().putInt(clave, pr).apply()
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {
                p("nina").edit()
                    .putInt("cansancio", p("ser").getInt("animo_cans", 60)).apply()
            }
        })
        padre.addView(filaT)
        padre.addView(s)
    }

    private fun campo(padre: LinearLayout, clave: String, ejemplo: String) {
        val e = EditText(this)
        e.setText(p("cfg").getString(clave, ""))
        e.setTextColor(Color.WHITE)
        e.setHintTextColor(tenue)
        e.hint = ejemplo
        e.textSize = 12f
        e.background = null
        e.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                p("cfg").edit().putString(clave, s?.toString() ?: "").apply()
            }

            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        padre.addView(e, LinearLayout.LayoutParams(-1, -2))
    }

    private fun pintaMente() {
        val tIA = tarjeta()
        tIA.addView(titulo("BOCA DE VERDAD"))

        val chk = CheckBox(this)
        chk.text = "Usar modelo externo"
        chk.setTextColor(Color.WHITE)
        chk.isChecked = p("ser").getBoolean("ia", true)
        chk.setOnCheckedChangeListener { _, v ->
            p("ser").edit().putBoolean("ia", v).apply()
        }
        tIA.addView(chk)
        tIA.addView(nota("Apagado, contesta solo con lo suyo."))
        caja.addView(tIA)

        val tM = tarjeta()
        tM.addView(titulo("MOTOR"))
        campo(tM, "url", "http://192.168.1.10:11434/v1/chat/completions")
        campo(tM, "key", "local")
        campo(tM, "modelo", "qwen2.5:14b")
        tM.addView(nota("Vacío en URL = sin modelo. Queda la heurística sola."))
        caja.addView(tM)

        val t1 = tarjeta()
        t1.addView(titulo("EN QUÉ APRENDE"))
        val leidos = p("escuela").getStringSet("leido", emptySet())?.size ?: 0
        t1.addView(nota("Temas aprendidos: $leidos"))
        t1.addView(nota(Escuela.hoy(this)))
        caja.addView(t1)

        val off = p("escuela").getStringSet("off", emptySet()) ?: emptySet()
        for (campo in CAMPOS) {
            val t = tarjeta()
            val c = CheckBox(this)
            c.text = campo
            c.setTextColor(Color.WHITE)
            c.textSize = 13f
            c.isChecked = !off.contains(campo)
            c.setOnCheckedChangeListener { _, marcado ->
                val s = HashSet(p("escuela").getStringSet("off", emptySet()) ?: emptySet<String>())
                if (marcado) s.remove(campo) else s.add(campo)
                p("escuela").edit().putStringSet("off", s).apply()
            }
            t.addView(c)
            caja.addView(t)
        }

        val tProf = tarjeta()
        tProf.addView(titulo("PROFUNDIDAD DE DEDUCCIÓN"))

        val sProf = SeekBar(this)
        sProf.max = 5
        val p0 = p("ser").getInt("prof", 3)
        sProf.progress = (p0 - 1).coerceIn(0, 5)
        val vProf = nota("$p0 saltos")
        sProf.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, pr: Int, u: Boolean) {
                vProf.text = (pr + 1).toString() + " saltos"
                p("ser").edit().putInt("prof", pr + 1).apply()
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        tProf.addView(sProf)
        tProf.addView(vProf)
        tProf.addView(nota("Más saltos, más encadena y más tarda."))
        caja.addView(tProf)

        val t2 = tarjeta()
        t2.addView(titulo("TODO GUARDADO"))

        val b = Button(this)
        b.text = "Guardar y cerrar"
        b.setTextColor(fondo)
        b.textSize = 12f
        b.background = cajaDe(rosa, 18)
        b.setOnClickListener {
            p("nina").edit()
                .putInt("cansancio", p("ser").getInt("animo_cans", 60)).apply()
            Toast.makeText(this, "Guardado.", Toast.LENGTH_SHORT).show()
            finish()
        }
        t2.addView(b, LinearLayout.LayoutParams(-1, -2))
        caja.addView(t2)
    }
}