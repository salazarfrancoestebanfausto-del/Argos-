package dev.tuyo.argos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lengua. Vocabulario y cadenas de palabras a partir de un texto.
 *
 * Sirve para dos cosas:
 *  - reconocer mejor: saber que una palabra existe y con cuales se junta
 *  - hablar: encadenar palabras del libro para armar una frase
 *
 * No entiende. Solo asocia.
 */
object Lengua {

    private const val V = 1
    private const val FUENTE =
        "https://www.gutenberg.org/cache/epub/29506/pg29506.txt"
    private const val MAX_PAL = 30000
    private const val MAX_GRAM = 120000

    private class Base(c: Context) :
        SQLiteOpenHelper(c.applicationContext, "lengua.db", null, V) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE pal (p TEXT PRIMARY KEY, n INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE gram (a TEXT NOT NULL, b TEXT NOT NULL," +
                    "n INTEGER NOT NULL, PRIMARY KEY (a, b))"
            )
            db.execSQL("CREATE INDEX ix_gram_a ON gram(a)")
            db.execSQL("CREATE INDEX ix_pal_n ON pal(n)")
        }

        override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}
    }

    @Volatile
    private var base: Base? = null

    private fun db(c: Context): SQLiteDatabase {
        val b = base ?: synchronized(this) {
            base ?: Base(c).also { base = it }
        }
        return b.writableDatabase
    }

    fun lista(c: Context): Boolean {
        val r = runCatching {
            db(c).rawQuery("SELECT COUNT(*) FROM pal", null)
                .use { q -> if (q.moveToNext()) q.getInt(0) else 0 }
        }
        return r.getOrDefault(0) > 2000
    }

    /** Descarga el libro, lo limpia y lo aprende. Llamar desde un hilo. */
    fun nutrir(c: Context, avance: (String) -> Unit): Boolean {
        avance("descargando")
        val texto = runCatching { bajar(FUENTE) }.getOrNull() ?: return false
        val cuerpo = recortar(texto)
        if (cuerpo.length < 20000) return false
        avance("leyendo")
        val palabras = palabras(cuerpo)
        if (palabras.size < 5000) return false
        avance("aprendiendo")
        val d = db(c)
        d.beginTransaction()
        try {
            d.delete("pal", null, null)
            d.delete("gram", null, null)
            val conteo = HashMap<String, Int>(4096)
            val pares = HashMap<String, Int>(16384)
            for (i in palabras.indices) {
                val p = palabras[i]
                conteo[p] = (conteo[p] ?: 0) + 1
                if (i > 0) {
                    val k = palabras[i - 1] + "\u0000" + p
                    pares[k] = (pares[k] ?: 0) + 1
                }
            }
            val cv = ContentValues()
            for ((p, n) in conteo.entries.sortedByDescending { it.value }.take(MAX_PAL)) {
                cv.clear()
                cv.put("p", p)
                cv.put("n", n)
                d.insertWithOnConflict("pal", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            for ((k, n) in pares.entries.sortedByDescending { it.value }.take(MAX_GRAM)) {
                val i = k.indexOf('\u0000')
                cv.clear()
                cv.put("a", k.substring(0, i))
                cv.put("b", k.substring(i + 1))
                cv.put("n", n)
                d.insertWithOnConflict("gram", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
        avance("listo")
        return true
    }

    private fun bajar(u: String): String {
        val cn = URL(u).openConnection() as HttpURLConnection
        cn.connectTimeout = 20000
        cn.readTimeout = 30000
        cn.setRequestProperty("User-Agent", "Argos/1 (Android)")
        return try {
            cn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            cn.disconnect()
        }
    }

    private fun recortar(t: String): String {
        val a = t.indexOf("START OF THE PROJECT GUTENBERG")
        val b = t.indexOf("END OF THE PROJECT GUTENBERG")
        return when {
            a >= 0 && b > a -> t.substring(a, b)
            else -> t
        }
    }

    private fun palabras(t: String): List<String> =
        t.lowercase()
            .replace(Regex("[^a-zñáéíóúü]+"), " ")
            .split(" ")
            .filter { it.length > 1 }

    fun conocida(c: Context, p: String): Boolean {
        val r = runCatching {
            db(c).rawQuery(
                "SELECT n FROM pal WHERE p = ?", arrayOf(p)
            ).use { q -> if (q.moveToNext()) q.getInt(0) else 0 }
        }
        return r.getOrDefault(0) > 0
    }

    /**
     * Palabra conocida mas parecida, por distancia de edicion.
     * Devuelve la misma palabra si ya existe, o null si no hay nada cerca.
     */
    fun parecida(c: Context, p: String): String? {
        if (p.length < 3) return null
        if (conocida(c, p)) return p
        val r = runCatching {
            db(c).rawQuery(
                "SELECT p, n FROM pal WHERE length(p) BETWEEN ? AND ? AND n > 2 " +
                    "ORDER BY n DESC LIMIT 400",
                arrayOf((p.length - 1).toString(), (p.length + 1).toString())
            ).use { q ->
                val l = ArrayList<String>()
                while (q.moveToNext()) l.add(q.getString(0))
                l
            }
        }.getOrDefault(emptyList())
        return r.firstOrNull { distancia(it, p) <= 2 }
    }

    private fun distancia(a: String, b: String): Int {
        val m = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) m[i][0] = i
        for (j in 0..b.length) m[0][j] = j
        for (i in 1..a.length) for (j in 1..b.length) {
            val costo = if (a[i - 1] == b[j - 1]) 0 else 1
            m[i][j] = minOf(m[i - 1][j] + 1, m[i][j - 1] + 1, m[i - 1][j - 1] + costo)
        }
        return m[a.length][b.length]
    }

    /** Arma una frase encadenando palabras del libro. */
    fun frase(c: Context, semilla: String?, largo: Int = 12): String {
        val d = db(c)
        val inicio = semilla?.lowercase()?.takeIf { conocida(c, it) } ?: runCatching {
            d.rawQuery("SELECT p FROM pal ORDER BY n DESC LIMIT 40", null).use { q ->
                val l = ArrayList<String>()
                while (q.moveToNext()) l.add(q.getString(0))
                if (l.isEmpty()) null else l.random()
            }
        }.getOrNull() ?: return ""
        val salida = StringBuilder(inicio)
        var actual = inicio
        for (i in 1 until largo) {
            val sig = runCatching {
                d.rawQuery(
                    "SELECT b FROM gram WHERE a = ? ORDER BY n DESC LIMIT 6",
                    arrayOf(actual)
                ).use { q ->
                    val l = ArrayList<String>()
                    while (q.moveToNext()) l.add(q.getString(0))
                    if (l.isEmpty()) null else l.random()
                }
            }.getOrNull() ?: break
            salida.append(' ').append(sig)
            actual = sig
        }
        return salida.append('.').toString()
    }

    fun olvidar(c: Context) {
        runCatching {
            db(c).delete("pal", null, null)
            db(c).delete("gram", null, null)
        }
    }
}
