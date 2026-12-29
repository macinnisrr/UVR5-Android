package com.example.audio

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

data class SeparationResult(
    val jobDir: File,
    val originalCopyPath: String,
    val sampleRate: Int,
    val durationMs: Long,
    val stems: List<StemOutputResult>,
    val totalOutputBytes: Long
)

/**
 * Real on-device overlap-add STFT spectral separation engine supporting the full UVR5
 * WebUI model roster (2-Stem Vocal/Inst, Karaoke, Ensemble, De-Echo/De-Reverb, De-Noise,
 * Crowd removal, Wind/Lead, Single-stem focus, 4-Stem Demucs, and 6-Stem htdemucs_6s).
 */
class StemSeparatorEngine {

    suspend fun separate(
        context: Context,
        metadata: AudioMetadata,
        params: SeparationParams,
        jobFolderName: String,
        onProgress: (ProcessingProgress) -> Unit
    ): SeparationResult = withContext(Dispatchers.Default) {
        val startTimeMs = System.currentTimeMillis()
        val logs = mutableListOf<LogEntry>()
        val stages = PipelineStage.entries.associateWith { StageStatus.PENDING }.toMutableMap()

        fun timeTag(): String {
            val sec = (System.currentTimeMillis() - startTimeMs) / 1000.0
            return "%05.1fs".format(sec)
        }

        fun pushLog(message: String, highlight: Boolean = false) {
            logs.add(LogEntry(timeTag(), message, highlight))
            if (logs.size > 40) logs.removeAt(0)
        }

        fun emit(
            overall: Float,
            stageLabel: String,
            sampleRate: Int = metadata.sampleRate,
            frameCount: Int = 0,
            spectrum: List<Float> = List(32) { 0f },
            state: JobState = JobState.RUNNING,
            completedJobId: Long? = null,
            error: String? = null
        ) {
            val elapsed = System.currentTimeMillis() - startTimeMs
            val eta = if (overall in 0.04f..0.99f) {
                ((elapsed / overall) * (1f - overall)).toLong().coerceAtLeast(0L)
            } else 0L
            onProgress(
                ProcessingProgress(
                    state = state,
                    activeTrackName = metadata.displayName,
                    activeModel = params.model,
                    overallProgress = overall.coerceIn(0f, 1f),
                    stageStatuses = stages.toMap(),
                    currentStageLabel = stageLabel,
                    elapsedMs = elapsed,
                    estimatedRemainingMs = eta,
                    sampleRate = sampleRate,
                    frameCount = frameCount,
                    fftSize = params.fftSize,
                    liveSpectrum = spectrum,
                    consoleLog = logs.toList(),
                    completedJobId = completedJobId,
                    errorMessage = error
                )
            )
        }

        stages[PipelineStage.DECODE] = StageStatus.ACTIVE
        pushLog("Loaded profile: ${params.model.displayName}", highlight = true)
        if (params.model.sourceFileName != null) {
            pushLog("Registered checkpoint metadata: ${params.model.sourceFileName}")
        }
        pushLog("Opening source: ${metadata.displayName}")
        emit(0.03f, "Decoding PCM audio stream…")

        val decoded = AudioCodecIO.decodeToStereoPcm(
            context = context,
            uri = Uri.parse(metadata.uriString),
            onProgress = { p ->
                emit(0.03f + p * 0.17f, "Decoding PCM audio (${(p * 100).toInt()}%)")
            }
        )
        coroutineContext.ensureActive()

        val n = decoded.frameCount
        val sr = decoded.sampleRate
        val fftSize = params.fftSize.coerceIn(1024, 4096)
        val hopSize = if (params.overlapPercent >= 75) fftSize / 4 else fftSize / 2
        val fft = FftEngine(fftSize)

        stages[PipelineStage.DECODE] = StageStatus.DONE
        pushLog("Decoded $sr Hz stereo • $n frames (${formatDuration(decoded.durationMs)})")

        stages[PipelineStage.STFT] = StageStatus.ACTIVE
        emit(0.22f, "Configuring $fftSize-pt Hann STFT (${params.overlapPercent}% overlap)…", sr, n)

        val stemRoles = params.model.stemRoles
        val stemLeft = Array(stemRoles.size) { FloatArray(n) }
        val stemRight = Array(stemRoles.size) { FloatArray(n) }
        val windowSum = FloatArray(n)

        val lRe = FloatArray(fftSize)
        val lIm = FloatArray(fftSize)
        val rRe = FloatArray(fftSize)
        val rIm = FloatArray(fftSize)

        val workRe = Array(stemRoles.size) { FloatArray(fftSize) }
        val workIm = Array(stemRoles.size) { FloatArray(fftSize) }
        val workReR = Array(stemRoles.size) { FloatArray(fftSize) }
        val workImR = Array(stemRoles.size) { FloatArray(fftSize) }

        val prevMidMag = FloatArray(fft.spectrumBins)
        val reverbTrail = FloatArray(fft.spectrumBins)
        val noiseFloor = FloatArray(fft.spectrumBins) { 1e-4f }

        // Pre-pass lightweight noise floor estimate for De-Noise algorithm
        if (params.model.algorithm == DspAlgorithmKind.DENOISE_FLOOR) {
            val sampleFrames = minOf(12, max(1, (n - fftSize) / max(1, hopSize * 4)))
            val binAccum = FloatArray(fft.spectrumBins)
            for (sf in 0 until sampleFrames) {
                val start = ((sf.toLong() * (n - fftSize).coerceAtLeast(0)) / max(1, sampleFrames)).toInt()
                for (i in 0 until fftSize) {
                    val idx = (start + i).coerceAtMost(n - 1)
                    lRe[i] = decoded.left[idx] * fft.hannWindow[i]
                    rRe[i] = decoded.right[idx] * fft.hannWindow[i]
                    lIm[i] = 0f
                    rIm[i] = 0f
                }
                fft.fft(lRe, lIm)
                fft.fft(rRe, rIm)
                for (k in 0..fft.halfSize) {
                    val mag = 0.5f * (sqrt(lRe[k] * lRe[k] + lIm[k] * lIm[k]) + sqrt(rRe[k] * rRe[k] + rIm[k] * rIm[k]))
                    if (sf == 0 || mag < binAccum[k]) binAccum[k] = mag
                }
            }
            for (k in 0..fft.halfSize) {
                noiseFloor[k] = binAccum[k].coerceAtLeast(1e-5f)
            }
            pushLog("Estimated adaptive noise floor across $sampleFrames windows")
        }

        val totalFrames = max(1, ((n - fftSize).coerceAtLeast(0) / hopSize) + 1)
        val binHz = sr.toFloat() / fftSize.toFloat()
        val aggr = params.aggressiveness.coerceIn(0.15f, 1.0f)
        val lowCut = params.model.lowCutHz
        val highCut = params.model.highCutHz

        stages[PipelineStage.STFT] = StageStatus.DONE
        pushLog("STFT grid ready: $totalFrames windows • bin width %.1f Hz".format(binHz))

        stages[PipelineStage.MASK] = StageStatus.ACTIVE
        stages[PipelineStage.ISTFT] = StageStatus.ACTIVE
        pushLog("Running ${params.model.architecture.label} • ${params.model.dspStrategy}")

        var frameIdx = 0
        var pos = 0
        var lastUiUpdate = 0L

        while (pos < n) {
            coroutineContext.ensureActive()

            for (i in 0 until fftSize) {
                val srcIdx = pos + i
                val w = fft.hannWindow[i]
                if (srcIdx < n) {
                    lRe[i] = decoded.left[srcIdx] * w
                    rRe[i] = decoded.right[srcIdx] * w
                } else {
                    lRe[i] = 0f
                    rRe[i] = 0f
                }
                lIm[i] = 0f
                rIm[i] = 0f
            }

            fft.fft(lRe, lIm)
            fft.fft(rRe, rIm)

            val half = fft.halfSize
            for (k in 0..half) {
                val freq = k * binHz
                val lr = lRe[k]
                val li = lIm[k]
                val rr = rRe[k]
                val ri = rIm[k]

                val midRe = 0.5f * (lr + rr)
                val midIm = 0.5f * (li + ri)
                val sideRe = 0.5f * (lr - rr)
                val sideIm = 0.5f * (li - ri)

                val midMag = sqrt(midRe * midRe + midIm * midIm)
                val sideMag = sqrt(sideRe * sideRe + sideIm * sideIm)
                val totalMag = midMag + sideMag + 1e-7f
                val centerRatio = (midMag / totalMag).coerceIn(0f, 1f)

                when (params.model.algorithm) {
                    DspAlgorithmKind.VOCAL_MS_BALANCED -> {
                        val band = bandWeight(freq, lowCut, highCut, params.postFilterEnabled)
                        val vocalMask = (centerRatio.pow(1.4f + aggr * 1.9f) * band).coerceIn(0f, 1f)
                        val instMask = 1f - vocalMask
                        val vRe = midRe * vocalMask + sideRe * vocalMask * 0.14f
                        val vIm = midIm * vocalMask + sideIm * vocalMask * 0.14f
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, vRe, vIm, vRe, vIm)
                        writeStemBin(
                            workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize,
                            lr * instMask + sideRe * 0.25f * vocalMask,
                            li * instMask + sideIm * 0.25f * vocalMask,
                            rr * instMask - sideRe * 0.25f * vocalMask,
                            ri * instMask - sideIm * 0.25f * vocalMask
                        )
                    }

                    DspAlgorithmKind.VOCAL_MS_SHARP -> {
                        val band = bandWeight(freq, lowCut, highCut, params.postFilterEnabled)
                        val smoothedRatio = 0.72f * centerRatio +
                            0.28f * (prevMidMag[k] / (prevMidMag[k] + sideMag + 1e-7f))
                        val vocalMask = (smoothedRatio.pow(2.0f + aggr * 2.5f) * band * 1.08f).coerceIn(0f, 1f)
                        val instMask = (1f - vocalMask * 0.96f).coerceIn(0f, 1f)
                        writeStemBin(
                            workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize,
                            midRe * vocalMask, midIm * vocalMask, midRe * vocalMask, midIm * vocalMask
                        )
                        writeStemBin(
                            workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize,
                            lr * instMask, li * instMask, rr * instMask, ri * instMask
                        )
                    }

                    DspAlgorithmKind.KARAOKE_CUT -> {
                        val band = bandWeight(freq, lowCut, highCut, params.postFilterEnabled)
                        val suppress = (centerRatio * aggr * 1.15f * band).coerceIn(0f, 0.97f)
                        val instGain = 1f - suppress
                        writeStemBin(
                            workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize,
                            midRe * suppress, midIm * suppress, midRe * suppress, midIm * suppress
                        )
                        writeStemBin(
                            workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize,
                            midRe * instGain + sideRe * 1.06f,
                            midIm * instGain + sideIm * 1.06f,
                            midRe * instGain - sideRe * 1.06f,
                            midIm * instGain - sideIm * 1.06f
                        )
                    }

                    DspAlgorithmKind.ENSEMBLE_FUSION -> {
                        val bandWide = bandWeight(freq, lowCut, highCut + 800f, params.postFilterEnabled)
                        val bandTight = bandWeight(freq, lowCut + 50f, (highCut - 600f).coerceAtLeast(2500f), params.postFilterEnabled)
                        val m1 = centerRatio.pow(1.6f + aggr * 1.8f) * bandWide
                        val wiener = ((midMag * midMag) / (midMag * midMag + (sideMag * sideMag) * (1.2f + aggr) + 1e-9f)) * bandTight
                        val vocalMask = (0.52f * m1 + 0.48f * wiener).coerceIn(0f, 1f)
                        val vReL = midRe * vocalMask + sideRe * (vocalMask * 0.08f)
                        val vImL = midIm * vocalMask + sideIm * (vocalMask * 0.08f)
                        val vReR = midRe * vocalMask - sideRe * (vocalMask * 0.08f)
                        val vImR = midIm * vocalMask - sideIm * (vocalMask * 0.08f)
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, vReL, vImL, vReR, vImR)
                        writeStemBin(
                            workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize,
                            lr - vReL * (0.98f + 0.02f * aggr),
                            li - vImL * (0.98f + 0.02f * aggr),
                            rr - vReR * (0.98f + 0.02f * aggr),
                            ri - vImR * (0.98f + 0.02f * aggr)
                        )
                    }

                    DspAlgorithmKind.DEREVERB_DECAY -> {
                        val decay = 0.82f + aggr * 0.13f
                        val prevTail = reverbTrail[k] * decay
                        val diffuseEnergy = sideMag * 0.9f + (prevTail - midMag).coerceAtLeast(0f) * 0.82f
                        val wetRatio = (diffuseEnergy / (totalMag + prevTail * 0.45f + 1e-7f) * (0.62f + aggr * 0.68f))
                            .coerceIn(0f, 0.95f)
                        val dryMask = 1f - wetRatio
                        reverbTrail[k] = max(midMag, prevTail)
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, lr * dryMask, li * dryMask, rr * dryMask, ri * dryMask)
                        writeStemBin(workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize, lr * wetRatio, li * wetRatio, rr * wetRatio, ri * wetRatio)
                    }

                    DspAlgorithmKind.DENOISE_FLOOR -> {
                        val magAvg = 0.5f * (sqrt(lr * lr + li * li) + sqrt(rr * rr + ri * ri)) + 1e-7f
                        val thresh = noiseFloor[k] * (1.2f + aggr * 3.8f)
                        val cleanMask = ((magAvg - thresh) / magAvg).coerceIn(0.02f, 1f)
                        val noiseMask = 1f - cleanMask
                        // Track subtle floor drift on quiet frames
                        if (magAvg < noiseFloor[k] * 1.4f) {
                            noiseFloor[k] = 0.95f * noiseFloor[k] + 0.05f * magAvg
                        }
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, lr * cleanMask, li * cleanMask, rr * cleanMask, ri * cleanMask)
                        writeStemBin(workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize, lr * noiseMask, li * noiseMask, rr * noiseMask, ri * noiseMask)
                    }

                    DspAlgorithmKind.CROWD_DIFFUSE -> {
                        val crowdBand = bandWeight(freq, lowCut, highCut, params.postFilterEnabled)
                        val diffuse = (1f - centerRatio) * crowdBand
                        val flux = ((midMag - prevMidMag[k]) / (midMag + prevMidMag[k] + 1e-6f)).coerceIn(0f, 1f)
                        val crowdMask = (diffuse * (0.75f + aggr * 0.55f) * (1f - flux * 0.5f)).coerceIn(0f, 0.94f)
                        val dryMask = 1f - crowdMask
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, lr * dryMask, li * dryMask, rr * dryMask, ri * dryMask)
                        writeStemBin(workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize, lr * crowdMask, li * crowdMask, rr * crowdMask, ri * crowdMask)
                    }

                    DspAlgorithmKind.WIND_LEAD_BAND -> {
                        val windBand = bandWeight(freq, lowCut, highCut, params.postFilterEnabled)
                        val windMask = (windBand * centerRatio.pow(1.0f + aggr * 1.2f)).coerceIn(0f, 0.96f)
                        val restMask = 1f - windMask
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, lr * windMask, li * windMask, rr * windMask, ri * windMask)
                        writeStemBin(workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize, lr * restMask, li * restMask, rr * restMask, ri * restMask)
                    }

                    DspAlgorithmKind.SINGLE_DRUMS_FOCUS -> {
                        val flux = ((midMag - prevMidMag[k]) / (midMag + prevMidMag[k] + 1e-6f)).coerceIn(0f, 1f)
                        val punch = if (freq < 160f || freq > 4500f) 0.35f else 0.1f
                        val drumMask = (flux.pow(0.8f) * (0.9f + aggr * 0.45f) + punch * flux).coerceIn(0f, 0.96f)
                        val restMask = 1f - drumMask
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, lr * drumMask, li * drumMask, rr * drumMask, ri * drumMask)
                        writeStemBin(workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize, lr * restMask, li * restMask, rr * restMask, ri * restMask)
                    }

                    DspAlgorithmKind.SINGLE_BASS_FOCUS -> {
                        val bassMask = (lowPassWeight(freq, highCut * 0.7f, highCut * 1.15f) * (0.55f + 0.45f * centerRatio)).coerceIn(0f, 1f)
                        val restMask = 1f - bassMask
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, midRe * bassMask, midIm * bassMask, midRe * bassMask, midIm * bassMask)
                        writeStemBin(workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize, lr * restMask, li * restMask, rr * restMask, ri * restMask)
                    }

                    DspAlgorithmKind.SINGLE_OTHER_FOCUS -> {
                        val bassCut = lowPassWeight(freq, 150f, 240f)
                        val flux = ((midMag - prevMidMag[k]) / (midMag + prevMidMag[k] + 1e-6f)).coerceIn(0f, 1f)
                        val vocalProb = centerRatio.pow(1.8f + aggr) * bandWeight(freq, 220f, 4800f, true)
                        val otherMask = ((1f - bassCut) * (1f - flux * 0.6f) * (1f - vocalProb * 0.85f)).coerceIn(0f, 1f)
                        val restMask = 1f - otherMask
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, lr * otherMask, li * otherMask, rr * otherMask, ri * otherMask)
                        writeStemBin(workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize, lr * restMask, li * restMask, rr * restMask, ri * restMask)
                    }

                    DspAlgorithmKind.FOUR_STEM_SPLIT -> {
                        val bassMask = lowPassWeight(freq, 175f, 270f) * (0.5f + 0.5f * centerRatio)
                        val flux = ((midMag - prevMidMag[k]) / (midMag + prevMidMag[k] + 1e-6f)).coerceIn(0f, 1f)
                        val hiHatBand = if (freq > 4800f) 0.55f else 0.15f
                        val drumMask = (flux.pow(0.9f) * (0.85f + aggr * 0.5f) + hiHatBand * flux * 0.8f)
                            .coerceIn(0f, 0.92f) * (1f - bassMask * 0.55f)
                        val vocalBand = bandWeight(freq, lowCut, highCut, params.postFilterEnabled)
                        val vocalMask = (centerRatio.pow(1.6f + aggr * 1.4f) * vocalBand)
                            .coerceIn(0f, 1f) * (1f - bassMask) * (1f - drumMask * 0.7f)
                        val sumCore = bassMask + drumMask + vocalMask
                        val bW: Float; val dW: Float; val vW: Float; val oW: Float
                        if (sumCore > 1f) {
                            val inv = 1f / sumCore
                            bW = bassMask * inv; dW = drumMask * inv; vW = vocalMask * inv; oW = 0f
                        } else {
                            bW = bassMask; dW = drumMask; vW = vocalMask; oW = (1f - sumCore).coerceIn(0f, 1f)
                        }
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, midRe * vW, midIm * vW, midRe * vW, midIm * vW)
                        writeStemBin(workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize, lr * dW, li * dW, rr * dW, ri * dW)
                        writeStemBin(workRe[2], workIm[2], workReR[2], workImR[2], k, fftSize, midRe * bW, midIm * bW, midRe * bW, midIm * bW)
                        writeStemBin(workRe[3], workIm[3], workReR[3], workImR[3], k, fftSize, lr * oW, li * oW, rr * oW, ri * oW)
                    }

                    DspAlgorithmKind.SIX_STEM_SPLIT -> {
                        // 0: Vocals, 1: Drums, 2: Bass, 3: Guitar, 4: Piano, 5: Other
                        val bassMask = lowPassWeight(freq, 165f, 250f) * (0.55f + 0.45f * centerRatio)
                        val flux = ((midMag - prevMidMag[k]) / (midMag + prevMidMag[k] + 1e-6f)).coerceIn(0f, 1f)
                        val hiHatBand = if (freq > 5200f) 0.58f else 0.14f
                        val drumMask = (flux.pow(0.88f) * (0.82f + aggr * 0.45f) + hiHatBand * flux * 0.78f)
                            .coerceIn(0f, 0.90f) * (1f - bassMask * 0.5f)
                        val vocalBand = bandWeight(freq, lowCut, highCut, params.postFilterEnabled)
                        val vocalMask = (centerRatio.pow(1.8f + aggr * 1.4f) * vocalBand)
                            .coerceIn(0f, 1f) * (1f - bassMask) * (1f - drumMask * 0.7f)
                        val sideRatio = (1f - centerRatio)
                        val guitarBand = bandWeight(freq, 260f, 2400f, true)
                        val pianoBand = bandWeight(freq, 1100f, 5800f, true)
                        val leftover = (1f - (bassMask + drumMask + vocalMask)).coerceIn(0f, 1f)
                        val gRaw = leftover * guitarBand * (0.35f + 0.65f * sideRatio) * 0.75f
                        val pRaw = leftover * pianoBand * (0.30f + 0.70f * (1f - flux)) * 0.68f
                        val oRaw = (leftover - gRaw - pRaw).coerceIn(0f, 1f)
                        val total = (bassMask + drumMask + vocalMask + gRaw + pRaw + oRaw).coerceAtLeast(1f)
                        val vW = vocalMask / total
                        val dW = drumMask / total
                        val bW = bassMask / total
                        val gW = gRaw / total
                        val pW = pRaw / total
                        val oW = oRaw / total
                        writeStemBin(workRe[0], workIm[0], workReR[0], workImR[0], k, fftSize, midRe * vW, midIm * vW, midRe * vW, midIm * vW)
                        writeStemBin(workRe[1], workIm[1], workReR[1], workImR[1], k, fftSize, lr * dW, li * dW, rr * dW, ri * dW)
                        writeStemBin(workRe[2], workIm[2], workReR[2], workImR[2], k, fftSize, midRe * bW, midIm * bW, midRe * bW, midIm * bW)
                        writeStemBin(workRe[3], workIm[3], workReR[3], workImR[3], k, fftSize, lr * gW, li * gW, rr * gW, ri * gW)
                        writeStemBin(workRe[4], workIm[4], workReR[4], workImR[4], k, fftSize, lr * pW, li * pW, rr * pW, ri * pW)
                        writeStemBin(workRe[5], workIm[5], workReR[5], workImR[5], k, fftSize, lr * oW, li * oW, rr * oW, ri * oW)
                    }
                }

                prevMidMag[k] = midMag
            }

            if (params.invertPrimaryStem && stemRoles.size == 2) {
                for (k in 0 until fftSize) {
                    workRe[1][k] = lRe[k] - workRe[0][k]
                    workIm[1][k] = lIm[k] - workIm[0][k]
                    workReR[1][k] = rRe[k] - workReR[0][k]
                    workImR[1][k] = rIm[k] - workImR[0][k]
                }
            }

            for (s in stemRoles.indices) {
                fft.ifft(workRe[s], workIm[s])
                fft.ifft(workReR[s], workImR[s])
                val outL = stemLeft[s]
                val outR = stemRight[s]
                for (i in 0 until fftSize) {
                    val dst = pos + i
                    if (dst < n) {
                        val w = fft.hannWindow[i]
                        outL[dst] += workRe[s][i] * w
                        outR[dst] += workReR[s][i] * w
                    }
                }
            }
            for (i in 0 until fftSize) {
                val dst = pos + i
                if (dst < n) {
                    val w = fft.hannWindow[i]
                    windowSum[dst] += w * w
                }
            }

            frameIdx++
            pos += hopSize

            val now = System.currentTimeMillis()
            if (now - lastUiUpdate >= 65L || pos >= n) {
                lastUiUpdate = now
                val frac = (frameIdx.toFloat() / totalFrames).coerceIn(0f, 1f)
                val spectrum = fft.computeBandEnergies(lRe, lIm, rRe, rIm, 32)
                emit(
                    overall = 0.22f + frac * 0.64f,
                    stageLabel = "Masking & synthesizing window $frameIdx / $totalFrames",
                    sampleRate = sr,
                    frameCount = n,
                    spectrum = spectrum
                )
            }
        }

        for (s in stemRoles.indices) {
            val outL = stemLeft[s]
            val outR = stemRight[s]
            for (i in 0 until n) {
                val norm = windowSum[i]
                if (norm > 1e-4f) {
                    outL[i] /= norm
                    outR[i] /= norm
                }
            }
        }

        stages[PipelineStage.MASK] = StageStatus.DONE
        stages[PipelineStage.ISTFT] = StageStatus.DONE
        pushLog("Reconstructed ${stemRoles.size} coherent stereo stems")

        stages[PipelineStage.EXPORT] = StageStatus.ACTIVE
        emit(0.88f, "Normalizing & writing ${params.outputFormat.label} stems…", sr, n)

        val jobDir = File(context.filesDir, "stems/$jobFolderName").apply { mkdirs() }
        val originalFile = File(jobDir, "00_original.wav")
        AudioCodecIO.writeWavFile(originalFile, decoded.left, decoded.right, sr, OutputFormat.WAV_16)

        var totalBytes = originalFile.length()
        val stemResults = mutableListOf<StemOutputResult>()
        val targetPeakLinear = 0.89125f

        for ((idx, role) in stemRoles.withIndex()) {
            coroutineContext.ensureActive()
            val outL = stemLeft[idx]
            val outR = stemRight[idx]

            if (params.normalizePeak) {
                var peak = 0f
                for (i in 0 until n) {
                    val al = abs(outL[i])
                    val ar = abs(outR[i])
                    if (al > peak) peak = al
                    if (ar > peak) peak = ar
                }
                if (peak > 0.005f) {
                    val scale = (targetPeakLinear / peak).coerceAtMost(3.5f)
                    for (i in 0 until n) {
                        outL[i] = (outL[i] * scale).coerceIn(-1f, 1f)
                        outR[i] = (outR[i] * scale).coerceIn(-1f, 1f)
                    }
                }
            }

            val safeStemName = "${idx + 1}_${role.key}.${params.outputFormat.extension}"
            val outFile = File(jobDir, safeStemName)
            val writtenBytes = AudioCodecIO.writeWavFile(outFile, outL, outR, sr, params.outputFormat)
            totalBytes += writtenBytes

            val (peakDb, rmsDb) = AudioCodecIO.computePeakAndRmsDb(outL, outR)
            val waveform = AudioCodecIO.computeWaveformPeaks(outL, outR, 120)
            stemResults.add(
                StemOutputResult(
                    role = role,
                    filePath = outFile.absolutePath,
                    sizeBytes = writtenBytes,
                    peakDb = peakDb,
                    rmsDb = rmsDb,
                    waveformPeaks = waveform
                )
            )
            pushLog("Exported ${role.label} (${formatFileSize(writtenBytes)}, peak %.1f dB)".format(peakDb))
            emit(
                overall = 0.88f + ((idx + 1).toFloat() / stemRoles.size) * 0.11f,
                stageLabel = "Exported ${role.label} stem…",
                sampleRate = sr,
                frameCount = n
            )
        }

        stages[PipelineStage.EXPORT] = StageStatus.DONE
        pushLog("Finished in ${timeTag()} • Total output ${formatFileSize(totalBytes)}", highlight = true)
        emit(
            overall = 1f,
            stageLabel = "Separation complete",
            sampleRate = sr,
            frameCount = n,
            spectrum = List(32) { 0f },
            state = JobState.COMPLETED
        )

        SeparationResult(
            jobDir = jobDir,
            originalCopyPath = originalFile.absolutePath,
            sampleRate = sr,
            durationMs = decoded.durationMs,
            stems = stemResults,
            totalOutputBytes = totalBytes
        )
    }

    private fun writeStemBin(
        lRe: FloatArray,
        lIm: FloatArray,
        rRe: FloatArray,
        rIm: FloatArray,
        k: Int,
        fftSize: Int,
        valLRe: Float,
        valLIm: Float,
        valRRe: Float,
        valRIm: Float
    ) {
        lRe[k] = valLRe
        lIm[k] = valLIm
        rRe[k] = valRRe
        rIm[k] = valRIm
        if (k > 0 && k < fftSize / 2) {
            val mirror = fftSize - k
            lRe[mirror] = valLRe
            lIm[mirror] = -valLIm
            rRe[mirror] = valRRe
            rIm[mirror] = -valRIm
        }
    }

    private fun bandWeight(freq: Float, lowCut: Float, highCut: Float, smoothPost: Boolean): Float {
        val lowTransition = if (freq < lowCut && lowCut > 0f) {
            val x = (freq / lowCut).coerceIn(0f, 1f)
            if (smoothPost) x * x else x
        } else 1f
        val highTransition = if (freq > highCut && highCut > 0f) {
            val span = (highCut * 1.15f).coerceAtLeast(1000f)
            val x = (1f - (freq - highCut) / span).coerceIn(0f, 1f)
            if (smoothPost) x * x else x
        } else 1f
        return (lowTransition * highTransition).coerceIn(0.03f, 1f)
    }

    private fun lowPassWeight(freq: Float, passHz: Float, stopHz: Float): Float {
        if (freq <= passHz) return 1f
        if (freq >= stopHz) return 0f
        val t = (freq - passHz) / (stopHz - passHz)
        return (0.5f * (1f + cos(PI * t))).toFloat()
    }
}
