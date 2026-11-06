package com.techiart.bmicalculator

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import org.json.JSONObject
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object AccountCloudBackup {
    private const val BACKUP_PATH = "healthscale_backups"

    fun upload(context: Context, onComplete: (Result<Unit>) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onComplete(Result.failure(IllegalStateException("Sign in to back up your check-ins")))
            return
        }

        val preferences = context.getSharedPreferences("healthscale", Context.MODE_PRIVATE)
        val checkins = runCatching {
            JSONArray(preferences.getString("saved_checkins", "[]"))
        }.getOrDefault(JSONArray())
        if (checkins.length() == 0 && preferences.contains("saved_bmi")) {
            checkins.put(JSONObject().apply {
                put("id", preferences.getString("saved_checkin_id", java.util.UUID.randomUUID().toString()))
                put("bmi", preferences.getFloat("saved_bmi", 0f).toDouble())
                put("weight", preferences.getString("saved_weight", "") ?: "")
                put("unit", preferences.getString("saved_unit", "") ?: "")
                put("status", preferences.getString("saved_status", "") ?: "")
                put("updated_at", System.currentTimeMillis())
            })
        }
        val snapshot = JSONObject().apply {
            put("saved_bmi", preferences.getFloat("saved_bmi", 0f).toDouble())
            put("saved_weight", preferences.getString("saved_weight", "") ?: "")
            put("saved_unit", preferences.getString("saved_unit", "") ?: "")
            put("saved_status", preferences.getString("saved_status", "") ?: "")
            put("account_name", preferences.getString("account_name", user.displayName ?: "") ?: "")
            put("account_email", user.email ?: "")
            put("imperial", preferences.getBoolean("imperial", false))
            put("language", preferences.getString("language", "en") ?: "en")
            put("goal", preferences.getString("goal", "maintain") ?: "maintain")
            put("checkins", checkins)
        }.toString()
        val value = hashMapOf<String, Any>(
            "snapshot" to snapshot,
            "updated_at" to ServerValue.TIMESTAMP
        )
        FirebaseDatabase.getInstance().reference
            .child(BACKUP_PATH)
            .child(user.uid)
            .setValue(value)
            .addOnSuccessListener {
                val time = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date())
                preferences.edit().putString("last_backup", time).apply()
                onComplete(Result.success(Unit))
            }
            .addOnFailureListener { onComplete(Result.failure(it)) }
    }

    suspend fun uploadAwait(context: Context): Result<Unit> =
        suspendCancellableCoroutine { continuation ->
            upload(context) { result ->
                if (continuation.isActive) continuation.resume(result)
            }
        }

    fun restore(context: Context, onComplete: (Result<Unit>) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onComplete(Result.failure(IllegalStateException("Sign in to restore your check-ins")))
            return
        }
        FirebaseDatabase.getInstance().reference
            .child(BACKUP_PATH)
            .child(user.uid)
            .child("snapshot")
            .get()
            .addOnSuccessListener { result ->
                val jsonText = result.getValue(String::class.java)
                if (jsonText.isNullOrBlank()) {
                    onComplete(Result.failure(IllegalStateException("No backup was found for this account")))
                    return@addOnSuccessListener
                }
                runCatching {
                    val data = JSONObject(jsonText)
                    val preferences = context.getSharedPreferences("healthscale", Context.MODE_PRIVATE)
                    val localCheckins = runCatching {
                        JSONArray(preferences.getString("saved_checkins", "[]"))
                    }.getOrDefault(JSONArray())
                    val merged = mergeCheckins(localCheckins, data.optJSONArray("checkins") ?: JSONArray())
                    val latest = newestCheckin(merged)
                    preferences.edit()
                        .putFloat("saved_bmi", data.optDouble("saved_bmi", 0.0).toFloat())
                        .putString("saved_weight", data.optString("saved_weight"))
                        .putString("saved_unit", data.optString("saved_unit"))
                        .putString("saved_status", data.optString("saved_status"))
                        .putString("account_name", data.optString("account_name", user.displayName ?: ""))
                        .putString("account_email", user.email)
                        .putBoolean("imperial", data.optBoolean("imperial", false))
                        .putString("language", data.optString("language", "en"))
                        .putString("goal", data.optString("goal", "maintain"))
                        .putString("saved_checkins", merged.toString())
                        .apply()
                    if (latest != null) {
                        preferences.edit()
                            .putString("saved_checkin_id", latest.optString("id"))
                            .putFloat("saved_bmi", latest.optDouble("bmi", 0.0).toFloat())
                            .putString("saved_weight", latest.optString("weight"))
                            .putString("saved_unit", latest.optString("unit"))
                            .putString("saved_status", latest.optString("status"))
                            .apply()
                    }
                }.onSuccess {
                    onComplete(Result.success(Unit))
                }.onFailure {
                    onComplete(Result.failure(it))
                }
            }
            .addOnFailureListener { onComplete(Result.failure(it)) }
    }

    private fun mergeCheckins(local: JSONArray, cloud: JSONArray): JSONArray {
        val byId = linkedMapOf<String, JSONObject>()
        listOf(local, cloud).forEach { source ->
            for (index in 0 until source.length()) {
                val item = source.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val current = byId[id]
                if (current == null || item.optLong("updated_at") >= current.optLong("updated_at")) {
                    byId[id] = item
                }
            }
        }
        return JSONArray().apply { byId.values.forEach(::put) }
    }

    private fun newestCheckin(checkins: JSONArray): JSONObject? =
        (0 until checkins.length())
            .mapNotNull { checkins.optJSONObject(it) }
            .maxByOrNull { it.optLong("updated_at") }
}
