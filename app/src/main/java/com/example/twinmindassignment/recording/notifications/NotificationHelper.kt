package com.example.twinmindassignment.recording.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.twinmindassignment.MainActivity
import com.example.twinmindassignment.R
import com.example.twinmindassignment.recording.RecordingService

class NotificationHelper(private val context: Context) {

	companion object {
		private const val CHANNEL_ID_RECORDING = "recording_channel"
	}

	private val notificationManager = ContextCompat.getSystemService(context, NotificationManager::class.java)!!

	fun ensureChannels() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			val channel = NotificationChannel(
				CHANNEL_ID_RECORDING,
				context.getString(R.string.notification_channel_recording),
				NotificationManager.IMPORTANCE_LOW
			)
			notificationManager.createNotificationChannel(channel)
		}
	}

    fun buildRecordingNotification(status: String, elapsedSeconds: Long): Notification {
        return baseBuilder(status)
            .setContentTitle(formattedTimer(elapsedSeconds))
            .setUsesChronometer(true)
            .setWhen(System.currentTimeMillis() - elapsedSeconds * 1000L)
            .setOnlyAlertOnce(true)
            .addAction(actionPause())
            .addAction(actionStop())
            .build()
    }

	fun buildPausedNotification(reason: String): Notification {
		return baseBuilder(reason)
			.setContentTitle(reason)
			.addAction(actionResume())
			.addAction(actionStop())
			.build()
	}

    private fun baseBuilder(status: String): NotificationCompat.Builder {
		val openIntent = Intent(context, MainActivity::class.java)
		val contentIntent = PendingIntent.getActivity(
			context,
			0,
			openIntent,
			PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
		)
		return NotificationCompat.Builder(context, CHANNEL_ID_RECORDING)
			.setSmallIcon(R.drawable.ic_launcher_foreground)
			.setContentText(status)
			.setContentIntent(contentIntent)
			.setOngoing(true)
			.setSilent(true)
	}

    fun notify(id: Int, notification: Notification) {
        notificationManager.notify(id, notification)
    }

	private fun actionPause(): NotificationCompat.Action {
		val intent = Intent(context, RecordingService::class.java).apply { action = RecordingService.ACTION_PAUSE }
		val pi = PendingIntent.getService(context, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
		return NotificationCompat.Action(0, context.getString(R.string.action_pause), pi)
	}

	private fun actionResume(): NotificationCompat.Action {
		val intent = Intent(context, RecordingService::class.java).apply { action = RecordingService.ACTION_RESUME }
		val pi = PendingIntent.getService(context, 2, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
		return NotificationCompat.Action(0, context.getString(R.string.action_resume), pi)
	}

	private fun actionStop(): NotificationCompat.Action {
		val intent = Intent(context, RecordingService::class.java).apply { action = RecordingService.ACTION_STOP }
		val pi = PendingIntent.getService(context, 3, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
		return NotificationCompat.Action(0, context.getString(R.string.action_stop), pi)
	}

	private fun formattedTimer(elapsedSeconds: Long): String {
		val minutes = elapsedSeconds / 60
		val seconds = elapsedSeconds % 60
		return String.format("%02d:%02d", minutes, seconds)
	}
}


