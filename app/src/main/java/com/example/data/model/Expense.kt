package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val date: Long,
    val category: String,
    val tags: String, // Comma-separated tags
    val denominationsJson: String = "" // JSON-encoded map, e.g. {"C_1": 2, "N_10": 1}
)
