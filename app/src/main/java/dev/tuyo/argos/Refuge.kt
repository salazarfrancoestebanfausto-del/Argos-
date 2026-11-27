package dev.tuyo.argos

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File

object Refuge {

    private const val P = "refugio"

    fun elegir(a: Activity, req: Int) = a.startActivityForResult(
        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), req)

    fun adoptar(c: Context, uri: Uri) {
        runCatching {
            c.contentResolver.takePersistableUriPermission(uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        c.getSharedPreferences(P, 0).edit().putString("t", uri.toString()).apply()
    }

    private fun raiz(c: Context): DocumentFile? = runCatching {
        c.getSharedPreferences(P, 0).getString("t", null)
            ?.let { DocumentFile.fromTreeUri(c, it) }?.takeIf { it.canWrite() }
    }.getOrNull()

    fun hay(c: Context): Boolean = raiz(c) != null

    fun escribir(c: Context, nombre: String, claro: ByteArray): Boolean = runCatching {
        val d = raiz(c) ?: return false
        val f = d.findFile(nombre) ?: d.createFile("application/octet-stream", nombre) ?: return false
        c.contentResolver.openOutputStream(f.uri, "wt")!!.use { it.write(Seal.enc(claro)) }
        true
    }.getOrDefault(false)

    fun leer(c: Context, nombre: String): ByteArray? = runCatching {
        val f = raiz(c)?.findFile(nombre) ?: return null
        c.contentResolver.openInputStream(f.uri)!!.use { Seal.dec(it.readBytes()) }
    }.getOrNull()

    fun respaldar(c: Context) {
        runCatching {
            escribir(c, "reglas.bin", Rules.load(c).toByteArray())
            escribir(c, "memoria.bin", c.getDatabasePath("a.db").readBytes())
        }
    }

    fun restaurar(c: Context) {
        runCatching {
            leer(c, "reglas.bin")?.let { Rules.save(c, String(it)) }
            leer(c, "memoria.bin")?.let { File(c.filesDir, "a.db").writeBytes(it) }
        }
    }
}
