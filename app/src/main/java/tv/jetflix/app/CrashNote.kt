package tv.jetflix.app

import android.content.Context

/** Keeps the last crash on this TV so the next launch can show it. Nothing leaves the device. */
object CrashNote {
    private fun file(c: Context) = java.io.File(c.filesDir, "last_crash.txt")

    fun install(c: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { file(c).writeText(sanitized(e)) }
            previous?.uncaughtException(t, e)
        }
    }

    /** Class names and app code locations only. Exception messages can hold addresses or tokens, so they are dropped. */
    internal fun sanitized(e: Throwable): String {
        val out = StringBuilder()
        var t: Throwable? = e
        var depth = 0
        while (t != null && depth < 3) {
            out.append(t.javaClass.name).append('\n')
            t.stackTrace.filter { it.className.startsWith("tv.jetflix") }.take(4).forEach { out.append("  at ${it.className}.${it.methodName}:${it.lineNumber}\n") }
            t = t.cause
            depth++
        }
        return out.toString().take(600)
    }

    fun read(c: Context): String? = file(c).takeIf { it.exists() }?.readText()

    fun clear(c: Context) { file(c).delete() }
}
