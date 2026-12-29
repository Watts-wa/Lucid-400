package com.example.lucid400.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * A compact mechanical shutter sound synthesizer. The short WAV file is generated locally (no
 * third-party audio assets) and played through SoundPool at low latency when the shutter is pressed.
 */
class ShutterSound(context: Context) {
    private val appContext = context.applicationContext
    private var soundPool: SoundPool? = null
    private var shutterId = 0

    init {
        try {
            soundPool = SoundPool.Builder()
                .setMaxStreams(3)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()
            val shutter = ensureWavFile("lucid_shutter_v1.wav", buildShutterPcm())
            shutterId = soundPool?.load(shutter.absolutePath, 1) ?: 0
        } catch (t: Throwable) {
            Log.w(TAG, "sound init failed", t)
        }
    }

    fun playShutter(enabled: Boolean) {
        if (!enabled) return
        play(shutterId, 0.85f, 1f)
    }

    fun release() {
        runCatching { soundPool?.release() }
        soundPool = null
    }

    private fun play(id: Int, volume: Float, rate: Float) {
        if (id == 0) return
        runCatching { soundPool?.play(id, volume, volume, 1, 0, rate) }
    }

    private fun ensureWavFile(name: String, pcm: ShortArray): File {
        val file = File(appContext.cacheDir, name)
        if (file.exists() && file.length() > 1000) return file
        val out = ByteArrayOutputStream(pcm.size * 2 + 64)
        val sampleRate = SAMPLE_RATE
        val dataSize = pcm.size * 2
        fun intLE(v: Int) {
            out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
            out.write((v ushr 16) and 0xFF); out.write((v ushr 24) and 0xFF)
        }
        fun shortLE(v: Int) { out.write(v and 0xFF); out.write((v ushr 8) and 0xFF) }
        out.write("RIFF".toByteArray(Charsets.US_ASCII)); intLE(36 + dataSize)
        out.write("WAVE".toByteArray(Charsets.US_ASCII))
        out.write("fmt ".toByteArray(Charsets.US_ASCII)); intLE(16); shortLE(1); shortLE(1)
        intLE(sampleRate); intLE(sampleRate * 2); shortLE(2); shortLE(16)
        out.write("data".toByteArray(Charsets.US_ASCII)); intLE(dataSize)
        for (s in pcm) shortLE(s.toInt())
        file.writeBytes(out.toByteArray())
        return file
    }

    /** Two-stage SLR-like click: mirror slap followed by the shutter curtain thunk. */
    private fun buildShutterPcm(): ShortArray {
        val duration = 0.24
        val total = (SAMPLE_RATE * duration).toInt()
        val pcm = ShortArray(total)
        val rng = Random(400)
        var noise1 = 0f
        var noise2 = 0f
        var lp = 0f
        for (i in 0 until total) {
            val t = i.toFloat() / SAMPLE_RATE
            // Quiet motor whir before the first click (0..45 ms).
            val whir = if (t < 0.045f) {
                ((sin(2.0 * PI * 92.0 * t) * 0.045 + sin(2.0 * PI * 184.0 * t) * 0.02) * (t / 0.045f).coerceIn(0f, 1f)).toFloat()
            } else 0f
            // Click 1: bright short impulse.
            val t1 = t
            val e1 = if (t1 >= 0f) exp(-t1 / 0.0105) else 0.0
            val click1 = (rng.nextFloat() * 2f - 1f) * e1 * 0.62
            var click2 = 0.0
            val t2 = t - 0.060
            if (t2 >= 0.0) {
                val e2 = exp(-t2 / 0.015)
                val lowThunk = sin(2.0 * PI * 150.0 * t2) * exp(-t2 / 0.036) * 0.75
                val mid = sin(2.0 * PI * 420.0 * t2) * exp(-t2 / 0.025) * 0.28
                click2 = (rng.nextFloat() * 2f - 1f) * e2 * 0.45 + lowThunk + mid
            }
            noise1 = noise1 * 0.45f + (rng.nextFloat() * 2f - 1f) * 0.55f
            val bright = (rng.nextFloat() * 2f - 1f) * 0.55f
            val body = (noise1 * 0.6f + bright * 0.4f)
            noise2 = noise2 * 0.92f + body * 0.08f
            val tail = (noise2 * exp(-t / 0.09) * 0.18).toFloat()
            lp = lp * 0.7f + (click1.toFloat() + click2.toFloat() + tail) * 0.3f
            val s = (lp + whir).coerceIn(-1f, 1f)
            pcm[i] = (s * 32000f).toInt().toShort()
        }
        // Soft fade-out to avoid a trailing click at the file end.
        val fade = (SAMPLE_RATE * 0.02).toInt()
        for (i in 0 until fade) {
            val g = 1f - i.toFloat() / fade
            pcm[total - fade + i] = (pcm[total - fade + i] * g).toInt().toShort()
        }
        return pcm
    }

    /** Ratchet clicks and a short film-wind slur. */
    private fun buildAdvancePcm(): ShortArray {
        val duration = 0.30
        val total = (SAMPLE_RATE * duration).toInt()
        val pcm = ShortArray(total)
        val rng = Random(401)
        val clickTimes = doubleArrayOf(0.0, 0.055, 0.108, 0.160, 0.215)
        var lowNoise = 0f
        var bandNoise = 0f
        for (i in 0 until total) {
            val t = i.toFloat() / SAMPLE_RATE
            var sample = 0.0
            // Winding emulsion transport noise.
            val windEnv = if (t in 0.02..0.22) sin(PI * (t - 0.02) / 0.20).coerceAtLeast(0.0) else 0.0
            val white = rng.nextFloat() * 2f - 1f
            lowNoise = lowNoise * 0.82f + white * 0.18f
            bandNoise = bandNoise * 0.55f + white * 0.45f
            sample += (lowNoise * 0.55f + (bandNoise - lowNoise) * 0.35f) * windEnv * 0.16
            // Ratchet pawl clicks.
            for (ct in clickTimes) {
                val dt = t - ct
                if (dt >= 0.0 && dt < 0.035) {
                    val env = exp(-dt / 0.0038)
                    sample += white * env * 0.38 + sin(2.0 * PI * (1900.0 + 300.0 * ct / 0.215) * dt) * env * 0.30
                }
            }
            val s = sample.coerceIn(-1.0, 1.0)
            pcm[i] = (s * 30000f).toInt().toShort()
        }
        val fade = (SAMPLE_RATE * 0.025).toInt()
        for (i in 0 until fade) {
            val g = 1f - i.toFloat() / fade
            pcm[total - fade + i] = (pcm[total - fade + i] * g).toInt().toShort()
        }
        return pcm
    }

    companion object {
        private const val TAG = "LucidSound"
        private const val SAMPLE_RATE = 44100
    }
}
