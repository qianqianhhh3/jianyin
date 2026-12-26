package com.qian.jianyin.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * 挂在音频管线最前面的透传处理器：数据原样交给下游，
 * 同时把原始解码后的 PCM 交给 [WaveformStore] 采集真实波形。
 * 放在 Sonic / 静音跳过之前，所以采样帧数与媒体时间轴一一对应。
 */
@UnstableApi
internal class WaveformAudioProcessor : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_8BIT,
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT -> inputAudioFormat

            else -> AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun onFlush() {
        WaveformStore.onAudioFlush()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes <= 0) return

        // duplicate 只移动副本的位置，原始 buffer 继续原样转给下游
        WaveformStore.onPcm(
            buffer = inputBuffer.duplicate(),
            sampleRate = inputAudioFormat.sampleRate,
            channelCount = inputAudioFormat.channelCount,
            encoding = inputAudioFormat.encoding
        )

        val output = replaceOutputBuffer(bytes)
        output.put(inputBuffer)
        output.flip()
    }
}
