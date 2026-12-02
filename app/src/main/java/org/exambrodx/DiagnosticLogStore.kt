package org.exambrodx

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Stores a bounded, app-private diagnostic history.
 *
 * Android does not grant ordinary apps unrestricted access to the system Logcat buffer.
 * This store therefore records only events explicitly emitted by ExambroDX and uncaught
 * exceptions handled by the process default exception handler.
 */
internal object DiagnosticLogStore {
    private const val FILE_NAME = "exambrodx-diagnostics.log"
    private const val MAX_BYTES = 256 * 1024
    private val lock = Any()
    @Volatile private var appContext: Context? = null

    fun install(context: Context) {
        val app = context.applicationContext
        appContext = app
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is DiagnosticExceptionHandler) return
        Thread.setDefaultUncaughtExceptionHandler(
            DiagnosticExceptionHandler(app, previous)
        )
    }

    fun info(context: Context, tag: String, message: String) =
        write(context, "INFO", tag, message)

    fun warn(context: Context, tag: String, message: String) =
        write(context, "WARN", tag, message)

    fun error(context: Context, tag: String, message: String, throwable: Throwable? = null) {
        val details = if (throwable == null) message else {
            message + "\\n" + Log.getStackTraceString(throwable)
        }
        write(context, "ERROR", tag, details)
    }

    fun read(context: Context): String = synchronized(lock) {
        runCatching { File(context.filesDir, FILE_NAME).takeIf { it.exists() }?.readText() }
            .getOrNull().orEmpty()
    }

    fun clear(context: Context) {
        synchronized(lock) {
            runCatching { File(context.filesDir, FILE_NAME).delete() }
        }
    }

    private fun write(context: Context, level: String, tag: String, message: String) {
        val app = context.applicationContext
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val entry = "$timestamp $level/$tag: $message\\n"
        synchronized(lock) {
            runCatching {
                val file = File(app.filesDir, FILE_NAME)
                file.appendText(entry)
                if (file.length() > MAX_BYTES) {
                    val tail = file.readText().takeLast(MAX_BYTES)
                    file.writeText("[older diagnostic entries trimmed]\\n$tail")
                }
            }
        }
        when (level) {
            "ERROR" -> Log.e("ExambroDX/$tag", message)
            "WARN" -> Log.w("ExambroDX/$tag", message)
            else -> Log.i("ExambroDX/$tag", message)
        }
    }

    private class DiagnosticExceptionHandler(
        private val context: Context,
        private val delegate: Thread.UncaughtExceptionHandler?
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            error(
                context,
                "Crash",
                "Uncaught exception on thread ${thread.name}",
                throwable
            )
            delegate?.uncaughtException(thread, throwable)
        }
    }
}
