package com.mizan.finance.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [FinanceTransaction::class, MonthlyBudget::class, AppSetting::class], version = 1, exportSchema = true)
abstract class MizanDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao
    companion object {
        @Volatile private var INSTANCE: MizanDatabase? = null
        fun get(context: Context): MizanDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, MizanDatabase::class.java, "mizan.db").build().also { INSTANCE = it }
        }
    }
}
