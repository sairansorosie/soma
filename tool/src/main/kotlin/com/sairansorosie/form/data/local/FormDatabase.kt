package com.sairansorosie.form.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [WorkoutEntity::class, WorkoutRevisionEntity::class, SectionEntity::class, SessionEntity::class, WorkoutLogEntity::class, FormPreference::class],
    version = 7,
    exportSchema = true,
)
abstract class FormDatabase : RoomDatabase() {
    internal abstract fun backup(): BackupDao
    abstract fun workouts(): WorkoutDao
    abstract fun sessions(): SessionDao
    abstract fun logs(): WorkoutLogDao
    abstract fun preferences(): FormPreferenceDao
}
