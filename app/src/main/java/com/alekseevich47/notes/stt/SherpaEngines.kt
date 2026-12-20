package com.alekseevich47.notes.stt

import com.alekseevich47.notes.log.AppLog
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiser
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiserConfig
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiserDpdfNetModelConfig
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiserGtcrnModelConfig
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiserModelConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineToneCtcModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import com.k2fsa.sherpa.onnx.WaveReader
import java.io.File
import kotlin.math.min

/** Shared by T-one and GigaAM. At least two threads, never more than four. */
internal fun sherpaNumThreads(processors: Int = Runtime.getRuntime().availableProcessors()): Int {
    return min(4, processors.coerceAtLeast(2))
}

object SherpaEngines {
    private const val TAG = "SherpaEngines"

    fun onlineTone(modelDir: File): OnlineRecognizer? = runCatching {
        val model = File(modelDir, "model.onnx")
        val tokens = File(modelDir, "tokens.txt")
        require(model.isFile && tokens.isFile)
        val config = OnlineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = AudioPrep.SAMPLE_RATE, featureDim = 80, dither = 0f),
            modelConfig = OnlineModelConfig(
                toneCtc = OnlineToneCtcModelConfig(model = model.absolutePath),
                tokens = tokens.absolutePath,
                numThreads = sherpaNumThreads(),
                debug = false,
                provider = "cpu",
            ),
            enableEndpoint = true,
            decodingMethod = "greedy_search",
        )
        OnlineRecognizer(assetManager = null, config = config)
    }.onFailure { AppLog.e(TAG, "T-one init failed", it) }.getOrNull()

    fun offlineGiga(modelDir: File, tuning: RecognitionTuning.Values = RecognitionTuning.Values()): OfflineRecognizer? =
        runCatching {
            val encoder = File(modelDir, "encoder.int8.onnx")
            val decoder = File(modelDir, "decoder.onnx")
            val joiner = File(modelDir, "joiner.onnx")
            val tokens = File(modelDir, "tokens.txt")
            require(encoder.isFile && decoder.isFile && joiner.isFile && tokens.isFile)
            val config = OfflineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = AudioPrep.SAMPLE_RATE, featureDim = 64, dither = 0f),
                modelConfig = OfflineModelConfig(
                    transducer = OfflineTransducerModelConfig(
                        encoder = encoder.absolutePath,
                        decoder = decoder.absolutePath,
                        joiner = joiner.absolutePath,
                    ),
                    tokens = tokens.absolutePath,
                    numThreads = sherpaNumThreads(),
                    debug = false,
                    provider = "cpu",
                    modelType = "nemo_transducer",
                ),
                decodingMethod = "modified_beam_search",
                maxActivePaths = tuning.beamPaths,
                hotwordsScore = tuning.hotwordScore,
            )
            OfflineRecognizer(assetManager = null, config = config)
        }.onFailure { AppLog.e(TAG, "GigaAM init failed", it) }.getOrNull()

    fun openVad(model: File, tuning: RecognitionTuning.Values): Vad? = runCatching {
        require(model.isFile && model.length() > 0L)
        Vad(
            assetManager = null,
            config = VadModelConfig(
                sileroVadModelConfig = SileroVadModelConfig(
                    model = model.absolutePath,
                    threshold = tuning.vadThreshold,
                    minSilenceDuration = tuning.vadMinSilenceSec,
                    minSpeechDuration = tuning.vadMinSpeechSec,
                    windowSize = 512,
                    maxSpeechDuration = tuning.vadMaxSpeechSec,
                ),
                sampleRate = AudioPrep.SAMPLE_RATE,
                numThreads = 1,
                provider = "cpu",
                debug = false,
            ),
        )
    }.onFailure { AppLog.e(TAG, "VAD init failed", it) }.getOrNull()

    fun openDenoiser(model: File, denoise: String): OfflineSpeechDenoiser? = runCatching {
        require(model.isFile && model.length() > 0L)
        val models = if (denoise == RecognitionTuning.DENOISE_DPDF) {
            OfflineSpeechDenoiserModelConfig(
                dpdfnet = OfflineSpeechDenoiserDpdfNetModelConfig(model = model.absolutePath),
                numThreads = 1,
                provider = "cpu",
            )
        } else {
            OfflineSpeechDenoiserModelConfig(
                gtcrn = OfflineSpeechDenoiserGtcrnModelConfig(model = model.absolutePath),
                numThreads = 1,
                provider = "cpu",
            )
        }
        OfflineSpeechDenoiser(assetManager = null, config = OfflineSpeechDenoiserConfig(model = models))
    }.onFailure { AppLog.e(TAG, "denoiser init failed", it) }.getOrNull()

    /**
     * Splits a long WAV on speech pauses, prepares each piece, then decodes.
     * One shot of the whole file is what made notes longer than ~30 seconds collapse.
     */
    fun transcribeFile(
        recognizer: OfflineRecognizer,
        wavPath: String,
        tuning: RecognitionTuning.Values,
        vadFile: File?,
        denoiseFile: File?,
    ): String = runCatching {
        val wave = WaveReader.readWave(wavPath)
        val samples = wave.samples
        val sampleRate = wave.sampleRate
        if (samples.isEmpty()) return ""
        val vad = vadFile?.let { openVad(it, tuning) }
        val denoiser = denoiseFile?.let { openDenoiser(it, tuning.denoise) }
        try {
            val pieces = if (vad != null) {
                val detected = vadSegments(vad, samples)
                detected.ifEmpty { AudioPrep.fixedWindows(samples, sampleRate, tuning.vadMaxSpeechSec, tuning.vadMinSpeechSec) }
            } else {
                AudioPrep.fixedWindows(samples, sampleRate, tuning.vadMaxSpeechSec, tuning.vadMinSpeechSec)
            }
            pieces.mapNotNull { piece ->
                decodePrepared(recognizer, piece, sampleRate, tuning, denoiser).ifBlank { null }
            }.joinToString(" ")
        } finally {
            runCatching { vad?.release() }
            runCatching { denoiser?.release() }
        }
    }.onFailure { AppLog.e(TAG, "GigaAM decode failed", it) }.getOrDefault("")

    fun decodePrepared(
        recognizer: OfflineRecognizer,
        samples: FloatArray,
        sampleRate: Int,
        tuning: RecognitionTuning.Values,
        denoiser: OfflineSpeechDenoiser?,
    ): String {
        if (samples.isEmpty()) return ""
        val heard = if (shouldDenoise(samples, tuning, denoiser)) {
            runCatching { denoiser!!.run(samples, sampleRate).samples }.getOrElse { samples }
        } else {
            samples
        }
        val prepared = AudioPrep.prepare(heard, sampleRate, tuning)
        return decodeChunk(recognizer, prepared, sampleRate, tuning.hotwords)
    }

    fun vadSegments(vad: Vad, samples: FloatArray): List<FloatArray> {
        vad.clear()
        val hop = AudioPrep.SAMPLE_RATE / 2
        var offset = 0
        while (offset < samples.size) {
            val end = min(offset + hop, samples.size)
            vad.acceptWaveform(samples.copyOfRange(offset, end))
            offset = end
        }
        vad.flush()
        val minSamples = (0.2f * AudioPrep.SAMPLE_RATE).toInt()
        val out = ArrayList<FloatArray>()
        while (!vad.empty()) {
            val segment = vad.front()
            vad.pop()
            if (segment.samples.size >= minSamples) out.add(segment.samples)
        }
        return out
    }

    private fun shouldDenoise(
        samples: FloatArray,
        tuning: RecognitionTuning.Values,
        denoiser: OfflineSpeechDenoiser?,
    ): Boolean {
        if (denoiser == null) return false
        return when (tuning.denoise) {
            RecognitionTuning.DENOISE_GTCRN, RecognitionTuning.DENOISE_DPDF -> true
            RecognitionTuning.DENOISE_AUTO -> AudioPrep.peak(samples) < AudioPrep.QUIET_PEAK
            else -> false
        }
    }

    private fun decodeChunk(
        recognizer: OfflineRecognizer,
        samples: FloatArray,
        sampleRate: Int,
        hotwords: String,
    ): String {
        val stream = runCatching {
            if (hotwords.isBlank()) recognizer.createStream() else recognizer.createStream(hotwords)
        }.getOrElse { recognizer.createStream() }
        return try {
            stream.acceptWaveform(samples, sampleRate)
            recognizer.decode(stream)
            recognizer.getResult(stream).text.trim()
        } finally {
            stream.release()
        }
    }
}
