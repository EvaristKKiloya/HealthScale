package com.techiart.bmicalculator

import android.os.Bundle
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class LanguageActivity : HealthScaleActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_language, applyTopInset = false)
        findViewById<View>(R.id.language_continue).setOnClickListener {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
        }
        val prefs = getSharedPreferences("healthscale", MODE_PRIVATE)
        val initialLanguage = prefs.getString("language", null)
            ?: if (java.util.Locale.getDefault().language == "sw") "sw" else "en"
        selectLanguage(initialLanguage == "en")
        updateUnits(prefs.getBoolean("imperial", false))
        findViewById<View>(R.id.language_english).setOnClickListener { selectLanguage(true) }
        findViewById<View>(R.id.language_swahili).setOnClickListener { selectLanguage(false) }
        findViewById<View>(R.id.language_metric).setOnClickListener { updateUnits(false) }
        findViewById<View>(R.id.language_imperial).setOnClickListener { updateUnits(true) }
    }

    private fun selectLanguage(english: Boolean) {
        val language = if (english) "en" else "sw"
        getSharedPreferences("healthscale", MODE_PRIVATE).edit().putString("language", language).apply()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language))
        val englishCard = findViewById<View>(R.id.language_english)
        val swahiliCard = findViewById<View>(R.id.language_swahili)
        englishCard.setBackgroundResource(if (english) R.drawable.bg_bottom_navigation else R.drawable.bg_panel_white)
        swahiliCard.setBackgroundResource(if (english) R.drawable.bg_panel_white else R.drawable.bg_bottom_navigation)
        setLanguageCardColors(englishCard, selected = english)
        setLanguageCardColors(swahiliCard, selected = !english)
        findViewById<View>(R.id.english_check).visibility = if (english) View.VISIBLE else View.GONE
        findViewById<View>(R.id.swahili_check).visibility = if (english) View.GONE else View.VISIBLE
    }

    private fun setLanguageCardColors(card: View, selected: Boolean) {
        val labels = (card as ViewGroup).getChildAt(0) as ViewGroup
        labels.getChildAt(0).let { (it as TextView).setTextColor(getColor(if (selected) R.color.white else R.color.healthscale_ink)) }
        labels.getChildAt(1).let { (it as TextView).setTextColor(getColor(if (selected) R.color.nav_inactive else R.color.healthscale_ink)) }
    }

    private fun updateUnits(imperial: Boolean) {
        getSharedPreferences("healthscale", MODE_PRIVATE).edit().putBoolean("imperial", imperial).apply()
        listOf(R.id.language_metric to !imperial, R.id.language_imperial to imperial).forEach { (id, selected) ->
            findViewById<TextView>(id).apply {
                setBackgroundResource(if (selected) R.drawable.bg_unit_selected else 0)
                setTextColor(getColor(if (selected) R.color.white else R.color.healthscale_ink))
            }
        }
    }
}
