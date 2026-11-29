package com.example.quickmemo

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class UpdateInfo(val versionCode: Int) {
    val versionName get() = "1.0.$versionCode"
}

/**
 * GitHub の rel/version.txt（CI の実行番号）と自分の versionCode を比べて、新しい版があるかを調べる。
 * 調べるのは 1 時間に 1 回まで。インストールは UpdateActivity が行う。
 */
object UpdateChecker {
    const val BASE_URL = "https://raw.githubusercontent.com/paijp/note4phone/main/rel/"
    private const val PREFS_NAME = "quick_memo_prefs"
    private const val KEY_LATEST = "update_latest"
    private const val KEY_CHECKED = "update_checked_at"
    private const val CACHE_DURATION_MS = 60 * 60 * 1000L

    private val executor = Executors.newSingleThreadExecutor()

    // force = true なら、間隔に関係なく毎回確認する（アプリのメイン画面から）
    fun checkIfNeeded(context: Context, force: Boolean = false, onResult: (UpdateInfo?) -> Unit) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong(KEY_CHECKED, 0) < CACHE_DURATION_MS) {
            onResult(newer(prefs.getInt(KEY_LATEST, 0)))
            return
        }
        executor.execute {
            val latest = try {
                fetchLatest()
            } catch (_: Exception) {
                null
            }
            if (latest != null) prefs.edit().putInt(KEY_LATEST, latest).putLong(KEY_CHECKED, now).apply()
            Handler(Looper.getMainLooper()).post { onResult(newer(latest ?: 0)) }
        }
    }

    fun fetchLatest(): Int {
        val c = URL(BASE_URL + "version.txt").openConnection() as HttpURLConnection
        c.useCaches = false
        c.connectTimeout = 10000
        c.readTimeout = 10000
        try {
            if (c.responseCode != 200) throw Exception("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8).trim().toInt()
        } finally {
            c.disconnect()
        }
    }

    private fun newer(latest: Int) = if (latest > BuildConfig.VERSION_CODE) UpdateInfo(latest) else null

    fun openDownload(context: Context, info: UpdateInfo) {
        context.startActivity(Intent(context, UpdateActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
