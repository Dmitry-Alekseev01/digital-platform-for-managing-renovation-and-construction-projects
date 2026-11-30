package com.supikashi.diplom.feature.diagnostics.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diagnostic_counter")
internal data class CounterEntity(
    @PrimaryKey val id: Int = 1,
    val value: Long = 0,
)
