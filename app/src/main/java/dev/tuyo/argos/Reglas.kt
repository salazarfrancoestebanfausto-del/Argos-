package dev.tuyo.argos

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Reglas. Deduccion con tope, con confianza, contradiccion, transitividad,
 * analogia, huecos, preguntas propias y respuestas por definicion.
 *
 * Si no alcanza, devuelve nulo y que otro pregunte fuera.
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

    private fun negado(t: String): String =
        if (t.startsWith("no ")) t.removePrefix("no ") else "no " + t

    private fun tiene(c: Context, t: String): Boolean = runCatching {
        d(c).rawQuery("SELECT 1 FROM h WHERE t = ? LIMIT 1", arrayOf(t))
            .use { q -> q.moveToNext() }
    }.getOrDefault(false)

    private fun meteHecho(c: Context, t: String) {
        if (t.length < 2) return
        runCatching { d(c).execSQL("INSERT OR IGNORE INTO h(t) VALUES(?)", arrayOf(t)) }
    }

    private fun meteRegla(c: Context, a: String, b: String) {
        if (a.length < 2 || b.length < 2 || a == b) return
        runCatching {
            val ya = d(c).rawQuery("SELECT 1 FROM r WHERE a = ? AND b = ? LIMIT 1",
                arrayOf(a, b)).use { q -> q.moveToNext() }
            if (!ya) d(c).execSQL("INSERT INTO r(a,b) VALUES(?,?)", arrayOf(a, b))
        }
    }

    private fun hacia(c: Context, meta: String): List<String> = runCatching {
        d(c).rawQuery("SELECT a FROM r WHERE b = ? LIMIT 6", arrayOf(meta)).use { q ->
            val l = ArrayList<String>()
            while (q.moveToNext()) q.getString(0)?.let { l.add(it) }
            l
        }
    }.getOrDefault(emptyList())

    /** Cuantos hechos distintos respaldan algo. Tope cinco. */
    private fun apoyos(c: Context, meta: String, prof: Int, vistos: HashSet<String>): Int {
        if (tiene(c, meta)) return 1
        if (prof <= 0 || !vistos.add(meta)) return 0
        var n = 0
        for (a in hacia(c, meta)) {
            n += apoyos(c, a, prof - 1, vistos)
            if (n >= 5) return 5
        }
        return n
    }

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

    /** Une cadenas de dos saltos en una regla directa. */
    fun cierra(c: Context) {
        runCatching {
            val n = d(c).rawQuery("SELECT COUNT(*) FROM r", null).use { q ->
                if (q.moveToNext()) q.getInt(0) else 0
            }
            if (n > 2500) return
            val pares = ArrayList<Pair<String, String>>()
            d(c).rawQuery("SELECT a,b FROM r LIMIT 400", null).use { q ->
                while (q.moveToNext()) pares.add(q.getString(0) to q.getString(1))
            }
            for ((a, b) in pares) {
                for ((b2, c2) in pares) {
                    if (b == b2 && a != c2) meteRegla(c, a, c2)
                }
            }
        }
    }

    /** Por parecido: mismo final de frase en algo ya sabido. */
    private fun analogia(c: Context, meta: String): String? {
        val cola = meta.split(" ").lastOrNull { it.length > 3 } ?: return null
        val par = runCatching {
            d(c).rawQuery("SELECT t FROM h WHERE t LIKE ? AND t != ? LIMIT 1",
                arrayOf("%" + cola, meta)).use { q ->
                if (q.moveToNext()) q.getString(0) else null
            }
        }.getOrNull() ?: return null
        meteRegla(c, par, meta)
        return par
    }

    /** Lo que tenga sobre algo, un salto y medio. */
    private fun queEs(c: Context, x: String): String? {
        val b = runCatching {
            d(c).rawQuery("SELECT b FROM r WHERE a = ? LIMIT 1", arrayOf(x))
                .use { q -> if (q.moveToNext()) q.getString(0) else null }
        }.getOrNull() ?: return null
        val b2 = runCatching {
            d(c).rawQuery("SELECT b FROM r WHERE a = ? LIMIT 1", arrayOf(b))
                .use { q -> if (q.moveToNext()) q.getString(0) else null }
        }.getOrNull()
        return if (b2 != null) "$x es $b, y $b es $b2." else "$x es $b."
    }

    /** Contesta. Null si no alcanza. */
    fun responde(c: Context, pregunta: String): String? {
        val p = limpia(pregunta)

        if (p.startsWith("que es ") || p.startsWith("quien es ") || p.startsWith("que son ")) {
            val x = p.substringAfter(" ").trim()
            if (x.length >= 3) queEs(c, x)?.let { return "Creo que " + it }
        }

        val meta = when {
            p.startsWith("es cierto que ") -> p.removePrefix("es cierto que ")
            p.startsWith("por que ") -> p.removePrefix("por que ")
            p.startsWith("si ") && p.endsWith(" entonces") -> p.removeSuffix(" entonces")
            else -> return null
        }
        if (meta.length < 3) return null

        val prof = c.getSharedPreferences("ser", 0).getInt("prof", 3).coerceIn(1, TOPE)
        val usadas = ArrayList<String>()
        var porParecido: String? = null

        if (!deriva(c, meta, prof, usadas)) {
            porParecido = analogia(c, meta)
            if (porParecido == null || !deriva(c, meta, prof, usadas)) return null
        }

        val n = apoyos(c, meta, prof, HashSet())
        val choca = runCatching { tiene(c, negado(meta)) }.getOrDefault(false)

        val creencia = if (n >= 2) "Sí" else "Creo que sí"
        val parecido = if (porParecido != null) " por parecido con " + porParecido else ""
        val choque = if (choca) " Aunque también tengo lo contrario." else ""

        if (usadas.isEmpty()) return creencia + ". " + meta + parecido + "." + choque
        return creencia + ": " + usadas.reversed().joinToString(", ") + parecido + "." + choque
    }

    /** Cosas que necesita y no tiene, para preguntarse sola. */
    fun huecos(c: Context, n: Int): List<String> = runCatching {
        d(c).rawQuery(
            "SELECT DISTINCT a FROM r WHERE a NOT IN (SELECT t FROM h) LIMIT ?",
            arrayOf(n.toString())).use { q ->
            val l = ArrayList<String>()
            while (q.moveToNext()) q.getString(0)?.let { l.add(it) }
            l
        }
    }.getOrDefault(emptyList())

    /** Una vez al dia, pregunta por un hueco de su red. */
    fun preguntaSola(c: Context) {
        val p = c.getSharedPreferences("reglas", 0)
        val hoy = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
            .format(java.util.Date())
        if (p.getString("dia", "") == hoy) return
        p.edit().putString("dia", hoy).apply()
        val l = huecos(c, 3)
        if (l.isEmpty()) return
        val h = l.random()
        Tema.marca(c, h)
        Decir.say(c, "Me falta saber de " + h + ". ¿Me lo explicas?")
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
        cierra(c)
    }

    fun olvidar(c: Context) {
        runCatching {
            d(c).delete("r", null, null)
            d(c).delete("h", null, null)
        }
    }
}