package com.alekseevich47.notes.stt

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import com.alekseevich47.notes.data.audio.Pcm
import com.alekseevich47.notes.data.audio.SoftBeep
import com.alekseevich47.notes.data.audio.WavWriter
import com.alekseevich47.notes.data.download.ModelDownloadManager
import com.alekseevich47.notes.data.download.ModelKind
import com.alekseevich47.notes.data.repository.NotesRepository
import com.alekseevich47.notes.data.secure.NotesPrefs
import com.alekseevich47.notes.data.secure.SecureSettingsStore
import com.alekseevich47.notes.domain.MicPhase
import com.alekseevich47.notes.domain.NoteDocument
import com.alekseevich47.notes.log.AppLog
import com.alekseevich47.notes.service.ModelWarmupService
import com.alekseevich47.notes.ui.widgets.WidgetUpdater
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineStream
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

@Singleton
class RecordingSession @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: NotesRepository,
    private val models: ModelDownloadManager,
    private val settings: SecureSettingsStore,
) {
    private val _phase = MutableStateFlow(MicPhase.IDLE)
    private val _level = MutableStateFlow(0f)
    private val _text = MutableStateFlow("")
    private val _noteId = MutableStateFlow<Long?>(null)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    val phase: StateFlow<MicPhase> = _phase.asStateFlow()
    val level: StateFlow<Float> = _level.asStateFlow()
    val liveText: StateFlow<String> = _text.asStateFlow()
    val lastNoteId: StateFlow<Long?> = _noteId.asStateFlow()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val stopRequested = AtomicBoolean(false)
    private var active: CompletableDeferred<Unit>? = null
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var toneJob: Job? = null

    val isBusy: Boolean
        get() = _phase.value == MicPhase.RECORDING || _phase.value == MicPhase.PROCESSING

    fun requestStop() {
        stopRequested.set(true)
        AppLog.i(TAG, "stop requested phase=${_phase.value}")
    }

    suspend fun recordAndSave(): Long? {
        if (isBusy) {
            AppLog.i(TAG, "recordAndSave busy phase=${_phase.value}")
            active?.await()
            return _noteId.value
        }
        val gate = CompletableDeferred<Unit>()
        active = gate
        stopRequested.set(false)
        _noteId.value = null
        _text.value = ""
        _level.value = 0f
        warnIfLowSpace()
        var noteId: Long? = null
        var audioBase: String? = null
        var startedAt = 0L
        try {
            startedAt = SystemClock.elapsedRealtime()
            AppLog.i(TAG, "start requested")
            _phase.value = MicPhase.RECORDING
            AppLog.i(TAG, "phase RECORDING")
            pushWidgets()
            val recordingsDir = File(context.filesDir, "recordings")
            if (!recordingsDir.exists()) {
                check(recordingsDir.mkdirs() || recordingsDir.isDirectory) {
                    "Не удалось создать папку записей"
                }
            }
            val file = File(recordingsDir, "note-${System.currentTimeMillis()}.wav")
            audioBase = file.name
            val stack = NotesPrefs.stackOf(settings.recognizer.value)
            val tuning = RecognitionTuning.read(NotesPrefs.open(context))
            var toneSlot: ModelLoadSlot<OnlineRecognizer>? = null
            var toneLoad: Job? = null
            var gigaSlot: ModelLoadSlot<OfflineRecognizer>? = null
            var gigaLoad: Job? = null
            var borrowedTone: OnlineRecognizer? = null
            var borrowedGiga: OfflineRecognizer? = null
            var live: LiveGiga? = null
            var freezeLiveText = false
            val captured = try {
                // The WAV starts as soon as the beep has been kicked off. A warm
                // model is borrowed; otherwise it loads beside the write.
                // If a task killer dropped the warmup process, start it again so
                // the ongoing notification shows. Do not wait for that load.
                if (
                    settings.warmupOnBoot.value &&
                    !WarmEngines.toneReady() &&
                    !WarmEngines.gigaReady()
                ) {
                    ModelWarmupService.start(context)
                }
                when (MicRouting.liveMode(stack, settings.warmupOnBoot.value)) {
                    LiveMode.TONE_COLD -> {
                        freezeLiveText = true
                        _text.value = MicRouting.COLD_TONE_TEXT
                        pushWidgets()
                        AppLog.i(TAG, "model ready elapsedMs=${elapsedSince(startedAt)} skipped=warmup")
                        AppLog.i(TAG, "route=hint")
                    }
                    LiveMode.GIGA_V4 -> {
                        val installed = withContext(Dispatchers.IO) { models.isInstalled(ModelKind.GIGA_V4) }
                        val enabled = settings.isModelEnabled(ModelKind.GIGA_V4)
                        live = LiveGiga(
                            tuning = tuning,
                            vadFile = EngineDirector.installedFile(models, ModelKind.SILERO_VAD, "silero_vad.onnx"),
                            denoiseFile = denoiseFile(tuning),
                            onText = { value ->
                                _text.value = value
                                pushWidgets()
                            },
                        )
                        if (!models.isInstalled(ModelKind.SILERO_VAD)) models.start(ModelKind.SILERO_VAD)
                        if (!installed || !enabled) {
                            AppLog.i(TAG, "model ready elapsedMs=${elapsedSince(startedAt)} skipped=giga-v4")
                            _messages.tryEmit("Скачайте GigaAM v4 в настройках, чтобы видеть текст во время записи.")
                        } else {
                            val warm = WarmEngines.borrowGiga()
                            if (warm != null) {
                                borrowedGiga = warm
                                live?.attach(warm)
                                AppLog.i(TAG, "model ready elapsedMs=${elapsedSince(startedAt)} warm=v4")
                            } else {
                                val slot = ModelLoadSlot<OfflineRecognizer>()
                                gigaSlot = slot
                                gigaLoad = loadGiga(slot, startedAt, tuning)
                            }
                        }
                    }
                    LiveMode.TONE_WARM -> {
                        val toneInstalled = withContext(Dispatchers.IO) { models.isInstalled(ModelKind.T_ONE) }
                        val toneEnabled = settings.isModelEnabled(ModelKind.T_ONE)
                        val warm = if (toneEnabled && toneInstalled) WarmEngines.borrowTone() else null
                        if (warm != null) {
                            borrowedTone = warm
                            AppLog.i(TAG, "model ready elapsedMs=${elapsedSince(startedAt)} warm=1")
                        } else {
                            when (MicRouting.toneStartup(toneInstalled, toneEnabled)) {
                                ToneStartup.PARALLEL -> {
                                    val slot = ModelLoadSlot<OnlineRecognizer>()
                                    toneSlot = slot
                                    toneLoad = loadTone(slot, startedAt)
                                }
                                ToneStartup.SKIP -> {
                                    val elapsed = elapsedSince(startedAt)
                                    val why = if (toneInstalled) "disabled" else "absent"
                                    AppLog.i(TAG, "model ready elapsedMs=$elapsed skipped=$why")
                                    if (toneInstalled && !toneEnabled) AppLog.i(TAG, "route=disabled kind=T_ONE")
                                }
                            }
                        }
                    }
                }
                SoftBeep.play()
                delay(BEEP_GAP_MS)
                withContext(Dispatchers.IO) {
                    capture(file, startedAt, toneSlot, borrowedTone, gigaSlot, borrowedGiga, live, freezeLiveText)
                }
            } finally {
                borrowedTone?.let { WarmEngines.unborrowTone(it) }
                borrowedGiga?.let { WarmEngines.unborrowGiga(it) }
                abandonTone(toneSlot, toneLoad)
                abandonGiga(gigaSlot, gigaLoad)
            }
            _phase.value = MicPhase.PROCESSING
            AppLog.i(TAG, "phase PROCESSING bytes=${file.length()}")
            _level.value = 0f
            pushWidgets()
            val finalized = finalize(file, captured)
            _text.value = finalized
            val document = NoteDocument(text = finalized.trim())
            noteId = repository.create(document = document, audioPath = file.absolutePath)
            _noteId.value = noteId
            _phase.value = MicPhase.DONE
            AppLog.i(TAG, "phase DONE bytes=${file.length()} durationMs=${elapsedSince(startedAt)}")
            pushWidgets()
            delay(800)
            _phase.value = MicPhase.IDLE
            AppLog.i(TAG, "phase IDLE")
            _level.value = 0f
            pushWidgets()
        } catch (error: Throwable) {
            val elapsed = elapsedSince(startedAt)
            if (error is kotlinx.coroutines.CancellationException) {
                AppLog.i(TAG, "phase IDLE cancelled durationMs=$elapsed")
            } else {
                AppLog.e(TAG, "phase IDLE recording failed file=${audioBase ?: "-"} durationMs=$elapsed", error)
            }
            _messages.tryEmit(error.message ?: "Не удалось записать заметку")
            _phase.value = MicPhase.IDLE
            _level.value = 0f
            pushWidgets()
        } finally {
            gate.complete(Unit)
            active = null
            stopRequested.set(false)
        }
        return noteId
    }

    private fun loadTone(slot: ModelLoadSlot<OnlineRecognizer>, startedAt: Long): Job {
        toneJob?.cancel()
        val job = background.launch {
            val scope = this
            var owned: OnlineRecognizer? = null
            var reported = false
            try {
                SherpaLoadLock.mutex.withLock {
                    if (!scope.isActive) {
                        AppLog.i(TAG, "model ready elapsedMs=${elapsedSince(startedAt)} discarded=1")
                        reported = true
                        return@withLock
                    }
                    owned = runCatching {
                        SherpaEngines.onlineTone(models.directory(ModelKind.T_ONE))
                    }.onFailure { error ->
                        AppLog.e(TAG, "tone load failed", error)
                    }.getOrNull()
                    val elapsed = elapsedSince(startedAt)
                    if (slot.publish(owned)) {
                        AppLog.i(TAG, "model ready elapsedMs=$elapsed ok=${owned != null}")
                        owned = null
                    } else {
                        AppLog.i(TAG, "model ready elapsedMs=$elapsed discarded=1")
                    }
                    reported = true
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                if (!reported) AppLog.i(TAG, "model ready elapsedMs=${elapsedSince(startedAt)} discarded=1")
                throw error
            } finally {
                runCatching { owned?.release() }
            }
        }
        toneJob = job
        return job
    }

    private fun abandonTone(slot: ModelLoadSlot<OnlineRecognizer>?, job: Job?) {
        val leftover = slot?.close()
        runCatching { leftover?.release() }
        job?.cancel()
    }

    private fun loadGiga(
        slot: ModelLoadSlot<OfflineRecognizer>,
        startedAt: Long,
        tuning: RecognitionTuning.Values,
    ): Job {
        return background.launch {
            val scope = this
            var owned: OfflineRecognizer? = null
            var reported = false
            try {
                SherpaLoadLock.mutex.withLock {
                    if (!scope.isActive) {
                        AppLog.i(TAG, "model ready elapsedMs=${elapsedSince(startedAt)} discarded=1")
                        reported = true
                        return@withLock
                    }
                    owned = runCatching {
                        SherpaEngines.offlineGiga(models.directory(ModelKind.GIGA_V4), tuning)
                    }.onFailure { error ->
                        AppLog.e(TAG, "giga v4 load failed", error)
                    }.getOrNull()
                    val elapsed = elapsedSince(startedAt)
                    if (slot.publish(owned)) {
                        AppLog.i(TAG, "model ready elapsedMs=$elapsed ok=${owned != null} kind=GIGA_V4")
                        owned = null
                    } else {
                        AppLog.i(TAG, "model ready elapsedMs=$elapsed discarded=1")
                    }
                    reported = true
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                if (!reported) AppLog.i(TAG, "model ready elapsedMs=${elapsedSince(startedAt)} discarded=1")
                throw error
            } finally {
                runCatching { owned?.release() }
            }
        }
    }

    private fun abandonGiga(slot: ModelLoadSlot<OfflineRecognizer>?, job: Job?) {
        val leftover = slot?.close()
        runCatching { leftover?.release() }
        job?.cancel()
    }

    private fun denoiseFile(tuning: RecognitionTuning.Values): File? {
        val kind = RecognitionTuning.denoiseKind(tuning.denoise) ?: return null
        val name = if (kind == ModelKind.DPDFNET) "dpdfnet2.onnx" else "gtcrn_simple.onnx"
        if (!models.isInstalled(kind)) {
            models.start(kind)
            return null
        }
        return EngineDirector.installedFile(models, kind, name)
    }

    @SuppressLint("MissingPermission")
    private fun capture(
        file: File,
        startedAt: Long,
        tone: ModelLoadSlot<OnlineRecognizer>?,
        sharedTone: OnlineRecognizer?,
        giga: ModelLoadSlot<OfflineRecognizer>?,
        sharedGiga: OfflineRecognizer?,
        live: LiveGiga?,
        freezeLiveText: Boolean,
    ): String {
        var mic = openMic()
        AppLog.i(TAG, "mic opened elapsedMs=${elapsedSince(startedAt)} source=${mic.source}")
        val writer = WavWriter(file)
        var buffer = ByteArray(mic.bufferSize)
        var toneRecognizer: OnlineRecognizer? = null
        var loadedGiga: OfflineRecognizer? = null
        var stream: OnlineStream? = null
        var toneSettled = tone == null
        var gigaSettled = giga == null
        var toneAttached = false
        var liveRoute = when {
            freezeLiveText -> "hint"
            live != null -> "giga-v4"
            sharedTone != null || tone != null -> "tone"
            else -> "file"
        }
        var committed = ""
        var smoothed = 0f
        var wrote = 0
        var strikes = 0
        var reopens = 0
        var heard = false
        var gigaText = ""
        var liveFinished = false
        if (!freezeLiveText && sharedTone != null) {
            val opened = runCatching { sharedTone.createStream() }
                .onFailure { error ->
                    AppLog.e(TAG, "tone stream failed", error)
                }
                .getOrNull()
            if (opened != null) {
                toneRecognizer = sharedTone
                stream = opened
                toneAttached = true
                liveRoute = "tone"
                AppLog.i(TAG, "route=tone warm=1 elapsedMs=${elapsedSince(startedAt)}")
            } else {
                AppLog.i(TAG, "route=file elapsedMs=${elapsedSince(startedAt)}")
                _messages.tryEmit("Модель T-one не открылась. Запись идёт без неё.")
            }
        }
        try {
            while (!stopRequested.get()) {
                val read = mic.record.read(buffer, 0, buffer.size)
                val recording = mic.record.recordingState == AudioRecord.RECORDSTATE_RECORDING
                if (read < 0 || !recording) {
                    strikes++
                    if (strikes < 3) continue
                    strikes = 0
                    if (reopens >= 2) {
                        AppLog.w(TAG, "mic stalled reopens=$reopens read=$read")
                        break
                    }
                    reopens++
                    val reopened = runCatching { reopen(mic) }
                    if (reopened.isFailure) {
                        val error = reopened.exceptionOrNull()
                        AppLog.e(TAG, "mic reopen failed n=$reopens", error)
                        break
                    }
                    mic = reopened.getOrThrow()
                    buffer = ByteArray(mic.bufferSize)
                    AppLog.w(TAG, "mic reopened n=$reopens source=${mic.source}")
                    continue
                }
                strikes = 0
                writer.write(buffer, read)
                wrote += read
                if (!heard && read > 0) {
                    heard = true
                    AppLog.i(TAG, "first pcm elapsedMs=${elapsedSince(startedAt)}")
                }
                val floats = Pcm.toFloats(buffer, read)
                smoothed = smoothed * 0.65f + Pcm.level(floats) * 0.35f
                _level.value = smoothed
                if (!freezeLiveText && !toneSettled && tone != null) {
                    when (val claim = tone.claim()) {
                        ModelLoadSlot.Claim.Pending -> Unit
                        is ModelLoadSlot.Claim.Taken -> {
                            toneSettled = true
                            val recognizer = claim.value
                            val opened = recognizer?.let { ready ->
                                runCatching { ready.createStream() }
                                    .onFailure { error ->
                                        AppLog.e(TAG, "tone stream failed", error)
                                    }
                                    .getOrNull()
                            }
                            if (recognizer != null && opened != null) {
                                toneRecognizer = recognizer
                                stream = opened
                                toneAttached = true
                                liveRoute = "tone"
                                AppLog.i(TAG, "route=tone elapsedMs=${elapsedSince(startedAt)}")
                            } else {
                                if (recognizer != null && recognizer !== sharedTone) {
                                    runCatching { recognizer.release() }
                                }
                                AppLog.i(TAG, "route=file elapsedMs=${elapsedSince(startedAt)}")
                                _messages.tryEmit("Модель T-one не открылась. Запись идёт без неё.")
                            }
                        }
                    }
                }
                if (live != null && !gigaSettled && giga != null) {
                    when (val claim = giga.claim()) {
                        ModelLoadSlot.Claim.Pending -> Unit
                        is ModelLoadSlot.Claim.Taken -> {
                            gigaSettled = true
                            val recognizer = claim.value
                            if (recognizer != null) {
                                loadedGiga = recognizer
                                live.attach(recognizer)
                                liveRoute = "giga-v4"
                                AppLog.i(TAG, "route=giga-v4 elapsedMs=${elapsedSince(startedAt)}")
                            } else {
                                _messages.tryEmit("Модель GigaAM v4 не открылась. Запись идёт без живого текста.")
                            }
                        }
                    }
                }
                live?.accept(floats)
                val activeRecognizer = toneRecognizer
                val activeStream = stream
                if (!freezeLiveText && activeRecognizer != null && activeStream != null) {
                    val fed = feedTone(activeRecognizer, activeStream, floats, finish = false, committed)
                    committed = fed.committed
                    if (fed.failed) {
                        runCatching { activeStream.release() }
                        stream = null
                        if (activeRecognizer !== sharedTone) {
                            runCatching { activeRecognizer.release() }
                        }
                        toneRecognizer = null
                    }
                }
                pushWidgets()
            }
            val closingRecognizer = toneRecognizer
            val closingStream = stream
            if (!freezeLiveText && closingRecognizer != null && closingStream != null) {
                val fed = feedTone(closingRecognizer, closingStream, FloatArray(0), finish = true, committed)
                committed = fed.committed
            }
            if (live != null) {
                gigaText = live.finish()
                liveFinished = true
            }
        } finally {
            if (live != null && !liveFinished) {
                gigaText = runCatching { live.finish() }.getOrDefault(gigaText)
            }
            runCatching { mic.record.stop() }
            runCatching { mic.record.release() }
            runCatching { writer.close() }
            runCatching { stream?.release() }
            if (toneRecognizer != null && toneRecognizer !== sharedTone) {
                runCatching { toneRecognizer?.release() }
            }
            if (loadedGiga != null && loadedGiga !== sharedGiga) {
                runCatching { loadedGiga?.release() }
            }
            val audioMs = wrote * 1000L / (SAMPLE_RATE * 2)
            val attached = if (liveRoute == "tone") " attached=${if (toneAttached) 1 else 0}" else ""
            AppLog.i(
                TAG,
                "capture bytes=$wrote durationMs=$audioMs elapsedMs=${elapsedSince(startedAt)} route=$liveRoute$attached",
            )
        }
        if (freezeLiveText) {
            _text.value = MicRouting.liveLine(LiveMode.TONE_COLD, committed)
            return _text.value
        }
        if (live != null) return gigaText.ifBlank { _text.value }
        return if (toneAttached) LiveTranscript.prefer(committed, _text.value) else _text.value
    }

    private data class ToneFeed(val committed: String, val failed: Boolean)

    /**
     * [committed] stays finalized text. The current hypothesis is only the
     * open segment and is replaced on every decode. It is appended once when
     * the stream endpoints or when capture finishes. [_text] (and therefore
     * the widget) shows the same join, never the partial written back into
     * [committed].
     */
    private fun feedTone(
        recognizer: OnlineRecognizer,
        stream: OnlineStream,
        floats: FloatArray,
        finish: Boolean,
        committed: String,
    ): ToneFeed {
        var next = LiveTranscript(committed = committed)
        var published = false
        val failed = runCatching {
            if (finish) {
                stream.inputFinished()
            } else {
                stream.acceptWaveform(floats, SAMPLE_RATE)
            }
            while (recognizer.isReady(stream)) recognizer.decode(stream)
            val partial = recognizer.getResult(stream).text
            val endpoint = !finish && recognizer.isEndpoint(stream)
            next = next.onPartial(partial)
            if (endpoint || finish) next = next.onEndpoint()
            _text.value = next.display
            published = true
            if (endpoint) recognizer.reset(stream)
        }.onFailure { error ->
            AppLog.e(TAG, "tone decode stopped", error)
        }.isFailure
        val committedOut = if (failed && !published) committed else next.committed
        return ToneFeed(committedOut, failed)
    }

    @SuppressLint("MissingPermission")
    private fun openMic(): OpenMic {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
        )
        var failure = "Не удалось открыть микрофон"
        for (source in sources) {
            val min = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (min <= 0) {
                failure = "Микрофон недоступен"
                continue
            }
            val bufferSize = max(min, SAMPLE_RATE / 5 * 2)
            val recorder = AudioRecord(
                source,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                continue
            }
            val started = runCatching { recorder.startRecording() }.isSuccess &&
                recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING
            if (!started) {
                recorder.release()
                failure = "Микрофон занят"
                continue
            }
            return OpenMic(recorder, bufferSize, sourceLabel(source))
        }
        error(failure)
    }

    private fun sourceLabel(source: Int): String {
        return when (source) {
            MediaRecorder.AudioSource.VOICE_RECOGNITION -> "voice"
            MediaRecorder.AudioSource.MIC -> "mic"
            else -> "source-$source"
        }
    }

    private fun reopen(current: OpenMic): OpenMic {
        runCatching { current.record.stop() }
        current.record.release()
        return openMic()
    }

    private data class OpenMic(val record: AudioRecord, val bufferSize: Int, val source: String)

    /** Same final pass as a recording, for a file the user picked or received. */
    suspend fun transcribeExisting(file: File): String {
        if (isBusy) return ""
        return finalize(file, "")
    }

    private suspend fun finalize(file: File, live: String): String {
        val fallback = live.trim()
        val stack = NotesPrefs.stackOf(settings.recognizer.value)
        val kind = if (stack == NotesPrefs.STACK_V4) ModelKind.GIGA_V4 else ModelKind.GIGA_AM
        val installed = models.isInstalled(kind)
        val enabled = settings.isModelEnabled(kind)
        if (installed && !enabled) AppLog.i(TAG, "route=disabled kind=$kind")
        if (!MicRouting.useGiga(installed, enabled) || !file.exists() || file.length() < 44) {
            return fallback
        }
        if (!models.isInstalled(ModelKind.SILERO_VAD)) models.start(ModelKind.SILERO_VAD)
        val tuning = RecognitionTuning.read(NotesPrefs.open(context))
        AppLog.i(TAG, "route=giga kind=$kind bytes=${file.length()}")
        val borrowed = WarmEngines.borrowGiga()
        val recognizer = if (borrowed != null) {
            borrowed
        } else {
            try {
                withContext(Dispatchers.Default) {
                    SherpaLoadLock.mutex.withLock {
                        SherpaEngines.offlineGiga(models.directory(kind), tuning)
                    }
                }
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                AppLog.e(TAG, "giga failed", error)
                null
            }
        }
        if (recognizer == null) {
            AppLog.w(TAG, "giga failed")
            return fallback
        }
        return try {
            val text = withContext(Dispatchers.Default) {
                SherpaLoadLock.mutex.withLock {
                    SherpaEngines.transcribeFile(
                        recognizer = recognizer,
                        wavPath = file.absolutePath,
                        tuning = tuning,
                        vadFile = EngineDirector.installedFile(models, ModelKind.SILERO_VAD, "silero_vad.onnx"),
                        denoiseFile = denoiseFile(tuning),
                    )
                }
            }
            text.ifBlank { fallback }
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            AppLog.e(TAG, "giga failed", error)
            fallback
        } finally {
            if (borrowed != null) {
                WarmEngines.unborrowGiga(borrowed)
            } else {
                runCatching { recognizer.release() }
            }
        }
    }

    private var lastWidgetAt = 0L

    private fun pushWidgets() {
        val now = SystemClock.elapsedRealtime()
        val phase = _phase.value
        if (phase == MicPhase.RECORDING && now - lastWidgetAt < 120) return
        lastWidgetAt = now
        WidgetUpdater.push(context, phase, _level.value, _text.value)
    }

    private fun elapsedSince(startedAt: Long): Long {
        return if (startedAt == 0L) 0L else SystemClock.elapsedRealtime() - startedAt
    }

    /** One stat of filesDir. Does not cancel the recording or walk model folders. */
    private fun warnIfLowSpace() {
        background.launch(Dispatchers.IO) {
            val free = runCatching { context.filesDir.usableSpace }.getOrNull() ?: return@launch
            if (free < LOW_SPACE_BYTES) {
                AppLog.w(TAG, "low space freeMb=${free / (1024 * 1024)}")
            }
        }
    }

    private companion object {
        const val TAG = "RecordingSession"
        const val SAMPLE_RATE = 16_000
        const val BEEP_GAP_MS = 80L
        const val LOW_SPACE_BYTES = 100L * 1024L * 1024L
    }
}
