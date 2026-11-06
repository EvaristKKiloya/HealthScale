package com.techiart.bmicalculator

import android.os.Bundle
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class HistoryActivity : HealthScaleActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_history, selectedTab = 1)
        findViewById<View>(R.id.history_add_button).setOnClickListener {
            startActivity(Intent(this, AddCheckInActivity::class.java))
        }
        findViewById<View>(R.id.history_empty_home).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        loadHistory()
    }

    private fun loadHistory() {
        Executors.newSingleThreadExecutor().execute {
            val checkIns = HealthScaleDatabase.get(this).checkInDao().all()
            runOnUiThread {
                findViewById<View>(R.id.history_scroll).visibility = if (checkIns.isEmpty()) View.GONE else View.VISIBLE
                findViewById<View>(R.id.history_empty_state).visibility = if (checkIns.isEmpty()) View.VISIBLE else View.GONE
                if (checkIns.isNotEmpty()) bindHistory(checkIns)
            }
        }
    }

    private fun bindHistory(checkIns: List<CheckIn>) {
        val latest = checkIns.first()
            val row = findViewById<ViewGroup>(R.id.latest_measurement)
            val details = row.getChildAt(0) as ViewGroup
            (details.getChildAt(0) as TextView).text = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(latest.measuredAt))
            (details.getChildAt(1) as TextView).text = "BMI %.1f · %s".format(Locale.getDefault(), latest.bmi, latest.category)
            val imperial = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getBoolean("imperial", false)
            val shownWeight = if (imperial) latest.weightKg / 0.45359237 else latest.weightKg
            (row.getChildAt(1) as TextView).text = "%.1f".format(Locale.getDefault(), shownWeight)
            (row.getChildAt(2) as TextView).text = if (imperial) "lb" else "kg"
            row.setOnClickListener {
                startActivity(Intent(this, AddCheckInActivity::class.java).putExtra(AddCheckInActivity.EXTRA_ID, latest.id))
            }
            findViewById<TextView>(R.id.history_current_bmi).text = "%.1f".format(Locale.getDefault(), latest.bmi)
            findViewById<TextView>(R.id.history_current_status).text = "${latest.category} range"
            findViewById<TextView>(R.id.history_saved_count).text = "${checkIns.size} saved check-in${if (checkIns.size == 1) "" else "s"}"
    }
}
