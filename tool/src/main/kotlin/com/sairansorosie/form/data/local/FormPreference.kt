package com.sairansorosie.form.data.local

import kotlinx.serialization.Serializable
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Serializable
@Entity(tableName = "form_preferences")
data class FormPreference(@PrimaryKey val key: String, val value: String)

@Dao
interface FormPreferenceDao {
    @Query("SELECT value FROM form_preferences WHERE `key` = :key")
    fun observe(key: String): Flow<String?>

    @Upsert
    suspend fun save(preference: FormPreference)

    @Query("DELETE FROM form_preferences")
    suspend fun clear()
}
