package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "offline_tracks")
data class OfflineTrackEntity(
  @PrimaryKey val id: String,
  val title: String,
  val artist: String,
  val album: String,
  val localFilePath: String,
  val remoteStreamUrl: String,
  val artworkUrl: String,
  val coverKey: String,
  val durationMs: Long,
  val genre: String,
  val moodTag: String,
  val isImportedLocal: Boolean,
  val addedAtMs: Long = System.currentTimeMillis(),
)
