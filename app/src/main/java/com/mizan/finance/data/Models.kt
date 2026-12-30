package com.mizan.finance.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class FinanceTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amount: String,
    val currency: String,
    val category: String,
    val dateMillis: Long,
    val description: String = "",
    val notes: String = "",
    val exchangeRateToPrimary: String = "1"
)

@Entity(tableName = "budgets", primaryKeys = ["yearMonth", "currency"])
data class MonthlyBudget(val yearMonth: String, val amount: String, val currency: String)

@Entity(tableName = "settings")
data class AppSetting(@PrimaryKey val key: String, val value: String)
