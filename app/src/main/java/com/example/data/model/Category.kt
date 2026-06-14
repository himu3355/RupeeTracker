package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String, // String representation of the design icon
    val isCustom: Boolean = true,
    val monthlyBudget: Double = 0.0
)
