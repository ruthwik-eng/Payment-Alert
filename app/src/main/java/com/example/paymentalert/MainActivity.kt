package com.example.paymentalert

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.google.android.material.switchmaterial.SwitchMaterial

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView
    private lateinit var switchDarkMode: SwitchMaterial

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)

        // If user already saved a preference, use it; otherwise check system mode
        val isDarkModeSaved = prefs.contains("dark_mode")
        val isDarkMode = if (isDarkModeSaved) {
            prefs.getBoolean("dark_mode", false)
        } else {
            val nightModeFlags = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            nightModeFlags == Configuration.UI_MODE_NIGHT_YES
        }

        AppCompatDelegate.setDefaultNightMode(
            if (isDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus       = findViewById(R.id.tvStatus)
        tvLog          = findViewById(R.id.tvLog)
        switchDarkMode = findViewById(R.id.switchDarkMode)

        // Initialize switch without triggering listener immediately
        switchDarkMode.isChecked = isDarkMode
        switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("dark_mode", isChecked).apply()
            AppCompatDelegate.setDefaultNightMode(
                if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        // ── "Enable Notification Access" button ───────────────────────────────
        findViewById<Button>(R.id.btnEnableAccess).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        // ── "Test Sound" button ───────────────────────────────────────────────
        findViewById<Button>(R.id.btnTestSound).setOnClickListener {
            val testPhrase = AmountSpeechFormatter.buildAlertPhrase("500", "PhonePe")
            PaymentSoundPlayer.play(this, testPhrase)
            Toast.makeText(this, "Speaking: \"$testPhrase\"", Toast.LENGTH_SHORT).show()
        }

        // ── "Open PhonePe App Settings" button ───────────────────────────────
        findViewById<Button>(R.id.btnPhonePeSettings).setOnClickListener {
            try {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:com.phonepe.app")
                }
                startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(this, "Could not open PhonePe settings", Toast.LENGTH_SHORT).show()
            }
        }

        // ── "Keep App Alive in Background" button ────────────────────────────
        findViewById<Button>(R.id.btnBatteryOptimization).setOnClickListener {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } catch (e: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                } catch (e2: Exception) {
                    Toast.makeText(this, "Could not open battery settings", Toast.LENGTH_SHORT).show()
                }
            }
        }

        // ── "Refresh" button ──────────────────────────────────────────────────
        findViewById<Button>(R.id.btnRefreshLog).setOnClickListener {
            tvLog.text = LogStore.read(this)
        }

        // ── "Copy" button ─────────────────────────────────────────────────────
        findViewById<Button>(R.id.btnCopyLog).setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Payment Alert Log", tvLog.text))
            Toast.makeText(this, "Log copied to clipboard", Toast.LENGTH_SHORT).show()
        }

        // ── "Clear" button ────────────────────────────────────────────────────
        findViewById<Button>(R.id.btnClearLog).setOnClickListener {
            LogStore.clear(this)
            tvLog.text = LogStore.read(this)
            Toast.makeText(this, "Log cleared", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        tvLog.text = LogStore.read(this)
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Checks whether this app's package name appears in the system's
     * enabled notification listener list and updates the status TextView.
     */
    private fun refreshStatus() {
        val enabledListeners = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ) ?: ""

        val granted = enabledListeners.contains(packageName)

        tvStatus.text = if (granted) {
            "✅  Notification access: GRANTED"
        } else {
            "❌  Notification access: NOT GRANTED"
        }
        tvStatus.setTextColor(
            ContextCompat.getColor(
                this,
                if (granted) R.color.status_granted else R.color.status_not_granted
            )
        )
    }
}
