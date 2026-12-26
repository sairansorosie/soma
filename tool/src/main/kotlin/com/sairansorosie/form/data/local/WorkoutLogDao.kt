package com.sairansorosie.form.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface WorkoutLogDao {
    @Query("SELECT * FROM workout_logs WHERE sessionId = :sessionId")
    suspend fun find(sessionId: String): WorkoutLogEntity?

    @Upsert
    suspend fun save(log: WorkoutLogEntity)

    @Query("DELETE FROM workout_logs")
    suspend fun removeAll()

    @Query("DELETE FROM workout_logs WHERE sessionId = :sessionId")
    suspend fun remove(sessionId: String)
}
