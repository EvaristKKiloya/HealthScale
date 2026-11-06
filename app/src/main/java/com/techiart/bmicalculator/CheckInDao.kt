package com.techiart.bmicalculator

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface CheckInDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(checkIn: CheckIn)

    @Update
    fun update(checkIn: CheckIn)

    @Query("SELECT * FROM checkins WHERE deleted = 0 ORDER BY measuredAt DESC")
    fun all(): List<CheckIn>

    @Query("SELECT * FROM checkins WHERE deleted = 0 ORDER BY measuredAt DESC LIMIT 1")
    fun latest(): CheckIn?

    @Query("SELECT * FROM checkins WHERE dirty = 1")
    fun dirty(): List<CheckIn>

    @Query("SELECT * FROM checkins WHERE id = :id LIMIT 1")
    fun byId(id: String): CheckIn?

    @Query("UPDATE checkins SET deleted = 1, dirty = 1, updatedAt = :updatedAt WHERE id = :id")
    fun markDeleted(id: String, updatedAt: Long)

    @Query("UPDATE checkins SET dirty = 0 WHERE id IN (:ids)")
    fun markSynced(ids: List<String>)
}
