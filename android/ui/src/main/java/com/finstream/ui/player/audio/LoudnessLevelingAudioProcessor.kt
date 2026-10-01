package com.finstream.ui.player.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.finstream.shared.settings.AudioLeveling
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Real-time loudness leveling: a slow AGC pulls every title towards one average level, a
 * compressor tames sudden loud effects, and a limiter keeps the boosted signal from clipping.
 * All stages are linked across channels so the stereo / surround image does not shift.
 *
 * [mode] may change while audio flows; [AudioLeveling.OFF] copies samples through untouched.
 */
@UnstableApi
class LoudnessLevelingAudioProcessor(initialMode: AudioLeveling) : BaseAudioProcessor() {

    @Volatile
    var mode: AudioLeveling = initialMode

    private var activeMode: AudioLeveling = initialMode
    private var tuning = Tuning.forMode(initialMode)

    private var channelCount = 0
    private var sampleRate = 0
    private var isFloat = false

    private var blockFrames = 0
    private var blockFrameCount = 0
    private var blockSumSquares = 0.0

    /** Mean square of recent non-silent blocks, seeded at the target so playback starts at 0 dB. */
    private var loudnessMeanSquare = 0.0
    private var agcGainDb = 0.0
    private var agcTargetLinear = 1f
    private var agcGainLinear = 1f
    private var compressorEnvelope = 0f
    private var limiterGain = 1f

    private var agcBlockCoefficient = 0.0
    private var agcRiseDbPerBlock = 0.0
    private var agcFallDbPerBlock = 0.0
    private var gainSmoothingCoefficient = 0f
    private var compressorAttackCoefficient = 0f
    private var compressorReleaseCoefficient = 0f
    private var limiterReleaseCoefficient = 0f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            // Throwing here would fail the whole audio sink; staying inactive just skips leveling.
            return AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        channelCount = inputAudioFormat.channelCount
        sampleRate = inputAudioFormat.sampleRate
        isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        applyTuning(mode)
    }

    override fun onReset() {
        channelCount = 0
        sampleRate = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size)
        val requestedMode = mode
        if (requestedMode != activeMode) applyTuning(requestedMode)

        if (requestedMode == AudioLeveling.OFF || channelCount <= 0 || sampleRate <= 0) {
            output.put(inputBuffer)
        } else {
            val input = inputBuffer.order(ByteOrder.nativeOrder())
            if (isFloat) processFloat(input, output) else process16Bit(input, output)
        }
        output.flip()
    }

    private fun process16Bit(input: ByteBuffer, output: ByteBuffer) {
        val frame = FloatArray(channelCount)
        val frameBytes = channelCount * 2
        while (input.remaining() >= frameBytes) {
            for (ch in 0 until channelCount) frame[ch] = input.short / 32768f
            processFrame(frame)
            for (ch in 0 until channelCount) {
                output.putShort((frame[ch] * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            }
        }
        input.position(input.limit())
    }

    private fun processFloat(input: ByteBuffer, output: ByteBuffer) {
        val frame = FloatArray(channelCount)
        val frameBytes = channelCount * 4
        while (input.remaining() >= frameBytes) {
            for (ch in 0 until channelCount) frame[ch] = input.float
            processFrame(frame)
            for (ch in 0 until channelCount) output.putFloat(frame[ch].coerceIn(-1f, 1f))
        }
        input.position(input.limit())
    }

    private fun processFrame(frame: FloatArray) {
        var peak = 0f
        var sumSquares = 0.0
        for (sample in frame) {
            val magnitude = abs(sample)
            if (magnitude > peak) peak = magnitude
            sumSquares += sample * sample
        }
        blockSumSquares += sumSquares / channelCount
        if (++blockFrameCount >= blockFrames) updateAgc()

        agcGainLinear += (agcTargetLinear - agcGainLinear) * gainSmoothingCoefficient
        var gain = agcGainLinear * tuning.makeupLinear

        val boostedPeak = peak * agcGainLinear
        val envelopeCoefficient =
            if (boostedPeak > compressorEnvelope) compressorAttackCoefficient else compressorReleaseCoefficient
        compressorEnvelope += (boostedPeak - compressorEnvelope) * envelopeCoefficient
        if (compressorEnvelope > tuning.thresholdLinear) {
            gain *= (tuning.thresholdLinear / compressorEnvelope).pow(tuning.compressionExponent)
        }

        limiterGain += (1f - limiterGain) * limiterReleaseCoefficient
        val outputPeak = peak * gain * limiterGain
        if (outputPeak > LIMITER_CEILING) limiterGain = LIMITER_CEILING / (peak * gain)
        gain *= limiterGain

        for (ch in frame.indices) frame[ch] *= gain
    }

    private fun updateAgc() {
        val blockMeanSquare = blockSumSquares / blockFrameCount
        blockSumSquares = 0.0
        blockFrameCount = 0
        // Holding during silence keeps quiet gaps from being pumped up to full level.
        if (blockMeanSquare < SILENCE_MEAN_SQUARE) return

        loudnessMeanSquare += (blockMeanSquare - loudnessMeanSquare) * agcBlockCoefficient
        val loudnessDb = 10.0 * log10(max(loudnessMeanSquare, 1e-12))
        val desiredDb = (tuning.targetDb - loudnessDb).coerceIn(-tuning.maxCutDb, tuning.maxBoostDb)
        agcGainDb = if (desiredDb > agcGainDb) {
            min(desiredDb, agcGainDb + agcRiseDbPerBlock)
        } else {
            max(desiredDb, agcGainDb - agcFallDbPerBlock)
        }
        agcTargetLinear = dbToLinear(agcGainDb)
    }

    private fun applyTuning(newMode: AudioLeveling) {
        activeMode = newMode
        tuning = Tuning.forMode(newMode)
        if (sampleRate <= 0) return

        blockFrames = max(1, sampleRate * BLOCK_MS / 1000)
        blockFrameCount = 0
        blockSumSquares = 0.0
        loudnessMeanSquare = 10.0.pow(tuning.targetDb / 10.0)
        agcGainDb = 0.0
        agcTargetLinear = 1f
        agcGainLinear = 1f
        compressorEnvelope = 0f
        limiterGain = 1f

        val blocksPerSecond = 1000.0 / BLOCK_MS
        agcBlockCoefficient = 1.0 - exp(-1.0 / (tuning.loudnessWindowMs / BLOCK_MS))
        agcRiseDbPerBlock = tuning.riseDbPerSecond / blocksPerSecond
        agcFallDbPerBlock = tuning.fallDbPerSecond / blocksPerSecond
        gainSmoothingCoefficient = sampleCoefficient(GAIN_SMOOTHING_MS)
        compressorAttackCoefficient = sampleCoefficient(tuning.attackMs)
        compressorReleaseCoefficient = sampleCoefficient(tuning.releaseMs)
        limiterReleaseCoefficient = sampleCoefficient(LIMITER_RELEASE_MS)
    }

    private fun sampleCoefficient(timeMs: Double): Float =
        (1.0 - exp(-1.0 / (timeMs * sampleRate / 1000.0))).toFloat()

    private class Tuning(
        val targetDb: Double,
        val maxBoostDb: Double,
        val maxCutDb: Double,
        val loudnessWindowMs: Double,
        val riseDbPerSecond: Double,
        val fallDbPerSecond: Double,
        thresholdDb: Double,
        ratio: Double,
        val attackMs: Double,
        val releaseMs: Double,
        makeupDb: Double,
    ) {
        val thresholdLinear = dbToLinear(thresholdDb)
        val compressionExponent = (1.0 - 1.0 / ratio).toFloat()
        val makeupLinear = dbToLinear(makeupDb)

        companion object {
            private val light = Tuning(
                targetDb = -22.0, maxBoostDb = 6.0, maxCutDb = 12.0,
                loudnessWindowMs = 3_000.0, riseDbPerSecond = 2.0, fallDbPerSecond = 6.0,
                thresholdDb = -16.0, ratio = 2.0, attackMs = 10.0, releaseMs = 200.0,
                makeupDb = 1.0,
            )
            private val strong = Tuning(
                targetDb = -20.0, maxBoostDb = 12.0, maxCutDb = 15.0,
                loudnessWindowMs = 1_500.0, riseDbPerSecond = 4.0, fallDbPerSecond = 12.0,
                thresholdDb = -24.0, ratio = 4.0, attackMs = 5.0, releaseMs = 150.0,
                makeupDb = 4.0,
            )

            fun forMode(mode: AudioLeveling): Tuning =
                if (mode == AudioLeveling.STRONG) strong else light
        }
    }

    private companion object {
        const val BLOCK_MS = 10
        const val GAIN_SMOOTHING_MS = 50.0
        const val LIMITER_RELEASE_MS = 100.0
        const val LIMITER_CEILING = 0.89f
        /** About -50 dBFS. */
        const val SILENCE_MEAN_SQUARE = 1e-5

        fun dbToLinear(db: Double): Float = 10.0.pow(db / 20.0).toFloat()
    }
}
