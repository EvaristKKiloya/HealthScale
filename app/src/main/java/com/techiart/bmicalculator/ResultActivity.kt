package com.techiart.bmicalculator

import android.os.Bundle
import android.content.Intent
import android.widget.TextView

class ResultActivity : HealthScaleActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_result)
        intent?.extras?.let { data ->
            val bmi = data.getDouble("bmi", 23.5)
            val status = data.getString("status", "Healthy") ?: "Healthy"
            val weight = data.getString("weight", "68") ?: "68"
            val unit = data.getString("unit", "kg") ?: "kg"
            findViewById<TextView>(R.id.result_bmi).text = "%.1f".format(bmi)
            findViewById<TextView>(R.id.result_status).apply {
                text = status
                visibility = if (status.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
            }
            findViewById<TextView>(R.id.result_weight).text = "$weight $unit"
            findViewById<TextView>(R.id.result_range).text = data.getString("range", "53.5–72 kg")
            findViewById<TextView>(R.id.result_description).text = if (status.isBlank()) {
                "BMI for children and teens uses age-based charts. Please ask a health professional."
            } else when (status) {
                "Underweight" -> "Your weight is below the healthy range for your height."
                "Overweight", "Obese" -> "Your weight is above the healthy range for your height."
                else -> "Your weight is in the healthy range for your height."
            }
        }
        findViewById<TextView>(R.id.save_history_button).apply {
            text = "View history"
            setOnClickListener {
                startActivity(Intent(this@ResultActivity, HistoryActivity::class.java))
                finish()
            }
        }
    }
}
