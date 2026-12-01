package com.example.project.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {
    @Query("SELECT * FROM users ORDER BY id")
    fun observeAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM users ORDER BY id")
    suspend fun getAll(): List<PersonEntity>

    @Insert
    suspend fun insert(person: PersonEntity): Long

    @Query("UPDATE users SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun delete(id: Long)
}