package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.SpreadsheetDao
import com.example.data.local.entity.CellEntity
import com.example.data.local.entity.ColumnMetaEntity
import com.example.data.local.entity.WorkbookEntity

@Database(
  entities = [WorkbookEntity::class, ColumnMetaEntity::class, CellEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun spreadsheetDao(): SpreadsheetDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "smart_sheets.db",
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
