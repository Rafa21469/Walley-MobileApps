package com.example.walley.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.walley.data.local.dao.AppSourceDao
import com.example.walley.data.local.dao.MerchantMappingDao
import com.example.walley.data.local.dao.TransactionDao
import com.example.walley.data.local.entity.AppSourceEntity
import com.example.walley.data.local.entity.CategoryEntity
import com.example.walley.data.local.entity.MerchantMappingEntity
import com.example.walley.data.local.entity.TransactionEntity

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        MerchantMappingEntity::class,
        AppSourceEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WalleyDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun appSourceDao(): AppSourceDao
    abstract fun merchantMappingDao(): MerchantMappingDao

    companion object {
        @Volatile
        private var INSTANCE: WalleyDatabase? = null

        fun getDatabase(context: Context): WalleyDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    WalleyDatabase::class.java,
                    "walley_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
