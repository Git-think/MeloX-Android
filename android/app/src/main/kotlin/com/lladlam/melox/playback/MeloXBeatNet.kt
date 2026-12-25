package com.lladlam.melox.playback

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.nio.FloatBuffer
import kotlin.math.*

/** BeatNet frontend and temporal decoder based on MeloX iOS (4934cc9, GPL-3.0). */
internal class MeloXBeatNet(context: Context) {
    private val environment by lazy { OrtEnvironment.getEnvironment() }
    private val session by lazy {
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(2)
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.NO_OPT)
            val model = context.assets.open("BeatNet/BeatNetBDA.onnx").use { it.readBytes() }
            environment.createSession(model, options)
        }
    }

    fun predict(features: FloatArray): FloatArray = synchronized(this) {
        OnnxTensor.createTensor(environment, FloatBuffer.wrap(features), longArrayOf(1, 1600, 272)).use { input ->
            session.run(mapOf("features" to input)).use { result ->
                val output = result[0] as OnnxTensor
                require(output.info.shape.contentEquals(longArrayOf(1, 1600, 2)))
                FloatArray(3200).also { output.floatBuffer.get(it) }
            }
        }
    }

    internal data class Segment(
        val frames: List<MeloXAutoMixFrame>, val beats: LongArray, val downbeats: LongArray,
        val bpm: Double, val confidence: Double,
    )

    companion object {
        const val SAMPLE_RATE = 22_050
        const val SAMPLES = SAMPLE_RATE * 32
        private const val FFT_SIZE = 2048
        private const val WINDOW_SIZE = 1411
        private const val FRAME_COUNT = 1600
        private const val HOP = 441
        private val window = FloatArray(WINDOW_SIZE) { (.5 - .5 * cos(2 * PI * it / WINDOW_SIZE)).toFloat() }
        private data class Band(val start: Int, val weights: FloatArray, val group: Int)
        private val bands = run {
            val spacing = SAMPLE_RATE / 1410.0
            val bins = (-93 until 127).map { 440 * 2.0.pow(it / 24.0) }
                .filter { it in 30.0..17_000.0 }
                .map { (it / spacing).roundToInt().coerceIn(1, 704) }.distinct()
            bins.windowed(3).map { (left, middle, right) ->
                val start = (left * FFT_SIZE / 1410.0).roundToInt()
                val center = (middle * FFT_SIZE / 1410.0).roundToInt()
                val stop = (right * FFT_SIZE / 1410.0).roundToInt()
                val weights = FloatArray(stop - start) { offset ->
                    val bin = start + offset
                    if (bin < center) offset.toFloat() / (center - start)
                    else (stop - bin).toFloat() / (stop - center)
                }
                val sum = weights.sum().coerceAtLeast(Float.MIN_VALUE)
                val frequency = middle * spacing
                Band(start, FloatArray(weights.size) { weights[it] / sum }, when {
                    frequency < 250 -> 0
                    frequency < 4000 -> 1
                    else -> 2
                })
            }.also { check(it.size == 136) }
        }
        private val groupCounts = IntArray(3) { group -> bands.count { it.group == group } }

        fun analyze(samples: FloatArray, count: Int, offset: Long, predict: (FloatArray) -> FloatArray): Segment {
            val features = FloatArray(FRAME_COUNT * 272)
            val energy = FloatArray(FRAME_COUNT)
            val flux = FloatArray(FRAME_COUNT)
            val ratios = Array(3) { FloatArray(FRAME_COUNT) }
            val real = FloatArray(FFT_SIZE)
            val imaginary = FloatArray(FFT_SIZE)
            val magnitudes = FloatArray(FFT_SIZE / 2)
            for (frame in 0 until FRAME_COUNT) {
                real.fill(0f)
                imaginary.fill(0f)
                val start = frame * HOP - WINDOW_SIZE / 2
                var squares = 0f
                for (i in 0 until WINDOW_SIZE) {
                    val sample = if (start + i in 0 until count) samples[start + i] else 0f
                    real[i] = sample * window[i]
                    squares += sample * sample
                }
                energy[frame] = sqrt(squares / WINDOW_SIZE)
                MeloXAutoMixAudioAnalyzer.fft(real, imaginary)
                for (i in magnitudes.indices) magnitudes[i] = sqrt(real[i] * real[i] + imaginary[i] * imaginary[i])
                val base = frame * 272
                for ((i, band) in bands.withIndex()) {
                    var magnitude = 0f
                    for (j in band.weights.indices) magnitude += magnitudes[band.start + j] * band.weights[j]
                    val value = log10(1f + magnitude)
                    val delta = (value - if (frame == 0) 0f else features[base - 272 + i]).coerceAtLeast(0f)
                    features[base + i] = value
                    features[base + 136 + i] = delta
                    ratios[band.group][frame] += value / groupCounts[band.group]
                    if (frame > 0) flux[frame] += delta
                }
                val total = ratios.sumOf { it[frame].toDouble() }.toFloat().coerceAtLeast(Float.MIN_VALUE)
                ratios.forEach { it[frame] /= total }
            }
            val validFrames = ((count + HOP - 1) / HOP).coerceIn(1, FRAME_COUNT)
            val activation = predict(features)
            val beat = FloatArray(FRAME_COUNT) { activation[it * 2] }
            val downbeat = FloatArray(FRAME_COUNT) { activation[it * 2 + 1] }
            val timing = decode(beat, downbeat)
            val normalizedEnergy = normalize(energy)
            val normalizedFlux = normalize(flux)
            val smooth = FloatArray(FRAME_COUNT) { index ->
                val range = (index - 10).coerceAtLeast(0)..(index + 10).coerceAtMost(FRAME_COUNT - 1)
                range.sumOf { normalizedEnergy[it].toDouble() }.toFloat() / range.count()
            }
            val novelty = normalize(FloatArray(FRAME_COUNT) {
                normalizedFlux[it] * .72f + abs(smooth[it] - smooth[(it - 25).coerceAtLeast(0)]) * .28f
            })
            fun times(frames: List<Int>) = frames.filter { it < validFrames }.map { offset + it * 20L }.toLongArray()
            return Segment(List(validFrames) {
                MeloXAutoMixFrame(offset + it * 20L, normalizedEnergy[it], ratios[0][it], ratios[1][it],
                    ratios[2][it], novelty[it], beat[it], 20 * log10(energy[it].coerceAtLeast(1e-6f)))
            }, times(timing.beats), times(timing.downbeats), timing.bpm, timing.confidence)
        }

        private fun normalize(values: FloatArray): FloatArray {
            val sorted = values.sortedArray()
            val reference = max(sorted[(sorted.lastIndex * .9).toInt()], sorted.last() * .25f).coerceAtLeast(Float.MIN_VALUE)
            return FloatArray(values.size) { (values[it] / reference).coerceIn(0f, 1f) }
        }

        internal data class Timing(val bpm: Double, val confidence: Double, val beats: List<Int>, val downbeats: List<Int>)

        internal fun decode(beat: FloatArray, downbeat: FloatArray): Timing {
            val lags = 12..55
            val scores = FloatArray(56)
            for (lag in lags) {
                var sum = 0f
                var left = 0f
                var right = 0f
                for (i in lag until beat.size) {
                    sum += beat[i] * beat[i - lag]
                    left += beat[i] * beat[i]
                    right += beat[i - lag] * beat[i - lag]
                }
                scores[lag] = sum / sqrt(left * right).coerceAtLeast(Float.MIN_VALUE)
            }
            val best = lags.maxBy { scores[it] }
            val alternate = when {
                3000.0 / best > 180 -> best * 2
                3000.0 / best < 75 -> best / 2
                else -> best
            }
            val lag = if (alternate in lags && scores[alternate] >= scores[best] * (if (alternate > best) .86f else .9f)) alternate else best
            val phase = (0 until lag).maxBy { offset -> (offset until beat.size step lag).sumOf { beat[it].toDouble() } }
            val beats = (phase until beat.size step lag).map { center ->
                ((center - 2).coerceAtLeast(0)..(center + 2).coerceAtMost(beat.lastIndex)).maxBy { beat[it] }
            }.distinct()
            val downPhase = (0..3).maxBy { offset -> (offset until beats.size step 4).sumOf { downbeat[beats[it]].toDouble() } }
            val downbeats = beats.filterIndexed { index, _ -> index % 4 == downPhase }
            val background = beat.average()
            val contrast = ((beats.map { beat[it] }.average() - background) / (1 - background).coerceAtLeast(.01)).coerceAtLeast(0.0)
            val confidence = contrast * .5 + scores[best].coerceAtLeast(0f) * .35 + downbeats.map { downbeat[it] }.average() * .15
            return Timing(3000.0 / lag, confidence.coerceIn(0.0, 1.0), beats, downbeats)
        }
    }
}
