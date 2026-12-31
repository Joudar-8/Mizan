package com.mizan.finance.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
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

/**
 * Stores non-secret metadata only. Never persist provider tokens, passwords or PINs here.
 */
@Entity(tableName = "bank_connections")
data class BankConnectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerId: String,
    val institutionId: String,
    val institutionName: String,
    val accountReference: String,
    val accountName: String,
    val currency: String,
    val connectionStatus: String = "PENDING",
    val consentExpiresAt: Long? = null,
    val lastSyncedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Provider transactions are staged here before becoming normal Mizan transactions.
 * The composite unique key prevents importing the same provider row twice.
 */
@Entity(
    tableName = "bank_imported_transactions",
    foreignKeys = [
        ForeignKey(
            entity = BankConnectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["bankConnectionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["bankConnectionId", "providerTransactionId"], unique = true),
        Index(value = ["bankConnectionId", "bookingDateMillis"])
    ]
)
data class BankImportedTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankConnectionId: Long,
    val providerTransactionId: String,
    val amount: String,
    val currency: String,
    val direction: String,
    val description: String,
    val bookingDateMillis: Long,
    val importStatus: String = "PENDING",
    val financeTransactionId: Long? = null
)


data class BankReviewItem(
    @Embedded val transaction: BankImportedTransactionEntity,
    val institutionName: String
)


@Entity(
    tableName = "categories",
    indices = [Index(value = ["type", "normalizedName"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val name: String,
    val normalizedName: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isArchived: Boolean = false
)
