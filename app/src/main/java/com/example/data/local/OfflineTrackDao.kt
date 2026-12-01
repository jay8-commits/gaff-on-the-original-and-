package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineTrackDao {
  @Query("SELECT * FROM offline_tracks ORDER BY addedAtMs DESC")
  fun observeAllOfflineTracks(): Flow<List<OfflineTrackEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTrack(track: OfflineTrackEntity)

  @Query("DELETE FROM offline_tracks WHERE id = :trackId")
  suspend fun deleteById(trackId: String)
}
