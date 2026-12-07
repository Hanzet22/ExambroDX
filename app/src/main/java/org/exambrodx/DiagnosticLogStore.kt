package org.exambrodx

import android.annotation.TargetApi
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Stores a bounded, app-private diagnostic history.
 *
 * Android does not grant ordinary apps unrestricted access to the system Logcat buffer.
 * This store records events explicitly emitted by ExambroDX, uncaught exceptions, and
 * historical process-exit metadata supplied by Android.
 */
internal object DiagnosticLogStore {
    private const val FILE_NAME = "exambrodx-diagnostics.log"
    private const val MAX_BYTES = 256 * 1024
    private const val MAX_TRACE_BYTES = 1024 * 1024
    private const val MAX_TRACE_FILES = 5
    private const val EXIT_HISTORY_LIMIT = 32
    private const val EXIT_STATE_PREFERENCES = "diagnostic_exit_state"
    private const val LAST_IMPORTED_EXIT_TIMESTAMP = "last_imported_exit_timestamp"
    private const val TAG = "ExambroDX.DiagnosticLogs"
    private const val TRACE_DIRECTORY = "crash-traces"
    private val lock = Any()
    private val historicalImportScheduled = AtomicBoolean(false)

    // The executor creates its worker lazily, so Application startup does not wait for
    // disk access or historical-exit trace extraction to finish.
    private val diagnosticsIo = Executors.newSingleThreadExecutor { task ->
        Thread(task, "ExambroDX-Diagnostics-IO").apply { isDaemon = true }
    }

    fun install(context: Context) {
        val app = context.applicationContext

        // Install crash forwarding immediately; historical log import is non-critical
        // startup work and must not delay the first frame.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous !is DiagnosticExceptionHandler) {
            Thread.setDefaultUncaughtExceptionHandler(DiagnosticExceptionHandler(app, previous))
        }

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            historicalImportScheduled.compareAndSet(false, true)
        ) {
            diagnosticsIo.execute {
                runCatching { importHistoricalExits(app) }
                    .onFailure { Log.w(TAG, "Unable to import historical process exits", it) }
            }
        }
    }

    fun info(context: Context, tag: String, message: String) =
        write(context, "INFO", tag, message)

    fun warn(context: Context, tag: String, message: String) =
        write(context, "WARN", tag, message)

    fun error(context: Context, tag: String, message: String, throwable: Throwable? = null) {
        val details = if (throwable == null) message else {
            message + "\n" + Log.getStackTraceString(throwable)
        }
        write(context, "ERROR", tag, details)
    }

    fun read(context: Context): String = synchronized(lock) {
        runCatching { File(context.filesDir, FILE_NAME).takeIf { it.exists() }?.readText() }
            .getOrNull().orEmpty()
    }

    /**
     * Reads the bounded diagnostic history on the shared I/O executor.
     * The callback runs on that worker; UI callers must dispatch to the main thread.
     */
    fun readAsync(context: Context, callback: (String) -> Unit) {
        val app = context.applicationContext
        diagnosticsIo.execute {
            callback(read(app))
        }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            runCatching { File(context.filesDir, FILE_NAME).delete() }
            runCatching {
                File(context.filesDir, TRACE_DIRECTORY).listFiles()?.forEach { it.delete() }
                File(context.filesDir, TRACE_DIRECTORY).delete()
            }
        }
    }

    @TargetApi(Build.VERSION_CODES.R)
    private fun importHistoricalExits(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val activityManager = context.getSystemService(ActivityManager::class.java) ?: return
        val exits = try {
            activityManager.getHistoricalProcessExitReasons(context.packageName, 0, EXIT_HISTORY_LIMIT)
        } catch (error: RuntimeException) {
            Log.w(TAG, "Android could not provide historical process exits", error)
            return
        }

        val preferences = context.getSharedPreferences(EXIT_STATE_PREFERENCES, Context.MODE_PRIVATE)
        var lastImported = preferences.getLong(LAST_IMPORTED_EXIT_TIMESTAMP, -1L)

        // Android returns newest-first history. Import oldest-first and advance a persistent
        // timestamp cursor so the same exit is not appended on every app launch.
        exits.asSequence()
            .filter { it.processName == context.packageName && it.timestamp > lastImported }
            .sortedBy { it.timestamp }
            .forEach { exit ->
                val traceFile = persistSystemTrace(context, exit)
                val details = buildString {
                    append("Previous process exited")
                    append("\nTimestamp: ").append(formatTimestamp(exit.timestamp))
                    append("\nReason: ").append(reasonName(exit.reason)).append(" (").append(exit.reason).append(')')
                    append("\nProcess: ").append(exit.processName)
                    append("\nPID: ").append(exit.pid)
                    append("\nStatus: ").append(exit.status)
                    append("\nImportance: ").append(exit.importance)
                    append("\nPSS: ").append(exit.pss).append(" KB")
                    append("\nRSS: ").append(exit.rss).append(" KB")
                    exit.description?.takeIf { it.isNotBlank() }?.let {
                        append("\nSystem description: ").append(it)
                    }
                    if (traceFile != null) {
                        append("\nSystem trace saved: ").append(traceFile)
                        if (exit.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
                            append(" (raw native tombstone protobuf)")
                        }
                    } else {
                        append("\nSystem trace: unavailable for this exit record")
                    }
                }
                write(context, "SYSTEM", "ProcessExit", details)
                lastImported = maxOf(lastImported, exit.timestamp)
            }

        preferences.edit().putLong(LAST_IMPORTED_EXIT_TIMESTAMP, lastImported).apply()
    }

    @TargetApi(Build.VERSION_CODES.R)
    private fun persistSystemTrace(context: Context, exit: ApplicationExitInfo): String? {
        val input = runCatching { exit.traceInputStream }.getOrNull() ?: return null
        val extension = if (exit.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) "pb" else "trace"
        val directory = File(context.filesDir, TRACE_DIRECTORY)
        val target = File(directory, "process-exit-" + exit.timestamp + "." + extension)
        return synchronized(lock) {
            runCatching {
                directory.mkdirs()
                var totalBytes = 0
                input.use { stream ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        while (totalBytes < MAX_TRACE_BYTES) {
                            val count = stream.read(buffer, 0, minOf(buffer.size, MAX_TRACE_BYTES - totalBytes))
                            if (count <= 0) break
                            output.write(buffer, 0, count)
                            totalBytes += count
                        }
                    }
                }
                pruneTraceFiles(directory)
                if (totalBytes == 0) {
                    target.delete()
                    null
                } else {
                    target.name + if (totalBytes >= MAX_TRACE_BYTES) " (truncated at 1 MiB)" else ""
                }
            }.getOrElse {
                target.delete()
                Log.w(TAG, "Unable to persist system trace for exit " + exit.timestamp, it)
                null
            }
        }
    }

    /**
     * Keeps the five newest system traces. The timestamp is embedded in the fixed-width
     * filename, so descending lexical order is deterministic and avoids extra file I/O.
     * Callers hold [lock] to serialize pruning with trace writes and clear().
     */
    private fun pruneTraceFiles(directory: File) {
        val traces = directory.listFiles()
            ?.filter {
                it.isFile &&
                    it.name.startsWith("process-exit-") &&
                    (it.extension == "trace" || it.extension == "pb")
            }
            ?: return

        traces.sortedByDescending { it.name }
            .drop(MAX_TRACE_FILES)
            .forEach { trace ->
                if (!trace.delete() && trace.exists()) {
                    Log.w(TAG, "Unable to remove old system trace " + trace.name)
                }
            }
    }

    @TargetApi(Build.VERSION_CODES.R)
    private fun reasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_CRASH -> "Java/Kotlin crash"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "Native crash"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "Low memory"
        ApplicationExitInfo.REASON_SIGNALED -> "Process signaled"
        ApplicationExitInfo.REASON_EXIT_SELF -> "Application requested exit"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "Initialization failure"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "Permission change"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Excessive resource usage"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "User requested stop"
        ApplicationExitInfo.REASON_USER_STOPPED -> "User stopped"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "Dependency died"
        ApplicationExitInfo.REASON_FREEZER -> "App freezer"
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "Package state changed"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "Package updated"
        ApplicationExitInfo.REASON_OTHER -> "Other"
        else -> "Unknown (unmapped reason)"
    }

    private fun formatTimestamp(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(timestamp))

    private fun write(context: Context, level: String, tag: String, message: String) {
        val app = context.applicationContext
        val timestamp = formatTimestamp(System.currentTimeMillis())
        val entry = "$timestamp $level/$tag: $message\n"
        synchronized(lock) {
            runCatching {
                val file = File(app.filesDir, FILE_NAME)
                file.appendText(entry)
                if (file.length() > MAX_BYTES) {
                    val tail = file.readText().takeLast(MAX_BYTES)
                    file.writeText("[older diagnostic entries trimmed]\n$tail")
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
            error(context, "Crash", "Uncaught exception on thread " + thread.name, throwable)
            delegate?.uncaughtException(thread, throwable)
        }
    }
}
