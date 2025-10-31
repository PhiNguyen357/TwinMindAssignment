package com.example.twinmindassignment.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recording_sessions")
data class RecordingSession(
	@PrimaryKey(autoGenerate = true) val id: Long = 0L,
	val title: String?,
	val startedAtEpochMs: Long,
	val endedAtEpochMs: Long?,
	val status: String, // active, paused, stopped, completed, error
	val storageDir: String?,
	val isActive: Boolean
)


