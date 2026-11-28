package dev.tuyo.argos

import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class ForjaUI : AppCompatActivity() {

    private val archivos = listOf(
        "Brain.kt", "Loop.kt", "Overlay.kt", "Hand.kt", "Base.kt",
        "Aprender.kt", "Animo.kt", "Mouth.kt", "Ear.kt", "Apps.kt"
    )

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)

        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 80, 48, 48)
            setBackgroundColor(0xFF0B0D10.toInt())
        }

        l.addView(TextView(this).apply {
            text = "FORJA"
            setTextColor(0xFF22D3EE.toInt())
            textSize = 20f
        })
        l.addView(TextView(this).apply {
            text = "Ella propone el cambio en una rama aparte. main no se toca."
            setTextColor(0xFF8B949E.toInt())
            textSize = 11f
            setPadding(0, 12, 0, 20)
        })

        val prefs = getSharedPreferences("cfg", 0)

        val token = EditText(this).apply {
            hint = "token de GitHub"
            setText(prefs.getString("gh", ""))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(0xFFE6EDF3.toInt())
            setHintTextColor(0xFF6E7681.toInt())
            textSize = 12f
        }
        l.addView(token)

        l.addView(boton("Guardar token") {
            prefs.edit().putString("gh", token.text.toString().trim()).apply()
            aviso("token guardado")
        })

        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@ForjaUI,
                android.R.layout.simple_spinner_dropdown_item, archivos)
            setPadding(0, 20, 0, 8)
        }
        l.addView(spinner)

        val pedido = EditText(this).apply {
            hint = "qué quieres que cambie"
            setTextColor(0xFFE6EDF3.toInt())
            setHintTextColor(0xFF6E7681.toInt())
            textSize = 12f
            minLines = 3
            gravity = Gravity.TOP
        }
        l.addView(pedido)

        val estado = TextView(this).apply {
            setTextColor(0xFF8B949E.toInt())
            textSize = 11f
            setPadding(0, 16, 0, 8)
        }
        l.addView(estado)

        l.addView(boton("PROPONER") {
            val p = pedido.text.toString().trim()
            if (p.isBlank()) { aviso("escribe qué quieres"); return@boton }
            if (!Forja.hayToken(this)) { aviso("falta el token"); return@boton }
            val archivo = "app/src/main/java/dev/tuyo/argos/" +
                archivos[spinner.selectedItemPosition]
            estado.text = "pensando... esto tarda"
            Thread {
                val r = Forja.proponer(this, archivo, p)
                runOnUiThread { estado.text = r }
            }.start()
        })

        setContentView(ScrollView(this).apply { addView(l) })
    }

    private fun boton(t: String, f: () -> Unit) = Button(this).apply {
        text = t
        textSize = 11f
        isAllCaps = false
        setOnClickListener { f() }
    }

    private fun aviso(t: String) =
        Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
}
