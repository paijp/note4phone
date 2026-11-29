package com.example.quickmemo

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 問題があったときに貼ってもらうためのデバッグ用ログ。
 * アプリ内の出来事をファイルに追記し（最大 1000 行）、落ちたときの例外も残す。
 * コピーするときは、端末の情報と、このアプリの logcat も付ける。
 */
object DebugLog {
    private const val TAG = "QuickMemo"
    private const val MAX_LINES = 1000
    private var file: File? = null

    fun init(context: Context) {
        if (file != null) return
        file = File(context.filesDir, "debug.log")
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            write("CRASH in ${t.name}: ${Log.getStackTraceString(e)}")
            prev?.uncaughtException(t, e)
        }
    }

    fun d(msg: String) {
        Log.d(TAG, msg)
        write(msg)
    }

    @Synchronized
    private fun write(msg: String) {
        val f = file ?: return
        try {
            val line = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date()) + " " + msg + "\n"
            f.appendText(line)
            // 長くなりすぎたら古い行を捨てる
            if (f.length() > 200_000) {
                val lines = f.readLines()
                f.writeText(lines.takeLast(MAX_LINES).joinToString("\n") + "\n")
            }
        } catch (_: Exception) {
        }
    }

    fun text(context: Context): String {
        val head = listOf(
            "== QuickMemo debug log ==",
            "app: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            "device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
            "",
            "== app log ==",
        ).joinToString("\n")
        val app = try {
            File(context.filesDir, "debug.log").readText()
        } catch (_: Exception) {
            "(none)"
        }
        // 自分のプロセスの logcat は、権限なしで読める
        val logcat = try {
            val p = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "300", "--pid", android.os.Process.myPid().toString()))
            p.inputStream.bufferedReader().readText()
        } catch (e: Exception) {
            "(logcat unavailable: $e)"
        }
        return "$head\n$app\n== logcat (this process, last 300 lines) ==\n$logcat"
    }

    fun clear(context: Context) {
        try {
            File(context.filesDir, "debug.log").writeText("")
        } catch (_: Exception) {
        }
    }
}
