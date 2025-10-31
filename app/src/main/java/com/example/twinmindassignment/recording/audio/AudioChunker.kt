package com.example.twinmindassignment.recording.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

class AudioChunker(
	private val outputDir: File,
	private val onChunkReady: (file: File, chunkIndex: Int, startMs: Long, endMs: Long, silenceScore: Float) -> Unit
) {

	// Audio config
	private val sampleRateHz = 16000
	private val channelConfig = AudioFormat.CHANNEL_IN_MONO
	private val audioFormat = AudioFormat.ENCODING_PCM_16BIT

	// Chunking config
	private val chunkDurationMs = 30_000L
	private val overlapMs = 2_000L

	private var record: AudioRecord? = null
	private var scope: CoroutineScope? = null
	private var job: Job? = null

	private var chunkIndex = 0
	private var sessionStartMs = 0L
	private var currentChunkStartMs = 0L
	private var currentChunkBytes = 0L
	private var overlapBytes: Int = 0

	private var wavCurrentFile: File? = null
	private var wavCurrentStream: FileOutputStream? = null

	fun start() {
		stop()
		outputDir.mkdirs()
		sessionStartMs = System.currentTimeMillis()

		val minBufferSize = AudioRecord.getMinBufferSize(sampleRateHz, channelConfig, audioFormat)
		val bufferSize = maxOf(minBufferSize, 4096)
		record = AudioRecord(
			MediaRecorder.AudioSource.MIC,
			sampleRateHz,
			channelConfig,
			audioFormat,
			bufferSize
		)
		// Calculate bytes per millisecond: 16kHz * 2 bytes (16-bit) / 1000ms = 32 bytes/ms
		val bytesPerMs = (sampleRateHz * 2 /*16-bit mono*/ / 1000.0).toInt()
		// Overlap: 2000ms * 32 bytes/ms = 64000 bytes (2 seconds of audio)
		overlapBytes = (overlapMs * bytesPerMs).toInt()

		record?.startRecording()
		scope = CoroutineScope(Dispatchers.IO)
		openNewChunk()
		job = scope?.launch {
			val buf = ByteArray(bufferSize)
			val overlapBuffer = CircularByteArray(overlapBytes)
			while (isActive) {
				val read = record?.read(buf, 0, buf.size) ?: break
				if (read > 0) {
					wavCurrentStream?.write(buf, 0, read)
					overlapBuffer.add(buf, read)
					currentChunkBytes += read
					val elapsedMsForChunk = bytesToMs(currentChunkBytes)
					if (elapsedMsForChunk >= chunkDurationMs) {
						finalizeCurrentChunk(silenceScore = computeSilenceScore(File(wavCurrentFile!!.path)))
						openNewChunk(prefill = overlapBuffer.snapshot())
					}
				}
			}
		}
	}

	fun pause() {
		record?.stop()
	}

	fun resume() {
		record?.startRecording()
	}

	fun stop() {
		job?.cancel()
		job = null
		scope?.cancel()
		scope = null
		record?.stop()
		record?.release()
		record = null
		if (wavCurrentFile != null) {
			finalizeCurrentChunk(silenceScore = computeSilenceScore(File(wavCurrentFile!!.path)))
		}
	}

	private fun openNewChunk(prefill: ByteArray? = null) {
		chunkIndex += 1
		currentChunkBytes = 0
		currentChunkStartMs = System.currentTimeMillis() - sessionStartMs
		wavCurrentFile = File(outputDir, "chunk_${chunkIndex}.wav")
		wavCurrentStream = FileOutputStream(wavCurrentFile!!)
		writeWavHeader(wavCurrentStream!!, sampleRateHz, 1, 16, 0)
		prefill?.let {
			wavCurrentStream?.write(it)
			currentChunkBytes += it.size
		}
	}

	private fun finalizeCurrentChunk(silenceScore: Float) {
		val stream = wavCurrentStream ?: return
		val file = wavCurrentFile ?: return
		val totalPcmBytes = (file.length() - 44).toInt().coerceAtLeast(0)
		stream.flush()
		stream.channel.position(0)
		writeWavHeader(stream, sampleRateHz, 1, 16, totalPcmBytes)
		stream.flush()
		stream.close()
		wavCurrentStream = null
		val endMs = currentChunkStartMs + bytesToMs(totalPcmBytes.toLong())
		Log.i("AudioChunker", "Chunk #$chunkIndex ready: ${file.absolutePath} start=${currentChunkStartMs}ms end=${endMs}ms silence=${String.format("%.3f", silenceScore)}")
		onChunkReady(file, chunkIndex, currentChunkStartMs, endMs, silenceScore)
		wavCurrentFile = null
	}

	private fun bytesToMs(bytes: Long): Long {
		val bytesPerMs = (sampleRateHz * 2 /*16-bit mono*/ / 1000.0)
		return (bytes / bytesPerMs).toLong()
	}

	private fun computeSilenceScore(file: File): Float {
		return try {
			file.inputStream().use { input ->
				if (file.length() <= 44) return 0f
				input.skip(44) // skip WAV header
				val buf = ByteArray(4096)
				var sumSquares = 0.0
				var count = 0
				while (true) {
					val r = input.read(buf)
					if (r <= 0) break
					val bb = ByteBuffer.wrap(buf, 0, r).order(ByteOrder.LITTLE_ENDIAN)
					while (bb.remaining() >= 2) {
						val s = bb.short
						sumSquares += (s.toDouble() / Short.MAX_VALUE)
						count += 1
					}
				}
				if (count == 0) return 0f
				val rms = sqrt(abs(sumSquares) / count)
				return rms.coerceIn(0.0, 1.0).toFloat()
			}
		} catch (_: Throwable) {
			0f
		}
	}

	private fun writeWavHeader(stream: FileOutputStream, sampleRate: Int, channels: Int, bitsPerSample: Int, dataSize: Int) {
		val byteRate = sampleRate * channels * bitsPerSample / 8
		val blockAlign = channels * bitsPerSample / 8
		val totalDataLen = dataSize + 36
		val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
		header.put("RIFF".toByteArray())
		header.putInt(totalDataLen)
		header.put("WAVE".toByteArray())
		header.put("fmt ".toByteArray())
		header.putInt(16) // PCM
		header.putShort(1) // audio format
		header.putShort(channels.toShort())
		header.putInt(sampleRate)
		header.putInt(byteRate)
		header.putShort(blockAlign.toShort())
		header.putShort(bitsPerSample.toShort())
		header.put("data".toByteArray())
		header.putInt(dataSize)
		stream.write(header.array())
	}

	private class CircularByteArray(private val capacity: Int) {
		private val buf = ByteArray(capacity.coerceAtLeast(0))
		private var size = 0
		private var writePos = 0
		fun add(src: ByteArray, length: Int) {
			var remaining = length
			var offset = 0
			while (remaining > 0 && capacity > 0) {
				val space = capacity - writePos
				val toCopy = minOf(space, remaining)
				System.arraycopy(src, offset, buf, writePos, toCopy)
				writePos = (writePos + toCopy) % capacity
				offset += toCopy
				remaining -= toCopy
				size = minOf(capacity, size + toCopy)
			}
		}
		fun snapshot(): ByteArray {
			if (capacity == 0 || size == 0) return ByteArray(0)
			val out = ByteArray(size)
			val start = (writePos - size + capacity) % capacity
			val firstLen = minOf(size, capacity - start)
			System.arraycopy(buf, start, out, 0, firstLen)
			if (size > firstLen) {
				System.arraycopy(buf, 0, out, firstLen, size - firstLen)
			}
			return out
		}
	}
}


