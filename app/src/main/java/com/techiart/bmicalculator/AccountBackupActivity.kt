package com.techiart.bmicalculator

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Switch
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import android.widget.EditText

class AccountBackupActivity : HealthScaleActivity() {
    private val preferences by lazy { getSharedPreferences(PREFERENCES, MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_account_backup, applyTopInset = false)
        bindAccount()
        findViewById<Switch>(R.id.backup_switch).apply {
            isChecked = preferences.getBoolean("automatic_backup", true)
            setOnCheckedChangeListener { _, checked ->
                preferences.edit().putBoolean("automatic_backup", checked).apply()
                scheduleAutomaticBackup(checked)
            }
        }
        scheduleAutomaticBackup(preferences.getBoolean("automatic_backup", true))
        findViewById<View>(R.id.backup_now).setOnClickListener {
            findViewById<View>(R.id.backup_now).isEnabled = false
            AccountCloudBackup.upload(this) { result ->
                findViewById<View>(R.id.backup_now).isEnabled = true
                result.onSuccess {
                    bindLastBackup()
                    findViewById<TextView>(R.id.account_sync_status).text = "Synced"
                    showMessage("Backup complete")
                }.onFailure { error -> showMessage(error.localizedMessage ?: "Backup failed") }
            }
        }
        findViewById<View>(R.id.restore_backup).setOnClickListener {
            findViewById<View>(R.id.restore_backup).isEnabled = false
            AccountCloudBackup.restore(this) { result ->
                findViewById<View>(R.id.restore_backup).isEnabled = true
                result.onSuccess {
                    bindLastBackup()
                    showMessage("Backup restored")
                }.onFailure { error -> showMessage(error.localizedMessage ?: "Could not restore backup") }
            }
        }
        findViewById<View>(R.id.export_data).setOnClickListener { exportData() }
        findViewById<View>(R.id.sign_out).setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            scheduleAutomaticBackup(false)
            preferences.edit().putBoolean("signed_in", false).remove("account_name").remove("account_email").apply()
            startActivity(Intent(this, MainActivity::class.java))
            finishAffinity()
        }
        findViewById<View>(R.id.delete_account).setOnClickListener {
            val content = layoutInflater.inflate(R.layout.dialog_delete_account, null)
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setView(content)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete account") { _, _ ->
                    val user = FirebaseAuth.getInstance().currentUser
                    if (user == null) {
                        showMessage("Sign in again before deleting this account")
                        return@setPositiveButton
                    }
                    val password = content.findViewById<EditText>(R.id.delete_password).text.toString()
                    if (user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID } && password.isBlank()) {
                        showMessage("Enter your password to delete this account")
                    } else deleteAccount(user, password)
                }
                .show()
        }
    }

    private fun deleteAccount(user: com.google.firebase.auth.FirebaseUser, password: String? = null) {
        if (user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID } && password != null) {
            val credential = EmailAuthProvider.getCredential(user.email.orEmpty(), password)
            user.reauthenticate(credential).addOnCompleteListener { result ->
                if (result.isSuccessful) removeCloudDataAndDelete(user)
                else showMessage(result.exception?.localizedMessage ?: "Could not confirm your password")
            }
            return
        }
        if (user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }) {
            reauthenticateThenDelete(user)
            return
        }
        removeCloudDataAndDelete(user)
    }

    private fun removeCloudDataAndDelete(user: com.google.firebase.auth.FirebaseUser) {
        FirebaseDatabase.getInstance().reference.child("healthscale_backups").child(user.uid)
            .removeValue()
            .addOnSuccessListener {
                user.delete().addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        preferences.edit().remove("signed_in").remove("account_name")
                            .remove("account_email").remove("last_backup").apply()
                        scheduleAutomaticBackup(false)
                        startActivity(Intent(this, MainActivity::class.java))
                        finishAffinity()
                    } else if (task.exception is FirebaseAuthRecentLoginRequiredException) {
                        reauthenticateThenDelete(user)
                    } else showMessage(task.exception?.localizedMessage ?: "Could not delete account")
                }
            }
            .addOnFailureListener { error -> showMessage(error.localizedMessage ?: "Could not delete account data") }
    }

    private fun reauthenticateThenDelete(user: com.google.firebase.auth.FirebaseUser) {
        if (user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }) {
            val passwordInput = EditText(this).apply {
                hint = "Password"
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Sign in again")
                .setMessage("For your security, enter your password to delete this account.")
                .setView(passwordInput)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Continue") { _, _ ->
                    val credential = EmailAuthProvider.getCredential(user.email.orEmpty(), passwordInput.text.toString())
                    user.reauthenticate(credential).addOnCompleteListener { result ->
                        if (result.isSuccessful) removeCloudDataAndDelete(user)
                        else showMessage(result.exception?.localizedMessage ?: "Could not sign in again")
                    }
                }.show()
        } else {
            showMessage("Sign in with Google again to delete this account")
            startGoogleSignIn(
                onSuccess = { deleteAccount(FirebaseAuth.getInstance().currentUser ?: user) },
                onFailure = { showMessage(it) }
            )
        }
    }

    private fun bindAccount() {
        val name = preferences.getString("account_name", null)?.takeIf { it.isNotBlank() } ?: "Account"
        val email = preferences.getString("account_email", null)?.takeIf { it.isNotBlank() } ?: "No email available"
        findViewById<TextView>(R.id.account_name).text = name
        findViewById<TextView>(R.id.account_email).text = email
        findViewById<TextView>(R.id.account_initials).text = name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
        findViewById<TextView>(R.id.account_sync_status).text = if (preferences.contains("last_backup")) "Synced" else "Ready"
        bindLastBackup()
    }

    private fun bindLastBackup() {
        findViewById<TextView>(R.id.last_backup).text = preferences.getString("last_backup", "Not backed up yet")
    }

    private fun exportData() {
        val weight = preferences.getString("saved_weight", "")
        val csv = "date,bmi,weight,unit,status\n" +
            "${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())}," +
            "${preferences.getFloat("saved_bmi", 0f)}," +
            "$weight,${preferences.getString("saved_unit", "")},${preferences.getString("saved_status", "")}\n"
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_TITLE, "healthscale-data.csv")
        }, EXPORT_REQUEST)
        exportContent = csv
    }

    private var exportContent: String? = null

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == EXPORT_REQUEST && resultCode == Activity.RESULT_OK) {
            val uri: Uri = data?.data ?: return
            contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(exportContent.orEmpty()) }
            showMessage("Data exported")
        }
    }

    private companion object {
        const val EXPORT_REQUEST = 1001
    }
}
