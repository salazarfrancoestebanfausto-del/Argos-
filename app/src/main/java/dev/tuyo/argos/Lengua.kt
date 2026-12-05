package dev.tuyo.argos

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.sqrt

/**
 * Lengua. Vocabulario, cadenas y frases.
 *
 * Aprende de libros, de enciclopedia y de lo que dice el dueno.
 * Sirve para reconocer, para responder y para hablar.
 */
object Lengua {

    private const val V = 2
    private const val MAX_CHARS = 700_000
    private const val MAX_PAL = 40000
    private const val MAX_GRAM = 200000
    private const val MAX_FRASE = 12000
    private const val SCAN = 6000

    private val INGLES = listOf("the", "and", "of", "to", "is", "you", "that")

    private class Base(c: Context) :
        SQLiteOpenHelper(c.applicationContext, "lengua.db", null, V) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE pal (p TEXT PRIMARY KEY, n INTEGER NOT NULL, voz INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("CREATE TABLE gram (a TEXT NOT NULL, b TEXT NOT NULL, n INTEGER NOT NULL, PRIMARY KEY (a, b))")
            db.execSQL("CREATE TABLE frase (t TEXT NOT NULL, k TEXT NOT NULL)")
            db.execSQL("CREATE INDEX ix_gram_a ON gram(a)")
            db.execSQL("CREATE INDEX ix_pal_n ON pal(n)")
        }

        override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {
            db.execSQL("DROP TABLE IF EXISTS pal")
            db.execSQL("DROP TABLE IF EXISTS gram")
            db.execSQL("DROP TABLE IF EXISTS frase")
            onCreate(db)
        }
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

    fun nutrir(c: Context, u: String, avance: (String) -> Unit): Boolean {
        avance("descargando")
        val texto = runCatching { bajar(u) }.getOrNull() ?: return false
        return aprende(c, texto, avance)
    }

    fun aprende(c: Context, texto: String, avance: (String) -> Unit): Boolean {
        val cuerpo = recortar(texto).take(MAX_CHARS)
        if (cuerpo.length < 20000) return false
        if (esIngles(cuerpo)) return false
        avance("leyendo")

        val ps = palabras(cuerpo)
        if (ps.size < 3000) return false
        avance("aprendiendo")

        val d = db(c)
        val conteo = HashMap<String, Int>(8192)
        val pares = HashMap<String, Int>(32768)
        for (i in ps.indices) {
            val p = ps[i]
            conteo[p] = (conteo[p] ?: 0) + 1
            if (i > 0) {
                val k = ps[i - 1] + "\u0000" + p
                pares[k] = (pares[k] ?: 0) + 1
            }
        }

        d.beginTransaction()
        try {
            val st = d.compileStatement("INSERT OR REPLACE INTO pal(p,n,voz) VALUES(?,?,0)")
            for ((p, n) in conteo.entries.sortedByDescending { it.value }.take(MAX_PAL)) {
                st.bindString(1, p)
                st.bindLong(2, n.toLong())
                st.executeInsert()
            }
            st.close()

            val sg = d.compileStatement("INSERT OR REPLACE INTO gram(a,b,n) VALUES(?,?,?)")
            for ((k, n) in pares.entries.sortedByDescending { it.value }.take(MAX_GRAM)) {
                val i = k.indexOf('\u0000')
                sg.bindString(1, k.substring(0, i))
                sg.bindString(2, k.substring(i + 1))
                sg.bindLong(3, n.toLong())
                sg.executeInsert()
            }
            sg.close()

            val sf = d.compileStatement("INSERT INTO frase(t,k) VALUES(?,?)")
            for (f in frases(cuerpo).take(MAX_FRASE)) {
                sf.bindString(1, f)
                sf.bindString(2, tokens(f).joinToString(" "))
                sf.executeInsert()
            }
            sf.close()
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
        poda(c)
        avance("listo")
        return true
    }

    /** Aprende un texto corto, como un resumen de enciclopedia. */
    fun mete(c: Context, texto: String) {
        val ps = palabras(texto).filter { it.length > 2 }
        if (ps.size < 6) return
        runCatching {
            val d = db(c)
            d.beginTransaction()
            try {
                val st = d.compileStatement(
                    "INSERT INTO pal(p,n,voz) VALUES(?,1,0) " +
                        "ON CONFLICT(p) DO UPDATE SET n = n + 1")
                for (p in ps.distinct()) {
                    st.bindString(1, p)
                    st.executeInsert()
                }
                st.close()

                val sg = d.compileStatement(
                    "INSERT INTO gram(a,b,n) VALUES(?,?,1) " +
                        "ON CONFLICT(a,b) DO UPDATE SET n = n + 1")
                for (i in 1 until ps.size) {
                    sg.bindString(1, ps[i - 1])
                    sg.bindString(2, ps[i])
                    sg.executeInsert()
                }
                sg.close()

                val sf = d.compileStatement("INSERT INTO frase(t,k) VALUES(?,?)")
                for (f in frases(texto).take(6)) {
                    sf.bindString(1, f)
                    sf.bindString(2, tokens(f).joinToString(" "))
                    sf.executeInsert()
                }
                sf.close()
                d.setTransactionSuccessful()
            } finally {
                d.endTransaction()
            }
        }
    }

    private fun bajar(u: String): String {
        val cn = URL(u).openConnection() as HttpURLConnection
        cn.connectTimeout = 20000
        cn.readTimeout = 40000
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
        return if (a >= 0 && b > a) t.substring(a, b) else t
    }

    private fun esIngles(t: String): Boolean {
        val s = t.lowercase()
        val ing = INGLES.sumOf { i -> Regex("\\b$i\\b").findAll(s).count() }
        val esp = Regex("\\b(de|la|que|el|los|las)\\b").findAll(s).count()
        return ing > esp / 2
    }

    private fun palabras(t: String): List<String> =
        t.lowercase().replace(Regex("[^a-zñáéíóúü]+"), " ").split(" ")
            .filter { it.length > 1 }

    private fun tokens(t: String): List<String> =
        t.lowercase().replace(Regex("[^a-zñáéíóúü ]+"), " ").split(" ")
            .filter { it.length > 2 }.distinct()

    private fun frases(t: String): List<String> =
        t.split(Regex("[.!?¡¿\\n]+"))
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { f -> f.split(" ").size in 3..18 }

    fun absorbe(c: Context, texto: String) {
        val ps = palabras(texto.lowercase())
            .filter { it.length > 2 && it != "argos" }
            .distinct()
        if (ps.isEmpty()) return
        runCatching {
            val d = db(c)
            d.beginTransaction()
            try {
                val ins = d.compileStatement("INSERT OR IGNORE INTO pal(p,n,voz) VALUES(?,0,0)")
                val upd = d.compileStatement("UPDATE pal SET voz = voz + 1 WHERE p = ?")
                for (p in ps) {
                    ins.bindString(1, p)
                    ins.executeInsert()
                    upd.bindString(1, p)
                    upd.executeUpdateDelete()
                }
                ins.close()
                upd.close()
                d.setTransactionSuccessful()
            } finally {
                d.endTransaction()
            }
        }
    }

    fun conocida(c: Context, p: String): Boolean {
        val r = runCatching {
            db(c).rawQuery("SELECT n, voz FROM pal WHERE p = ?", arrayOf(p))
                .use { q -> if (q.moveToNext()) q.getInt(0) to q.getInt(1) else 0 to 0 }
        }.getOrDefault(0 to 0)
        return r.first > 0 && (r.second == 0 || r.second >= 2)
    }

    fun parecida(c: Context, consulta: String): String? {
        val q = tokens(consulta).filter { it.length > 3 }
        if (q.isEmpty()) return null
        val r = runCatching {
            db(c).rawQuery("SELECT t, k FROM frase LIMIT $SCAN", null).use { cur ->
                var mejor: String? = null
                var mejorP = 0.0
                while (cur.moveToNext()) {
                    val k = cur.getString(1)
                    if (k.isBlank()) continue
                    val ks = k.split(" ")
                    var cruce = 0
                    for (w in q) if (ks.contains(w)) cruce++
                    if (cruce < 2) continue
                    val p = cruce / sqrt(ks.size.toDouble())
                    if (p > mejorP) { mejorP = p; mejor = cur.getString(0) }
                }
                mejor
            }
        }
        return r.getOrNull()
    }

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
                d.rawQuery("SELECT b FROM gram WHERE a = ? ORDER BY n DESC LIMIT 6", arrayOf(actual))
                    .use { q ->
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

    private fun poda(c: Context) {
        runCatching {
            val d = db(c)
            d.execSQL("DELETE FROM pal WHERE p NOT IN (SELECT p FROM pal ORDER BY n DESC LIMIT $MAX_PAL)")
            d.execSQL("DELETE FROM gram WHERE a NOT IN (SELECT a FROM gram GROUP BY a ORDER BY SUM(n) DESC LIMIT $MAX_GRAM)")
            d.execSQL("DELETE FROM frase WHERE rowid NOT IN (SELECT rowid FROM frase LIMIT $MAX_FRASE)")
        }
    }

    fun olvidar(c: Context) {
        runCatching {
            db(c).delete("pal", null, null)
            db(c).delete("gram", null, null)
            db(c).delete("frase", null, null)
        }
    }
}