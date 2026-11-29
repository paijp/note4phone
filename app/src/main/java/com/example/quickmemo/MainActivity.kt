package com.example.quickmemo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    companion object {
        private const val NOTIFICATION_PERMISSION_CODE = 1001
    }
    private lateinit var statusText: TextView
    private lateinit var toggleButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DebugLog.init(this)
        DebugLog.d("MainActivity.onCreate")
        setContentView(R.layout.activity_main)
        findViewById<Button>(R.id.btnCopyLog).setOnClickListener {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("debug log", DebugLog.text(this)))
            Toast.makeText(this, getString(R.string.log_copied), Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnClearLog).setOnClickListener {
            DebugLog.clear(this)
            Toast.makeText(this, getString(R.string.log_cleared), Toast.LENGTH_SHORT).show()
        }
        statusText = findViewById(R.id.statusText)
        toggleButton = findViewById(R.id.toggleButton)
        toggleButton.setOnClickListener {
            if (MemoNotificationService.isRunning) stopMemoService() else startMemoService()
        }
        // 通知（Android 13 以降）とマイク（音声入力）の許可をまとめて求める。
        // メモ画面はロック画面の上に出るので、そこでは許可のダイアログを出せない
        val need = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) need.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = need.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        DebugLog.d("permissions missing=$missing")
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), NOTIFICATION_PERMISSION_CODE)
        }
    }
    override fun onResume() {
        super.onResume()
        updateUI()
        // この画面を開くたびに、更新があるか確認する（デバッグ中にすぐ新しい版を入れられるように）
        UpdateChecker.checkIfNeeded(this, force = true) { info ->
            DebugLog.d("update check: latest=${info?.versionCode ?: "none"} current=${BuildConfig.VERSION_CODE}")
            if (info != null && !isFinishing) {
                android.app.AlertDialog.Builder(this)
                    .setTitle(getString(R.string.update_available, info.versionName))
                    .setPositiveButton(getString(R.string.btn_update)) { _, _ -> UpdateChecker.openDownload(this, info) }
                    .setNegativeButton(getString(R.string.btn_cancel), null)
                    .show()
            }
        }
    }
    private fun startMemoService() {
        ContextCompat.startForegroundService(this, Intent(this, MemoNotificationService::class.java))
        Toast.makeText(this, getString(R.string.msg_enabled), Toast.LENGTH_SHORT).show()
        toggleButton.postDelayed({ updateUI() }, 500)
    }
    private fun stopMemoService() {
        stopService(Intent(this, MemoNotificationService::class.java))
        Toast.makeText(this, getString(R.string.msg_disabled), Toast.LENGTH_SHORT).show()
        toggleButton.postDelayed({ updateUI() }, 300)
    }
    private fun updateUI() {
        if (MemoNotificationService.isRunning) {
            statusText.text = getString(R.string.status_active)
            toggleButton.text = getString(R.string.btn_disable)
        } else {
            statusText.text = getString(R.string.status_inactive)
            toggleButton.text = getString(R.string.btn_enable)
        }
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == NOTIFICATION_PERMISSION_CODE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val i = permissions.indexOf(Manifest.permission.POST_NOTIFICATIONS)
            if (i < 0) return
            if (grantResults.getOrNull(i) == PackageManager.PERMISSION_GRANTED)
                Toast.makeText(this, getString(R.string.msg_notif_granted), Toast.LENGTH_SHORT).show()
            else Toast.makeText(this, getString(R.string.msg_notif_required), Toast.LENGTH_LONG).show()
        }
    }
}
