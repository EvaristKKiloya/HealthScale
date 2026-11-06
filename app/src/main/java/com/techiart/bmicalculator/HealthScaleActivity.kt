package com.techiart.bmicalculator

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.WorkManager
import org.json.JSONArray
import org.json.JSONObject
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions

abstract class HealthScaleActivity : AppCompatActivity() {
    private var googleSuccess: ((FirebaseUser) -> Unit)? = null
    private var googleFailure: ((String) -> Unit)? = null
    private val legacyGoogleSignIn = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) {
            googleFailure?.invoke("Google sign-in was cancelled")
            return@registerForActivityResult
        }

        val accountTask = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        val account = runCatching { accountTask.getResult(com.google.android.gms.common.api.ApiException::class.java) }
            .getOrElse {
                googleFailure?.invoke(it.localizedMessage ?: "Google sign-in failed")
                return@registerForActivityResult
            }

        val idToken = account.idToken
        if (idToken.isNullOrBlank()) {
            googleFailure?.invoke("Google did not return an ID token")
            return@registerForActivityResult
        }

        FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
            .addOnCompleteListener(this) { task ->
                val user = task.result?.user
                if (task.isSuccessful && user != null) {
                    googleSuccess?.invoke(user)
                } else {
                    googleFailure?.invoke(task.exception?.localizedMessage ?: "Google sign-in failed")
                }
            }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        AppCompatDelegate.setDefaultNightMode(
            if (preferences.getBoolean("dark_mode", false)) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
        super.onCreate(savedInstanceState)
    }

    protected fun showScreen(layout: Int, selectedTab: Int? = null, applyTopInset: Boolean = true) {
        enableEdgeToEdge()
        setContentView(layout)
        val root = findViewById<View?>(R.id.main)
        root?.let { view ->
            val initialLeft = view.paddingLeft
            val initialTop = view.paddingTop
            val initialRight = view.paddingRight
            val initialBottom = view.paddingBottom
            ViewCompat.setOnApplyWindowInsetsListener(view) { target, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                target.setPadding(
                    initialLeft + bars.left,
                    initialTop + if (applyTopInset) bars.top else 0,
                    initialRight + bars.right,
                    initialBottom + bars.bottom
                )
                insets
            }
        }
        setupNavigation(selectedTab)
        findViewById<View?>(R.id.settings_button)?.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View?>(R.id.back_button)?.setOnClickListener { finish() }
    }

    private fun setupNavigation(selectedTab: Int?) {
        val destinations = listOf(
            R.id.nav_home to MainActivity::class.java,
            R.id.nav_history to HistoryActivity::class.java,
            R.id.nav_insights to InsightsActivity::class.java,
            R.id.nav_profile to ProfileActivity::class.java
        )
        destinations.forEachIndexed { index, (viewId, destination) ->
            val item = findViewById<View?>(viewId) ?: return@forEachIndexed
            val active = index == selectedTab
            item.setBackgroundResource(if (active) R.drawable.bg_nav_selected else 0)
            (item as? android.view.ViewGroup)?.let { group ->
                (group.getChildAt(0) as? android.widget.ImageView)?.imageTintList = android.content.res.ColorStateList.valueOf(
                    getColor(if (active) R.color.healthscale_ink else R.color.nav_inactive)
                )
                (group.getChildAt(1) as? TextView)?.setTextColor(
                    getColor(if (active) R.color.healthscale_ink else R.color.nav_inactive)
                )
            }
            item.setOnClickListener {
                if (!active) {
                    startActivity(Intent(this, destination))
                    finish()
                }
            }
        }
        findViewById<View?>(R.id.save_checkin_button)?.setOnClickListener {
            startActivity(Intent(this, ResultActivity::class.java))
        }
        findViewById<View?>(R.id.save_history_button)?.setOnClickListener {
            Toast.makeText(this, "Saved to history", Toast.LENGTH_SHORT).show()
        }
        findViewById<View?>(R.id.share_button)?.setOnClickListener {
            val result = findViewById<TextView?>(R.id.result_bmi)?.text?.toString()
            val status = findViewById<TextView?>(R.id.result_status)?.text?.toString()
            val weight = findViewById<TextView?>(R.id.result_weight)?.text?.toString()
            val message = listOfNotNull(
                result?.takeIf { it.isNotBlank() }?.let { "BMI: $it" },
                status?.takeIf { it.isNotBlank() }?.let { "Status: $it" },
                weight?.takeIf { it.isNotBlank() }?.let { "Weight: $it" }
            ).joinToString("\n")
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }, "Share result"))
        }
    }

    protected fun saveMeasurement(bmi: Double, weight: Double, unit: String, status: String, height: Double) {
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        val id = java.util.UUID.randomUUID().toString()
        val checkins = runCatching { JSONArray(preferences.getString("saved_checkins", "[]")) }.getOrDefault(JSONArray())
        val measurement = JSONObject().apply {
            put("id", id)
            put("bmi", bmi)
            put("weight", weight)
            put("unit", unit)
            put("status", status)
            put("height", height)
            put("updated_at", System.currentTimeMillis())
        }
        var replaced = false
        for (index in 0 until checkins.length()) {
            if (checkins.optJSONObject(index)?.optString("id") == id) {
                checkins.put(index, measurement)
                replaced = true
                break
            }
        }
        if (!replaced) checkins.put(measurement)
        val now = System.currentTimeMillis()
        val kg = if (unit == "lb") weight * 0.45359237 else weight
        val cm = if (unit == "in") height * 2.54 else height
        java.util.concurrent.Executors.newSingleThreadExecutor().execute {
            HealthScaleDatabase.get(this).checkInDao().insert(
                CheckIn(id, now, kg, cm, bmi, status, createdAt = now, updatedAt = now)
            )
        }
        preferences.edit()
            .putFloat("saved_bmi", bmi.toFloat())
            .putString("saved_weight", weight.toString())
            .putString("saved_unit", unit)
            .putString("saved_status", status)
            .putString("saved_height", height.toString())
            .putString("saved_checkin_id", id)
            .putString("saved_checkins", checkins.toString())
            .apply()
    }

    protected fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    protected fun savedDisplayName(): String? {
        return getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getString("profile_name", null)
            ?.takeIf { it.isNotBlank() }
            ?: getSharedPreferences(PREFERENCES, MODE_PRIVATE)
                .getString("account_name", null)
                ?.takeIf { it.isNotBlank() }
    }

    protected fun scheduleAutomaticBackup(enabled: Boolean) {
        val workManager = WorkManager.getInstance(applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(AccountBackupWorker.WORK_NAME)
            return
        }

        workManager.enqueueUniquePeriodicWork(
            AccountBackupWorker.WORK_NAME,
            androidx.work.ExistingPeriodicWorkPolicy.UPDATE,
            androidx.work.PeriodicWorkRequestBuilder<AccountBackupWorker>(1, java.util.concurrent.TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        )
    }

    protected fun scheduleWeeklyReminder(enabled: Boolean) {
        val workManager = WorkManager.getInstance(applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(WeeklyReminderWorker.WORK_NAME)
            return
        }
        workManager.enqueueUniquePeriodicWork(
            WeeklyReminderWorker.WORK_NAME,
            androidx.work.ExistingPeriodicWorkPolicy.UPDATE,
            androidx.work.PeriodicWorkRequestBuilder<WeeklyReminderWorker>(7, java.util.concurrent.TimeUnit.DAYS).build()
        )
    }

    protected fun startGoogleSignIn(onSuccess: (FirebaseUser) -> Unit, onFailure: (String) -> Unit) {
        googleSuccess = onSuccess
        googleFailure = onFailure
        val googleOption = GetGoogleIdOption.Builder()
            .setServerClientId(getString(R.string.default_web_client_id))
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()
        CredentialManager.create(this).getCredentialAsync(
            this,
            request,
            null,
            ContextCompat.getMainExecutor(this),
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) {
                    val credential = result.credential
                    if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        onFailure("Google did not return a supported sign-in credential")
                        return
                    }
                    val idToken = runCatching { GoogleIdTokenCredential.createFrom(credential.data).idToken }
                        .getOrElse {
                            onFailure("Could not read your Google sign-in")
                            return
                        }
                    val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                    FirebaseAuth.getInstance().signInWithCredential(firebaseCredential)
                        .addOnCompleteListener(this@HealthScaleActivity) { task ->
                            val user = task.result?.user
                            if (task.isSuccessful && user != null) onSuccess(user)
                            else onFailure(task.exception?.localizedMessage ?: "Google sign-in failed")
                        }
                }

                override fun onError(e: GetCredentialException) {
                    val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestIdToken(getString(R.string.default_web_client_id))
                        .requestEmail()
                        .build()
                    legacyGoogleSignIn.launch(GoogleSignIn.getClient(this@HealthScaleActivity, options).signInIntent)
                }
            }
        )
    }

    protected companion object {
        const val PREFERENCES = "healthscale"
    }
}
