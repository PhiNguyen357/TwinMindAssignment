package com.example.twinmindassignment.di

import android.content.Context
import androidx.room.Room
import com.example.twinmindassignment.data.db.AppDatabase
import com.example.twinmindassignment.data.db.dao.AudioChunkDao
import com.example.twinmindassignment.data.db.dao.RecordingSessionDao
import com.example.twinmindassignment.data.db.dao.SummaryDao
import com.example.twinmindassignment.data.db.dao.TranscriptDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
	@Provides
	@Singleton
	fun provideDb(@ApplicationContext context: Context): AppDatabase =
		Room.databaseBuilder(context, AppDatabase::class.java, "twinmind.db").build()

	@Provides
	fun provideRecordingSessionDao(db: AppDatabase): RecordingSessionDao = db.recordingSessionDao()

	@Provides
	fun provideAudioChunkDao(db: AppDatabase): AudioChunkDao = db.audioChunkDao()

	@Provides
	fun provideTranscriptDao(db: AppDatabase): TranscriptDao = db.transcriptDao()

	@Provides
	fun provideSummaryDao(db: AppDatabase): SummaryDao = db.summaryDao()
}


