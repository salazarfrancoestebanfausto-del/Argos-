package dev.tuyo.argos

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

object Refuge {

    private const val P = "refugio"

    fun elegir(a: Activity, req: Int) {
        a.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), req)
    }

    fun adoptar(c: Context, uri: Uri) {
        runCatching {
            c.contentResolver.takePersistableUriPermission(uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        c.getSharedPreferences(P, 0).edit().putString("t", uri.toString()).apply()
    }

    private fun raiz(c: Context): DocumentFile? {
        val s = c.getSharedPreferences(P, 0).getString("t", null) ?: return null
        val d = runCatching { DocumentFile.fromTreeUri(c, Uri.parse(s)) }.getOrNull()
        return if (d != null && d.canWrite()) d else null
    }

    fun hay(c: Context): Boolean = raiz(c) != null

    fun escribir(c: Context, nombre: String, claro: ByteArray): Boolean {
        val d = raiz(c) ?: return false
        val f = d.findFile(nombre) ?: d.createFile("application/octet-stream", nombre) ?: return false
        return runCatching {
            c.contentResolver.openOutputStream(f.uri, "wt")!!.use { it.write(Seal.enc(claro)) }
            true
        }.getOrDefault(false)
    }

    fun leer(c: Context, nombre: String): ByteArray? {
        val f = raiz(c)?.findFile(nombre) ?: return null
        return runCatching {
            c.contentResolver.openInputStream(f.uri)!!.use { Seal.dec(it.readBytes()) }
        }.getOrNull()
    }

    fun respaldar(c: Context) {
        escribir(c, "reglas.bin", Rules.load(c).toByteArray())
        runCatching { escribir(c, "memoria.bin", c.getDatabasePath("a.db").readBytes()) }
    }

    fun restaurar(c: Context) {
        leer(c, "reglas.bin")?.let { Rules.save(c, String(it)) }
        leer(c, "memoria.bin")?.let { b ->
            runCatching { c.getDatabasePath("a.db").writeBytes(b) }
        }
    }
}
