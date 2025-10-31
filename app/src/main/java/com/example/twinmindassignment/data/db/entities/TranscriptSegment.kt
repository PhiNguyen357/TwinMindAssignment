package com.example.twinmindassignment.data.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
	tableName = "transcript_segments",
	indices = [Index(value = ["sessionId", "startMs"])]
)
data class TranscriptSegment(
	@PrimaryKey(autoGenerate = true) val id: Long = 0L,
	val sessionId: Long,
	val chunkIndex: Int,
	val startMs: Long,
	val endMs: Long,
	val text: String
)


