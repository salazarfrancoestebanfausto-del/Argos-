package dev.tuyo.argos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper

/**
 * Voluntad. Cola de tareas pendientes.
 * Cuando termina algo y no esta agotada, toma la siguiente sola.
 */
object Tareas {

    private class Base(c: Context) :
        SQLiteOpenHelper(c.applicationContext, "tareas.db", null, 1) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE t (id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "texto TEXT NOT NULL, estado INTEGER NOT NULL DEFAULT 0," +
                    "ts INTEGER NOT NULL)"
            )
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

    fun apunta(c: Context, texto: String): Long {
        val v = ContentValues().apply {
            put("texto", texto.trim())
            put("ts", System.currentTimeMillis())
        }
        return runCatching { db(c).insert("t", null, v) }.getOrDefault(0L)
    }

    fun pendientes(c: Context): Int = runCatching {
        db(c).rawQuery("SELECT COUNT(*) FROM t WHERE estado = 0", null)
            .use { q -> if (q.moveToNext()) q.getInt(0) else 0 }
    }.getOrDefault(0)

    fun siguiente(c: Context): Pair<Long, String>? = runCatching {
        db(c).rawQuery(
            "SELECT id, texto FROM t WHERE estado = 0 ORDER BY ts LIMIT 1", null
        ).use { q -> if (q.moveToNext()) q.getLong(0) to q.getString(1) else null }
    }.getOrNull()

    fun hecha(c: Context, id: Long) {
        runCatching {
            val v = ContentValues().apply { put("estado", 1) }
            db(c).update("t", v, "id = ?", arrayOf(id.toString()))
        }
    }

    fun vaciar(c: Context) {
        runCatching { db(c).delete("t", "estado = 1", null) }
    }

    /** Si esta libre y descansada, toma la siguiente tarea sola. */
    fun siToca(c: Context) {
        if (Loop.corriendo) return
        val cansancio = c.getSharedPreferences("nina", 0).getInt("cansancio", 0)
        if (cansancio >= 80) return
        val t = siguiente(c) ?: return
        Handler(Looper.getMainLooper()).postDelayed({
            if (!Loop.corriendo) Loop.lanzar(c, t.second, null) { hecha(c, t.first) }
        }, 4000)
    }
}
