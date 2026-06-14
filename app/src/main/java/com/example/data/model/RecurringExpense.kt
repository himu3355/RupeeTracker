package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurring_expenses")
data class RecurringExpense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val category: String,
    val tags: String = "",
    val denominationsJson: String = "",
    val frequency: String, // "Daily", "Weekly", "Monthly", "Yearly"
    val startDate: Long,
    val endDate: Long? = null,
    val lastAppliedDate: Long = 0L // Last time this recurring item was processed as a real expense
)
