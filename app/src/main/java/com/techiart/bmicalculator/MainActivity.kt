package com.techiart.bmicalculator

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

class MainActivity : HealthScaleActivity() {
    private var imperial = false
    private lateinit var heightInput: EditText
    private lateinit var weightInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_main, selectedTab = 0)

        heightInput = findViewById(R.id.height_input)
        weightInput = findViewById(R.id.weight_input)
        findViewById<TextView>(R.id.metric_button).setOnClickListener { setUnits(false) }
        findViewById<TextView>(R.id.imperial_button).setOnClickListener { setUnits(true) }
        findViewById<View>(R.id.save_checkin_button).setOnClickListener {
            val weight = parseNumber(weightInput.text.toString())
            val height = parseNumber(heightInput.text.toString())
            if (weight == null || height == null) {
                showMessage("Enter a valid height and weight")
                return@setOnClickListener
            }
            val kg = if (imperial) weight * 0.45359237 else weight
            val cm = if (imperial) height * 2.54 else height
            if (kg !in 20.0..300.0 || cm !in 100.0..230.0) {
                showMessage("Height must be 100–230 cm and weight 20–300 kg")
                return@setOnClickListener
            }
            val bmi = if (imperial) weight * 703 / (height * height) else weight / ((height / 100) * (height / 100))
            if (!bmi.isFinite()) {
                showMessage("Unable to calculate BMI")
                return@setOnClickListener
            }
            val status = if ((getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("profile_age", "")?.toIntOrNull() ?: 18) < 18) "" else findViewById<TextView>(R.id.bmi_status).text.toString()
            saveMeasurement(bmi, weight, if (imperial) "lb" else "kg", status, height)
            startActivity(Intent(this, ResultActivity::class.java).apply {
                putExtra("bmi", bmi)
                putExtra("height", height)
                putExtra("weight", weightInput.text.toString())
                putExtra("unit", if (imperial) "lb" else "kg")
                putExtra("status", status)
                putExtra("range", findViewById<TextView>(R.id.healthy_range_value).text.toString())
            })
        }
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = updateBmi()
            override fun afterTextChanged(s: Editable?) = Unit
        }
        heightInput.addTextChangedListener(watcher)
        weightInput.addTextChangedListener(watcher)
        val prefs = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        if (prefs.getBoolean("imperial", false)) setUnits(true)
        java.util.concurrent.Executors.newSingleThreadExecutor().execute {
            val latest = HealthScaleDatabase.get(this).checkInDao().latest()
            runOnUiThread {
                if (latest != null && heightInput.text.isNullOrEmpty() && weightInput.text.isNullOrEmpty()) {
                    val displayHeight = if (imperial) latest.heightCm / 2.54 else latest.heightCm
                    val displayWeight = if (imperial) latest.weightKg / 0.45359237 else latest.weightKg
                    heightInput.setText("%.1f".format(java.util.Locale.getDefault(), displayHeight).trimEnd('0').trimEnd('.'))
                    weightInput.setText("%.1f".format(java.util.Locale.getDefault(), displayWeight).trimEnd('0').trimEnd('.'))
                }
            }
        }
        updateBmi()
    }

    override fun onResume() {
        super.onResume()
        findViewById<TextView?>(R.id.home_greeting)?.text = savedDisplayName()
            ?.let { "Hi, $it" }
            ?: "Hi"
        if (::heightInput.isInitialized && ::weightInput.isInitialized) {
            val savedImperial = getSharedPreferences("healthscale", MODE_PRIVATE).getBoolean("imperial", false)
            if (savedImperial != imperial) setUnits(savedImperial)
        }
    }

    private fun setUnits(useImperial: Boolean) {
        if (imperial == useImperial) return
        val height = parseNumber(heightInput.text.toString())
        val weight = parseNumber(weightInput.text.toString())
        imperial = useImperial
        getSharedPreferences("healthscale", MODE_PRIVATE).edit().putBoolean("imperial", imperial).apply()
        height?.let { heightInput.setText(formatOneDecimal(if (imperial) it / 2.54 else it * 2.54)) }
        weight?.let { weightInput.setText(formatOneDecimal(if (imperial) it / 0.45359237 else it * 0.45359237)) }
        findViewById<TextView>(R.id.height_unit).text = if (imperial) "in" else "cm"
        findViewById<TextView>(R.id.weight_unit).text = if (imperial) "lb" else "kg"
        val metric = findViewById<TextView>(R.id.metric_button)
        val imperialView = findViewById<TextView>(R.id.imperial_button)
        metric.setBackgroundResource(if (imperial) 0 else R.drawable.bg_unit_selected)
        imperialView.setBackgroundResource(if (imperial) R.drawable.bg_unit_selected else 0)
        metric.setTextColor(ContextCompat.getColor(this, if (imperial) R.color.healthscale_ink else R.color.healthscale_off_white))
        imperialView.setTextColor(ContextCompat.getColor(this, if (imperial) R.color.healthscale_off_white else R.color.healthscale_ink))
    }

    private fun updateBmi() {
        val height = parseNumber(heightInput.text.toString())
        val weight = parseNumber(weightInput.text.toString())
        if (height == null || weight == null) {
            findViewById<TextView>(R.id.bmi_value).text = "—"
            findViewById<TextView>(R.id.bmi_status).text = ""
            findViewById<TextView>(R.id.bmi_scale_status).text = ""
            findViewById<TextView>(R.id.healthy_range_value).text = "—"
            return
        }
        val kg = if (imperial) weight * 0.45359237 else weight
        val cm = if (imperial) height * 2.54 else height
        if (kg !in 20.0..300.0 || cm !in 100.0..230.0) {
            findViewById<TextView>(R.id.bmi_value).text = "—"
            findViewById<TextView>(R.id.bmi_status).text = ""
            findViewById<TextView>(R.id.healthy_range_value).text = "—"
            return
        }
        val bmi = if (imperial) weight * 703 / (height * height) else weight / ((height / 100) * (height / 100))
        if (!bmi.isFinite() || height <= 0 || weight <= 0) return
        val value = String.format(java.util.Locale.getDefault(), "%.1f", bmi)
        findViewById<TextView>(R.id.bmi_value).text = value
        val marker = findViewById<View>(R.id.bmi_marker)
        marker.post {
            val position = ((bmi - 15.0) / 25.0).coerceIn(0.0, 1.0)
            marker.translationX = ((marker.parent as View).width - marker.width) * position.toFloat()
        }
        val under18 = (getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("profile_age", null)?.toIntOrNull() ?: 18) < 18
        val status = if (under18) "" else when {
            bmi < 18.5 -> "Underweight"
            bmi < 25 -> "Healthy"
            bmi < 30 -> "Overweight"
            else -> "Obese"
        }
        findViewById<TextView>(R.id.bmi_status).text = status
        findViewById<TextView>(R.id.bmi_scale_status).text = status
        val heightCm = cm
        val lower = 18.5 * (heightCm / 100) * (heightCm / 100)
        val upper = 24.9 * (heightCm / 100) * (heightCm / 100)
        findViewById<TextView>(R.id.healthy_range_label).text = "Healthy range for ${height.roundToInt()} ${if (imperial) "in" else "cm"}"
        val range = if (imperial) "%.0f–%.0f lb".format(lower * 2.20462, upper * 2.20462) else "%.1f–%.0f kg".format(lower, upper)
        findViewById<TextView>(R.id.healthy_range_value).text = range
    }

    private fun parseNumber(value: String): Double? = value.trim().replace(',', '.').toDoubleOrNull()
    private fun formatOneDecimal(value: Double): String = "%.1f".format(java.util.Locale.getDefault(), value).trimEnd('0').trimEnd('.')

}
