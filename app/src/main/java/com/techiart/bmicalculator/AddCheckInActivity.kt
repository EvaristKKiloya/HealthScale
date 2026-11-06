package com.techiart.bmicalculator

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import android.text.Editable
import android.text.TextWatcher
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class AddCheckInActivity : HealthScaleActivity() {
    private var measuredAt = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_add_checkin)
        val prefs = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        val imperial = prefs.getBoolean("imperial", false)
        findViewById<TextView>(R.id.checkin_weight_unit).text = if (imperial) "lb" else "kg"
        findViewById<TextView>(R.id.checkin_height_unit).text = if (imperial) "in" else "cm"
        val dateView = findViewById<TextView>(R.id.checkin_date)
        val weightInput = findViewById<EditText>(R.id.checkin_weight)
        val heightInput = findViewById<EditText>(R.id.checkin_height)
        val noteInput = findViewById<EditText>(R.id.checkin_note)
        val bmiPreview = findViewById<TextView>(R.id.checkin_bmi)
        val categoryPreview = findViewById<TextView>(R.id.checkin_category)
        val profileAge = prefs.getString("profile_age", null)?.toIntOrNull() ?: 18
        fun refreshPreview() {
            val shownWeight = weightInput.text.toString().trim().replace(',', '.').toDoubleOrNull()
            val shownHeight = heightInput.text.toString().trim().replace(',', '.').toDoubleOrNull()
            if (shownWeight == null || shownHeight == null || shownWeight <= 0 || shownHeight <= 0) {
                bmiPreview.text = "—"
                categoryPreview.text = "Enter measurements"
                return
            }
            val weightKg = if (imperial) shownWeight * 0.45359237 else shownWeight
            val heightCm = if (imperial) shownHeight * 2.54 else shownHeight
            val bmi = weightKg / ((heightCm / 100) * (heightCm / 100))
            bmiPreview.text = String.format(Locale.getDefault(), "%.1f", bmi)
            categoryPreview.text = if (profileAge < 18) "Adult ranges" else when {
                bmi < 18.5 -> "Underweight"
                bmi < 25 -> "Healthy"
                bmi < 30 -> "Overweight"
                else -> "Obese"
            }
        }
        val previewWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = refreshPreview()
            override fun afterTextChanged(s: Editable?) = Unit
        }
        weightInput.addTextChangedListener(previewWatcher)
        heightInput.addTextChangedListener(previewWatcher)
        val id = intent.getStringExtra(EXTRA_ID)
        if (id != null) {
            findViewById<TextView>(R.id.checkin_title).text = "Edit check-in"
            findViewById<TextView>(R.id.checkin_save_button).text = "Save changes"
            Thread {
                val record = HealthScaleDatabase.get(this).checkInDao().byId(id)
                runOnUiThread {
                    if (record != null) {
                        measuredAt = record.measuredAt
                        weightInput.setText((if (imperial) record.weightKg / 0.45359237 else record.weightKg).displayValue())
                        heightInput.setText((if (imperial) record.heightCm / 2.54 else record.heightCm).displayValue())
                        noteInput.setText(record.note.orEmpty())
                        dateView.text = dateLabel(measuredAt)
                    }
                }
            }.start()
        } else {
            Thread {
                val latest = HealthScaleDatabase.get(this).checkInDao().latest()
                runOnUiThread {
                    latest?.let {
                        heightInput.setText((if (imperial) it.heightCm / 2.54 else it.heightCm).displayValue())
                    }
                }
            }.start()
        }
        dateView.text = dateLabel(measuredAt)
        refreshPreview()
        dateView.setOnClickListener { chooseDate(dateView) }
        findViewById<TextView>(R.id.checkin_save_button).setOnClickListener {
            if (saving) return@setOnClickListener
            val shownWeight = weightInput.text.toString().trim().replace(',', '.').toDoubleOrNull()
            val shownHeight = heightInput.text.toString().trim().replace(',', '.').toDoubleOrNull()
            if (shownWeight == null || shownHeight == null) {
                showMessage("Enter a valid height and weight")
                return@setOnClickListener
            }
            val weightKg = if (imperial) shownWeight * 0.45359237 else shownWeight
            val heightCm = if (imperial) shownHeight * 2.54 else shownHeight
            if (weightKg !in 20.0..300.0 || heightCm !in 100.0..230.0) {
                showMessage("Height must be 100–230 cm and weight 20–300 kg")
                return@setOnClickListener
            }
            if (measuredAt > System.currentTimeMillis()) {
                showMessage("A check-in date cannot be in the future")
                return@setOnClickListener
            }
            val now = System.currentTimeMillis()
            val bmi = weightKg / ((heightCm / 100) * (heightCm / 100))
            val age = prefs.getString("profile_age", null)?.toIntOrNull() ?: 18
            val category = if (age < 18) "" else when {
                bmi < 18.5 -> "Underweight"
                bmi < 25 -> "Healthy"
                bmi < 30 -> "Overweight"
                else -> "Obese"
            }
            saving = true
            findViewById<TextView>(R.id.checkin_save_button).isEnabled = false
            Thread {
                val dao = HealthScaleDatabase.get(this).checkInDao()
                val existing = id?.let(dao::byId)
                dao.insert(CheckIn(
                    id = id ?: UUID.randomUUID().toString(),
                    measuredAt = measuredAt,
                    weightKg = weightKg,
                    heightCm = heightCm,
                    bmi = bmi,
                    category = category,
                    note = noteInput.text.toString().trim().takeIf { it.isNotEmpty() },
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    dirty = true
                ))
                runOnUiThread { finish() }
            }.start()
        }
    }

    private fun chooseDate(view: TextView) {
        val today = Calendar.getInstance()
        val selected = Calendar.getInstance().apply { timeInMillis = measuredAt }
        DatePickerDialog(this, { _, year, month, day ->
            selected.set(year, month, day, 12, 0, 0)
            selected.set(Calendar.MILLISECOND, 0)
            measuredAt = selected.timeInMillis
            view.text = dateLabel(measuredAt)
        }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH), selected.get(Calendar.DAY_OF_MONTH)).apply {
            datePicker.maxDate = today.timeInMillis
            show()
        }
    }

    private fun dateLabel(value: Long): String = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(Date(value))
    private fun Double.displayValue(): String = "%.1f".format(Locale.getDefault(), this).trimEnd('0').trimEnd('.', ',')

    companion object { const val EXTRA_ID = "checkin_id" }
}
