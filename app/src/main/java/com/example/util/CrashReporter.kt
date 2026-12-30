package com.example.util

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight uncaught-exception logger that writes the most recent crash stack trace
 * to app-private storage so it can be displayed once on the next successful launch.
 */
object CrashReporter {
    private const val CRASH_FILE_NAME = "last_crash.txt"
    private const val MAX_STACK_CHARS = 8_000
    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            installed = true
            val appContext = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val sw = StringWriter()
                    PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
                    val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                    val report = buildString {
                        appendLine("Time: $timestamp")
                        appendLine("SDK: ${Build.VERSION.SDK_INT} (${Build.MODEL})")
                        appendLine("Thread: ${thread.name}")
                        appendLine()
                        append(sw.toString().take(MAX_STACK_CHARS))
                    }
                    File(appContext.filesDir, CRASH_FILE_NAME).writeText(report)
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun readLastCrash(context: Context): String? {
        return runCatching {
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (file.exists() && file.length() > 0L) file.readText() else null
        }.getOrNull()
    }

    fun clearLastCrash(context: Context) {
        runCatching {
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (file.exists()) file.delete()
        }
    }
}
