package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class P21SoundFx {
  @Volatile
  var enabled: Boolean = true

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun playClick() {
    if (!enabled) return
    scope.launch { playTone(520.0, 45, 0.25f) }
  }

  fun playSuccess() {
    if (!enabled) return
    scope.launch {
      playTone(587.0, 85, 0.35f)
      delay(70)
      playTone(880.0, 130, 0.4f)
    }
  }

  fun playError() {
    if (!enabled) return
    scope.launch { playTone(190.0, 140, 0.35f) }
  }

  fun playWin() {
    if (!enabled) return
    scope.launch {
      val freqs = listOf(523.0, 659.0, 784.0, 1046.0)
      for (f in freqs) {
        playTone(f, 140, 0.38f)
        delay(95)
      }
    }
  }

  private fun playTone(freqHz: Double, durationMs: Int, volume: Float) {
    try {
      val sampleRate = 22050
      val count = (sampleRate * durationMs / 1000).coerceAtLeast(1)
      val samples = ShortArray(count)
      for (i in 0 until count) {
        val env = 1.0 - (i.toDouble() / count.toDouble())
        val angle = 2.0 * PI * i * freqHz / sampleRate
        samples[i] = (sin(angle) * env * Short.MAX_VALUE * volume).toInt().toShort()
      }
      val track = AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(samples.size * 2)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()

      track.write(samples, 0, samples.size)
      track.play()
      Thread.sleep(durationMs.toLong() + 20L)
      track.release()
    } catch (_: Throwable) {
      // Ignore audio failures on headless test environments
    }
  }
}
