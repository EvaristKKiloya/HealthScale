package com.techiart.bmicalculator

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat

class SplashActivity : AppCompatActivity() {
    private fun route() {
        val firstRun = !getSharedPreferences("healthscale", MODE_PRIVATE).getBoolean("onboarding_complete", false)
        startActivity(Intent(this, if (firstRun) LanguageActivity::class.java else MainActivity::class.java))
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_splash)
        Thread {
            HealthScaleDatabase.migrateLegacyPreferences(this)
            runOnUiThread(::route)
        }.start()
    }
}
