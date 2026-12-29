package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class DecodedAudio(
    val left: FloatArray,
    val right: FloatArray,
    val sampleRate: Int,
    val originalChannels: Int
) {
    val frameCount: Int get() = left.size
    val durationMs: Long get() = if (sampleRate > 0) (left.size * 1000L) / sampleRate else 0L
}

object AudioCodecIO {

    private const val MAX_DECODE_FRAMES = 48_000 * 180 // Cap at ~3 min for safe on-device heap

    suspend fun queryMetadata(context: Context, uri: Uri): AudioMetadata = withContext(Dispatchers.IO) {
        var displayName = "audio_track.wav"
        var sizeBytes = 0L
        val mimeType = context.contentResolver.getType(uri) ?: "audio/*"

        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) cursor.getString(nameIdx)?.let { displayName = it }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        } else {
            val file = File(uri.path ?: "")
            if (file.exists()) {
                displayName = file.name
                sizeBytes = file.length()
            }
        }

        var durationMs = 0L
        var sampleRate = 44100
        var channels = 2

        try {
            val extractor = MediaExtractor()
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        durationMs = format.getLong(MediaFormat.KEY_DURATION) / 1000L
                    }
                    if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    break
                }
            }
            extractor.release()
        } catch (_: Exception) {
            // Fallback for raw WAV files if MediaExtractor rejects header variant
            if (uri.scheme == "file") {
                val f = File(uri.path ?: "")
                if (f.exists()) {
                    readWavHeaderInfo(f)?.let { info ->
                        durationMs = info.first
                        sampleRate = info.second
                        channels = info.third
                    }
                }
            }
        }

        // Fast preview waveform
        val preview = try {
            val decoded = decodeQuickPreview(context, uri, 96)
            decoded
        } catch (_: Exception) {
            List(96) { i -> (0.25f + 0.55f * abs(sin(i * 0.27f))).coerceIn(0.08f, 0.95f) }
        }

        AudioMetadata(
            uriString = uri.toString(),
            displayName = displayName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            durationMs = durationMs.coerceAtLeast(1000L),
            sampleRate = sampleRate,
            channels = channels.coerceAtLeast(1),
            previewWaveform = preview,
            isSynthesizedTestMix = false
        )
    }

    private fun readWavHeaderInfo(file: File): Triple<Long, Int, Int>? {
        return try {
            FileInputStream(file).use { input ->
                val header = ByteArray(44)
                if (input.read(header) < 44) return null
                val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                val riff = String(header, 0, 4)
                val wave = String(header, 8, 4)
                if (riff != "RIFF" || wave != "WAVE") return null
                val channels = bb.getShort(22).toInt()
                val sampleRate = bb.getInt(24)
                val bitsPerSample = bb.getShort(34).toInt().coerceAtLeast(8)
                val byteRate = sampleRate * channels * (bitsPerSample / 8)
                val dataSize = file.length() - 44L
                val durationMs = if (byteRate > 0) (dataSize * 1000L) / byteRate else 0L
                Triple(durationMs, sampleRate, channels)
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun decodeQuickPreview(context: Context, uri: Uri, buckets: Int): List<Float> {
        val stream = context.contentResolver.openInputStream(uri) ?: return List(buckets) { 0.2f }
        stream.use { input ->
            val buf = ByteArray(64 * 1024)
            val peaks = FloatArray(buckets)
            var totalRead = 0L
            val allSamples = mutableListOf<Int>()
            while (totalRead < 512 * 1024) {
                val r = input.read(buf)
                if (r <= 0) break
                totalRead += r
                var i = 0
                while (i + 1 < r) {
                    val sample = ((buf[i + 1].toInt() shl 8) or (buf[i].toInt() and 0xFF))
                    allSamples.add(abs(sample))
                    i += 16
                }
            }
            if (allSamples.isEmpty()) return List(buckets) { 0.25f }
            val step = (allSamples.size.toFloat() / buckets).coerceAtLeast(1f)
            var maxVal = 1f
            for (b in 0 until buckets) {
                val s = (b * step).toInt().coerceIn(0, allSamples.lastIndex)
                val e = ((b + 1) * step).toInt().coerceIn(s + 1, allSamples.size)
                var m = 0f
                for (k in s until e) {
                    if (allSamples[k] > m) m = allSamples[k].toFloat()
                }
                peaks[b] = m
                if (m > maxVal) maxVal = m
            }
            return peaks.map { (it / maxVal).coerceIn(0.08f, 1f) }
        }
    }

    /**
     * Decodes a local URI (WAV fast path, or any Android-supported compressed format via MediaCodec)
     * into normalized stereo FloatArray PCM [-1f..1f].
     */
    suspend fun decodeToStereoPcm(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit
    ): DecodedAudio = withContext(Dispatchers.IO) {
        // Fast direct WAV path for lossless accuracy & speed
        if (uri.scheme == "file") {
            val f = File(uri.path ?: "")
            if (f.exists() && f.extension.equals("wav", ignoreCase = true)) {
                readWavPcm(f, onProgress)?.let { return@withContext it }
            }
        } else {
            val mime = context.contentResolver.getType(uri).orEmpty()
            if (mime.contains("wav", ignoreCase = true) || uri.toString().endsWith(".wav", ignoreCase = true)) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    readWavStreamPcm(stream, onProgress)?.let { return@withContext it }
                }
            }
        }

        // General MediaExtractor + MediaCodec PCM decoder (MP3, M4A, AAC, FLAC, OGG, etc.)
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        require(trackIndex >= 0 && format != null) { "No supported audio track found in file." }
        extractor.selectTrack(trackIndex)

        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
            format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
        } else {
            1L
        }
        var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        } else {
            44100
        }
        var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
        } else {
            2
        }

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val bufferInfo = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        var leftChunks = FloatArray(1024 * 64)
        var rightChunks = FloatArray(1024 * 64)
        var framesWritten = 0

        fun ensureCapacity(needed: Int) {
            if (needed <= leftChunks.size) return
            val newSize = max(leftChunks.size * 2, needed)
            leftChunks = leftChunks.copyOf(newSize)
            rightChunks = rightChunks.copyOf(newSize)
        }

        try {
            while (!outputDone && framesWritten < MAX_DECODE_FRAMES) {
                coroutineContext.ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                                onProgress((pts.toFloat() / durationUs).coerceIn(0f, 0.95f))
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val sampleCount = shortBuf.remaining()
                            val newFrames = sampleCount / channels
                            val cappedFrames = newFrames.coerceAtMost(MAX_DECODE_FRAMES - framesWritten)
                            ensureCapacity(framesWritten + cappedFrames)
                            for (f in 0 until cappedFrames) {
                                val l = shortBuf.get(f * channels) / 32768f
                                val r = if (channels >= 2) shortBuf.get(f * channels + 1) / 32768f else l
                                leftChunks[framesWritten + f] = l
                                rightChunks[framesWritten + f] = r
                            }
                            framesWritten += cappedFrames
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            try { codec.stop() } catch (_: Exception) {}
            try { codec.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }

        require(framesWritten > 0) { "Decoded audio contains no PCM samples." }
        onProgress(1f)
        DecodedAudio(
            left = leftChunks.copyOf(framesWritten),
            right = rightChunks.copyOf(framesWritten),
            sampleRate = sampleRate,
            originalChannels = channels
        )
    }

    private fun readWavPcm(file: File, onProgress: (Float) -> Unit): DecodedAudio? {
        FileInputStream(file).use { stream ->
            return readWavStreamPcm(stream, onProgress)
        }
    }

    private fun readWavStreamPcm(input: InputStream, onProgress: (Float) -> Unit): DecodedAudio? {
        return try {
            val all = input.readBytes()
            if (all.size < 44) return null
            val bb = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN)
            if (String(all, 0, 4) != "RIFF" || String(all, 8, 4) != "WAVE") return null

            var pos = 12
            var audioFormat = 1
            var channels = 2
            var sampleRate = 44100
            var bitsPerSample = 16
            var dataOffset = -1
            var dataSize = 0

            while (pos + 8 <= all.size) {
                val chunkId = String(all, pos, 4)
                val chunkSize = bb.getInt(pos + 4)
                if (chunkSize < 0) break
                val bodyStart = pos + 8
                when (chunkId) {
                    "fmt " -> {
                        if (bodyStart + 16 <= all.size) {
                            audioFormat = bb.getShort(bodyStart).toInt() and 0xFFFF
                            channels = (bb.getShort(bodyStart + 2).toInt() and 0xFFFF).coerceAtLeast(1)
                            sampleRate = bb.getInt(bodyStart + 4).coerceAtLeast(8000)
                            bitsPerSample = (bb.getShort(bodyStart + 14).toInt() and 0xFFFF).coerceAtLeast(8)
                        }
                    }
                    "data" -> {
                        dataOffset = bodyStart
                        dataSize = chunkSize.coerceAtMost(all.size - bodyStart)
                        break
                    }
                }
                pos = bodyStart + chunkSize + (chunkSize and 1)
            }

            if (dataOffset < 0 || dataSize <= 0) return null
            val bytesPerSample = bitsPerSample / 8
            val frameSize = bytesPerSample * channels
            if (frameSize <= 0) return null
            // Only fast-path PCM (1) or IEEE float (3)
            if (audioFormat != 1 && audioFormat != 3) return null

            val totalFrames = (dataSize / frameSize).coerceAtMost(MAX_DECODE_FRAMES)
            val left = FloatArray(totalFrames)
            val right = FloatArray(totalFrames)
            var p = dataOffset

            for (i in 0 until totalFrames) {
                left[i] = readPcmSample(all, p, bitsPerSample, audioFormat)
                right[i] = if (channels >= 2) {
                    readPcmSample(all, p + bytesPerSample, bitsPerSample, audioFormat)
                } else {
                    left[i]
                }
                p += frameSize
                if (i % 65536 == 0) {
                    onProgress((i.toFloat() / totalFrames).coerceIn(0f, 0.99f))
                }
            }
            onProgress(1f)
            DecodedAudio(left, right, sampleRate, channels)
        } catch (_: Exception) {
            null
        }
    }

    private fun readPcmSample(data: ByteArray, offset: Int, bits: Int, format: Int): Float {
        return when {
            format == 3 && bits == 32 -> {
                ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).float.coerceIn(-1f, 1f)
            }
            bits == 16 -> {
                val lo = data[offset].toInt() and 0xFF
                val hi = data[offset + 1].toInt()
                ((hi shl 8) or lo).toFloat() / 32768f
            }
            bits == 24 -> {
                val b0 = data[offset].toInt() and 0xFF
                val b1 = data[offset + 1].toInt() and 0xFF
                val b2 = data[offset + 2].toInt()
                val v = (b2 shl 16) or (b1 shl 8) or b0
                v.toFloat() / 8388608f
            }
            bits == 8 -> {
                ((data[offset].toInt() and 0xFF) - 128) / 128f
            }
            else -> {
                val lo = data[offset].toInt() and 0xFF
                val hi = data[offset + 1].toInt()
                ((hi shl 8) or lo).toFloat() / 32768f
            }
        }
    }

    fun writeWavFile(
        outputFile: File,
        left: FloatArray,
        right: FloatArray,
        sampleRate: Int,
        format: OutputFormat
    ): Long {
        outputFile.parentFile?.mkdirs()
        val numFrames = left.size.coerceAtMost(right.size)
        val channels = 2
        val bytesPerSample = format.bitDepth / 8
        val dataBytes = numFrames.toLong() * channels * bytesPerSample
        val totalRiffSize = (36L + dataBytes).toInt()
        val byteRate = sampleRate * channels * bytesPerSample
        val blockAlign = channels * bytesPerSample

        BufferedOutputStream(FileOutputStream(outputFile), 64 * 1024).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(totalRiffSize)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16) // PCM fmt chunk size
            header.putShort(1) // PCM format
            header.putShort(channels.toShort())
            header.putInt(sampleRate)
            header.putInt(byteRate)
            header.putShort(blockAlign.toShort())
            header.putShort(format.bitDepth.toShort())
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(dataBytes.toInt())
            out.write(header.array())

            if (format.bitDepth == 24) {
                val row = ByteArray(6)
                for (i in 0 until numFrames) {
                    val l = (left[i].coerceIn(-1f, 1f) * 8388607f).toInt()
                    val r = (right[i].coerceIn(-1f, 1f) * 8388607f).toInt()
                    row[0] = (l and 0xFF).toByte()
                    row[1] = ((l shr 8) and 0xFF).toByte()
                    row[2] = ((l shr 16) and 0xFF).toByte()
                    row[3] = (r and 0xFF).toByte()
                    row[4] = ((r shr 8) and 0xFF).toByte()
                    row[5] = ((r shr 16) and 0xFF).toByte()
                    out.write(row)
                }
            } else {
                val row = ByteArray(4)
                for (i in 0 until numFrames) {
                    val l = (left[i].coerceIn(-1f, 1f) * 32767f).toInt()
                    val r = (right[i].coerceIn(-1f, 1f) * 32767f).toInt()
                    row[0] = (l and 0xFF).toByte()
                    row[1] = ((l shr 8) and 0xFF).toByte()
                    row[2] = (r and 0xFF).toByte()
                    row[3] = ((r shr 8) and 0xFF).toByte()
                    out.write(row)
                }
            }
        }
        return outputFile.length()
    }

    fun computeWaveformPeaks(left: FloatArray, right: FloatArray, buckets: Int = 120): List<Float> {
        if (left.isEmpty() || buckets <= 0) return emptyList()
        val peaks = MutableList(buckets) { 0f }
        val step = left.size.toFloat() / buckets
        var maxPeak = 0.001f
        for (b in 0 until buckets) {
            val s = (b * step).toInt().coerceIn(0, left.lastIndex)
            val e = ((b + 1) * step).toInt().coerceIn(s + 1, left.size)
            var m = 0f
            val stride = max(1, (e - s) / 128)
            var k = s
            while (k < e) {
                val v = 0.5f * (abs(left[k]) + abs(right[k]))
                if (v > m) m = v
                k += stride
            }
            peaks[b] = m
            if (m > maxPeak) maxPeak = m
        }
        return peaks.map { (it / maxPeak).coerceIn(0.03f, 1f) }
    }

    fun computePeakAndRmsDb(left: FloatArray, right: FloatArray): Pair<Float, Float> {
        if (left.isEmpty()) return -96f to -96f
        var peak = 0f
        var sumSq = 0.0
        val stride = max(1, left.size / 150_000)
        var count = 0
        var i = 0
        while (i < left.size) {
            val l = left[i]
            val r = right[i]
            val al = abs(l)
            val ar = abs(r)
            if (al > peak) peak = al
            if (ar > peak) peak = ar
            sumSq += 0.5 * (l * l + r * r)
            count++
            i += stride
        }
        val rms = sqrt(sumSq / count.coerceAtLeast(1)).toFloat()
        val peakDb = if (peak > 1e-5f) (20.0 * kotlin.math.log10(peak.toDouble())).toFloat() else -96f
        val rmsDb = if (rms > 1e-5f) (20.0 * kotlin.math.log10(rms.toDouble())).toFloat() else -96f
        return peakDb to rmsDb
    }

    /**
     * Synthesizes a real 8-second stereo musical test mix WAV file containing:
     * - Center-panned formant-rich vocal melody (330-660 Hz)
     * - Wide stereo synth pad chords (detuned L/R)
     * - Centered sub-bass groove (55-110 Hz)
     * - Crisp percussive kick & hi-hat transients
     * Ideal for testing every UVR5 separation profile immediately on-device.
     */
    suspend fun synthesizeTestMix(context: Context): AudioMetadata = withContext(Dispatchers.IO) {
        val sampleRate = 44100
        val durationSec = 8
        val frames = sampleRate * durationSec
        val left = FloatArray(frames)
        val right = FloatArray(frames)

        val leadNotes = doubleArrayOf(329.63, 392.00, 440.00, 523.25, 493.88, 440.00, 392.00, 329.63)
        val bassNotes = doubleArrayOf(82.41, 82.41, 98.00, 65.41, 73.42, 73.42, 98.00, 82.41)

        var leadPhase = 0.0
        var bassPhase = 0.0
        var padPhaseL1 = 0.0
        var padPhaseR1 = 0.0
        var padPhaseL2 = 0.0
        var padPhaseR2 = 0.0
        var rng = 133742

        for (i in 0 until frames) {
            val t = i.toDouble() / sampleRate
            val beatPos = (t * 2.0) // 120 BPM
            val beatIdx = beatPos.toInt()
            val beatFrac = beatPos - beatIdx

            // 1. Centered vocal-like formant melody (strictly mono center for realistic M/S)
            val noteIdx = (t.toInt()) % leadNotes.size
            val vibrato = 1.0 + 0.008 * sin(2.0 * PI * 5.2 * t)
            val fLead = leadNotes[noteIdx] * vibrato
            leadPhase += 2.0 * PI * fLead / sampleRate
            val noteFrac = t - t.toInt()
            val vocalEnv = ((noteFrac / 0.08).coerceAtMost(1.0) * (1.0 - (noteFrac - 0.72).coerceAtLeast(0.0) / 0.28).coerceIn(0.0, 1.0))
            val vocal = vocalEnv * 0.34 * (
                0.62 * sin(leadPhase) +
                    0.26 * sin(leadPhase * 2.0) +
                    0.12 * sin(leadPhase * 3.0)
                )

            // 2. Wide stereo synth pad chords (strong L/R side energy)
            val fPadRoot = bassNotes[noteIdx] * 2.0
            padPhaseL1 += 2.0 * PI * (fPadRoot * 1.495) / sampleRate
            padPhaseR1 += 2.0 * PI * (fPadRoot * 1.505) / sampleRate
            padPhaseL2 += 2.0 * PI * (fPadRoot * 1.992) / sampleRate
            padPhaseR2 += 2.0 * PI * (fPadRoot * 2.008) / sampleRate
            val padL = 0.19 * (0.65 * sin(padPhaseL1) + 0.35 * sin(padPhaseL2))
            val padR = 0.19 * (0.65 * sin(padPhaseR1) - 0.35 * sin(padPhaseR2))

            // 3. Sub-bass pulse
            val fBass = bassNotes[noteIdx]
            bassPhase += 2.0 * PI * fBass / sampleRate
            val bassEnv = exp(-beatFrac * 3.2)
            val bass = 0.30 * bassEnv * sin(bassPhase)

            // 4. Kick transient on every beat + crisp hi-hat off-beats
            val kick = if (beatFrac < 0.22) {
                val kt = beatFrac / 2.0
                val kf = 52.0 + 115.0 * exp(-kt * 28.0)
                0.40 * exp(-kt * 22.0) * sin(2.0 * PI * kf * kt)
            } else 0.0

            val hatFrac = (t * 4.0) - (t * 4.0).toInt()
            rng = (rng * 1103515245 + 12345) and 0x7fffffff
            val white = (rng.toDouble() / 0x7fffffff) * 2.0 - 1.0
            val hatPan = if ((t * 4.0).toInt() % 2 == 0) 0.3 else 0.7
            val hatEnv = exp(-hatFrac * 26.0) * 0.14
            val hatL = white * hatEnv * (1.0 - hatPan)
            val hatR = white * hatEnv * hatPan

            left[i] = (vocal + padL + bass + kick + hatL).toFloat().coerceIn(-0.98f, 0.98f)
            right[i] = (vocal + padR + bass + kick + hatR).toFloat().coerceIn(-0.98f, 0.98f)
        }

        val dir = File(context.cacheDir, "test_mix").apply { mkdirs() }
        val file = File(dir, "UVR_Reference_Mix_120BPM.wav")
        val size = writeWavFile(file, left, right, sampleRate, OutputFormat.WAV_16)
        val peaks = computeWaveformPeaks(left, right, 96)

        AudioMetadata(
            uriString = Uri.fromFile(file).toString(),
            displayName = file.name,
            mimeType = "audio/wav",
            sizeBytes = size,
            durationMs = durationSec * 1000L,
            sampleRate = sampleRate,
            channels = 2,
            previewWaveform = peaks,
            isSynthesizedTestMix = true
        )
    }
}
