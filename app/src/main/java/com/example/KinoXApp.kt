package com.example

import android.app.Application
import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KinoXApp : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashRecorder(this)
    }

    companion object {
        private const val CRASH_FILE_NAME = "last_crash.txt"
        private const val MAX_CRASH_CHARS = 16_000
        @Volatile
        private var handlerInstalled = false

        fun installCrashRecorder(context: Context) {
            if (handlerInstalled) return
            synchronized(this) {
                if (handlerInstalled) return
                val appContext = context.applicationContext
                val previous = Thread.getDefaultUncaughtExceptionHandler()
                Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                    recordCrash(appContext, throwable, thread.name)
                    previous?.uncaughtException(thread, throwable)
                }
                handlerInstalled = true
            }
        }

        fun recordCrash(context: Context, throwable: Throwable, threadName: String = Thread.currentThread().name) {
            runCatching {
                val report = buildCrashReport(context, throwable, threadName)
                val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
                file.writeText(report, Charsets.UTF_8)
            }
        }

        fun readLastCrash(context: Context): String? {
            return runCatching {
                val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
                if (file.exists() && file.isFile && file.length() > 0L) {
                    file.readText(Charsets.UTF_8).take(MAX_CRASH_CHARS)
                } else {
                    null
                }
            }.getOrNull()
        }

        fun clearLastCrash(context: Context) {
            runCatching {
                val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
                if (file.exists()) file.delete()
            }
        }

        private fun buildCrashReport(context: Context, throwable: Throwable, threadName: String): String {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val sw = StringWriter()
            PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
            val stack = sw.toString()
            val header = buildString {
                appendLine("KinoX Crash Report")
                appendLine("Time: $timestamp")
                appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                appendLine("Thread: $threadName")
                appendLine()
            }
            return (header + stack).take(MAX_CRASH_CHARS)
        }
    }
}
