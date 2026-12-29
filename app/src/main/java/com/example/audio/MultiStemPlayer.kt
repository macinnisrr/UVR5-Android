package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

data class MixerTrackState(
    val stemId: Long,
    val role: StemRole,
    val filePath: String,
    val peakDb: Float,
    val rmsDb: Float,
    val sizeBytes: Long,
    val waveformPeaks: List<Float>,
    val gain: Float = 1f,
    val isMuted: Boolean = false,
    val isSoloed: Boolean = false,
    val liveLevel: Float = 0f
)

data class MixerState(
    val jobId: Long? = null,
    val trackTitle: String = "",
    val modelName: String = "",
    val sampleRate: Int = 44100,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isLooping: Boolean = true,
    val compareOriginal: Boolean = false,
    val isLoading: Boolean = false,
    val hasOriginal: Boolean = false,
    val tracks: List<MixerTrackState> = emptyList()
)

private class LoadedPcm(val left: FloatArray, val right: FloatArray)

/**
 * Sample-accurate synchronized multi-stem AudioTrack player with real-time Mute/Solo/Gain,
 * A/B Original comparison, seamless seeking, looping, and live RMS VU metering.
 */
class MultiStemPlayer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null
    private var audioTrack: AudioTrack? = null

    private var originalPcm: LoadedPcm? = null
    private var stemPcms: List<LoadedPcm> = emptyList()
    private var totalFrames: Int = 0
    @Volatile private var playCursorFrame: Int = 0

    private val _state = MutableStateFlow(MixerState())
    val state: StateFlow<MixerState> = _state.asStateFlow()

    suspend fun loadSession(
        jobId: Long,
        title: String,
        modelName: String,
        sampleRate: Int,
        originalPath: String?,
        tracks: List<MixerTrackState>
    ) = withContext(Dispatchers.IO) {
        stopAndReleaseTrack()
        _state.value = MixerState(
            jobId = jobId,
            trackTitle = title,
            modelName = modelName,
            sampleRate = sampleRate,
            isLoading = true,
            tracks = tracks
        )

        val origLoaded = originalPath?.let { path ->
            val f = File(path)
            if (f.exists()) readWavQuick(f) else null
        }

        val loadedStems = tracks.map { t ->
            val f = File(t.filePath)
            if (f.exists()) readWavQuick(f) else LoadedPcm(FloatArray(0), FloatArray(0))
        }

        originalPcm = origLoaded
        stemPcms = loadedStems
        totalFrames = (loadedStems.maxOfOrNull { it.left.size } ?: origLoaded?.left?.size ?: 0)
        playCursorFrame = 0

        val durationMs = if (sampleRate > 0) (totalFrames * 1000L) / sampleRate else 0L
        _state.value = MixerState(
            jobId = jobId,
            trackTitle = title,
            modelName = modelName,
            sampleRate = sampleRate,
            durationMs = durationMs,
            positionMs = 0L,
            isPlaying = false,
            isLooping = true,
            compareOriginal = false,
            isLoading = false,
            hasOriginal = origLoaded != null,
            tracks = tracks
        )
    }

    fun togglePlayPause() {
        val current = _state.value
        if (current.tracks.isEmpty() || totalFrames <= 0 || current.isLoading) return
        if (current.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    fun play() {
        if (totalFrames <= 0 || _state.value.isPlaying) return
        if (playCursorFrame >= totalFrames - 128) playCursorFrame = 0
        _state.update { it.copy(isPlaying = true) }

        val sr = _state.value.sampleRate.coerceAtLeast(8000)
        val chunkFrames = 2048
        val minBuf = AudioTrack.getMinBufferSize(
            sr,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkFrames * 4)

        playbackJob = scope.launch {
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                    .also { it.play() }
            } catch (_: Exception) {
                _state.update { it.copy(isPlaying = false) }
                return@launch
            }
            audioTrack = track
            val outShort = ShortArray(chunkFrames * 2)

            try {
                while (isActive && _state.value.isPlaying) {
                    val snapshot = _state.value
                    val cursor = playCursorFrame
                    if (cursor >= totalFrames) {
                        if (snapshot.isLooping) {
                            playCursorFrame = 0
                            continue
                        } else {
                            _state.update {
                                it.copy(
                                    isPlaying = false,
                                    positionMs = it.durationMs,
                                    tracks = it.tracks.map { t -> t.copy(liveLevel = 0f) }
                                )
                            }
                            break
                        }
                    }

                    val framesToMix = chunkFrames.coerceAtMost(totalFrames - cursor)
                    val anySolo = snapshot.tracks.any { it.isSoloed }
                    val trackLevels = FloatArray(snapshot.tracks.size)

                    for (i in 0 until framesToMix) {
                        val fIdx = cursor + i
                        var mixL = 0f
                        var mixR = 0f

                        if (snapshot.compareOriginal && originalPcm != null) {
                            val o = originalPcm!!
                            if (fIdx < o.left.size) {
                                mixL = o.left[fIdx]
                                mixR = o.right[fIdx]
                            }
                        } else {
                            for (s in snapshot.tracks.indices) {
                                val t = snapshot.tracks[s]
                                val active = if (anySolo) t.isSoloed else !t.isMuted
                                val pcm = stemPcms.getOrNull(s) ?: continue
                                if (fIdx < pcm.left.size) {
                                    val sl = pcm.left[fIdx]
                                    val srSample = pcm.right[fIdx]
                                    val amp = 0.5f * (abs(sl) + abs(srSample))
                                    if (active) {
                                        val g = t.gain
                                        mixL += sl * g
                                        mixR += srSample * g
                                        trackLevels[s] += (amp * g) * (amp * g)
                                    }
                                }
                            }
                        }

                        outShort[i * 2] = (mixL.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                        outShort[i * 2 + 1] = (mixR.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                    }

                    track.write(outShort, 0, framesToMix * 2)
                    playCursorFrame = cursor + framesToMix
                    val posMs = (playCursorFrame * 1000L) / sr

                    _state.update { cur ->
                        cur.copy(
                            positionMs = posMs.coerceIn(0L, cur.durationMs),
                            tracks = cur.tracks.mapIndexed { idx, t ->
                                val rms = if (idx < trackLevels.size && !cur.compareOriginal) {
                                    (sqrt(trackLevels[idx] / framesToMix.coerceAtLeast(1)) * 1.8f).coerceIn(0f, 1f)
                                } else 0f
                                t.copy(liveLevel = rms)
                            }
                        )
                    }
                }
            } finally {
                try {
                    track.pause()
                    track.flush()
                    track.release()
                } catch (_: Exception) {}
                if (audioTrack === track) audioTrack = null
            }
        }
    }

    fun pause() {
        _state.update {
            it.copy(
                isPlaying = false,
                tracks = it.tracks.map { t -> t.copy(liveLevel = 0f) }
            )
        }
        playbackJob?.cancel()
        playbackJob = null
    }

    fun seekTo(positionMs: Long) {
        val sr = _state.value.sampleRate.coerceAtLeast(8000)
        val targetFrame = ((positionMs * sr) / 1000L).toInt().coerceIn(0, (totalFrames - 1).coerceAtLeast(0))
        playCursorFrame = targetFrame
        _state.update { it.copy(positionMs = positionMs.coerceIn(0L, it.durationMs)) }
    }

    fun skipBy(deltaMs: Long) {
        val target = (_state.value.positionMs + deltaMs).coerceIn(0L, _state.value.durationMs)
        seekTo(target)
    }

    fun toggleLoop() {
        _state.update { it.copy(isLooping = !it.isLooping) }
    }

    fun setCompareOriginal(compare: Boolean) {
        if (!_state.value.hasOriginal) return
        _state.update { it.copy(compareOriginal = compare) }
    }

    fun setTrackGain(stemId: Long, gain: Float) {
        _state.update { cur ->
            cur.copy(tracks = cur.tracks.map { if (it.stemId == stemId) it.copy(gain = gain.coerceIn(0f, 1.5f)) else it })
        }
    }

    fun toggleMute(stemId: Long) {
        _state.update { cur ->
            cur.copy(tracks = cur.tracks.map {
                if (it.stemId == stemId) it.copy(isMuted = !it.isMuted, isSoloed = if (!it.isMuted) false else it.isSoloed) else it
            })
        }
    }

    fun toggleSolo(stemId: Long) {
        _state.update { cur ->
            cur.copy(tracks = cur.tracks.map {
                if (it.stemId == stemId) it.copy(isSoloed = !it.isSoloed, isMuted = if (!it.isSoloed) false else it.isMuted) else it
            })
        }
    }

    fun resetMix() {
        _state.update { cur ->
            cur.copy(
                compareOriginal = false,
                tracks = cur.tracks.map { it.copy(gain = 1f, isMuted = false, isSoloed = false) }
            )
        }
    }

    fun clearIfMatches(jobId: Long) {
        if (_state.value.jobId == jobId) {
            stopAndReleaseTrack()
            originalPcm = null
            stemPcms = emptyList()
            totalFrames = 0
            _state.value = MixerState()
        }
    }

    fun stopAndReleaseTrack() {
        pause()
        try {
            audioTrack?.release()
        } catch (_: Exception) {}
        audioTrack = null
    }

    private fun readWavQuick(file: File): LoadedPcm {
        val bytes = FileInputStream(file).use { it.readBytes() }
        if (bytes.size < 44) return LoadedPcm(FloatArray(0), FloatArray(0))
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var channels = 2
        var bits = 16
        var dataOffset = 44
        var dataSize = (bytes.size - 44).coerceAtLeast(0)
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4)
            val sz = bb.getInt(pos + 4)
            val body = pos + 8
            if (id == "fmt " && body + 16 <= bytes.size) {
                channels = (bb.getShort(body + 2).toInt() and 0xFFFF).coerceAtLeast(1)
                bits = (bb.getShort(body + 14).toInt() and 0xFFFF).coerceAtLeast(8)
            } else if (id == "data") {
                dataOffset = body
                dataSize = sz.coerceAtMost(bytes.size - body)
                break
            }
            if (sz < 0) break
            pos = body + sz + (sz and 1)
        }
        val bps = bits / 8
        val frameBytes = bps * channels
        if (frameBytes <= 0) return LoadedPcm(FloatArray(0), FloatArray(0))
        val frames = dataSize / frameBytes
        val left = FloatArray(frames)
        val right = FloatArray(frames)
        var p = dataOffset
        for (i in 0 until frames) {
            left[i] = if (bits == 24) {
                (((bytes[p + 2].toInt() shl 16) or ((bytes[p + 1].toInt() and 0xFF) shl 8) or (bytes[p].toInt() and 0xFF)).toFloat() / 8388608f)
            } else {
                (((bytes[p + 1].toInt() shl 8) or (bytes[p].toInt() and 0xFF)).toFloat() / 32768f)
            }
            right[i] = if (channels >= 2) {
                if (bits == 24) {
                    (((bytes[p + 5].toInt() shl 16) or ((bytes[p + 4].toInt() and 0xFF) shl 8) or (bytes[p + 3].toInt() and 0xFF)).toFloat() / 8388608f)
                } else {
                    (((bytes[p + 3].toInt() shl 8) or (bytes[p + 2].toInt() and 0xFF)).toFloat() / 32768f)
                }
            } else left[i]
            p += frameBytes
        }
        return LoadedPcm(left, right)
    }
}
