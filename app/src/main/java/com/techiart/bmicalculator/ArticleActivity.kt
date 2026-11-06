package com.techiart.bmicalculator

import android.os.Bundle

class ArticleActivity : HealthScaleActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_article)
    }
}
