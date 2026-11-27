package dev.tuyo.argos

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.util.Base64
import java.io.ByteArrayOutputStream

object ScreenCapture {

    var token: Intent? = null
    private var proj: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vd: VirtualDisplay? = null

    fun init(c: Context): Boolean = runCatching {
        if (proj != null) return true
        val t = token ?: return false
        val m = c.resources.displayMetrics
        reader = ImageReader.newInstance(m.widthPixels, m.heightPixels, PixelFormat.RGBA_8888, 2)
        proj = c.getSystemService(MediaProjectionManager::class.java)
            .getMediaProjection(Activity.RESULT_OK, t)
        proj!!.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { vd?.release(); vd = null; proj = null }
        }, Handler(Looper.getMainLooper()))
        vd = proj!!.createVirtualDisplay(
            "argos", m.widthPixels, m.heightPixels, m.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader!!.surface, null, null
        )
        true
    }.getOrDefault(false)

    fun grab(): Bitmap? {
        val img = reader?.acquireLatestImage() ?: return null
        return runCatching {
            img.use {
                val pl = it.planes[0]
                val pad = pl.rowStride - pl.pixelStride * it.width
                val raw = Bitmap.createBitmap(
                    it.width + pad / pl.pixelStride, it.height, Bitmap.Config.ARGB_8888)
                raw.copyPixelsFromBuffer(pl.buffer)
                val cut = Bitmap.createBitmap(raw, 0, 0, it.width, it.height)
                Bitmap.createScaledBitmap(cut, 540, cut.height * 540 / cut.width, true)
            }
        }.getOrNull()
    }

    fun b64(b: Bitmap): String {
        val o = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, 55, o)
        return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP)
    }
}
