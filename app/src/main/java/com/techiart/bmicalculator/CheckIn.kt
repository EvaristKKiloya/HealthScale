package com.techiart.bmicalculator

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A measurement is always stored in metric units, regardless of the entry/display units. */
@Entity(tableName = "checkins")
data class CheckIn(
    @PrimaryKey val id: String,
    val measuredAt: Long,
    val weightKg: Double,
    val heightCm: Double,
    val bmi: Double,
    val category: String,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val dirty: Boolean = true
)
