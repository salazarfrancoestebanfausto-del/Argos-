package dev.tuyo.argos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Ganglios basales. Tabla de valor por contexto y objetivo.
 *
 * Cada boton de cada pantalla arranca con valor desconocido. Si tocarlo
 * sirve, sube; si no, baja. Con el tiempo la tabla prefiere lo que funciona
 * y deja de perder tiempo en lo que no.
 *
 * Regla de actualizacion: error de prediccion.
 *   V <- V + alfa * (r - V)
 * Donde r es +1 si acerto, -1 si fallo.
 *
 * Eleccion: se suma un bono a lo poco probado, para que lo nuevo tenga
 * turno, y luego se sortea con una ruleta cargada (softmax).
 */
object Valor {

    private const val V = 1
    private const val ALFA = 0.2
    private const val BONO = 0.6
    private const val TAU = 0.35
    private const val MAX = 20000

    private class Base(c: Context) :
        SQLiteOpenHelper(c.applicationContext, "valor.db", null, V) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE v (" +
                    "ctx TEXT NOT NULL," +
                    "obj TEXT NOT NULL," +
                    "v REAL NOT NULL DEFAULT 0," +
                    "n INTEGER NOT NULL DEFAULT 0," +
                    "ts INTEGER NOT NULL," +
                    "PRIMARY KEY (ctx, obj))"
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

    /** Valor crudo. 0 si nunca se probo. */
    fun valor(c: Context, ctx: String, obj: String): Double {
        val r = runCatching {
            db(c).rawQuery(
                "SELECT v FROM v WHERE ctx = ? AND obj = ?",
                arrayOf(ctx, obj)
            ).use { q -> if (q.moveToNext()) q.getDouble(0) else 0.0 }
        }
        return r.getOrDefault(0.0)
    }

    /** Veces probado. */
    fun veces(c: Context, ctx: String, obj: String): Int {
        val r = runCatching {
            db(c).rawQuery(
                "SELECT n FROM v WHERE ctx = ? AND obj = ?",
                arrayOf(ctx, obj)
            ).use { q -> if (q.moveToNext()) q.getInt(0) else 0 }
        }
        return r.getOrDefault(0)
    }

    /** Puntaje con bono de curiosidad. Lo nunca probado puntua alto. */
    fun puntaje(c: Context, ctx: String, obj: String): Double {
        val v = valor(c, ctx, obj)
        val n = veces(c, ctx, obj)
        return v + BONO / sqrt(n + 1.0)
    }

    /** Aprende del resultado: r = +1 acerto, -1 fallo, 0 neutro. */
    fun refuerza(c: Context, ctx: String, obj: String, r: Int) {
        if (r == 0) return
        val v = valor(c, ctx, obj)
        val n = veces(c, ctx, obj)
        val nuevo = v + ALFA * (r - v)
        val cv = ContentValues().apply {
            put("ctx", ctx)
            put("obj", obj)
            put("v", nuevo)
            put("n", n + 1)
            put("ts", System.currentTimeMillis())
        }
        runCatching {
            db(c).insertWithOnConflict("v", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    /**
     * Sortea un candidato con ruleta cargada sobre los puntajes.
     * Devuelve null si no hay candidatos.
     */
    fun elige(c: Context, ctx: String, candidatos: List<String>): String? {
        if (candidatos.isEmpty()) return null
        if (candidatos.size == 1) return candidatos[0]

        val ps = candidatos.map { puntaje(c, ctx, it) }
        val tope = ps.maxOrNull() ?: 0.0
        val ex = ps.map { exp((it - tope) / TAU) }
        val suma = ex.sum()
        if (suma <= 0.0) return candidatos.random()

        var r = Math.random() * suma
        for (i in candidatos.indices) {
            r -= ex[i]
            if (r <= 0.0) return candidatos[i]
        }
        return candidatos.last()
    }

    /** Los mejores de esta pantalla, para ordenar o para mostrar. */
    fun mejores(c: Context, ctx: String, limite: Int = 5): List<String> {
        val r = runCatching {
            db(c).rawQuery(
                "SELECT obj FROM v WHERE ctx = ? ORDER BY v DESC LIMIT ?",
                arrayOf(ctx, limite.toString())
            ).use { q ->
                val l = ArrayList<String>()
                while (q.moveToNext()) l.add(q.getString(0))
                l
            }
        }
        return r.getOrDefault(emptyList())
    }

    /** Cuantos objetivos distintos hay en este contexto. */
    fun ancho(c: Context, ctx: String): Int {
        val r = runCatching {
            db(c).rawQuery(
                "SELECT COUNT(*) FROM v WHERE ctx = ?",
                arrayOf(ctx)
            ).use { q -> if (q.moveToNext()) q.getInt(0) else 0 }
        }
        return r.getOrDefault(0)
    }

    /** Tira lo viejo y lo que nunca sirvio. */
    fun podar(c: Context) {
        runCatching {
            db(c).execSQL(
                "DELETE FROM v WHERE v < -0.3 AND n > 4"
            )
            db(c).execSQL(
                "DELETE FROM v WHERE ts < ?",
                arrayOf((System.currentTimeMillis() - 30L * 86400000L).toString())
            )
        }
    }
}
