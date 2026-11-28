package dev.tuyo.argos

import android.app.Application
import java.io.File

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        val previo = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { hilo, e ->
            runCatching {
                File(filesDir, "crash.txt").writeText(
                    e.stackTraceToString() + "\n\nhilo: " + hilo.name)
            }
            previo?.uncaughtException(hilo, e)
        }
    }
}
