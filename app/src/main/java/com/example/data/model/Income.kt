package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "incomes")
data class Income(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: String, // e.g. Salary, Freelance
    val amount: Double,
    val date: Long,
    val category: String, // Income source category
    val notes: String = "",
    val tags: String = "" // Comma-separated tags
)
