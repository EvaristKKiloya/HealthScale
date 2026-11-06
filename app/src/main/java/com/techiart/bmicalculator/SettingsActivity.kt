package com.techiart.bmicalculator

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat

class SettingsActivity : HealthScaleActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_settings, applyTopInset = false)
        val prefs = getSharedPreferences("healthscale", MODE_PRIVATE)
        updatePreferenceLabels()
        findViewById<View>(R.id.language_setting).setOnClickListener {
            startActivity(Intent(this, LanguageActivity::class.java))
        }
        findViewById<View>(R.id.units_setting).setOnClickListener {
            prefs.edit().putBoolean("imperial", !prefs.getBoolean("imperial", false)).apply()
            updatePreferenceLabels()
        }
        findViewById<View>(R.id.account_setting).setOnClickListener {
            val destination = if (prefs.getBoolean("signed_in", false)) {
                AccountBackupActivity::class.java
            } else {
                AccountChoiceActivity::class.java
            }
            startActivity(Intent(this, destination))
        }
        findViewById<View>(R.id.about_setting).setOnClickListener {
            startActivity(Intent(this, OnboardingActivity::class.java))
        }
        findViewById<View>(R.id.privacy_setting).setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Privacy")
                .setMessage("Your profile and measurements are stored locally on this device. HealthScale does not upload them.")
                .setPositiveButton("OK", null)
                .show()
        }
        findViewById<View>(R.id.rate_setting).setOnClickListener {
            val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
            startActivity(if (marketIntent.resolveActivity(packageManager) != null) marketIntent else browserIntent)
        }
        findViewById<Switch>(R.id.reminder_switch).apply {
            isChecked = prefs.getBoolean("weekly_reminder", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("weekly_reminder", checked).apply()
                scheduleWeeklyReminder(checked)
                if (checked && android.os.Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    ActivityCompat.requestPermissions(this@SettingsActivity, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2001)
                }
                showMessage(if (checked) "Weekly reminders enabled" else "Weekly reminders disabled")
            }
        }
        scheduleWeeklyReminder(prefs.getBoolean("weekly_reminder", true))
        findViewById<Switch>(R.id.dark_mode_switch).apply {
            isChecked = prefs.getBoolean("dark_mode", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("dark_mode", checked).apply()
                AppCompatDelegate.setDefaultNightMode(
                    if (checked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
                )
            }
        }
        scheduleAutomaticBackup(prefs.getBoolean("automatic_backup", true))
    }

    override fun onResume() {
        super.onResume()
        if (findViewById<View?>(R.id.language_value) != null) {
            updatePreferenceLabels()
            updateAccountLabel()
        }
    }

    private fun updatePreferenceLabels() {
        val prefs = getSharedPreferences("healthscale", MODE_PRIVATE)
        findViewById<TextView>(R.id.language_value).text = if (prefs.getString("language", "en") == "en") "English" else "Kiswahili"
        findViewById<TextView>(R.id.units_value).text = if (prefs.getBoolean("imperial", false)) "Imperial" else "Metric"
    }

    private fun updateAccountLabel() {
        val prefs = getSharedPreferences("healthscale", MODE_PRIVATE)
        findViewById<TextView>(R.id.account_status).text =
            if (prefs.getBoolean("signed_in", false)) "Signed in" else "Not signed in"
    }
}
