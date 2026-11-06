package com.techiart.bmicalculator

import android.content.Intent
import android.graphics.Paint
import android.os.Bundle
import android.view.View
import android.widget.TextView

class AccountChoiceActivity : HealthScaleActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showScreen(R.layout.activity_account_choice, applyTopInset = false)
        findViewById<TextView>(R.id.sign_in_existing).let { signInLink ->
            signInLink.paintFlags = signInLink.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        }
        findViewById<View>(R.id.continue_google).setOnClickListener {
            startGoogleSignIn(
                onSuccess = { user ->
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                        .putBoolean("onboarding_complete", true)
                        .putBoolean("signed_in", true)
                        .putString("account_email", user.email)
                        .also { editor ->
                            user.displayName?.takeIf { it.isNotBlank() }?.let {
                                editor.putString("account_name", it)
                                editor.putString("profile_name", it)
                            }
                        }
                        .apply()
                    startActivity(Intent(this, MainActivity::class.java))
                    finishAffinity()
                },
                onFailure = ::showMessage
            )
        }
        findViewById<View>(R.id.sign_up_email).setOnClickListener {
            openAuth(createAccount = true)
        }
        findViewById<View>(R.id.sign_in_existing).setOnClickListener {
            openAuth(createAccount = false)
        }
        findViewById<View>(R.id.continue_without_account).setOnClickListener {
            continueOffline()
        }
    }

    private fun openAuth(createAccount: Boolean) {
        startActivity(Intent(this, AccountAuthActivity::class.java).putExtra("create_account", createAccount))
    }

    private fun continueOffline() {
        com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
            .putBoolean("onboarding_complete", true)
            .putBoolean("signed_in", false)
            .remove("account_name")
            .remove("account_email")
            .apply()
        startActivity(Intent(this, MainActivity::class.java))
        finishAffinity()
    }
}
