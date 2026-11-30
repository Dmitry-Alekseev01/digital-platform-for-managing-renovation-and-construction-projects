package com.supikashi.diplom.feature.diagnostics.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
internal interface CounterDao {
    @Query("SELECT value FROM diagnostic_counter WHERE id = 1")
    fun observeCount(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(counter: CounterEntity)

    @Query("UPDATE diagnostic_counter SET value = value + 1 WHERE id = 1")
    suspend fun incrementValue()

    @Transaction
    suspend fun increment() {
        insertIfMissing(CounterEntity())
        incrementValue()
    }

    @Query("UPDATE diagnostic_counter SET value = 0 WHERE id = 1")
    suspend fun reset()
}
