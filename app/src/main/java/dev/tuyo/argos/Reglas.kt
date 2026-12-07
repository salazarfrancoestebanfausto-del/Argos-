package dev.tuyo.argos

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Reglas. Encadenamiento hacia atras con tope de profundidad.
 *
 * Guarda hechos y reglas del tipo "si A entonces B". Para probar algo,
 * busca reglas que lleven a ello y prueba sus condiciones. Si se agota el
 * tope, devuelve nulo y que otro pregunte fuera.
 */
object Reglas {

    private const val TOPE = 6

    private class B(c: Context) : SQLiteOpenHelper(c, "reglas.db", null, 1) {
        override fun onCreate(d: SQLiteDatabase) {
            d.execSQL("CREATE TABLE r (a TEXT, b TEXT)")
            d.execSQL("CREATE INDEX ir ON r(b)")
            d.execSQL("CREATE TABLE h (t TEXT UNIQUE)")
        }
        override fun onUpgrade(d: SQLiteDatabase, v: Int, n: Int) {}
    }

    private var db: B? = null

    private fun d(c: Context): SQLiteDatabase {
        var x = db
        if (x == null) {
            x = B(c.applicationContext)
            db = x
        }
        return x.writableDatabase
    }

    private fun limpia(t: String): String =
        t.lowercase()
            .replace(Regex("[¿?¡!.,]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun tiene(c: Context, t: String): Boolean = runCatching {
        d(c).rawQuery("SELECT 1 FROM h WHERE t = ? LIMIT 1", arrayOf(t))
            .use { q -> q.moveToNext() }
    }.getOrDefault(false)

    private fun meteHecho(c: Context, t: String) {
        if (t.length < 2) return
        runCatching {
            d(c).execSQL("INSERT OR IGNORE INTO h(t) VALUES(?)", arrayOf(t))
        }
    }

    private fun meteRegla(c: Context, a: String, b: String) {
        if (a.length < 2 || b.length < 2) return
        runCatching {
            d(c).execSQL("INSERT INTO r(a,b) VALUES(?,?)", arrayOf(a, b))
        }
    }

    private fun hacia(c: Context, meta: String): List<String> = runCatching {
        d(c).rawQuery("SELECT a FROM r WHERE b = ? LIMIT 6", arrayOf(meta)).use { q ->
            val l = ArrayList<String>()
            while (q.moveToNext()) q.getString(0)?.let { l.add(it) }
            l
        }
    }.getOrDefault(emptyList())

    private fun deriva(c: Context, meta: String, prof: Int, usadas: MutableList<String>): Boolean {
        if (tiene(c, meta)) return true
        if (prof <= 0) return false
        for (a in hacia(c, meta)) {
            if (deriva(c, a, prof - 1, usadas)) {
                usadas.add(a + " → " + meta)
                return true
            }
        }
        return false
    }

    /** Contesta si puede encadenar. Nulo si no alcanza. */
    fun responde(c: Context, pregunta: String): String? {
        val p = limpia(pregunta)
        val meta = when {
            p.startsWith("es cierto que ") -> p.removePrefix("es cierto que ")
            p.startsWith("por que ") -> p.removePrefix("por que ")
            p.startsWith("si ") && p.endsWith(" entonces") -> p.removeSuffix(" entonces")
            else -> return null
        }
        if (meta.length < 3) return null

        val prof = c.getSharedPreferences("ser", 0).getInt("prof", 3).coerceIn(1, TOPE)
        val usadas = ArrayList<String>()
        if (!deriva(c, meta, prof, usadas)) return null
        if (usadas.isEmpty()) return "Sí. " + meta + " ya lo tenía."
        return "Sí: " + usadas.reversed().joinToString(", ") + "."
    }

    /** Aprende hechos y reglas de un texto. */
    fun aprende(c: Context, texto: String) {
        val t = limpia(texto)
        if (t.length < 12) return

        for (m in Regex("si ([^,]{3,70}) entonces ([^,]{3,70})").findAll(t)) {
            meteRegla(c, m.groupValues[1].trim(), m.groupValues[2].trim())
        }
        for (m in Regex("([a-zñáéíóúü ]{3,40}) es (un|una) ([a-zñáéíóúü ]{3,60})").findAll(t)) {
            val a = m.groupValues[1].trim()
            val b = m.groupValues[2] + " " + m.groupValues[3].trim()
            meteHecho(c, b)
            meteRegla(c, a, b)
        }
    }

    fun olvidar(c: Context) {
        runCatching {
            d(c).delete("r", null, null)
            d(c).delete("h", null, null)
        }
    }
}