package com.chatkit.compose

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Downsamples a local voice message into WhatsApp/iOS-style normalized bar heights (`0..1`).
 * Matches iOS `AudioWaveformSampler.swift`.
 */
internal object AudioWaveformSampler {
    const val DefaultBarCount = 48

    private val cache = LruCache<String, List<Float>>(256)

    fun cached(key: String): List<Float>? = cache.get(key)

    fun placeholder(barCount: Int = DefaultBarCount): List<Float> {
        val count = max(8, barCount)
        return List(count) { index ->
            val t = index.toDouble() / max(count - 1, 1).toDouble()
            val wave = 0.22 +
                0.18 * abs(sin(t * PI * 2.4)) +
                0.12 * abs(sin(t * PI * 5.1 + 0.4))
            wave.toFloat().coerceIn(0.12f, 0.85f)
        }
    }

    suspend fun samples(
        context: Context,
        key: String,
        uri: Uri,
        barCount: Int = DefaultBarCount,
    ): List<Float> {
        cache.get(key)?.let { return it }
        val extracted = withContext(Dispatchers.IO) {
            extractSamples(context, uri, max(8, barCount))
        }
        cache.put(key, extracted)
        return extracted
    }

    private fun extractSamples(context: Context, uri: Uri, barCount: Int): List<Float> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) {
                return placeholder(barCount)
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return placeholder(barCount)
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }
            // Cap analysis length at 2 minutes, matching iOS.
            val maxDurationUs = min(
                if (durationUs > 0L) durationUs else 120_000_000L,
                120_000_000L,
            )

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFormat, null, null, 0)
                start()
            }

            val peaks = FloatArray(barCount) { 0f }
            val sumSquares = DoubleArray(barCount) { 0.0 }
            val counts = IntArray(barCount) { 0 }

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var decodedFrames = 0L
            var sampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
            } else {
                44_100
            }
            var channelCount = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else {
                1
            }

            while (!outputDone) {
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(10_000L)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        val sampleSize = if (inputBuffer != null) {
                            extractor.readSampleData(inputBuffer, 0)
                        } else {
                            -1
                        }
                        val sampleTimeUs = extractor.sampleTime
                        if (sampleSize < 0 || sampleTimeUs > maxDurationUs) {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inputIndex, 0, sampleSize, sampleTimeUs, 0)
                            extractor.advance()
                        }
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outputIndex >= 0 -> {
                        val outBuffer = codec.getOutputBuffer(outputIndex)
                        if (outBuffer != null && bufferInfo.size > 0) {
                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuffer = outBuffer.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuffer.remaining()
                            val frames = totalShorts / channelCount
                            val totalExpectedFrames = max(1L, (maxDurationUs * sampleRate) / 1_000_000L)
                            // Stride slightly on long clips to stay fast.
                            val stride = max(1, frames / 256)
                            var frame = 0
                            while (frame < frames) {
                                var sampleSum = 0f
                                val base = frame * channelCount
                                for (ch in 0 until channelCount) {
                                    sampleSum += abs(shortBuffer.get(base + ch).toInt()) / 32768f
                                }
                                val sample = sampleSum / channelCount
                                val bar = (((decodedFrames + frame) * barCount) / totalExpectedFrames)
                                    .toInt()
                                    .coerceIn(0, barCount - 1)
                                if (sample > peaks[bar]) peaks[bar] = sample
                                sumSquares[bar] += (sample * sample).toDouble()
                                counts[bar] += 1
                                frame += stride
                            }
                            decodedFrames += frames
                        }
                        codec.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (decodedFrames <= 0L) return placeholder(barCount)

            val bars = FloatArray(barCount) { i ->
                val count = counts[i]
                if (count <= 0) {
                    0.08f
                } else {
                    val rms = sqrt(sumSquares[i] / count).toFloat()
                    // Peak-weighted amplitude reads like WhatsApp/iOS ChatKit.
                    min(1f, (peaks[i] * 0.72f) + (rms * 0.55f)).coerceAtLeast(0.08f)
                }
            }
            val loudest = bars.maxOrNull() ?: 0f
            if (loudest > 0.001f) {
                for (i in bars.indices) {
                    bars[i] = ((bars[i] / loudest) * 0.96f).coerceIn(0.08f, 1f)
                }
            }
            bars.toList()
        } catch (_: Throwable) {
            placeholder(barCount)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
