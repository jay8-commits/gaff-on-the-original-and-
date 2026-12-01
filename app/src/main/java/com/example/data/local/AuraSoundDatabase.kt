package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [OfflineTrackEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class AuraSoundDatabase : RoomDatabase() {
  abstract fun offlineTrackDao(): OfflineTrackDao

  companion object {
    @Volatile
    private var INSTANCE: AuraSoundDatabase? = null

    fun getInstance(context: Context): AuraSoundDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          AuraSoundDatabase::class.java,
          "aurasound_offline.db",
        ).build().also { INSTANCE = it }
      }
    }
  }
}
