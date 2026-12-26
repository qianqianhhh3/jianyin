package com.qian.jianyin.playback

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import androidx.media3.common.C
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.sqrt

/** 波形时间格子的宽度，离线解码和边播边采都按这个粒度累计能量。 */
internal const val WAVEFORM_CELL_MS = 50

/** 进度条上显示的柱子数量。 */
internal const val WAVEFORM_BUCKETS = 31

/**
 * 按固定时间格子累计 PCM 能量。
 * 格子只保存平方和与样本数，等拿到总时长后再映射成进度条上的桶，
 * 这样边播边采时不需要提前知道整首歌有多长。
 */
internal class WaveformCells {
    private var sumSquares = DoubleArray(1024)
    private var sampleCounts = LongArray(1024)

    var size = 0
        private set

    fun add(index: Int, square: Double) {
        if (index < 0) return
        ensureCapacity(index + 1)
        sumSquares[index] += square
        sampleCounts[index] += 1L
        if (index >= size) size = index + 1
    }

    fun sumAt(index: Int): Double {
        return if (index in 0 until size) sumSquares[index] else 0.0
    }

    fun countAt(index: Int): Long {
        return if (index in 0 until size) sampleCounts[index] else 0L
    }

    private fun ensureCapacity(required: Int) {
        if (required <= sumSquares.size) return
        var capacity = sumSquares.size
        while (capacity < required) capacity *= 2
        sumSquares = sumSquares.copyOf(capacity)
        sampleCounts = sampleCounts.copyOf(capacity)
    }
}

/**
 * 把 PCM 数据折算成单声道并累加到时间格子。
 * 返回消费的采样帧数，编码不支持时返回 0。
 * 只读 [buffer] 的副本，不改变调用方 buffer 的位置。
 */
internal fun accumulatePcm(
    buffer: ByteBuffer,
    sampleRate: Int,
    channelCount: Int,
    encoding: Int,
    cells: WaveformCells,
    startTimeUs: Double
): Long {
    if (sampleRate <= 0 || channelCount <= 0 || !buffer.hasRemaining()) return 0L

    val bytesPerSample = when (encoding) {
        C.ENCODING_PCM_8BIT -> 1
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT -> 3
        C.ENCODING_PCM_32BIT -> 4
        C.ENCODING_PCM_FLOAT -> 4
        else -> return 0L
    }

    val frameBytes = bytesPerSample * channelCount
    val frames = buffer.remaining() / frameBytes
    if (frames <= 0) return 0L

    val samples = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    val stepUs = 1_000_000.0 / sampleRate
    val cellUs = WAVEFORM_CELL_MS * 1000.0
    var timeUs = startTimeUs

    when (encoding) {
        C.ENCODING_PCM_16BIT -> {
            for (f in 0 until frames) {
                var sum = 0f
                for (c in 0 until channelCount) {
                    sum += samples.short / 32768f
                }
                val mono = sum / channelCount
                cells.add((timeUs / cellUs).toInt(), (mono * mono).toDouble())
                timeUs += stepUs
            }
        }

        C.ENCODING_PCM_FLOAT -> {
            for (f in 0 until frames) {
                var sum = 0f
                for (c in 0 until channelCount) {
                    sum += samples.float
                }
                val mono = sum / channelCount
                cells.add((timeUs / cellUs).toInt(), (mono * mono).toDouble())
                timeUs += stepUs
            }
        }

        C.ENCODING_PCM_8BIT -> {
            for (f in 0 until frames) {
                var sum = 0f
                for (c in 0 until channelCount) {
                    sum += ((samples.get().toInt() and 0xFF) - 128) / 128f
                }
                val mono = sum / channelCount
                cells.add((timeUs / cellUs).toInt(), (mono * mono).toDouble())
                timeUs += stepUs
            }
        }

        C.ENCODING_PCM_24BIT -> {
            for (f in 0 until frames) {
                var sum = 0f
                for (c in 0 until channelCount) {
                    val b0 = samples.get().toInt() and 0xFF
                    val b1 = samples.get().toInt() and 0xFF
                    val b2 = samples.get().toInt() and 0xFF
                    var value = b0 or (b1 shl 8) or (b2 shl 16)
                    if (value and 0x800000 != 0) value = value or -0x1000000
                    sum += value / 8388608f
                }
                val mono = sum / channelCount
                cells.add((timeUs / cellUs).toInt(), (mono * mono).toDouble())
                timeUs += stepUs
            }
        }

        C.ENCODING_PCM_32BIT -> {
            for (f in 0 until frames) {
                var sum = 0f
                for (c in 0 until channelCount) {
                    sum += samples.int / 2147483648f
                }
                val mono = sum / channelCount
                cells.add((timeUs / cellUs).toInt(), (mono * mono).toDouble())
                timeUs += stepUs
            }
        }
    }

    return frames.toLong()
}

/**
 * 把时间格子聚合成进度条的分桶，返回每个桶的归一化 RMS 振幅。
 * 没有任何样本覆盖的桶返回 -1，调用方据此区分“还没采到”和“静音”。
 */
internal fun barsFromCells(cells: WaveformCells, durationMs: Long, bucketCount: Int): FloatArray {
    val bars = FloatArray(bucketCount) { -1f }
    if (durationMs <= 0 || bucketCount <= 0 || cells.size <= 0) return bars

    val rmsValues = FloatArray(bucketCount)
    val known = BooleanArray(bucketCount)
    var maxRms = 0f

    for (i in 0 until bucketCount) {
        val startMs = i.toDouble() * durationMs / bucketCount
        val endMs = (i + 1).toDouble() * durationMs / bucketCount
        val firstCell = (startMs / WAVEFORM_CELL_MS).toInt().coerceAtLeast(0)
        val lastCell = (ceil(endMs / WAVEFORM_CELL_MS).toInt() - 1).coerceAtMost(cells.size - 1)
        if (firstCell > lastCell) continue

        var sum = 0.0
        var count = 0L
        for (c in firstCell..lastCell) {
            val n = cells.countAt(c)
            if (n > 0L) {
                sum += cells.sumAt(c)
                count += n
            }
        }
        if (count > 0L) {
            val rms = sqrt(sum / count).toFloat()
            rmsValues[i] = rms
            known[i] = true
            if (rms > maxRms) maxRms = rms
        }
    }

    if (maxRms <= 1e-5f) {
        for (i in 0 until bucketCount) {
            if (known[i]) bars[i] = 0f
        }
    } else {
        for (i in 0 until bucketCount) {
            if (known[i]) bars[i] = (rmsValues[i] / maxRms).coerceIn(0f, 1f)
        }
    }
    return bars
}

/** 从本地音频文件离线解码出整首歌的波形。 */
internal object WaveformDecoder {
    data class Result(val bars: FloatArray, val durationMs: Long)

    suspend fun decode(
        context: Context,
        source: String,
        bucketCount: Int = WAVEFORM_BUCKETS
    ): Result? = withContext(Dispatchers.IO) {
        decodeBlocking(context, source, bucketCount)
    }

    private fun decodeBlocking(context: Context, source: String, bucketCount: Int): Result? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            when {
                source.startsWith("content://") ->
                    extractor.setDataSource(context, Uri.parse(source), null)
                source.startsWith("file://") ->
                    extractor.setDataSource(Uri.parse(source).path ?: return null)
                else -> extractor.setDataSource(source)
            }

            var audioTrack = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    trackFormat = format
                    break
                }
            }
            val format = trackFormat
            if (audioTrack < 0 || format == null) return null
            extractor.selectTrack(audioTrack)

            val declaredDurationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            val cells = WaveformCells()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var decodedUs = 0.0
            var unsupported = false
            var lastProgressAt = System.nanoTime()

            while (!outputDone) {
                var progressed = false

                if (!inputDone) {
                    val inputIndex = decoder.dequeueInputBuffer(10_000L)
                    if (inputIndex >= 0) {
                        val inputBuffer = decoder.getInputBuffer(inputIndex)
                        if (inputBuffer == null) {
                            inputDone = true
                        } else {
                            inputBuffer.clear()
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    sampleSize,
                                    extractor.sampleTime,
                                    0
                                )
                                extractor.advance()
                            }
                            progressed = true
                        }
                    }
                }

                val outputIndex = decoder.dequeueOutputBuffer(info, 10_000L)
                when {
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        // 下一轮从 decoder.outputFormat 读取新的采样参数
                    }

                    outputIndex >= 0 -> {
                        progressed = true
                        if (info.size > 0) {
                            val outputFormat = decoder.outputFormat
                            val sampleRate = outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            val channelCount = outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            val encoding = if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            } else {
                                AudioFormat.ENCODING_PCM_16BIT
                            }
                            val outputBuffer = decoder.getOutputBuffer(outputIndex)
                            if (outputBuffer != null) {
                                outputBuffer.position(info.offset)
                                outputBuffer.limit(
                                    minOf(info.offset + info.size, outputBuffer.capacity())
                                )
                                val frames = accumulatePcm(
                                    outputBuffer,
                                    sampleRate,
                                    channelCount,
                                    encoding,
                                    cells,
                                    decodedUs
                                )
                                if (frames > 0L) {
                                    decodedUs += frames * 1_000_000.0 / sampleRate
                                } else if (encoding != C.ENCODING_PCM_8BIT &&
                                    encoding != C.ENCODING_PCM_16BIT &&
                                    encoding != C.ENCODING_PCM_24BIT &&
                                    encoding != C.ENCODING_PCM_32BIT &&
                                    encoding != C.ENCODING_PCM_FLOAT
                                ) {
                                    unsupported = true
                                }
                            }
                        }
                        decoder.releaseOutputBuffer(outputIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }

                if (unsupported) return null
                if (progressed) {
                    lastProgressAt = System.nanoTime()
                } else if (System.nanoTime() - lastProgressAt > 5_000_000_000L) {
                    Log.w("WaveformDecoder", "解码超时: $source")
                    return null
                }
            }

            if (cells.size <= 0) return null
            // 文件被截断时宁可不展示，也不要把半截波形当成整曲缓存下来。
            if (declaredDurationUs > 0 && decodedUs > 0 &&
                decodedUs < declaredDurationUs * 0.5
            ) {
                Log.w("WaveformDecoder", "解码时长明显不足: $source")
                return null
            }

            val decodedDurationMs = (decodedUs / 1000.0).toLong()
            val durationMs = if (declaredDurationUs > 0) {
                declaredDurationUs / 1000L
            } else {
                decodedDurationMs
            }
            if (durationMs <= 0) return null
            val bars = barsFromCells(cells, durationMs, bucketCount)
            if (bars.none { it >= 0f }) return null
            return Result(bars, durationMs)
        } catch (t: Throwable) {
            Log.w("WaveformDecoder", "解码失败: $source", t)
            return null
        } finally {
            codec?.let { decoder ->
                runCatching { decoder.stop() }
                runCatching { decoder.release() }
            }
            runCatching { extractor.release() }
        }
    }
}
