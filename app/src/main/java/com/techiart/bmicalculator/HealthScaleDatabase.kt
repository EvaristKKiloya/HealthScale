package com.techiart.bmicalculator

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONArray
import java.util.UUID

@Database(entities = [CheckIn::class], version = 2, exportSchema = false)
abstract class HealthScaleDatabase : RoomDatabase() {
    abstract fun checkInDao(): CheckInDao

    companion object {
        @Volatile private var instance: HealthScaleDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE check_ins RENAME TO legacy_check_ins")
                db.execSQL("""CREATE TABLE IF NOT EXISTS checkins (
                    id TEXT NOT NULL PRIMARY KEY, measuredAt INTEGER NOT NULL, weightKg REAL NOT NULL,
                    heightCm REAL NOT NULL, bmi REAL NOT NULL, category TEXT NOT NULL, note TEXT,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL,
                    deleted INTEGER NOT NULL DEFAULT 0, dirty INTEGER NOT NULL DEFAULT 1)""")
                db.execSQL("""INSERT INTO checkins
                    (id, measuredAt, weightKg, heightCm, bmi, category, note, createdAt, updatedAt, deleted, dirty)
                    SELECT id, recordedAt,
                    CASE WHEN lower(unit) = 'lb' THEN weight * 0.45359237 ELSE weight END,
                    CASE WHEN lower(unit) = 'in' THEN height * 2.54 ELSE height END,
                    bmi, status, NULL, recordedAt, recordedAt, 0, 1 FROM legacy_check_ins""")
                db.execSQL("DROP TABLE legacy_check_ins")
            }
        }

        fun get(context: Context): HealthScaleDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                HealthScaleDatabase::class.java,
                "healthscale.db"
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }

        /** Imports the former preference based single measurement/list once, preserving its IDs. */
        fun migrateLegacyPreferences(context: Context) {
            val prefs = context.getSharedPreferences("healthscale", Context.MODE_PRIVATE)
            if (prefs.getBoolean("room_checkins_migrated", false)) return
            val json = runCatching { JSONArray(prefs.getString("saved_checkins", "[]")) }.getOrDefault(JSONArray())
            val parsedItems = (0 until json.length()).mapNotNull { index ->
                val item = json.optJSONObject(index) ?: return@mapNotNull null
                val weight = item.optString("weight").replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
                val bmi = item.optDouble("bmi", 0.0)
                val height = item.optDouble("height", 0.0).takeIf { it > 0 }
                    ?: prefs.getString("saved_height", null)?.replace(',', '.')?.toDoubleOrNull()
                    ?: if (bmi > 0) kotlin.math.sqrt((if (item.optString("unit").equals("lb", true)) weight * 0.45359237 else weight) / bmi) * 100 else 0.0
                val unit = item.optString("unit", "kg")
                val kg = if (unit.equals("lb", true)) weight * 0.45359237 else weight
                val cm = if (unit.equals("in", true)) height * 2.54 else height
                if (cm !in 100.0..230.0 || kg !in 20.0..300.0) return@mapNotNull null
                val at = item.optLong("updated_at", System.currentTimeMillis())
                CheckIn(
                    id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                    measuredAt = at, weightKg = kg, heightCm = cm,
                    bmi = bmi.takeIf { it > 0 } ?: kg / ((cm / 100) * (cm / 100)),
                    category = item.optString("status", item.optString("category", "")),
                    createdAt = at, updatedAt = at, dirty = true
                )
            }
            val items = if (parsedItems.isEmpty() && prefs.contains("saved_bmi")) {
                val weight = prefs.getString("saved_weight", null)?.replace(',', '.')?.toDoubleOrNull()
                val height = prefs.getString("saved_height", null)?.replace(',', '.')?.toDoubleOrNull()
                if (weight != null && height != null) {
                    val unit = prefs.getString("saved_unit", "kg") ?: "kg"
                    val kg = if (unit.equals("lb", true)) weight * 0.45359237 else weight
                    val cm = if (unit.equals("in", true)) height * 2.54 else height
                    if (kg in 20.0..300.0 && cm in 100.0..230.0) {
                        val at = System.currentTimeMillis()
                        listOf(CheckIn(
                            prefs.getString("saved_checkin_id", null) ?: UUID.randomUUID().toString(),
                            at, kg, cm, prefs.getFloat("saved_bmi", 0f).toDouble(),
                            prefs.getString("saved_status", "") ?: "", createdAt = at, updatedAt = at
                        ))
                    } else parsedItems
                } else parsedItems
            } else parsedItems
            if (items.isNotEmpty()) {
                val dao = get(context).checkInDao()
                items.forEach(dao::insert)
            }
            prefs.edit().putBoolean("room_checkins_migrated", true).apply()
        }
    }
}
