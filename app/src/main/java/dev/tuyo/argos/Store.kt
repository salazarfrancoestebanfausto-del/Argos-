package dev.tuyo.argos

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

object Memoria {

    private var h: SQLiteOpenHelper? = null

    fun helper(c: Context): SQLiteOpenHelper? {
        if (h != null) return h
        h = object : SQLiteOpenHelper(c, "a.db", null, 2) {
            override fun onCreate(d: SQLiteDatabase) {
                d.execSQL("CREATE TABLE obs(t INTEGER, pkg TEXT, accion TEXT)")
                d.execSQL("CREATE TABLE permiso(k TEXT PRIMARY KEY, n INTEGER DEFAULT 0, t INTEGER)")
                d.execSQL("CREATE TABLE gusto(k TEXT, v TEXT, fuerza INTEGER DEFAULT 0, " +
                    "visto INTEGER DEFAULT 0, PRIMARY KEY(k,v))")
                d.execSQL("CREATE TABLE corr(t INTEGER, accion TEXT, pkg TEXT)")
            }
            override fun onUpgrade(d: SQLiteDatabase, a: Int, b: Int) {
                runCatching { d.execSQL("CREATE TABLE corr(t INTEGER, accion TEXT, pkg TEXT)") }
            }
        }
        return h
    }

    fun ver(c: Context, pkg: String?, accion: String) {
        runCatching {
            helper(c)?.writableDatabase?.execSQL(
                "INSERT INTO obs(t,pkg,accion) VALUES(?,?,?)",
                arrayOf(System.currentTimeMillis(), pkg, accion))
        }
    }

    fun corregir(c: Context, pkg: String?, accion: String) {
        runCatching {
            helper(c)?.writableDatabase?.execSQL(
                "INSERT INTO corr(t,accion,pkg) VALUES(?,?,?)",
                arrayOf(System.currentTimeMillis(), accion, pkg))
        }
    }

    fun contar(c: Context, k: String): Int {
        return runCatching {
            val cur = helper(c)?.readableDatabase
                ?.rawQuery("SELECT n FROM permiso WHERE k = ?", arrayOf(k))
            if (cur != null && cur.moveToFirst()) {
                val v = cur.getInt(0)
                cur.close()
                v
            } else 0
        }.getOrDefault(0)
    }

    fun aprobar(c: Context, k: String) {
        runCatching {
            helper(c)?.writableDatabase?.execSQL(
                "INSERT INTO permiso(k,n,t) VALUES(?,1,?) ON CONFLICT(k) DO UPDATE SET n = n + 1",
                arrayOf(k, System.currentTimeMillis()))
        }
    }

    fun olvidar(c: Context, k: String) {
        runCatching {
            helper(c)?.writableDatabase?.execSQL("DELETE FROM permiso WHERE k = ?", arrayOf(k))
        }
    }
}
