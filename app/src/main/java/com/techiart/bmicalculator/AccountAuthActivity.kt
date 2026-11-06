package com.techiart.bmicalculator

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.ImageView
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.UnderlineSpan
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest

class AccountAuthActivity : HealthScaleActivity() {
    private val firebaseAuth by lazy { FirebaseAuth.getInstance() }
    private lateinit var nameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var privacyCheck: CheckBox
    private lateinit var title: TextView
    private lateinit var submit: TextView
    private var createAccount = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_account_auth, applyTopInset = false)
        createAccount = intent.getBooleanExtra("create_account", true)
        nameInput = findViewById(R.id.auth_name)
        emailInput = findViewById(R.id.auth_email)
        passwordInput = findViewById(R.id.auth_password)
        privacyCheck = findViewById(R.id.auth_privacy)
        title = findViewById(R.id.auth_title)
        submit = findViewById(R.id.auth_submit)
        findViewById<View>(R.id.auth_create_tab).setOnClickListener { setMode(true) }
        findViewById<View>(R.id.auth_signin_tab).setOnClickListener { setMode(false) }
        findViewById<View>(R.id.auth_submit).setOnClickListener { submit() }
        findViewById<View>(R.id.auth_google).setOnClickListener {
            setLoading(true)
            startGoogleSignIn(
                onSuccess = { user -> openApp(user) },
                onFailure = { message -> authFailed(message) }
            )
        }
        val privacyText = findViewById<TextView>(R.id.privacy_text)
        val privacyLabel = "I agree to the Privacy policy and understand my\ncheck-ins will be backed up to my account."
        privacyText.text = SpannableString(privacyLabel).apply {
            val start = privacyLabel.indexOf("Privacy policy")
            setSpan(UnderlineSpan(), start, start + "Privacy policy".length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(object : ClickableSpan() {
                override fun onClick(widget: View) {
                    startActivity(Intent(this@AccountAuthActivity, PrivacyPolicyActivity::class.java))
                }
            }, start, start + "Privacy policy".length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        privacyText.movementMethod = LinkMovementMethod.getInstance()
        privacyText.highlightColor = android.graphics.Color.TRANSPARENT
        privacyText.isClickable = true
        privacyText.isFocusable = true
        privacyCheck.isChecked = false
        val privacyVisual = findViewById<ImageView>(R.id.privacy_check_visual)
        privacyCheck.setOnCheckedChangeListener { _, checked ->
            privacyVisual.setImageResource(
                if (checked) R.drawable.bg_checkbox_checked else R.drawable.bg_checkbox_unchecked
            )
        }
        privacyVisual.setImageResource(R.drawable.bg_checkbox_unchecked)
        findViewById<View>(R.id.auth_forgot_password).setOnClickListener { sendPasswordReset() }
        findViewById<View>(R.id.auth_offline).setOnClickListener {
            firebaseAuth.signOut()
            getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                .putBoolean("onboarding_complete", true)
                .putBoolean("signed_in", false)
                .remove("account_name")
                .remove("account_email")
                .apply()
            startActivity(Intent(this, MainActivity::class.java))
            finishAffinity()
        }
        setMode(createAccount)
    }

    private fun setMode(create: Boolean) {
        createAccount = create
        title.text = if (create) "Create account" else "Sign in"
        submit.text = if (create) "Create account" else "Sign in"
        findViewById<View>(R.id.auth_name_row).visibility = if (create) View.VISIBLE else View.GONE
        findViewById<View>(R.id.auth_forgot_password).visibility = if (create) View.GONE else View.VISIBLE
        findViewById<View>(R.id.privacy_row).visibility = if (create) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.auth_create_tab).apply {
            setBackgroundResource(if (create) R.drawable.bg_bottom_navigation else 0)
            setTextColor(getColor(if (create) R.color.white else R.color.healthscale_ink))
        }
        findViewById<TextView>(R.id.auth_signin_tab).apply {
            setBackgroundResource(if (create) 0 else R.drawable.bg_bottom_navigation)
            setTextColor(getColor(if (create) R.color.healthscale_ink else R.color.white))
        }
    }

    private fun submit() {
        val email = emailInput.text.toString().trim().lowercase()
        val password = passwordInput.text.toString()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showMessage("Enter a valid email address")
            return
        }
        if (password.length < 8) {
            showMessage("Password must be at least 8 characters")
            return
        }
        if (createAccount && nameInput.text.toString().trim().isEmpty()) {
            showMessage("Enter your name")
            return
        }
        if (createAccount && !privacyCheck.isChecked) {
            showMessage("Agree to the privacy policy to continue")
            return
        }
        setLoading(true)
        if (createAccount) {
            val name = nameInput.text.toString().trim()
            firebaseAuth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(this) { task ->
                if (!task.isSuccessful) {
                    authFailed(task.exception?.localizedMessage ?: "Could not create your account")
                    return@addOnCompleteListener
                }
                val user = task.result?.user
                if (user == null) {
                    authFailed("Your account was created, but sign-in could not finish")
                    return@addOnCompleteListener
                }
                val profile = UserProfileChangeRequest.Builder().setDisplayName(name).build()
                user.updateProfile(profile).addOnCompleteListener(this) {
                    openApp(user, name)
                }
            }
        } else {
            firebaseAuth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this) { task ->
                if (!task.isSuccessful) {
                    authFailed(task.exception?.localizedMessage ?: "Could not sign in")
                    return@addOnCompleteListener
                }
                val user = task.result?.user
                if (user == null) {
                    authFailed("Sign-in could not finish. Please try again.")
                    return@addOnCompleteListener
                }
                openApp(user)
            }
        }
    }

    private fun sendPasswordReset() {
        val email = emailInput.text.toString().trim().lowercase()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showMessage("Enter your account email first")
            return
        }
        findViewById<View>(R.id.auth_forgot_password).isEnabled = false
        firebaseAuth.sendPasswordResetEmail(email).addOnCompleteListener(this) { task ->
            findViewById<View>(R.id.auth_forgot_password).isEnabled = true
            showMessage(if (task.isSuccessful) "Password reset email sent" else task.exception?.localizedMessage ?: "Could not send reset email")
        }
    }

    private fun setLoading(loading: Boolean) {
        submit.isEnabled = !loading
        submit.alpha = if (loading) 0.65f else 1f
        submit.text = when {
            loading && createAccount -> "Creating account…"
            loading -> "Signing in…"
            createAccount -> "Create account"
            else -> "Sign in"
        }
    }

    private fun authFailed(message: String) {
        setLoading(false)
        showMessage(message)
    }

    private fun openApp(user: FirebaseUser, requestedName: String? = null) {
        val name = user.displayName?.takeIf { it.isNotBlank() }
            ?: requestedName?.takeIf { it.isNotBlank() }
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
            .putBoolean("onboarding_complete", true)
            .putBoolean("signed_in", true)
            .putString("account_email", user.email)
            .also { editor ->
                if (name != null) {
                    editor.putString("account_name", name)
                    editor.putString("profile_name", name)
                } else {
                    editor.remove("account_name")
                    editor.remove("profile_name")
                }
            }
            .apply()
        scheduleAutomaticBackup(true)
        startActivity(Intent(this, MainActivity::class.java))
        finishAffinity()
    }
}
