package com.techiart.bmicalculator

import android.os.Bundle

class PrivacyPolicyActivity : HealthScaleActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_privacy_policy)
    }
}
