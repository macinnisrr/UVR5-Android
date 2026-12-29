package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin Radix-2 Cooley-Tukey FFT / IFFT engine with precomputed
 * bit-reversal table, twiddle factors, and periodic Hann window.
 */
class FftEngine(val size: Int) {
    init {
        require(size >= 64 && (size and (size - 1)) == 0) {
            "FFT size must be a power of 2 >= 64, got $size"
        }
    }

    val halfSize: Int = size / 2
    val spectrumBins: Int = halfSize + 1

    private val bitReverse = IntArray(size)
    private val cosTable = DoubleArray(halfSize)
    private val sinTable = DoubleArray(halfSize)
    val hannWindow = FloatArray(size)

    init {
        val bits = Integer.numberOfTrailingZeros(size)
        for (i in 0 until size) {
            var x = i
            var rev = 0
            repeat(bits) {
                rev = (rev shl 1) or (x and 1)
                x = x ushr 1
            }
            bitReverse[i] = rev
        }
        for (i in 0 until halfSize) {
            val angle = -2.0 * PI * i / size
            cosTable[i] = cos(angle)
            sinTable[i] = sin(angle)
        }
        for (i in 0 until size) {
            hannWindow[i] = (0.5 * (1.0 - cos(2.0 * PI * i / size))).toFloat()
        }
    }

    fun fft(real: FloatArray, imag: FloatArray) {
        transform(real, imag, inverse = false)
    }

    fun ifft(real: FloatArray, imag: FloatArray) {
        transform(real, imag, inverse = true)
        val invSize = 1f / size.toFloat()
        for (i in 0 until size) {
            real[i] *= invSize
            imag[i] *= invSize
        }
    }

    private fun transform(real: FloatArray, imag: FloatArray, inverse: Boolean) {
        // Bit-reversal permutation
        for (i in 0 until size) {
            val j = bitReverse[i]
            if (j > i) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }

        val sinSign = if (inverse) -1.0 else 1.0
        var step = 2
        while (step <= size) {
            val halfStep = step ushr 1
            val tableStride = size / step
            var i = 0
            while (i < size) {
                var k = 0
                for (j in 0 until halfStep) {
                    val wr = cosTable[k]
                    val wi = sinTable[k] * sinSign
                    val evenIdx = i + j
                    val oddIdx = evenIdx + halfStep
                    val or = real[oddIdx].toDouble()
                    val oi = imag[oddIdx].toDouble()
                    val tr = (wr * or - wi * oi).toFloat()
                    val ti = (wr * oi + wi * or).toFloat()
                    val er = real[evenIdx]
                    val ei = imag[evenIdx]
                    real[oddIdx] = er - tr
                    imag[oddIdx] = ei - ti
                    real[evenIdx] = er + tr
                    imag[evenIdx] = ei + ti
                    k += tableStride
                }
                i += step
            }
            step = step shl 1
        }
    }

    fun computeBandEnergies(
        leftRe: FloatArray,
        leftIm: FloatArray,
        rightRe: FloatArray,
        rightIm: FloatArray,
        bands: Int = 32
    ): List<Float> {
        val out = MutableList(bands) { 0f }
        // Log-spaced bin mapping across musically useful range
        val maxBin = (halfSize * 0.85f).toInt().coerceAtLeast(bands + 1)
        for (b in 0 until bands) {
            val t0 = b.toFloat() / bands
            val t1 = (b + 1).toFloat() / bands
            val start = (1 + ((maxBin - 1) * (t0 * t0))).toInt().coerceIn(1, maxBin - 1)
            val end = (1 + ((maxBin - 1) * (t1 * t1))).toInt().coerceIn(start + 1, maxBin)
            var sum = 0f
            for (k in start until end) {
                val ml = sqrt(leftRe[k] * leftRe[k] + leftIm[k] * leftIm[k])
                val mr = sqrt(rightRe[k] * rightRe[k] + rightIm[k] * rightIm[k])
                sum += 0.5f * (ml + mr)
            }
            val avg = sum / (end - start).coerceAtLeast(1)
            // Soft perceptual compression
            val normalized = (kotlin.math.ln(1f + avg * 0.35f) / 3.8f).coerceIn(0f, 1f)
            out[b] = normalized
        }
        return out
    }
}
