package com.techfox.pixelinstaller.util

import android.content.Context
import android.os.Build
import timber.log.Timber
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CrashHandler private constructor(
    private val filesDir: File,
    private val deviceInfo: String,
    private val defaultHandler: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {

    companion object {
        private const val TAG = "CrashHandler"
        private const val CRASH_LOG_FILE = "ui_crashes.log"
        private const val MAX_CRASH_LOG_SIZE = 500_000L

        @Volatile
        private var instance: CrashHandler? = null

        fun install(context: Context) {
            if (instance == null) {
                synchronized(this) {
                    if (instance == null) {
                        val appContext = context.applicationContext
                        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
                        val handler = CrashHandler(
                            filesDir = appContext.filesDir,
                            deviceInfo = buildDeviceInfo(appContext),
                            defaultHandler = defaultHandler,
                        )
                        instance = handler
                        Thread.setDefaultUncaughtExceptionHandler(handler)
                        Timber.tag(TAG).i("Crash handler installed")
                    }
                }
            }
        }

        fun getCrashLogs(context: Context): String {
            return try {
                val file = File(context.filesDir, CRASH_LOG_FILE)
                if (file.exists()) file.readText() else "No crash logs"
            } catch (e: Exception) {
                "Error reading crash logs: ${e.message}"
            }
        }

        fun clearCrashLogs(context: Context) {
            try {
                File(context.filesDir, CRASH_LOG_FILE).delete()
                Timber.tag(TAG).i("Crash logs cleared")
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Error clearing crash logs")
            }
        }

        private fun buildDeviceInfo(context: Context): String = buildString {
            appendLine("  Model: ${Build.MODEL}")
            appendLine("  Manufacturer: ${Build.MANUFACTURER}")
            appendLine("  Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("  Brand: ${Build.BRAND}")
            appendLine("  Device: ${Build.DEVICE}")
            try {
                val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pi.longVersionCode.toString()
                } else {
                    @Suppress("DEPRECATION") pi.versionCode.toString()
                }
                appendLine("  App Version: ${pi.versionName} ($code)")
            } catch (_: Exception) {
                appendLine("  App Version: Unknown")
            }
        }
    }

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            Timber.tag(TAG).e("=== UNCAUGHT EXCEPTION ===")
            Timber.tag(TAG).e("Thread: ${thread.name} (id=${threadId(thread)})")
            Timber.tag(TAG).e("Exception: ${throwable.javaClass.simpleName}: ${throwable.message}")
            Timber.tag(TAG).e(getStackTraceString(throwable))
            saveCrashToFile(thread, throwable)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in crash handler")
        } finally {
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun saveCrashToFile(thread: Thread, throwable: Throwable) {
        try {
            val file = File(filesDir, CRASH_LOG_FILE)
            if (file.exists() && file.length() > MAX_CRASH_LOG_SIZE) {
                val backup = File(filesDir, "${CRASH_LOG_FILE}.old")
                file.renameTo(backup)
            }
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
            val stackTrace = getStackTraceString(throwable)
            val crashReport = buildString {
                appendLine("=".repeat(60))
                appendLine("CRASH REPORT - $timestamp")
                appendLine("=".repeat(60))
                appendLine()
                appendLine("Device Info:")
                appendLine(deviceInfo)
                appendLine("Thread: ${thread.name} (id=${threadId(thread)})")
                appendLine("Exception: ${throwable.javaClass.name}")
                appendLine("Message: ${throwable.message}")
                appendLine()
                appendLine("Stack Trace:")
                appendLine(stackTrace)
                appendLine()
            }
            file.appendText(crashReport)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to save crash to file")
        }
    }

    // Thread.threadId() (Java 19) is not part of the Android SDK — it is absent
    // from the compileSdk 37 stubs — so getId() remains the only way to read it.
    @Suppress("DEPRECATION")
    private fun threadId(thread: Thread): Long = thread.id

    private fun getStackTraceString(throwable: Throwable): String {
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        throwable.printStackTrace(pw)
        return sw.toString()
    }
}
