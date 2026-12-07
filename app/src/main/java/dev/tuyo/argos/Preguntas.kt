package dev.tuyo.argos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Preguntas. Le pregunta cosas al usuario para conocerlo.
 *
 * La tarjeta se arrastra por el rotulo, se cierra sola a los veinte
 * segundos y guarda lo que responda en Lengua.
 */
object Preguntas {

    private const val HORAS = 1L * 3600L * 1000L
    private const val ESPERA = 20_000L

    private val BANCO = listOf(
        "¿Cómo te llamas?", "¿Qué edad tienes?", "¿De dónde eres?",
        "¿A qué te dedicas?", "¿Qué te gusta hacer los fines de semana?",
        "¿Qué canción te gusta últimamente?", "¿Qué te hace reír?",
        "¿A qué le dedicas más tiempo en el teléfono?", "¿Tienes mascotas?",
        "¿Cuál es tu comida favorita?", "¿Qué desayunas normalmente?",
        "¿A qué hora te levantas?", "¿A qué hora duermes?",
        "¿Qué app abres primero al despertar?", "¿Usas más el celular o la compu?",
        "¿Qué te molesta de la tecnología?", "¿Qué te gustaría automatizar?",
        "¿Tienes hermanos?", "¿Con quién vives?", "¿Cómo se llama tu mejor amigo?",
        "¿Qué haces cuando estás triste?", "¿Qué te pone de buen humor?",
        "¿Qué serie estás viendo?", "¿Qué libro te marcó?",
        "¿Qué música pones para trabajar?", "¿Te gusta el café o el té?",
        "¿Qué haces en un día libre?", "¿Cuál fue tu último viaje?",
        "¿Qué lugar quieres conocer?", "¿Qué te da miedo?",
        "¿Qué te enorgullece?", "¿Qué estás aprendiendo ahora?",
        "¿Qué idioma te gustaría hablar?", "¿Tienes algún proyecto pendiente?",
        "¿Cómo prefieres que te hable?", "¿Qué te cansa de las apps?",
        "¿Qué app borrarías?", "¿Qué te gustaría que hiciera por ti?",
        "¿Qué te hace desconfiar?", "¿Cómo tomas decisiones difíciles?",
        "¿Qué opinas de las compras por internet?", "¿Qué compras seguido?",
        "¿Cómo organizas tu día?", "¿Qué te ayuda a concentrarte?",
        "¿Qué te distrae?", "¿Qué harías con una hora libre?",
        "¿Qué te gustaría saber hacer?", "¿Qué te da pereza?",
        "¿Qué te gusta de tu trabajo o estudio?", "¿Qué cambiarías de él?",
        "¿Qué red social usas más?", "¿Qué opinas de las noticias?",
        "¿Qué te preocupa del futuro?", "¿Qué te ilusiona?",
        "¿Cómo te despides normalmente?", "¿Qué dices cuando algo te sale bien?",
        "¿Qué dices cuando algo te sale mal?", "¿Tienes alguna manía?",
        "¿Qué te gusta de tu ciudad?", "¿Qué no te gusta?",
        "¿A quién admiras?", "¿Qué consejo darías a alguien más joven?",
        "¿Qué te gustaría que recordara de ti?", "¿Qué te hace sentir en casa?"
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
        val texto = if (libres.isEmpty()) {
            d.rawQuery(
                "SELECT id, texto FROM p WHERE estado = 0 ORDER BY RANDOM() LIMIT 1", null
            ).use { q -> if (q.moveToNext()) q.getInt(0) to q.getString(1) else null }
        } else {
            val t = libres.random()
            val v = ContentValues().apply { put("texto", t) }
            d.insert("p", null, v).toInt() to t
        }
        texto
    }.getOrNull()

    private fun tarjeta(c: Context, h: Handler, id: Int, texto: String) {
        val wm = c.getSystemService(WindowManager::class.java) ?: return
        val d = c.resources.displayMetrics.density

        val raiz = LinearLayout(c)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setPadding((d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt())
        val fondo = GradientDrawable()
        fondo.cornerRadius = d * 14
        fondo.setColor(0xFF0E1216.toInt())
        fondo.setStroke((d * 1).toInt(), 0xFF22D3EE.toInt())
        raiz.background = fondo

        val titulo = TextView(c)
        titulo.text = "PREGUNTA"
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
        no.text = "  Luego  "
        no.setTextColor(0xFF8B949E.toInt())
        no.textSize = 11f
        no.gravity = Gravity.CENTER
        no.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        no.setOnClickListener {
            cerrar(wm)
            marcar(c, id, 0, null)
        }

        val si = TextView(c)
        si.text = "  Responder  "
        si.setTextColor(0xFF04222A.toInt())
        si.textSize = 11f
        si.gravity = Gravity.CENTER
        si.setPadding((d * 6).toInt(), (d * 8).toInt(), (d * 6).toInt(), (d * 8).toInt())
        val fondoSi = GradientDrawable()
        fondoSi.cornerRadius = d * 8
        fondoSi.setColor(0xFF22D3EE.toInt())
        si.background = fondoSi
        si.setOnClickListener {
            cerrar(wm)
            responder(c, h, id, texto)
        }

        fila.addView(no, LinearLayout.LayoutParams(0, -2, 1f))
        fila.addView(si, LinearLayout.LayoutParams(0, -2, 1.3f))

        raiz.addView(titulo)
        raiz.addView(que)
        raiz.addView(fila)

        poner(wm, raiz, d, false, titulo)
        Mouth.say(texto)
        h.postDelayed({ cerrar(wm) }, ESPERA)
    }

    private fun responder(c: Context, h: Handler, id: Int, texto: String) {
        val wm = c.getSystemService(WindowManager::class.java) ?: return
        val d = c.resources.displayMetrics.density

        val raiz = LinearLayout(c)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setPadding((d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt(), (d * 12).toInt())
        val fondo = GradientDrawable()
        fondo.cornerRadius = d * 14
        fondo.setColor(0xFF0E1216.toInt())
        fondo.setStroke((d * 1).toInt(), 0xFF22D3EE.toInt())
        raiz.background = fondo

        val que = TextView(c)
        que.text = texto
        que.setTextColor(0xFFE6EDF3.toInt())
        que.textSize = 12f
        que.setPadding(0, 0, 0, (d * 8).toInt())

        val campo = EditText(c)
        campo.setHint("Tu respuesta")
        campo.setTextColor(0xFFE6EDF3.toInt())
        campo.setHintTextColor(0xFF6E7781.toInt())
        campo.textSize = 12f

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
            cerrar(wm)
            if (r.isNotEmpty()) {
                marcar(c, id, 1, r)
                Lengua.absorbe(c, r)
                Mouth.say("Anotado.")
            }
        }

        raiz.addView(que)
        raiz.addView(campo)
        raiz.addView(guardar)

        poner(wm, raiz, d, true)
        campo.requestFocus()
    }

    private fun poner(
        wm: WindowManager, v: View, d: Float, enfocable: Boolean, asa: View? = null
    ) {
        var banderas = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (!enfocable) banderas = banderas or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE

        val p = WindowManager.LayoutParams(
            (d * 250).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, banderas, PixelFormat.TRANSLUCENT
        )
        p.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        p.y = (d * 90).toInt()
        p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE

        runCatching { wm.addView(v, p) }
        ventana = v
        params = p
        Mueve.arrastrable(wm, asa ?: v, p)
    }

    private fun cerrar(wm: WindowManager) {
        ventana?.let { runCatching { wm.removeView(it) } }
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
}