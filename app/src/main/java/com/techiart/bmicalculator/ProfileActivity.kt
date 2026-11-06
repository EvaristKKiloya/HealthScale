package com.techiart.bmicalculator

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat

class ProfileActivity : HealthScaleActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_profile, selectedTab = 3)
        val prefs = getSharedPreferences("healthscale", MODE_PRIVATE)
        findViewById<View>(R.id.profile_header).setOnClickListener {
            val destination = if (prefs.getBoolean("signed_in", false)) AccountBackupActivity::class.java else AccountChoiceActivity::class.java
            startActivity(Intent(this, destination))
        }
        val nameValue = findViewById<TextView>(R.id.profile_name_value)
        val ageValue = findViewById<TextView>(R.id.profile_age_value)
        val sexValue = findViewById<TextView>(R.id.profile_sex_value)
        val activityValue = findViewById<TextView>(R.id.profile_activity_value)
        val profileName = savedDisplayName()
        nameValue.text = profileName ?: "Not set"
        findViewById<TextView>(R.id.profile_header_name).text = profileName ?: "Your profile"
        findViewById<TextView>(R.id.profile_initials).text = profileName
            ?.split(" ")
            ?.filter { it.isNotBlank() }
            ?.take(2)
            ?.joinToString("") { it.first().uppercase() }
            ?.ifBlank { "?" }
            ?: "?"
        ageValue.text = prefs.getString("profile_age", null)?.takeIf { it.isNotBlank() } ?: "Not set"
        sexValue.text = (prefs.getString("profile_sex", null)?.takeIf { it.isNotBlank() } ?: "Not set") + "⌄"
        activityValue.text = (prefs.getString("profile_activity", null)?.takeIf { it.isNotBlank() } ?: "Not set") + "⌄"
        findViewById<View>(R.id.profile_name_row).setOnClickListener {
            val input = EditText(this).apply {
                setText(nameValue.text)
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
                selectAll()
            }
            AlertDialog.Builder(this)
                .setTitle("Your name")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save") { _, _ ->
                    val name = input.text.toString().trim()
                    if (name.isNotEmpty()) {
                        prefs.edit()
                            .putString("profile_name", name)
                            .putString("account_name", name)
                            .apply()
                        nameValue.text = name
                        findViewById<TextView>(R.id.profile_header_name).text = name
                        findViewById<TextView>(R.id.profile_initials).text = name.split(" ")
                            .filter { it.isNotBlank() }
                            .take(2)
                            .joinToString("") { it.first().uppercase() }
                    }
                }
                .show()
        }
        findViewById<View>(R.id.profile_age_row).setOnClickListener {
            val input = EditText(this).apply {
                setText(ageValue.text)
                inputType = InputType.TYPE_CLASS_NUMBER
                selectAll()
            }
            AlertDialog.Builder(this)
                .setTitle("Your age")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save") { _, _ ->
                    val age = input.text.toString().toIntOrNull()
                    if (age != null && age in 1..120) {
                        prefs.edit().putString("profile_age", age.toString()).apply()
                        ageValue.text = age.toString()
                    }
                }
                .show()
        }
        findViewById<View>(R.id.profile_sex_row).setOnClickListener {
            chooseProfileValue("Biological sex", arrayOf("Female", "Male", "Prefer not to say"), prefs.getString("profile_sex", "Female") ?: "Female") {
                prefs.edit().putString("profile_sex", it).apply()
                sexValue.text = "$it⌄"
            }
        }
        findViewById<View>(R.id.profile_activity_row).setOnClickListener {
            chooseProfileValue("Activity level", arrayOf("Sedentary", "Lightly active", "Moderately active", "Very active"), prefs.getString("profile_activity", "Moderately active") ?: "Moderately active") {
                prefs.edit().putString("profile_activity", it).apply()
                activityValue.text = "$it⌄"
            }
        }
        val goalIds = listOf(R.id.goal_maintain, R.id.goal_target, R.id.goal_habits)
        val goals = listOf("maintain", "target", "habits")
        fun selectGoal(selected: Int) {
            prefs.edit().putString("goal", goals[selected]).apply()
            goalIds.forEachIndexed { index, id ->
                val chosen = index == selected
                findViewById<TextView>(id).apply {
                    setBackgroundResource(if (chosen) R.drawable.bg_bottom_navigation else R.drawable.bg_measurement_tile)
                    setTextColor(ContextCompat.getColor(this@ProfileActivity, if (chosen) R.color.white else R.color.healthscale_ink))
                }
            }
        }
        goalIds.forEachIndexed { index, id -> findViewById<View>(id).setOnClickListener { selectGoal(index) } }
        selectGoal(goals.indexOf(prefs.getString("goal", "maintain")).coerceAtLeast(0))
        val imperial = prefs.getBoolean("imperial", false)
        updateUnitSelection(imperial)
        findViewById<View>(R.id.profile_metric).setOnClickListener {
            prefs.edit().putBoolean("imperial", false).apply()
            updateUnitSelection(false)
        }
        findViewById<View>(R.id.profile_imperial).setOnClickListener {
            prefs.edit().putBoolean("imperial", true).apply()
            updateUnitSelection(true)
        }
    }

    private fun updateUnitSelection(imperial: Boolean) {
        listOf(R.id.profile_metric to !imperial, R.id.profile_imperial to imperial).forEach { (id, selected) ->
            findViewById<TextView>(id).apply {
                setBackgroundResource(if (selected) R.drawable.bg_bottom_navigation else 0)
                setTextColor(ContextCompat.getColor(this@ProfileActivity, if (selected) R.color.white else R.color.healthscale_ink))
            }
        }
    }

    private fun chooseProfileValue(title: String, values: Array<String>, current: String, onSelected: (String) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(values, values.indexOf(current).coerceAtLeast(0)) { dialog, which ->
                onSelected(values[which])
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
