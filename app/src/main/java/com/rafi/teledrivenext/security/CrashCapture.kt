package com.rafi.teledrivenext.security

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * In-app crash capture: an uncaught-exception handler that writes the stack
 * trace to an app-private file before chaining to the previous (default)
 * handler, so the process still dies exactly as Android expects but the next
 * launch can show "Last crash" in Settings for diagnosis. Nothing is uploaded
 * anywhere; the user copies/shares it manually if they choose.
 */
object CrashCapture {
    private const val DIR = "crash"
    private const val FILE = "last_crash.txt"
    @Volatile private var installed = false

    fun install(context: Context, appVersion: String) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val file = crashFile(appContext)
                file.parentFile?.mkdirs()
                file.writeText(
                    formatCrashReport(
                        appVersion = appVersion,
                        sdkInt = Build.VERSION.SDK_INT,
                        device = "${Build.MANUFACTURER} ${Build.MODEL}",
                        threadName = thread.name,
                        timeMillis = System.currentTimeMillis(),
                        error = error,
                    ),
                )
            }
            // Chain: keep Android's normal crash behaviour.
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }

    fun crashFile(context: Context): File = File(File(context.filesDir, DIR), FILE)

    fun lastCrash(context: Context): String? =
        runCatching { crashFile(context).takeIf { it.isFile }?.readText() }
            .getOrNull()?.takeIf { it.isNotBlank() }

    fun clear(context: Context) {
        runCatching { crashFile(context).delete() }
    }
}

/** Pure formatter (unit-testable). Contains no user file names or credentials. */
fun formatCrashReport(
    appVersion: String,
    sdkInt: Int,
    device: String,
    threadName: String,
    timeMillis: Long,
    error: Throwable,
): String {
    val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
    val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timeMillis))
    return buildString {
        appendLine("TG Drive crash report")
        appendLine("Time: $time")
        appendLine("App version: $appVersion")
        appendLine("Android SDK: $sdkInt")
        appendLine("Device: $device")
        appendLine("Thread: $threadName")
        appendLine("Error: ${error.javaClass.name}: ${error.message}")
        appendLine()
        append(trace)
    }
}
