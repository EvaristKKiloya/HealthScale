package com.techiart.bmicalculator

import android.os.Bundle

class InsightsActivity : HealthScaleActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_insights, selectedTab = 2)
    }
}
