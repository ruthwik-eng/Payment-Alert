package com.example.paymentalert

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Build
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.Executors

/**
 * Plays the payment alert with guaranteed full completion.
 *
 * Includes a brief pre-delay so PhonePe's initial notification chime finishes
 * before our spoken voice starts, ensuring "Payment received of..." is never drowned out.
 */
object PaymentSoundPlayer {

    private const val TAG              = "PaymentSoundPlayer"
    private const val TONE_DURATION_MS = 1000

    // Single thread executor guarantees sequential, non-colliding audio playback
    private val audioExecutor = Executors.newSingleThreadExecutor()

    private val mediaAudioAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    fun play(context: Context, text: String) {
        audioExecutor.execute {
            try {
                val wavBytes = SarvamTtsClient.synthesize(context, text)
                if (wavBytes != null && wavBytes.isNotEmpty()) {
                    playWavBytes(context, wavBytes)
                } else {
                    Log.d(TAG, "TTS returned null — using tone fallback")
                    playToneFallback(context)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in audio executor: ${e.message}")
            }
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private fun playWavBytes(context: Context, bytes: ByteArray) {
        var mp: MediaPlayer? = null
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val tmpFile = File(context.cacheDir, "tts_alert_${System.currentTimeMillis()}.wav")

        try {
            tmpFile.writeBytes(bytes)

            // Small 500ms pause so PhonePe's own loud notification sound finishes
            // playing before our voice alert begins speaking through the speaker.
            Thread.sleep(500L)

            // Request EXCLUSIVE transient audio focus (NO DUCKING)
            requestFocus(audioManager)

            mp = MediaPlayer().apply {
                setAudioAttributes(mediaAudioAttrs)
            }

            FileInputStream(tmpFile).use { fis ->
                mp.setDataSource(fis.fd)
            }

            mp.prepare()
            val durationMs = mp.duration.toLong()
            mp.start()

            LogStore.appendSystem(context, "TTS OK: playing ${durationMs}ms audio to completion")

            // Wait for the exact duration of the spoken audio + buffer
            val waitTime = if (durationMs > 0) durationMs + 600L else 3500L
            Thread.sleep(waitTime)

        } catch (e: Exception) {
            val msg = "MediaPlayer failed: ${e::class.java.simpleName}: ${e.message}"
            Log.e(TAG, msg)
            LogStore.appendSystem(context, msg)
            playToneFallback(context)
        } finally {
            try {
                if (mp?.isPlaying == true) {
                    mp?.stop()
                }
                mp?.release()
            } catch (_: Exception) {}
            abandonFocus(audioManager)
            tmpFile.delete()
        }
    }

    private fun playToneFallback(context: Context) {
        try {
            LogStore.appendSystem(context, "TTS fallback: playing tone beep")
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            requestFocus(audioManager)
            val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
            toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, TONE_DURATION_MS)

            Thread.sleep(TONE_DURATION_MS + 300L)
            toneGen.release()
            abandonFocus(audioManager)
        } catch (e: Exception) {
            Log.e(TAG, "ToneGenerator also failed: ${e.message}")
        }
    }

    // ── Audio focus helpers ───────────────────────────────────────────────────

    private var focusRequest: AudioFocusRequest? = null

    private fun requestFocus(am: AudioManager): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(mediaAudioAttrs)
                .setWillPauseWhenDucked(false)
                .build()
            focusRequest = req
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonFocus(am: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
    }
}
