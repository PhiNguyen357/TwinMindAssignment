package com.example.twinmindassignment.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.MultiplePermissionsState
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.example.twinmindassignment.recording.RecordingService
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween

import androidx.compose.material3.ExperimentalMaterial3Api

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecordingScreen(
	onBack: () -> Unit,
	onOpenSummary: (Long?) -> Unit,
	viewModel: RecordingViewModel = hiltViewModel()
) {
	val context = LocalContext.current
	val isRecording = remember { mutableStateOf(false) }
	
	// Collect transcript and chunks from ViewModel
	val transcript by viewModel.transcript.collectAsState()
	val chunks by viewModel.chunks.collectAsState()
	val currentSessionId by viewModel.currentSessionId.collectAsState()
    val elapsed by viewModel.elapsedSeconds.collectAsState()

	val permissions = buildList {
		add(Manifest.permission.RECORD_AUDIO)
		if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
	}
	val permissionState: MultiplePermissionsState = rememberMultiplePermissionsState(permissions)

	LaunchedEffect(Unit) {
		permissionState.launchMultiplePermissionRequest()
	}

    Column(
		modifier = Modifier
			.fillMaxSize()
			.padding(16.dp)
			.verticalScroll(rememberScrollState()),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
        // Top bar
        TopAppBar(title = { Text("Recording") }, navigationIcon = {
            Button(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
        })

        // Centered timer & waveform
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
        ) {
			// Big timer display
			val minutes = (elapsed / 60).toInt()
			val seconds = (elapsed % 60).toInt()
			Text(
				String.format("%02d:%02d", minutes, seconds),
				fontSize = 48.sp,
				fontWeight = FontWeight.Bold
			)
            // Status text
            Text(
                if (isRecording.value) "Recording" else "Stopped",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )

            // Simple animated waveform bars (visual only)
            Spacer(Modifier.height(16.dp))
            Waveform(isActive = isRecording.value)
		}

        // Floating Action Button for Record/Stop
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FloatingActionButton(
                onClick = {
                    if (!isRecording.value) {
                        if (permissionState.allPermissionsGranted) {
                            viewModel.startSessionAndService(context) { isRecording.value = true }
                        } else {
                            permissionState.launchMultiplePermissionRequest()
                        }
                    } else {
                        stopService(context)
                        isRecording.value = false
                        viewModel.stopRecording(context)
                    }
                },
                modifier = Modifier.size(72.dp),
                containerColor = if (isRecording.value) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            ) {
                Icon(
                    imageVector = if (isRecording.value) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = if (isRecording.value) "Stop" else "Record",
                    tint = Color.White
                )
            }
        }

        // Optional: quick link to summary
        Button(
            onClick = { onOpenSummary(currentSessionId) },
            modifier = Modifier
                .padding(vertical = 8.dp)
                .align(Alignment.CenterHorizontally),
            enabled = currentSessionId != null
        ) {
            Text("Go to Summary ${if (currentSessionId != null) "(Session $currentSessionId)" else ""}")
        }
	}
}

@Composable
private fun Waveform(isActive: Boolean) {
    val bars = 12
    val transition = rememberInfiniteTransition(label = "wave")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(bars) { index ->
            val duration = 800 + (index * 50)
            val height by transition.animateFloat(
                initialValue = 6f,
                targetValue = if (isActive) 36f else 8f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar$index"
            )
            Spacer(
                modifier = Modifier
                    .size(width = 6.dp, height = height.dp)
                    .background(MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.small)
            )
        }
    }
}

fun startForegroundRecording(context: Context, sessionId: Long) {
	val intent = Intent(context, RecordingService::class.java).apply {
		action = RecordingService.ACTION_START
		putExtra(RecordingService.EXTRA_SESSION_ID, sessionId)
	}
	if (Build.VERSION.SDK_INT >= 26) {
		context.startForegroundService(intent)
	} else {
		context.startService(intent)
	}
}

fun stopService(context: Context) {
	val intent = Intent(context, RecordingService::class.java).apply { action = RecordingService.ACTION_STOP }
	context.startService(intent)
}


