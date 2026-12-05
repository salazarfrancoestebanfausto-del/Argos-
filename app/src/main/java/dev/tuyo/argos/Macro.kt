package dev.tuyo.argos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Macros. Secuencias que salieron bien y se repiten sin adivinar.
 *
 * Cada macro guarda pasos por texto de nodo, no por coordenada, para que
 * sobreviva a cambios de tamano. Lleva aciertos y fallos; la que falla
 * se tira.
 */
object Macro {

    private class Base(c: Context) :
        SQLiteOpenHelper(c.applicationContext, "macro.db", null, 1) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE m (id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "pkg TEXT NOT NULL, sig TEXT NOT NULL, meta TEXT NOT NULL," +
                    "pasos TEXT NOT NULL, bien INTEGER NOT NULL DEFAULT 0," +
                    "mal INTEGER NOT NULL DEFAULT 0, ts INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX ix_m_pkg ON m(pkg)")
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

    class M(val id: Long, val pasos: List<String>, val bien: Int, val mal: Int)

    fun guarda(c: Context, pkg: String?, sig: String, meta: List<String>, pasos: List<String>) {
        if (pkg == null || pasos.isEmpty() || meta.isEmpty()) return
        val texto = pasos.joinToString("\n")
        val ya = runCatching {
            db(c).rawQuery(
                "SELECT id FROM m WHERE pkg = ? AND pasos = ? LIMIT 1",
                arrayOf(pkg, texto)
            ).use { q -> if (q.moveToNext()) q.getLong(0) else 0L }
        }.getOrDefault(0L)
        if (ya > 0L) {
            premia(c, ya)
            return
        }
        val v = ContentValues().apply {
            put("pkg", pkg)
            put("sig", sig)
            put("meta", meta.joinToString(" "))
            put("pasos", texto)
            put("ts", System.currentTimeMillis())
        }
        runCatching { db(c).insert("m", null, v) }
    }

    /** La mejor macro para esta app y estas palabras. null si no hay. */
    fun busca(c: Context, pkg: String?, meta: List<String>): M? {
        if (pkg == null || meta.isEmpty()) return null
        val r = runCatching {
            db(c).rawQuery(
                "SELECT id, pasos, meta, bien, mal FROM m WHERE pkg = ? " +
                    "AND bien >= mal ORDER BY bien DESC, ts DESC LIMIT 8",
                arrayOf(pkg)
            ).use { q ->
                var mejor: M? = null
                var mejorP = 0
                while (q.moveToNext()) {
                    val suyas = q.getString(2).split(" ")
                    val cruce = meta.count { suyas.contains(it) }
                    if (cruce > mejorP) {
                        mejorP = cruce
                        mejor = M(q.getLong(0), q.getString(1).split("\n"), q.getInt(3), q.getInt(4))
                    }
                }
                if (mejorP >= 1) mejor else null
            }
        }
        return r.getOrNull()
    }

    fun premia(c: Context, id: Long) {
        runCatching {
            db(c).execSQL("UPDATE m SET bien = bien + 1 WHERE id = ?", arrayOf(id.toString()))
        }
    }

    fun castiga(c: Context, id: Long) {
        runCatching {
            db(c).execSQL("UPDATE m SET mal = mal + 1 WHERE id = ?", arrayOf(id.toString()))
        }
    }

    /**
     * Ejecuta una macro. Cada paso es "accion|objetivo|x|y".
     * Si un paso no prende, para y devuelve el indice del fallo (-1 si todo bien).
     */
    fun juega(c: Context, m: M): Int {
        val hand = Hand.inst ?: return 0
        for (i in m.pasos.indices) {
            val p = m.pasos[i].split("|")
            if (p.size < 4) continue
            val tipo = p[0]
            val objetivo = p[1]
            if (tipo != "tap") continue

            val antes = hand.pantalla()
            val previo = hand.ultimoToque
            val hecho = objetivo.isNotBlank() && hand.tocarTexto(objetivo)
            if (!hecho) return i

            var hubo = false
            val fin = System.currentTimeMillis() + 2000
            while (System.currentTimeMillis() < fin) {
                if (hand.ultimoToque != previo || hand.pantalla() != antes) { hubo = true; break }
                Thread.sleep(120)
            }
            if (!hubo) return i
            Thread.sleep(400)
        }
        return -1
    }

    /** Tira las macros que fallan mas de lo que aciertan. */
    fun poda(c: Context) {
        runCatching { db(c).execSQL("DELETE FROM m WHERE mal >= 3 AND mal > bien") }
    }
}
