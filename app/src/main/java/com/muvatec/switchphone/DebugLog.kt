package com.muvatec.switchphone

import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File

/**
 * Optional debug log: while switched on, everything this app writes to logcat under the tag "SwitchPhone"
 * is copied into a file (size capped) that can be shared as text from the Tools tab.
 */
object DebugLog {
    private const val MAX = 1_500_000L
    @Volatile private var thread: Thread? = null
    @Volatile private var proc: Process? = null

    fun file(c: Context) = File(c.applicationContext.filesDir, "debug.log")
    fun enabled(c: Context) = c.applicationContext.getSharedPreferences("autokit", Context.MODE_PRIVATE).getBoolean("debug_log", false)
    fun setEnabled(c: Context, v: Boolean) {
        c.applicationContext.getSharedPreferences("autokit", Context.MODE_PRIVATE).edit().putBoolean("debug_log", v).apply()
        if (v) start(c) else stop()
    }

    @Synchronized fun start(c: Context) {
        if (thread?.isAlive == true) return
        val f = file(c)
        thread = Thread {
            runCatching {
                val p = Runtime.getRuntime().exec(arrayOf("logcat", "-v", "time", "-s", "SwitchPhone:D"))
                proc = p
                f.appendText("\n=== Debug log started ${java.util.Date()} ===\n")
                p.inputStream.bufferedReader().useLines { lines ->
                    var n = 0
                    lines.forEach { l ->
                        f.appendText(l + "\n")
                        if (++n % 200 == 0 && f.length() > MAX) {
                            val keep = f.readText().takeLast((MAX / 2).toInt())
                            f.writeText(keep)
                        }
                    }
                }
            }
        }.apply { isDaemon = true; start() }
    }

    @Synchronized fun stop() {
        runCatching { proc?.destroy() }
        proc = null; thread = null
    }

    fun clear(c: Context) { runCatching { file(c).writeText("") } }

    /** Last part of the log plus device/app info, as shareable text. */
    fun report(c: Context): String {
        val ver = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull()
        val head = "AA Switcher $ver | ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})\n" +
            "priority='${Prefs.preferredName(c)}' autostart=${Prefs.autostart(c)} boot=${Prefs.bootStart(c)} stopOnDisc=${Prefs.stopOnDisconnect(c)} triggers='${Prefs.triggers(c)}' autoAccept=${Prefs.autoAccept(c)}\n" +
            "myName='${Presence.myName}' known=${Prefs.knownNames(c)}\n\n"
        val body = runCatching { file(c).readText().takeLast(120_000) }.getOrDefault("")
        return head + body
    }

    fun share(c: Context) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report(c)).putExtra(Intent.EXTRA_SUBJECT, "AA Switcher debug log")
        c.startActivity(Intent.createChooser(i, "AA Switcher log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
