package com.antiscroll.app

import android.content.Context
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Tiny private diagnostic log (app-internal storage, never leaves the device) so odd statistics
 * can be explained afterwards. Records only Halia's own decisions: which supervised app started /
 * stopped being measured and why, flushed seconds, screen off, service lifecycle. No content of
 * other apps is ever written.
 *
 * Read it with:  adb shell run-as com.antiscroll.app cat files/diag.log
 */
object DiagLog {
    private const val FILE = "diag.log"
    private const val MAX_BYTES = 256 * 1024L
    private val fmt = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")

    @Synchronized
    fun log(context: Context, msg: String) {
        try {
            val f = File(context.filesDir, FILE)
            if (f.length() > MAX_BYTES) {
                // Keep the newest half so the log never grows unbounded
                val keep = f.readText().takeLast((MAX_BYTES / 2).toInt())
                f.writeText(keep.substringAfter('\n'))
            }
            f.appendText("${LocalDateTime.now().format(fmt)} $msg\n")
        } catch (_: Exception) {
            // Diagnostics must never break the service
        }
    }

    fun read(context: Context): String =
        try { File(context.filesDir, FILE).readText() } catch (_: Exception) { "" }
}
