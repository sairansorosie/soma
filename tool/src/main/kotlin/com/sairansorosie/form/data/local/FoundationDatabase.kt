package com.sairansorosie.form.data.local

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(tableName = "foundation_records")
data class FoundationRecord(
    @PrimaryKey val id: Int,
    val value: Int,
    @ColumnInfo(defaultValue = "'migrated'")
    val note: String = "new" 
)

@Dao
interface FoundationDao {
    @Query("SELECT * FROM foundation_records WHERE id = 1")
    suspend fun read(): FoundationRecord?

    @Insert
    suspend fun insert(record: FoundationRecord)

    @Query("UPDATE foundation_records SET value = value + 1 WHERE id = 1")
    suspend fun increment(): Int

    @Query("DELETE FROM foundation_records WHERE id = 1")
    suspend fun delete(): Int
}

@Database(
    entities = [FoundationRecord::class],
    version = 2,
    exportSchema = true
)
abstract class FoundationDatabase : RoomDatabase() {
    abstract fun records(): FoundationDao
}


val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE foundation_records " +
            "ADD COLUMN note TEXT NOT NULL DEFAULT 'migrated'"
        )
    }
}
