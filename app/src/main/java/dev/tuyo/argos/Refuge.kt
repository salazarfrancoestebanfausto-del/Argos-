package dev.tuyo.argos

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File

object Refuge {

    private const val P = "refugio"

    fun elegir(a: Activity, req: Int) {
        a.startActivityForResult(
            Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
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
        val guardado = c.getSharedPreferences(P, 0).getString("t", null) ?: return null
        val carpeta = runCatching {
            DocumentFile.fromTreeUri(c, Uri.parse(guardado))
        }.getOrNull() ?: return
