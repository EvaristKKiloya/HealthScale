package com.techiart.bmicalculator

import android.os.Bundle
import android.content.Intent
import android.view.View
import android.widget.TextView
import android.widget.ImageView

class OnboardingActivity : HealthScaleActivity() {
    private var page = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_onboarding)
        findViewById<View>(R.id.onboarding_next).setOnClickListener {
            if (page < 2) {
                page++
                updatePage()
            } else {
                startActivity(Intent(this, AccountChoiceActivity::class.java))
                finish()
            }
        }
        findViewById<View>(R.id.onboarding_skip).setOnClickListener {
            startActivity(Intent(this, AccountChoiceActivity::class.java))
            finish()
        }
        updatePage()
    }

    private fun updatePage() {
        val pages = listOf(
            Triple("Track your BMI, simply", "Save a check-in in seconds and watch your progress build over time.", R.drawable.onboarding_track),
            Triple("See your progress clearly", "Keep your measurements together and understand how they change.", R.drawable.onboarding_progress),
            Triple("Build healthier habits", "Set a goal that fits your life and make steady progress at your pace.", R.drawable.onboarding_habits)
        )
        findViewById<TextView>(R.id.onboarding_title).text = pages[page].first
        findViewById<TextView>(R.id.onboarding_description).text = pages[page].second
        findViewById<ImageView>(R.id.onboarding_image).apply {
            setImageResource(pages[page].third)
            contentDescription = pages[page].first
        }
        findViewById<TextView>(R.id.onboarding_next).text = if (page == 2) "Get started" else "Next"
        val dots = findViewById<android.view.ViewGroup>(R.id.onboarding_dots)
        for (index in 0 until dots.childCount) {
            dots.getChildAt(index).apply {
                layoutParams = layoutParams.apply {
                    width = if (index == page) 28.dp else 8.dp
                }
                setBackgroundResource(if (index == page) R.drawable.bg_bottom_navigation else R.drawable.bg_icon_pale)
            }
        }
    }

    private val Int.dp: Int
        get() = (this * resources.displayMetrics.density).toInt()
}
