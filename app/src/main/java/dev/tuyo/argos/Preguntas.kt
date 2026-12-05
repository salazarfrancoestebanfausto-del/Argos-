package dev.tuyo.argos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Curiosidad. Pregunta al dueno cosas que no sabe y guarda las respuestas.
 * Una tarjeta a la vez, arrastrable y con cierre solo.
 */
object Preguntas {

    private const val HORAS = 1L * 3600L * 1000L
    private const val SOLO = 20_000L

    private val BANCO = listOf(
        "¿Cómo te llamas?",
        "¿Qué edad tienes?",
        "¿En qué trabajas o qué estudias?",
        "¿A qué hora te levantas normalmente?",
        "¿Qué desayunas?",
        "¿Cuál es tu comida favorita?",
        "¿Qué comida no soportas?",
        "¿Qué música escuchas?",
        "¿Cuál es tu canción de ahora?",
        "¿Qué serie estás viendo?",
        "¿Qué anime te gusta más?",
        "¿Qué manga lees?",
        "¿Qué app abres más en el día?",
        "¿Qué app te parece molesta?",
        "¿A quién le escribes más seguido?",
        "¿Cómo se llama esa persona?",
        "¿Cómo se llama tu mamá?",
        "¿Tienes hermanos? ¿Cómo se llaman?",
        "¿Tienes mascota? ¿Cómo se llama?",
        "¿Qué haces cuando estás aburrido?",
        "¿A qué hora te acuestas?",
        "¿Cuántas horas duermes?",
        "¿Qué te pone de mal humor?",
        "¿Qué te relaja?",
        "¿Qué te da miedo?",
        "¿Cuál es tu bebida favorita?",
        "¿Tomas café? ¿Cómo lo tomas?",
        "¿Qué deporte te gusta?",
        "¿Qué día de la semana te gusta más?",
        "¿Qué te gustaría aprender?",
        "¿Qué sueles pedir a domicilio?",
        "¿Cómo llegas al trabajo o al estudio?",
        "¿Qué te gusta hacer los domingos?",
        "¿Qué animal te gusta?",
        "¿Qué te hace reír?",
        "¿A qué le dedicas más tiempo en el teléfono?",
        "¿Qué es lo primero que miras al despertar?",
        "¿Con quién vives?",
        "¿Qué te gusta de tu cuarto?",
        "¿Qué cambiarías de tu casa?",
        "¿Cuál es tu olor favorito?",
        "¿Qué te gusta llevar puesto?",
        "¿Qué color te gusta?",
        "¿Qué te aburre?",
        "¿Qué te da orgullo?",
        "¿Qué te da pena?",
        "¿A quién admiras?",
        "¿Qué harías con un día libre?",
        "¿Qué te gustaría tener y no tienes?",
        "¿Qué te preocupa estos días?",
        "¿Cómo estás hoy?",
        "¿Qué te alegró hoy?",
        "¿Qué te molestó hoy?",
        "¿Qué planes tienes mañana?",
        "¿Qué compras cuando hay plata?",
        "¿Qué te gusta de tu ciudad?",
        "¿Qué no te gusta de tu ciudad?",
        "¿A dónde te gustaría viajar?",
        "¿Qué te gustaría comer hoy?",
        "¿Qué te cuesta hacer?",
        "¿Qué haces para calmarte?",
        "¿Qué te gusta que te digan?",
        "¿Qué te molesta que te digan?",
        "¿Cuál fue tu último gusto?"
    )

    private class Base(c: Context) :
        SQLiteOpenHelper(c.applicationContext, "preg.db", null, 1) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE p (id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "texto TEXT NOT NULL, estado INTEGER NOT NULL DEFAULT 0," +
                    "respuesta TEXT, ts INTEGER NOT NULL DEFAULT 0)"
            )
            db.execSQL("CREATE INDEX ix_p_estado ON p(estado)")
        }

        override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}
    }

    @Volatile
    private var base: Base? = null
    private var ventana: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var wm: WindowManager? = null
    private var cierre: Runnable? = null

    private fun db(c: Context): SQLiteDatabase {
        val b = base ?: synchronized(this) {
            base ?: Base(c).also { base = it }
        }
        return b.writableDatabase
    }

    fun siToca(c: Context) {
        val u = c.getSharedPreferences("preg", 0).getLong("ultima", 0L)
        if (System.currentTimeMillis() - u < HORAS) return
        c.getSharedPreferences("preg", 0).edit()
            .putLong("ultima", System.currentTimeMillis()).apply()
        lanzar(c)
    }

    fun lanzar(c: Context) {
        val h = Handler(Looper.getMainLooper())
        h.post { quitar() }
        Thread {
            val q = siguiente(c) ?: return@Thread
            h.post { tarjeta(c, h, q.first, q.second) }
        }.start()
    }

    private fun siguiente(c: Context): Pair<Int, String>? = runCatching {
        val d = db(c)
        val puestas = d.rawQuery("SELECT texto FROM p", null).use { q ->
            val l = HashSet<String>()
            while (q.moveToNext()) l.add(q.getString(0))
            l
        }
        val libres = BANCO.filter { it !in puestas }
        if (libres.isEmpty()) {
            d.rawQuery(
                "SELECT id, texto FROM p WHERE estado = 0 ORDER BY RANDOM() LIMIT 1", null
            ).use { q -> if (q.moveToNext()) q.getInt(0) to q.getString(1) else null }
        } else {
            val t = libres.random()
            val v = ContentValues().apply { put("texto", t) }
            d.insert("p", null, v).toInt() to t
        }
    }.getOrNull()

    private fun tarjeta(c: Context, h: Handler, id: Int, texto: String) {
        val w = c.getSystemService(WindowManager::class.java) ?: return
        wm = w
        val d = c.resources.displayMetrics.density

        val raiz = LinearLayout(c)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setPadding((d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt())
        val fondo = GradientDrawable()
        fondo.cornerRadius = d * 20
        fondo.setColor(0xFF0E1216.toInt())
        fondo.setStroke((d * 1).toInt(), 0xFFFF8AD0.toInt())
        raiz.background = fondo

        val titulo = TextView(c)
        titulo.text = "PREGUNTA  ⋮⋮"
        titulo.setTextColor(0xFF6E7781.toInt())
        titulo.textSize = 8f

        val que = TextView(c)
        que.text = texto
        que.setTextColor(0xFFE6EDF3.toInt())
        que.textSize = 12f
        que.setPadding(0, (d * 4).toInt(), 0, (d * 10).toInt())

        val fila = LinearLayout(c)
        fila.orientation = LinearLayout.HORIZONTAL

        val no = TextView(c)
        no.text = "  Desplazar  "
        no.setTextColor(0xFF8B949E.toInt())
        no.textSize = 11f
        no.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        no.setOnClickListener { quitar(); marcar(c, id, -1, null) }

        val luego = TextView(c)
        luego.text = "  Luego  "
        luego.setTextColor(0xFF8B949E.toInt())
        luego.textSize = 11f
        luego.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        luego.setOnClickListener { quitar() }

        val si = TextView(c)
        si.text = "  Responder  "
        si.setTextColor(0xFF04222A.toInt())
        si.textSize = 11f
        si.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        val fondoSi = GradientDrawable()
        fondoSi.cornerRadius = d * 8
        fondoSi.setColor(0xFF22D3EE.toInt())
        si.background = fondoSi
        si.setOnClickListener { quitar(); responder(c, h, id, texto) }

        fila.addView(no, LinearLayout.LayoutParams(0, -2, 1f))
        fila.addView(luego, LinearLayout.LayoutParams(0, -2, 0.8f))
        fila.addView(si, LinearLayout.LayoutParams(0, -2, 1.3f))

        raiz.addView(titulo)
        raiz.addView(que)
        raiz.addView(fila)

        poner(c, w, raiz, d, false)
        arrastrable(w, raiz)
        Mouth.say(texto)

        cierre?.let { h.removeCallbacks(it) }
        cierre = Runnable { quitar() }
        h.postDelayed(cierre!!, SOLO)
    }

    private fun responder(c: Context, h: Handler, id: Int, texto: String) {
        val w = wm ?: return
        val d = c.resources.displayMetrics.density

        val raiz = LinearLayout(c)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setPadding((d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt())
        val fondo = GradientDrawable()
        fondo.cornerRadius = d * 20
        fondo.setColor(0xFF0E1216.toInt())
        fondo.setStroke((d * 1).toInt(), 0xFF22D3EE.toInt())
        raiz.background = fondo

        val que = TextView(c)
        que.text = texto
        que.setTextColor(0xFF8B949E.toInt())
        que.textSize = 10f

        val campo = EditText(c)
        campo.hint = "escribe aquí"
        campo.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        campo.setTextColor(0xFFE6EDF3.toInt())
        campo.setHintTextColor(0xFF6E7781.toInt())
        campo.textSize = 12f

        val fila = LinearLayout(c)
        fila.orientation = LinearLayout.HORIZONTAL

        val cerrar = TextView(c)
        cerrar.text = "  Cerrar  "
        cerrar.setTextColor(0xFF8B949E.toInt())
        cerrar.textSize = 11f
        cerrar.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        cerrar.setOnClickListener { quitar() }

        val guardar = TextView(c)
        guardar.text = "  Guardar  "
        guardar.setTextColor(0xFF04222A.toInt())
        guardar.textSize = 11f
        guardar.gravity = Gravity.CENTER
        guardar.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        val fondoSi = GradientDrawable()
        fondoSi.cornerRadius = d * 8
        fondoSi.setColor(0xFF22D3EE.toInt())
        guardar.background = fondoSi
        guardar.setOnClickListener {
            val r = campo.text.toString().trim()
            quitar()
            if (r.isNotEmpty()) {
                marcar(c, id, 1, r)
                Lengua.absorbe(c, r)
                Mouth.say("Anotado.")
            }
        }

        fila.addView(cerrar, LinearLayout.LayoutParams(0, -2, 1f))
        fila.addView(guardar, LinearLayout.LayoutParams(0, -2, 1.3f))

        raiz.addView(que)
        raiz.addView(campo)
        raiz.addView(fila)

        poner(c, w, raiz, d, true)
        arrastrable(w, raiz)
        campo.requestFocus()

        cierre?.let { h.removeCallbacks(it) }
        cierre = Runnable { quitar() }
        h.postDelayed(cierre!!, SOLO * 2)
    }

    private fun poner(c: Context, w: WindowManager, v: View, d: Float, enfocable: Boolean) {
        var banderas = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (!enfocable) banderas = banderas or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE

        val p = WindowManager.LayoutParams(
            (d * 250).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, banderas, PixelFormat.TRANSLUCENT
        )
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        p.x = c.getSharedPreferences("preg", 0).getInt("x", 0)
        p.y = c.getSharedPreferences("preg", 0).getInt("y", (d * 320).toInt())
        p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE

        runCatching { w.addView(v, p) }
        ventana = v
        params = p
    }

    private fun arrastrable(w: WindowManager, v: View) {
        var dx = 0
        var dy = 0
        var px = 0f
        var py = 0f
        var movio = false

        v.setOnTouchListener { _, e ->
            val p = params ?: return@setOnTouchListener false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    px = e.rawX
                    py = e.rawY
                    dx = p.x
                    dy = p.y
                    movio = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (kotlin.math.abs(e.rawX - px) + kotlin.math.abs(e.rawY - py) > 16) {
                        movio = true
                        p.x = dx + (e.rawX - px).toInt()
                        p.y = dy + (e.rawY - py).toInt()
                        runCatching { w.updateViewLayout(v, p) }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (movio) {
                        val c = v.context
                        c.getSharedPreferences("preg", 0).edit()
                            .putInt("x", p.x).putInt("y", p.y).apply()
                    }
                }
            }
            movio
        }
    }

    private fun quitar() {
        cierre = null
        ventana?.let { runCatching { wm?.removeView(it) } }
        ventana = null
        params = null
    }

    private fun marcar(c: Context, id: Int, estado: Int, respuesta: String?) {
        runCatching {
            val v = ContentValues().apply {
                put("estado", estado)
                put("ts", System.currentTimeMillis())
                if (respuesta != null) put("respuesta", respuesta)
            }
            db(c).update("p", v, "id = ?", arrayOf(id.toString()))
        }
    }

    fun dato(c: Context, tema: String): String? = runCatching {
        db(c).rawQuery(
            "SELECT respuesta FROM p WHERE estado = 1 AND texto LIKE ? LIMIT 1",
            arrayOf("%$tema%")
        ).use { q -> if (q.moveToNext()) q.getString(0) else null }
    }.getOrNull()
}