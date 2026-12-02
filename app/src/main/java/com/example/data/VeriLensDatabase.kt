package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CaptureRecord::class],
    version = 1,
    exportSchema = false
)
abstract class VeriLensDatabase : RoomDatabase() {
    abstract fun captureDao(): CaptureDao

    companion object {
        @Volatile
        private var INSTANCE: VeriLensDatabase? = null

        fun getInstance(context: Context): VeriLensDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VeriLensDatabase::class.java,
                    "verilens_ledger.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
