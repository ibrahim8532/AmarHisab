
package com.amarhisab.app

import android.app.Application
import com.amarhisab.app.di.AppContainer
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class AmarHisabApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()

        installCrashReporter()

        container = AppContainer(this)
    }

    private fun installCrashReporter() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->

            try {
                val writer = StringWriter()
                throwable.printStackTrace(PrintWriter(writer))

                val report = """
                    AMAR HISAB CRASH REPORT

                    Thread: ${thread.name}

                    ${writer}
                """.trimIndent()

                File(filesDir, "amarhisab-crash.txt")
                    .writeText(report)

            } catch (_: Exception) {
                // Keep the original crash handler working.
            }

            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}
