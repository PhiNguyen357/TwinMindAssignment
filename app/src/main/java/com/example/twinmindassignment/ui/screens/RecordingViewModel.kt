package com.example.twinmindassignment.ui.screens

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.twinmindassignment.data.db.dao.TranscriptDao
import com.example.twinmindassignment.data.db.dao.AudioChunkDao
import com.example.twinmindassignment.data.db.entities.AudioChunk
import com.example.twinmindassignment.data.db.entities.TranscriptSegment
import com.example.twinmindassignment.recording.RecordingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import android.util.Log
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class RecordingViewModel @Inject constructor(
	private val recordingRepository: RecordingRepository,
	private val transcriptDao: TranscriptDao,
	private val audioChunkDao: AudioChunkDao
) : ViewModel() {

	private val _currentSessionId = MutableStateFlow<Long?>(null)
	val currentSessionId: StateFlow<Long?> = _currentSessionId

	val transcript: StateFlow<List<TranscriptSegment>> = _currentSessionId
		.flatMapLatest { id -> 
			Log.d("RecordingViewModel", "Observing transcript for session: $id")
			if (id != null) {
				transcriptDao.observeForSession(id)
					.onEach { segments -> 
						Log.d("RecordingViewModel", "Transcript segments updated: ${segments.size} segments for session $id")
						segments.forEach { seg -> Log.v("RecordingViewModel", "  - Chunk ${seg.chunkIndex}: ${seg.text.take(50)}") }
					}
			} else {
				flowOf(emptyList())
			}
		}
		.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

	val chunks: StateFlow<List<AudioChunk>> = _currentSessionId
		.flatMapLatest { id -> if (id != null) audioChunkDao.observeForSession(id) else flowOf(emptyList()) }
		.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

	// In-app timer
	private val _elapsedSeconds = MutableStateFlow(0L)
	val elapsedSeconds: StateFlow<Long> = _elapsedSeconds
	private var tickerJob: Job? = null

	private fun startTicker() {
		stopTicker()
		tickerJob = viewModelScope.launch {
			while (true) {
				delay(1000)
				_elapsedSeconds.value = _elapsedSeconds.value + 1
			}
		}
	}

	private fun stopTicker() {
		tickerJob?.cancel()
		tickerJob = null
	}

	fun startSessionAndService(context: Context, onStarted: () -> Unit) {
		viewModelScope.launch {
			val sessionId = recordingRepository.startSession()
			_currentSessionId.value = sessionId
			_elapsedSeconds.value = 0L
			startTicker()
			startForegroundRecording(context, sessionId)
			onStarted()
		}
	}

	fun stopRecording(context: Context) {
		stopTicker()
		// Service stop is triggered from UI helper; timer stops here
	}
}


