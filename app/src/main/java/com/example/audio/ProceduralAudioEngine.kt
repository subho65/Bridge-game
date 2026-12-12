package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Zero-dependency real-time procedural ASMR audio synthesizer built on Android AudioTrack.
 *
 * Synthesizes three tactile acoustic voices in real-time PCM:
 * 1. Soft marimba/pop on ball spawn and wall/train bounces.
 * 2. Crisp, rapid, pitch-ascending wooden tick/clack on slat shatters (rising across combos).
 * 3. Cheerful celebratory chime chord when all slats are smashed and balls reach the jar.
 */
class ProceduralAudioEngine {

    private enum class VoiceType {
        MARIMBA_POP,
        WOOD_TICK,
        CHIME_BELL
    }

    private data class SynthTrigger(
        val type: VoiceType,
        val baseFreq: Float,
        val amplitude: Float,
        val durationSec: Float,
        val delaySamples: Int = 0
    )

    private class ActiveVoice {
        var active = false
        var type = VoiceType.WOOD_TICK
        var baseFreq = 440f
        var amplitude = 0.3f
        var durationSamples = 2000
        var elapsedSamples = 0
        var delaySamples = 0
        var phase1 = 0.0
        var phase2 = 0.0
        var phase3 = 0.0
        var noiseSeed = 1234567
    }

    private val running = AtomicBoolean(false)
    private val muted = AtomicBoolean(false)
    private val triggers = ConcurrentLinkedQueue<SynthTrigger>()
    private var audioThread: Thread? = null

    @Volatile
    private var lastTickTimeMs = 0L

    @Volatile
    private var lastBounceTimeMs = 0L

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val CHUNK_SAMPLES = 512
        private const val MAX_VOICES = 28
        private const val TWO_PI = 2.0 * PI

        // Ascending pentatonic semitone offsets for musical ASMR slat combos
        private val PENTATONIC_OFFSETS = intArrayOf(
            0, 2, 4, 7, 9,
            12, 14, 16, 19, 21,
            24, 26, 28, 31, 33
        )

        // Base frequencies per ramp (Ramp 1..6 gradually brighter)
        private val RAMP_BASE_FREQS = floatArrayOf(
            440f, // Ramp 1
            493.88f, // Ramp 2
            554.37f, // Ramp 3
            622.25f, // Ramp 4
            698.46f, // Ramp 5
            783.99f // Ramp 6
        )

        // Celebratory C-major-9 ascending chime chord frequencies
        private val WIN_CHIME_FREQS = floatArrayOf(
            523.25f, // C5
            659.25f, // E5
            783.99f, // G5
            987.77f, // B5
            1174.66f, // D6
            1567.98f // G6
        )
    }

    /**
     * Unlocks and starts the low-latency PCM synthesis loop on first user interaction.
     */
    fun unlock() {
        if (running.compareAndSet(false, true)) {
            val thread = Thread(::audioLoop, "DropTheBridgeAudioSynth").apply {
                priority = Thread.MAX_PRIORITY
                isDaemon = true
            }
            audioThread = thread
            thread.start()
        }
    }

    fun setMuted(isMuted: Boolean) {
        muted.set(isMuted)
        if (isMuted) {
            triggers.clear()
        }
    }

    fun playSpawnPop() {
        if (muted.get()) return
        unlock()
        triggers.offer(
            SynthTrigger(
                type = VoiceType.MARIMBA_POP,
                baseFreq = 330f + ((System.nanoTime() and 0x1F) * 2.5f),
                amplitude = 0.24f,
                durationSec = 0.11f
            )
        )
    }

    fun playWallBounce(intensity: Float) {
        if (muted.get()) return
        val now = System.currentTimeMillis()
        if (now - lastBounceTimeMs < 32L) return
        lastBounceTimeMs = now
        unlock()

        val clamped = intensity.coerceIn(0.15f, 1.0f)
        triggers.offer(
            SynthTrigger(
                type = VoiceType.MARIMBA_POP,
                baseFreq = 250f + clamped * 145f,
                amplitude = 0.12f + clamped * 0.14f,
                durationSec = 0.085f
            )
        )
    }

    fun playSlatChip(rampIndex: Int) {
        if (muted.get()) return
        val now = System.currentTimeMillis()
        if (now - lastBounceTimeMs < 28L) return
        lastBounceTimeMs = now
        unlock()

        val safeRamp = rampIndex.coerceIn(0, RAMP_BASE_FREQS.lastIndex)
        // Deeper, duller armored wood knock before a tough slat breaks
        val freq = RAMP_BASE_FREQS[safeRamp] * 0.48f
        triggers.offer(
            SynthTrigger(
                type = VoiceType.WOOD_TICK,
                baseFreq = freq,
                amplitude = 0.16f,
                durationSec = 0.032f
            )
        )
    }

    fun playSlatSmash(rampIndex: Int, comboStep: Int) {
        if (muted.get()) return
        val now = System.currentTimeMillis()
        // Keep ultra-fast bursts crisp without audio pile-up
        if (now - lastTickTimeMs < 16L) return
        lastTickTimeMs = now
        unlock()

        val safeRamp = rampIndex.coerceIn(0, RAMP_BASE_FREQS.lastIndex)
        val base = RAMP_BASE_FREQS[safeRamp]
        val scaleIndex = (comboStep / 2).coerceIn(0, PENTATONIC_OFFSETS.lastIndex)
        val semitones = PENTATONIC_OFFSETS[scaleIndex]
        val pitchRatio = 2.0.pow(semitones / 12.0).toFloat()
        val freq = (base * pitchRatio).coerceAtMost(2400f)

        triggers.offer(
            SynthTrigger(
                type = VoiceType.WOOD_TICK,
                baseFreq = freq,
                amplitude = 0.22f,
                durationSec = 0.042f
            )
        )
    }

    fun playWinChime() {
        if (muted.get()) return
        unlock()

        WIN_CHIME_FREQS.forEachIndexed { idx, freq ->
            val staggerSamples = (idx * 0.062f * SAMPLE_RATE).toInt()
            triggers.offer(
                SynthTrigger(
                    type = VoiceType.CHIME_BELL,
                    baseFreq = freq,
                    amplitude = 0.22f,
                    durationSec = 1.45f,
                    delaySamples = staggerSamples
                )
            )
        }
    }

    fun release() {
        running.set(false)
        triggers.clear()
        audioThread?.interrupt()
        audioThread = null
    }

    private fun audioLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) {
            running.set(false)
            return
        }

        val bufferBytes = maxOf(minBufBytes, CHUNK_SAMPLES * 2 * 2)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        } catch (_: Throwable) {
            running.set(false)
            return
        }

        val voices = Array(MAX_VOICES) { ActiveVoice() }
        val pcmChunk = ShortArray(CHUNK_SAMPLES)
        var voiceCursor = 0

        try {
            track.play()

            while (running.get()) {
                // Drain queued synth triggers into pre-allocated voice pool
                while (true) {
                    val trigger = triggers.poll() ?: break
                    val slot = findVoiceSlot(voices, voiceCursor)
                    voiceCursor = (slot + 1) % MAX_VOICES
                    val v = voices[slot]
                    v.active = true
                    v.type = trigger.type
                    v.baseFreq = trigger.baseFreq
                    v.amplitude = trigger.amplitude
                    v.durationSamples = (trigger.durationSec * SAMPLE_RATE).toInt().coerceAtLeast(128)
                    v.elapsedSamples = 0
                    v.delaySamples = trigger.delaySamples
                    v.phase1 = 0.0
                    v.phase2 = 0.0
                    v.phase3 = 0.0
                    v.noiseSeed = (System.nanoTime().toInt() xor (slot * 7919)) or 1
                }

                val isMuted = muted.get()
                var anyActive = false

                for (s in 0 until CHUNK_SAMPLES) {
                    var mix = 0.0

                    if (!isMuted) {
                        for (i in 0 until MAX_VOICES) {
                            val v = voices[i]
                            if (!v.active) continue
                            anyActive = true

                            if (v.delaySamples > 0) {
                                v.delaySamples--
                                continue
                            }

                            val t = v.elapsedSamples.toDouble() / SAMPLE_RATE.toDouble()
                            val sample = when (v.type) {
                                VoiceType.MARIMBA_POP -> renderMarimbaPop(v, t)
                                VoiceType.WOOD_TICK -> renderWoodTick(v, t)
                                VoiceType.CHIME_BELL -> renderChimeBell(v, t)
                            }
                            mix += sample

                            v.elapsedSamples++
                            if (v.elapsedSamples >= v.durationSamples) {
                                v.active = false
                            }
                        }
                    }

                    // Soft tanh saturation prevents harsh digital clipping during dense cascades
                    val limited = tanh(mix * 1.15)
                    pcmChunk[s] = (limited * 30000.0).toInt().coerceIn(-32767, 32767).toShort()
                }

                if (!anyActive && isMuted) {
                    pcmChunk.fill(0)
                }

                val written = track.write(pcmChunk, 0, CHUNK_SAMPLES)
                if (written < 0) break
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } catch (_: Throwable) {
            // Gracefully handle audio device loss
        } finally {
            try {
                track.stop()
            } catch (_: Throwable) {
                // Ignore stop errors
            }
            try {
                track.release()
            } catch (_: Throwable) {
                // Ignore release errors
            }
            running.set(false)
        }
    }

    private fun findVoiceSlot(voices: Array<ActiveVoice>, startCursor: Int): Int {
        for (offset in 0 until MAX_VOICES) {
            val idx = (startCursor + offset) % MAX_VOICES
            if (!voices[idx].active) return idx
        }
        return startCursor
    }

    private fun renderMarimbaPop(v: ActiveVoice, t: Double): Double {
        // Quick downward pitch pop gives that soft rubbery-wood marimba bubble attack
        val freqSweep = v.baseFreq * (1.0 + 0.42 * exp(-t * 110.0))
        v.phase1 += TWO_PI * freqSweep / SAMPLE_RATE
        v.phase2 += TWO_PI * (v.baseFreq * 3.98) / SAMPLE_RATE

        val attack = (t / 0.0025).coerceAtMost(1.0)
        val envFund = exp(-t * 26.0)
        val envHarm = exp(-t * 85.0)

        return v.amplitude * attack * (sin(v.phase1) * envFund * 0.85 + sin(v.phase2) * envHarm * 0.22)
    }

    private fun renderWoodTick(v: ActiveVoice, t: Double): Double {
        // Dual woody resonant modes + ultra-short tactile click burst
        v.phase1 += TWO_PI * v.baseFreq / SAMPLE_RATE
        v.phase2 += TWO_PI * (v.baseFreq * 1.52) / SAMPLE_RATE
        v.phase3 += TWO_PI * (v.baseFreq * 2.74) / SAMPLE_RATE

        val envMain = exp(-t * 78.0)
        val envHigh = exp(-t * 145.0)
        val clickEnv = exp(-t * 620.0)

        // Fast Xorshift PRNG for crisp 2ms wood contact transient
        var x = v.noiseSeed
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        v.noiseSeed = x
        val noise = (x and 0xFFFF) / 32768.0 - 1.0

        val woody = sin(v.phase1) * envMain * 0.68 +
            sin(v.phase2) * envHigh * 0.30 +
            sin(v.phase3) * clickEnv * 0.14 +
            noise * clickEnv * 0.25

        return v.amplitude * woody
    }

    private fun renderChimeBell(v: ActiveVoice, t: Double): Double {
        v.phase1 += TWO_PI * v.baseFreq / SAMPLE_RATE
        v.phase2 += TWO_PI * (v.baseFreq * 2.0) / SAMPLE_RATE
        v.phase3 += TWO_PI * (v.baseFreq * 3.01) / SAMPLE_RATE

        val attack = (t / 0.006).coerceAtMost(1.0)
        val env1 = exp(-t * 2.4)
        val env2 = exp(-t * 4.8)
        val env3 = exp(-t * 8.5)

        val shimmer = sin(v.phase1) * env1 * 0.65 +
            sin(v.phase2) * env2 * 0.24 +
            sin(v.phase3) * env3 * 0.11

        return v.amplitude * attack * shimmer
    }
}
