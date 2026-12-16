package app.halia

import android.content.Context
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

/**
 * Tiny private diagnostic log (app-internal storage, never leaves the device) so odd statistics
 * can be explained afterwards. Records only Halia's own decisions: which supervised app started /
 * stopped being measured and why, flushed seconds, screen off, service lifecycle. No content of
 * other apps is ever written.
 *
 * Lines are written in order by a background thread: the service never waits for the disk.
 *
 * Read it with:  adb shell run-as app.halia cat files/diag.log
 */
object DiagLog {
    private const val FILE = "diag.log"
    private const val MAX_BYTES = 256 * 1024L
    private val fmt = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
    private val writer = Executors.newSingleThreadExecutor()

    fun log(context: Context, msg: String) {
        val line = "${LocalDateTime.now().format(fmt)} $msg\n"
        val app = context.applicationContext
        writer.execute { append(File(app.filesDir, FILE), line) }
    }

    private fun append(file: File, line: String) {
        try {
            if (file.length() > MAX_BYTES) {
                // Keep the newest half so the log never grows unbounded
                val keep = file.readText().takeLast((MAX_BYTES / 2).toInt())
                file.writeText(keep.substringAfter('\n'))
            }
            file.appendText(line)
        } catch (_: IOException) {
            // Diagnostics must never break the service
        }
    }
}
