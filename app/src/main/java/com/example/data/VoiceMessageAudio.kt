package com.example.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class VoiceRecordingResult(
    val audioBase64: String,
    val durationMs: Long,
    val waveform: List<Int>
)

data class VoicePlaybackState(
    val messageId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f
)

fun formatVoiceDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

fun defaultVoiceWaveform(seedKey: String, bars: Int = 28): List<Int> {
    val hash = seedKey.hashCode()
    return List(bars) { idx ->
        val raw = ((hash xor (idx * 7919)) and 0x7FFFFFFF) % 65
        22 + raw
    }
}

class VoiceMessageRecorder(private val context: Context) {

    companion object {
        const val MAX_DURATION_MS = 60_000L
        const val MIN_DURATION_MS = 600L
        const val MAX_BASE64_LENGTH = 255_000
    }

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun start(): Result<Unit> {
        cancel()
        return try {
            val file = File(context.cacheDir, "voice_rec_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context.applicationContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(20_000)
                setMaxDuration(MAX_DURATION_MS.toInt())
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = file
            startedAtMs = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            cancel()
            Result.failure(e)
        }
    }

    fun sampleNormalizedAmplitude(): Int {
        val raw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0).coerceIn(0, 32767)
        val normalized = sqrt(raw / 32767.0)
        return (14.0 + normalized * 86.0).roundToInt().coerceIn(14, 100)
    }

    suspend fun stopAndEncode(capturedBars: List<Int>): Result<VoiceRecordingResult> = withContext(Dispatchers.IO) {
        val activeRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)

        try {
            if (activeRecorder == null || file == null) {
                return@withContext Result.failure(IllegalStateException("No active voice recording"))
            }
            val stopSucceeded = runCatching { activeRecorder.stop() }.isSuccess
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }

            if (!stopSucceeded || !file.exists() || file.length() < 128L) {
                return@withContext Result.failure(IllegalStateException("Voice message too short"))
            }

            val measuredMs = runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull() ?: elapsedMs

            val finalDurationMs = measuredMs.coerceAtLeast(elapsedMs).coerceIn(0L, MAX_DURATION_MS)
            if (finalDurationMs < MIN_DURATION_MS) {
                return@withContext Result.failure(IllegalStateException("Voice message too short"))
            }

            val bytes = file.readBytes()
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (encoded.length > MAX_BASE64_LENGTH) {
                return@withContext Result.failure(IllegalStateException("Voice clip exceeded size limit"))
            }

            val waveform = downsampleWaveform(capturedBars, targetCount = 28)
            Result.success(
                VoiceRecordingResult(
                    audioBase64 = encoded,
                    durationMs = finalDurationMs,
                    waveform = waveform
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { activeRecorder?.release() }
            runCatching { file?.delete() }
        }
    }

    fun cancel() {
        val activeRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        runCatching { activeRecorder?.stop() }
        runCatching { activeRecorder?.reset() }
        runCatching { activeRecorder?.release() }
        runCatching { file?.delete() }
    }

    private fun downsampleWaveform(samples: List<Int>, targetCount: Int): List<Int> {
        if (samples.isEmpty()) return List(targetCount) { 28 }
        if (samples.size <= targetCount) {
            return List(targetCount) { i ->
                val srcIdx = ((i.toFloat() / targetCount.coerceAtLeast(1)) * samples.size).toInt()
                    .coerceIn(0, samples.lastIndex)
                samples[srcIdx].coerceIn(14, 100)
            }
        }
        val bucketSize = samples.size.toFloat() / targetCount
        return List(targetCount) { i ->
            val start = (i * bucketSize).toInt().coerceIn(0, samples.lastIndex)
            val end = (((i + 1) * bucketSize).toInt()).coerceIn(start + 1, samples.size)
            var peak = 14
            for (idx in start until end) {
                if (samples[idx] > peak) peak = samples[idx]
            }
            peak.coerceIn(14, 100)
        }
    }
}

class VoiceMessagePlayer(private val context: Context) {

    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    private var player: MediaPlayer? = null

    suspend fun togglePlayPause(
        messageId: String,
        audioBase64: String,
        fallbackDurationMs: Long
    ): Result<Unit> {
        val current = _state.value
        val activePlayer = player
        if (current.messageId == messageId && activePlayer != null) {
            return try {
                if (activePlayer.isPlaying) {
                    activePlayer.pause()
                    _state.value = current.copy(
                        isPlaying = false,
                        positionMs = activePlayer.currentPosition.toLong().coerceAtLeast(0L)
                    )
                } else {
                    activePlayer.start()
                    applySpeedIfPlaying(activePlayer, current.playbackSpeed)
                    _state.value = current.copy(isPlaying = true)
                }
                Result.success(Unit)
            } catch (e: Exception) {
                stop()
                Result.failure(e)
            }
        }

        stop()
        return try {
            val cachedFile = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "voice_cache").apply { mkdirs() }
                val target = File(dir, "${messageId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.m4a")
                if (!target.exists() || target.length() == 0L) {
                    val decoded = Base64.decode(audioBase64, Base64.DEFAULT)
                    FileOutputStream(target).use { it.write(decoded) }
                }
                target
            }

            val mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(cachedFile.absolutePath)
                prepare()
                setOnCompletionListener {
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        positionMs = 0L
                    )
                    runCatching { seekTo(0) }
                }
            }
            player = mediaPlayer
            val actualDuration = mediaPlayer.duration.toLong().takeIf { it > 0L } ?: fallbackDurationMs
            mediaPlayer.start()
            applySpeedIfPlaying(mediaPlayer, current.playbackSpeed)
            _state.value = VoicePlaybackState(
                messageId = messageId,
                isPlaying = true,
                positionMs = 0L,
                durationMs = actualDuration,
                playbackSpeed = current.playbackSpeed
            )
            Result.success(Unit)
        } catch (e: Exception) {
            stop()
            Result.failure(e)
        }
    }

    fun refreshProgress() {
        val activePlayer = player ?: return
        val current = _state.value
        if (!current.isPlaying) return
        runCatching {
            if (activePlayer.isPlaying) {
                _state.value = current.copy(
                    positionMs = activePlayer.currentPosition.toLong().coerceAtLeast(0L),
                    durationMs = activePlayer.duration.toLong().takeIf { it > 0L } ?: current.durationMs
                )
            }
        }
    }

    fun seekToFraction(messageId: String, fraction: Float) {
        val current = _state.value
        val activePlayer = player ?: return
        if (current.messageId != messageId || current.durationMs <= 0L) return
        val targetMs = (current.durationMs * fraction.coerceIn(0f, 1f)).toInt()
        runCatching {
            activePlayer.seekTo(targetMs)
            _state.value = current.copy(positionMs = targetMs.toLong())
        }
    }

    fun cyclePlaybackSpeed() {
        val current = _state.value
        val nextSpeed = when (current.playbackSpeed) {
            1f -> 1.5f
            1.5f -> 2f
            else -> 1f
        }
        _state.value = current.copy(playbackSpeed = nextSpeed)
        val activePlayer = player
        if (activePlayer != null && current.isPlaying) {
            applySpeedIfPlaying(activePlayer, nextSpeed)
        }
    }

    private fun applySpeedIfPlaying(mediaPlayer: MediaPlayer, speed: Float) {
        runCatching {
            if (mediaPlayer.isPlaying) {
                mediaPlayer.playbackParams = mediaPlayer.playbackParams.setSpeed(speed)
            }
        }
    }

    fun stop() {
        val activePlayer = player
        player = null
        runCatching {
            if (activePlayer?.isPlaying == true) activePlayer.stop()
        }
        runCatching { activePlayer?.reset() }
        runCatching { activePlayer?.release() }
        _state.value = VoicePlaybackState(playbackSpeed = _state.value.playbackSpeed)
    }
}
