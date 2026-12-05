package dev.tuyo.argos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Duda. Su base de aprendizaje autonomo.
 *
 * Cuando no sabe, guarda la pregunta y espera. Lo que le expliques se
 * queda como respuesta. Tambien guarda lo que resuelve sola en la red.
 */
object Duda {

    private class Base(c: Context) :
        SQLiteOpenHelper(c.applicationContext, "duda.db", null, 1) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE d (id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "preg TEXT NOT NULL, resp TEXT, fuente TEXT," +
                    "ts INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX ix_d_preg ON d(preg)")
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

    /** Guarda la pregunta pendiente, sin respuesta todavia. */
    fun apunta(c: Context, preg: String) {
        limpia(c)
        val v = ContentValues().apply {
            put("preg", preg.trim())
            put("ts", System.currentTimeMillis())
        }
        runCatching { db(c).insert("d", null, v) }
    }

    fun pendiente(c: Context): String? = runCatching {
        db(c).rawQuery(
            "SELECT preg FROM d WHERE resp IS NULL ORDER BY ts DESC LIMIT 1", null
        ).use { q -> if (q.moveToNext()) q.getString(0) else null }
    }.getOrNull()

    fun guarda(c: Context, preg: String, resp: String, fuente: String) {
        val v = ContentValues().apply {
            put("preg", preg.trim())
            put("resp", resp.trim())
            put("fuente", fuente)
            put("ts", System.currentTimeMillis())
        }
        runCatching { db(c).insert("d", null, v) }
    }

    /** Borra la pregunta pendiente. */
    fun limpia(c: Context) {
        runCatching { db(c).delete("d", "resp IS NULL", null) }
    }

    /** Respuesta ya guardada para algo parecido. null si no hay. */
    fun mira(c: Context, texto: String): String? {
        val t = texto.lowercase().replace(Regex("[^a-zñáéíóúü ]+"), " ")
            .split(" ").filter { it.length > 3 }.distinct()
        if (t.isEmpty()) return null
        val r = runCatching {
            db(c).rawQuery(
                "SELECT preg, resp FROM d WHERE resp IS NOT NULL ORDER BY ts DESC LIMIT 300", null
            ).use { q ->
                var mejor: String? = null
                var mejorP = 0
                while (q.moveToNext()) {
                    val ps = q.getString(0).lowercase()
                        .replace(Regex("[^a-zñáéíóúü ]+"), " ").split(" ")
                    val cruce = t.count { ps.contains(it) }
                    if (cruce > mejorP) { mejorP = cruce; mejor = q.getString(1) }
                }
                if (mejorP >= 2) mejor else null
            }
        }
        return r.getOrNull()
    }

    fun cuenta(c: Context): Int = runCatching {
        db(c).rawQuery("SELECT COUNT(*) FROM d WHERE resp IS NOT NULL", null)
            .use { q -> if (q.moveToNext()) q.getInt(0) else 0 }
    }.getOrDefault(0)
}
