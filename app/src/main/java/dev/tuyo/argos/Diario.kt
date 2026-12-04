package dev.tuyo.argos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.MessageDigest

/**
 * Hipocampo. Diario de episodios.
 *
 * Guarda cada intento con su contexto, su firma de pantalla y su resultado.
 * Es la materia prima de la recombinacion y de la mutacion: sin episodios
 * no hay nada que juntar ni que corregir.
 *
 * Nada sale del telefono.
 */
object Diario {

    private const val V = 1
    private const val MAX = 8000

    private class Base(c: Context) :
        SQLiteOpenHelper(c.applicationContext, "diario.db", null, V) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE epi (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "ts INTEGER NOT NULL," +
                    "tarea INTEGER NOT NULL," +
                    "paso INTEGER NOT NULL," +
                    "pkg TEXT," +
                    "sig TEXT," +
                    "accion TEXT NOT NULL," +
                    "objetivo TEXT," +
                    "x INTEGER," +
                    "y INTEGER," +
                    "resultado INTEGER NOT NULL DEFAULT 0," +
                    "ms INTEGER NOT NULL DEFAULT 0)"
            )
            db.execSQL("CREATE INDEX ix_epi_sig ON epi(sig)")
            db.execSQL("CREATE INDEX ix_epi_tarea ON epi(tarea)")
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

    private fun hash(t: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest(t.toByteArray())
        return d.joinToString("") { "%02x".format(it) }.take(12)
    }

    /**
     * Firma de pantalla. Normaliza para que "3 mensajes" y "5 mensajes"
     * cuenten como la misma pantalla: minusculas, numeros fuera, tokens
     * unicos y ordenados, y un hash corto al final.
     */
    fun firma(texto: String): String {
        val t = texto.lowercase()
            .replace(Regex("\\d{4,}"), "#")
            .replace(Regex("\\d+"), "#")
            .replace(Regex("[^a-z#]+"), " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
            .joinToString(" ")
        return hash(t)
    }

    fun contexto(pkg: String?, sig: String): String {
        val hora = (System.currentTimeMillis() / 3_600_000L) % 24
        val franja = when (hora.toInt()) {
            in 6..11 -> "m"
            in 12..18 -> "t"
            in 19..23 -> "n"
            else -> "ma"
        }
        return hash("$pkg|$sig|$franja")
    }

    /** Abre una tarea y devuelve su id. */
    fun abrir(c: Context): Long {
        podar(c)
        return System.currentTimeMillis()
    }

    /** Anota un intento. Devuelve el id del episodio para marcarlo despues. */
    fun apunta(
        c: Context,
        tarea: Long,
        paso: Int,
        pkg: String?,
        sig: String,
        accion: String,
        objetivo: String?,
        x: Int,
        y: Int
    ): Long {
        val v = ContentValues().apply {
            put("ts", System.currentTimeMillis())
            put("tarea", tarea)
            put("paso", paso)
            put("pkg", pkg)
            put("sig", sig)
            put("accion", accion)
            put("objetivo", objetivo)
            put("x", x)
            put("y", y)
        }
        return db(c).insert("epi", null, v)
    }

    /** Cierra un episodio: 1 acerto, 0 neutro, -1 error. */
    fun marca(c: Context, id: Long, resultado: Int, ms: Long) {
        if (id <= 0) return
        val v = ContentValues().apply {
            put("resultado", resultado)
            put("ms", ms)
        }
        runCatching { db(c).update("epi", v, "id = ?", arrayOf(id.toString())) }
    }

    /**
     * Secuencias completas que terminaron bien en esta pantalla.
     * Es lo que se recombinara despues.
     */
    fun buenas(c: Context, sig: String, limite: Int = 20): List<Long> {
        val r = runCatching {
            db(c).rawQuery(
                "SELECT tarea FROM epi WHERE sig = ? AND resultado = 1 " +
                    "GROUP BY tarea ORDER BY MAX(ts) DESC LIMIT ?",
                arrayOf(sig, limite.toString())
            ).use { q ->
                val l = ArrayList<Long>()
                while (q.moveToNext()) l.add(q.getLong(0))
                l
            }
        }
        return r.getOrDefault(emptyList())
    }

    /** Los pasos de una tarea, en orden. */
    fun pasos(c: Context, tarea: Long): List<String> {
        val r = runCatching {
            db(c).rawQuery(
                "SELECT accion, objetivo, x, y FROM epi WHERE tarea = ? ORDER BY paso",
                arrayOf(tarea.toString())
            ).use { q ->
                val l = ArrayList<String>()
                while (q.moveToNext()) {
                    l.add("${q.getString(0)}|${q.getString(1)}|${q.getInt(2)}|${q.getInt(3)}")
                }
                l
            }
        }
        return r.getOrDefault(emptyList())
    }

    /** Tasa de acierto en una pantalla. 0.0 a 1.0, o -1 si no hay datos. */
    fun acierto(c: Context, sig: String): Double {
        val r = runCatching {
            db(c).rawQuery(
                "SELECT SUM(CASE WHEN resultado = 1 THEN 1 ELSE 0 END), COUNT(*) " +
                    "FROM epi WHERE sig = ? AND resultado != 0",
                arrayOf(sig)
            ).use { q -> if (q.moveToNext()) q.getInt(0) to q.getInt(1) else 0 to 0 }
        }.getOrDefault(0 to 0)
        if (r.second == 0) return -1.0
        return r.first.toDouble() / r.second
    }

    /** Tira los episodios viejos y sin valor, dejando los aciertos. */
    fun podar(c: Context) {
        runCatching {
            db(c).execSQL(
                "DELETE FROM epi WHERE resultado != 1 AND id NOT IN " +
                    "(SELECT id FROM epi ORDER BY ts DESC LIMIT $MAX)"
            )
        }
    }
}
