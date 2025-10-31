package com.example.twinmindassignment.recording

import android.app.Notification
import android.util.Log
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Binder
import android.os.IBinder
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.example.twinmindassignment.recording.audio.AudioChunker
import com.example.twinmindassignment.recording.notifications.NotificationHelper
import com.example.twinmindassignment.data.db.dao.AudioChunkDao
import com.example.twinmindassignment.data.db.entities.AudioChunk
import java.io.File
import android.os.StatFs
import javax.inject.Inject
import dagger.hilt.android.AndroidEntryPoint
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.BackoffPolicy
import java.util.concurrent.TimeUnit
import com.example.twinmindassignment.work.TranscribeChunkWorker
import com.example.twinmindassignment.work.TranscribeChunkWorker.Companion.input
import com.example.twinmindassignment.work.FinalizeRecordingWorker
import com.example.twinmindassignment.data.db.dao.RecordingSessionDao
import com.example.twinmindassignment.data.db.entities.RecordingSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RecordingService : Service() {

	companion object {
		const val ACTION_START = "com.example.twinmindassignment.action.START"
		const val ACTION_STOP = "com.example.twinmindassignment.action.STOP"
		const val ACTION_PAUSE = "com.example.twinmindassignment.action.PAUSE"
		const val ACTION_RESUME = "com.example.twinmindassignment.action.RESUME"
		const val EXTRA_SESSION_ID = "extra_session_id"
		private const val NOTIFICATION_ID = 1001
	}

	private val binder = LocalBinder()
	private lateinit var notificationHelper: NotificationHelper

	private val serviceScope = CoroutineScope(Dispatchers.Main.immediate + Job())

	private var sessionId: Long? = null
	private var isRecording: Boolean = false
	private var isPausedByCall: Boolean = false
	private var isPausedByFocus: Boolean = false

	private var elapsedSeconds = 0L
	private var tickerJob: Job? = null
    private var startedForeground = false
	private var storageCheckJob: Job? = null
	private var silenceWarningShown = false
	private val SILENCE_THRESHOLD = 0.01f // Very low = silent

	@Inject lateinit var audioChunkDao: AudioChunkDao
	@Inject lateinit var recordingSessionDao: RecordingSessionDao
	private var chunker: AudioChunker? = null

	private lateinit var audioManager: AudioManager
    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
		when (change) {
			AudioManager.AUDIOFOCUS_GAIN -> {
				if (isPausedByFocus) {
					isPausedByFocus = false
					resumeInternal()
				}
			}
			AudioManager.AUDIOFOCUS_LOSS,
			AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
			AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
				if (isRecording) {
					isPausedByFocus = true
					pauseInternal()
					updateForeground("Paused - Audio focus lost")
				}
			}
		}
	}
    private val audioFocusRequest: AudioFocusRequest? by lazy {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .build()
                )
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
        } else null
    }

	private lateinit var telephonyManager: TelephonyManager
	private val phoneStateListener = object : PhoneStateListener() {
		override fun onCallStateChanged(state: Int, phoneNumber: String?) {
			when (state) {
				TelephonyManager.CALL_STATE_RINGING,
				TelephonyManager.CALL_STATE_OFFHOOK -> {
					if (isRecording) {
						isPausedByCall = true
						pauseInternal()
						updateForeground("Paused - Phone call")
					}
				}
				TelephonyManager.CALL_STATE_IDLE -> {
					if (isPausedByCall) {
						isPausedByCall = false
						resumeInternal()
					}
				}
			}
		}
	}

	private val deviceChangeReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context?, intent: Intent?) {
			when (intent?.action) {
				AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED -> {
					val state = intent.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1)
					when (state) {
						AudioManager.SCO_AUDIO_STATE_CONNECTED -> {
							Log.i("RecordingService", "Bluetooth headset connected")
							if (isRecording) {
								serviceScope.launch(Dispatchers.Main) {
									val notification = notificationHelper.buildRecordingNotification(
										"Recording - Bluetooth headset", 
										elapsedSeconds
									)
									startForeground(NOTIFICATION_ID, notification)
									startedForeground = true
								}
							}
						}
						AudioManager.SCO_AUDIO_STATE_DISCONNECTED -> {
							Log.i("RecordingService", "Bluetooth headset disconnected")
							if (isRecording) {
								serviceScope.launch(Dispatchers.Main) {
									val notification = notificationHelper.buildRecordingNotification(
										"Recording - Using device mic", 
										elapsedSeconds
									)
									startForeground(NOTIFICATION_ID, notification)
									startedForeground = true
								}
							}
						}
					}
				}
				AudioManager.ACTION_HEADSET_PLUG -> {
					val state = intent.getIntExtra("state", -1)
					val hasMicrophone = intent.getIntExtra("microphone", 0) == 1
					when (state) {
						1 -> { // Plugged in
							Log.i("RecordingService", "Headset plugged in (mic: $hasMicrophone)")
							if (isRecording) {
								val source = if (hasMicrophone) "wired headset" else "wired headphones"
								serviceScope.launch(Dispatchers.Main) {
									val notification = notificationHelper.buildRecordingNotification(
										"Recording - $source", 
										elapsedSeconds
									)
									startForeground(NOTIFICATION_ID, notification)
									startedForeground = true
								}
							}
						}
						0 -> { // Unplugged
							Log.i("RecordingService", "Headset unplugged")
							if (isRecording) {
								serviceScope.launch(Dispatchers.Main) {
									val notification = notificationHelper.buildRecordingNotification(
										"Recording - Using device mic", 
										elapsedSeconds
									)
									startForeground(NOTIFICATION_ID, notification)
									startedForeground = true
								}
							}
						}
					}
				}
			}
		}
	}

	inner class LocalBinder : Binder() {
		fun getService(): RecordingService = this@RecordingService
	}

	private val _status = MutableStateFlow("Stopped")
	val status: StateFlow<String> = _status

	override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
		super.onCreate()
		notificationHelper = NotificationHelper(this)
		notificationHelper.ensureChannels()
        val am = ContextCompat.getSystemService(this, AudioManager::class.java)
        if (am == null) {
            Log.e("RecordingService", "AudioManager unavailable; stopping service")
            startForeground(NOTIFICATION_ID, notificationHelper.buildPausedNotification("Recording stopped - Service init failed"))
            stopSelf()
            return
        }
        audioManager = am
        val tm = ContextCompat.getSystemService(this, TelephonyManager::class.java)
        if (tm == null) {
            Log.w("RecordingService", "TelephonyManager unavailable; continuing without call handling")
        } else {
            telephonyManager = tm
            val hasPhoneState = ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
            if (hasPhoneState) telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE)
        }
		registerReceiver(
			deviceChangeReceiver,
			IntentFilter().apply {
				addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
				addAction(AudioManager.ACTION_HEADSET_PLUG)
			}
		)
	}

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return try {
            when (intent?.action) {
                ACTION_START -> startRecording(intent.getLongExtra(EXTRA_SESSION_ID, -1L))
                ACTION_STOP -> stopRecording()
                ACTION_PAUSE -> pauseInternal()
                ACTION_RESUME -> resumeInternal()
            }
            START_STICKY
        } catch (t: Throwable) {
            Log.e("RecordingService", "onStartCommand error", t)
            startForeground(NOTIFICATION_ID, notificationHelper.buildPausedNotification("Recording stopped - Error"))
            stopSelf()
            START_NOT_STICKY
        }
    }

	private fun checkStorageAvailable(): Boolean {
		val stat = StatFs(filesDir.absolutePath)
		val availableBytes = if (android.os.Build.VERSION.SDK_INT >= 18) {
			stat.availableBytes
		} else {
			@Suppress("DEPRECATION")
			stat.availableBlocks.toLong() * stat.blockSize.toLong()
		}
		// Require at least 50MB free space
		val minRequiredBytes = 50 * 1024 * 1024L
		return availableBytes >= minRequiredBytes
	}

	private fun startRecording(sessionId: Long) {
		if (sessionId <= 0) return
		this.sessionId = sessionId

		// Check storage before starting
		if (!checkStorageAvailable()) {
			_updateStatus("Recording stopped - Low storage")
			startForeground(NOTIFICATION_ID, notificationHelper.buildPausedNotification("Recording stopped - Low storage"))
			Log.e("RecordingService", "Cannot start recording: insufficient storage")
			return
		}

        val focusGranted: Boolean = if (android.os.Build.VERSION.SDK_INT >= 26) {
            audioFocusRequest?.let { audioManager.requestAudioFocus(it) } == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (!focusGranted) {
			_updateStatus("Paused - Audio focus lost")
			startForeground(NOTIFICATION_ID, notificationHelper.buildPausedNotification("Paused - Audio focus lost"))
			return
		}
		isRecording = true
		elapsedSeconds = 0
		silenceWarningShown = false // Reset silence warning
		startForeground(NOTIFICATION_ID, notificationHelper.buildRecordingNotification("Recording", elapsedSeconds))
		startedForeground = true
		startTicker()
		startStorageChecker()
		_updateStatus("Recording")
		
		// Persist session state for process death recovery
		serviceScope.launch(Dispatchers.IO) {
			try {
				recordingSessionDao.observe(sessionId).first()?.let { existing ->
					recordingSessionDao.update(existing.copy(status = "active", isActive = true))
				}
			} catch (e: Throwable) {
				Log.w("RecordingService", "Failed to persist session state", e)
			}
		}
		
		// Start audio chunker
		val dir = File(filesDir, "session_${sessionId}")
		Log.i("RecordingService", "Recording chunks directory: ${dir.absolutePath}")
		chunker = AudioChunker(dir) { file, index, startMs, endMs, silenceScore ->
			// Check storage before processing chunk
			if (!checkStorageAvailable()) {
				Log.e("RecordingService", "Storage low, stopping recording")
				stopRecordingWithError("Recording stopped - Low storage")
				return@AudioChunker
			}
			
			// Check for silence and show warning
			// Chunks are 30s. If a chunk shows very low silenceScore, it indicates silence
			// Warning appears when silence is detected in a chunk (roughly after 10-30s of silence)
			if (silenceScore < SILENCE_THRESHOLD && isRecording) {
				if (!silenceWarningShown) {
					silenceWarningShown = true
					Log.w("RecordingService", "No audio detected - Check microphone")
					serviceScope.launch(Dispatchers.Main) {
						val notification = notificationHelper.buildPausedNotification("No audio detected - Check microphone")
						startForeground(NOTIFICATION_ID, notification)
						startedForeground = true
					}
				}
			} else if (silenceScore >= SILENCE_THRESHOLD) {
				// Audio detected, clear warning
				if (silenceWarningShown) {
					silenceWarningShown = false
					if (!isPausedByCall && !isPausedByFocus) {
						updateForeground("Recording")
					}
				}
			}
			// Persist chunk metadata
			val chunk = AudioChunk(
				id = 0L,
				sessionId = sessionId,
				chunkIndex = index,
				filePath = file.absolutePath,
				startMs = startMs,
				endMs = endMs,
				isUploaded = false,
				isTranscribed = false,
				silenceScore = silenceScore
			)
			// Fire and forget; service scope
			serviceScope.launch(Dispatchers.IO) {
				try {
					val id = audioChunkDao.upsert(chunk)
					Log.i("RecordingService", "Saved chunk #$index to DB: ${file.absolutePath}")
					
					// Throttle: Add delay between enqueuing to prevent rate limits
					// Delay increases with chunk index to space out API calls
					val delayMs = index * 5_000L // 5 seconds between chunks
					if (delayMs > 0) {
						kotlinx.coroutines.delay(delayMs)
					}
					
					// Enqueue transcription with retry and backoff
					// Use constraints to limit concurrent API calls and prevent rate limiting
					val constraints = Constraints.Builder()
						.setRequiredNetworkType(NetworkType.CONNECTED)
						.build()
					
					val work = OneTimeWorkRequestBuilder<TranscribeChunkWorker>()
						.setInputData(input(id, sessionId, index, file.absolutePath))
						.setConstraints(constraints)
						.setBackoffCriteria(
							BackoffPolicy.EXPONENTIAL,
							30_000L, // 30 seconds minimum backoff (increased for rate limits)
							TimeUnit.MILLISECONDS
						)
						.addTag("transcription") // Tag for potential future filtering
						.build()
					Log.i("RecordingService", "Enqueue transcription work ${work.id} for chunk #$index")
					try {
						val workManager = WorkManager.getInstance(this@RecordingService)
						workManager.enqueue(work)
						Log.d("RecordingService", "Work enqueued successfully. WorkInfo: ${work.id}")
					} catch (e: IllegalStateException) {
						Log.e("RecordingService", "WorkManager not initialized", e)
						// Fallback: try to get instance without context
						try {
							WorkManager.getInstance().enqueue(work)
						} catch (e2: Throwable) {
							Log.e("RecordingService", "Failed to enqueue work even with fallback", e2)
						}
					}
				} catch (t: Throwable) {
					Log.e("RecordingService", "Failed to save/enqueue chunk #$index", t)
				}
			}
		}
		chunker?.start()
	}

	private fun pauseInternal() {
		if (!isRecording) return
		_updateStatus(if (isPausedByCall) "Paused - Phone call" else "Paused - Audio focus lost")
		updateForeground(_status.value)
		stopTicker()
		stopStorageChecker()
		chunker?.pause()
	}

	private fun resumeInternal() {
		if (!isRecording) return
		_updateStatus("Recording")
		updateForeground("Recording")
		startTicker()
		startStorageChecker()
		chunker?.resume()
	}

	private fun stopRecording() {
		isRecording = false
		stopTicker()
		stopStorageChecker()
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusChangeListener)
        }
		_updateStatus("Stopped")
		
		// Mark session as stopped in DB
		val currentSessionId = sessionId
		if (currentSessionId != null) {
			serviceScope.launch(Dispatchers.IO) {
				try {
					recordingSessionDao.observe(currentSessionId).first()?.let { existing ->
						recordingSessionDao.update(existing.copy(
							status = "stopped",
							isActive = false,
							endedAtEpochMs = System.currentTimeMillis()
						))
					}
				} catch (e: Throwable) {
					Log.w("RecordingService", "Failed to update session state", e)
				}
			}
		}
		
		stopForeground(STOP_FOREGROUND_REMOVE)
		chunker?.stop()
		chunker = null
		stopSelf()
	}

	private fun startTicker() {
		stopTicker()
		tickerJob = serviceScope.launch(Dispatchers.Main.immediate) {
			while (isActive && isRecording) {
				delay(1000)
				elapsedSeconds += 1
				updateForeground(_status.value)
			}
		}
	}

	private fun stopTicker() {
		tickerJob?.cancel()
		tickerJob = null
	}

	private fun startStorageChecker() {
		stopStorageChecker()
		storageCheckJob = serviceScope.launch(Dispatchers.IO) {
			while (isActive && isRecording) {
				delay(10_000) // Check every 10 seconds
				if (!checkStorageAvailable()) {
					Log.e("RecordingService", "Storage low detected, stopping recording")
					stopRecordingWithError("Recording stopped - Low storage")
					break
				}
			}
		}
	}

	private fun stopStorageChecker() {
		storageCheckJob?.cancel()
		storageCheckJob = null
	}

	private fun stopRecordingWithError(errorMessage: String) {
		isRecording = false
		stopTicker()
		stopStorageChecker()
		if (android.os.Build.VERSION.SDK_INT >= 26) {
			audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
		} else {
			@Suppress("DEPRECATION")
			audioManager.abandonAudioFocus(audioFocusChangeListener)
		}
		_updateStatus(errorMessage)
		
		// Mark session as error in DB
		val currentSessionId = sessionId
		if (currentSessionId != null) {
			serviceScope.launch(Dispatchers.IO) {
				try {
					recordingSessionDao.observe(currentSessionId).first()?.let { existing ->
						recordingSessionDao.update(existing.copy(
							status = "error",
							isActive = false,
							endedAtEpochMs = System.currentTimeMillis()
						))
					}
				} catch (e: Throwable) {
					Log.w("RecordingService", "Failed to update session state", e)
				}
			}
		}
		
		startForeground(NOTIFICATION_ID, notificationHelper.buildPausedNotification(errorMessage))
		chunker?.stop()
		chunker = null
		stopSelf()
	}

	private fun updateForeground(status: String) {
		val notification: Notification = when (status) {
			"Recording" -> notificationHelper.buildRecordingNotification(status, elapsedSeconds)
			"Paused - Phone call", "Paused - Audio focus lost" -> notificationHelper.buildPausedNotification(status)
			else -> notificationHelper.buildRecordingNotification(status, elapsedSeconds)
		}
		if (startedForeground) {
			notificationHelper.notify(NOTIFICATION_ID, notification)
		} else {
			startForeground(NOTIFICATION_ID, notification)
			startedForeground = true
		}
	}

	private fun _updateStatus(newStatus: String) {
		_status.value = newStatus
	}

	override fun onDestroy() {
		// If recording was active, enqueue termination worker for process death recovery
		if (isRecording && sessionId != null) {
			try {
				val work = OneTimeWorkRequestBuilder<FinalizeRecordingWorker>()
					.setInputData(FinalizeRecordingWorker.input(sessionId!!))
					.build()
				WorkManager.getInstance(this).enqueue(work)
				Log.i("RecordingService", "Enqueued finalization worker for session ${sessionId}")
			} catch (e: Throwable) {
				Log.e("RecordingService", "Failed to enqueue finalization worker", e)
			}
		}
		
        if (this::telephonyManager.isInitialized) {
            telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE)
        }
		try {
			unregisterReceiver(deviceChangeReceiver)
		} catch (e: Exception) {
			Log.w("RecordingService", "Failed to unregister device change receiver", e)
		}
		
		// Stop Bluetooth SCO if active
		if (android.os.Build.VERSION.SDK_INT >= 31) {
			try {
				audioManager.stopBluetoothSco()
			} catch (e: Exception) {
				Log.w("RecordingService", "Failed to stop Bluetooth SCO", e)
			}
		}
		
		serviceScope.cancel()
		super.onDestroy()
	}
}


