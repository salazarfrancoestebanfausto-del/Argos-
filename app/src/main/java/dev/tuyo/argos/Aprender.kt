package dev.tuyo.argos

import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Context

object Aprender {

    fun destilar(c: Context) {
        val db = Memoria.helper(c)?.writableDatabase ?: return
        val desde = System.currentTimeMillis() - 30L * 86_400_000L
        runCatching {
            db.rawQuery(
                "SELECT pkg, accion, COUNT(*) n FROM obs " +
                "WHERE t > ? AND pkg IS NOT NULL GROUP BY pkg, accion " +
                "HAVING n >= 3 ORDER BY n DESC LIMIT 15",
                arrayOf(desde.toString())
            ).use { cur ->
                while (cur.moveToNext()) subir(db, cur.getString(1), cur.getString(0), cur.getInt(2))
            }
            db.execSQL("DELETE FROM obs WHERE t < ?",
                arrayOf((desde - 60L * 86_400_000L).toString()))
            val viejo = System.currentTimeMillis() - 60L * 86_400_000L
            db.execSQL("DELETE FROM gusto WHERE visto < ?", arrayOf(viejo.toString()))
            db.execSQL("DELETE FROM corr WHERE t < ?", arrayOf(viejo.toString()))
        }
    }

    private fun subir(db: android.database.sqlite.SQLiteDatabase, k: String, v: String, n: Int) {
        val ahora = System.currentTimeMillis()
        db.execSQL(
            "INSERT INTO gusto(k,v,fuerza,visto) VALUES(?,?,?,?) " +
            "ON CONFLICT(k,v) DO UPDATE SET fuerza = fuerza + ?, visto = ?",
            arrayOf(k, v, n, ahora, n, ahora)
        )
    }

    fun perfil(c: Context): String = runCatching {
        val db = Memoria.helper(c)?.readableDatabase ?: return ""
        val sb = StringBuilder()
        db.rawQuery(
            "SELECT k,v FROM gusto WHERE fuerza >= 3 ORDER BY fuerza DESC LIMIT 10", null
        ).use { cur ->
            while (cur.moveToNext()) sb.append("· ").append(cur.getString(0))
                .append(" → ").append(cur.getString(1)).append("\n")
        }
        sb.toString().take(500)
    }.getOrDefault("")

    fun malezas(c: Context): String = runCatching {
        val db = Memoria.helper(c)?.readableDatabase ?: return ""
        val desde = System.currentTimeMillis() - 30L * 86_400_000L
        val sb = StringBuilder()
        db.rawQuery(
            "SELECT accion, pkg, COUNT(*) n FROM corr WHERE t > ? " +
            "GROUP BY accion, pkg HAVING n >= 2 ORDER BY n DESC LIMIT 5",
            arrayOf(desde.toString())
        ).use { cur ->
            while (cur.moveToNext()) sb.append("· ").append(cur.getString(0))
                .append(" en ").append(cur.getString(1)).append("\n")
        }
        sb.toString().take(300)
    }.getOrDefault("")

    fun lista(c: Context): List<Triple<String, String, Int>> {
        val r = ArrayList<Triple<String, String, Int>>()
        runCatching {
            val db = Memoria.helper(c)?.readableDatabase ?: return r
            db.rawQuery("SELECT k,v,fuerza FROM gusto ORDER BY fuerza DESC LIMIT 40", null)
                .use { cur ->
                    while (cur.moveToNext())
                        r.add(Triple(cur.getString(0), cur.getString(1), cur.getInt(2)))
                }
        }
        return r
    }

    fun borrar(c: Context, k: String, v: String) {
        runCatching {
            Memoria.helper(c)?.writableDatabase?.execSQL(
                "DELETE FROM gusto WHERE k = ? AND v = ?", arrayOf(k, v))
        }
    }
}

class Destilar : JobService() {
    override fun onStartJob(p: JobParameters?): Boolean {
        Thread { Aprender.destilar(this); jobFinished(p, false) }.start()
        return true
    }
    override fun onStopJob(p: JobParameters?): Boolean = true
}
