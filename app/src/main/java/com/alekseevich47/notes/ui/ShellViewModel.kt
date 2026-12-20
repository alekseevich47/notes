package com.alekseevich47.notes.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alekseevich47.notes.data.repository.NotesRepository
import com.alekseevich47.notes.data.secure.InfoNoticeStore
import com.alekseevich47.notes.domain.MicPhase
import com.alekseevich47.notes.domain.NoteDocument
import com.alekseevich47.notes.log.AppLog
import com.alekseevich47.notes.service.PlaybackService
import com.alekseevich47.notes.service.RecordingService
import com.alekseevich47.notes.stt.AudioImport
import com.alekseevich47.notes.stt.RecordingSession
import com.alekseevich47.notes.ui.legal.TermsOfUse
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class Screen { LIST, SETTINGS, EDITOR }

data class ShellUi(
    val screen: Screen = Screen.LIST,
    val editorId: Long? = null,
)

@HiltViewModel
class ShellViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: NotesRepository,
    val session: RecordingSession,
    private val infoNotices: InfoNoticeStore,
    private val audioImport: AudioImport,
) : ViewModel() {
    private val _ui = MutableStateFlow(ShellUi())
    val ui: StateFlow<ShellUi> = _ui.asStateFlow()
    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()
    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()
    val infoPending: StateFlow<Int?> = infoNotices.pendingId
    val acceptedTerms: StateFlow<String?> = infoNotices.acceptedTerms

    init {
        AppLog.i(TAG, "screen enter ${Screen.LIST}")
        viewModelScope.launch {
            session.messages.collect { message -> _toast.value = message }
        }
    }

    fun showList() = navigate(Screen.LIST) { it.copy(screen = Screen.LIST) }
    fun showSettings() = navigate(Screen.SETTINGS) { it.copy(screen = Screen.SETTINGS) }

    fun openEditor(id: Long) = navigate(Screen.EDITOR) { it.copy(screen = Screen.EDITOR, editorId = id) }

    private fun navigate(next: Screen, reduce: (ShellUi) -> ShellUi) {
        val previous = _ui.value
        _ui.update(reduce)
        val editorChanged = next == Screen.EDITOR && previous.editorId != _ui.value.editorId
        if (previous.screen != next || editorChanged) {
            AppLog.i(TAG, "screen exit ${previous.screen}")
            AppLog.i(TAG, "screen enter $next")
        }
    }

    fun createManual() {
        viewModelScope.launch {
            val id = repository.create()
            openEditor(id)
        }
    }

    fun importShared(uri: Uri) {
        if (_importing.value) return
        viewModelScope.launch {
            if (session.isBusy) {
                toast("Сначала завершите запись")
                return@launch
            }
            _importing.value = true
            try {
                when (val prepared = audioImport.prepare(uri)) {
                    is AudioImport.Outcome.Ready -> {
                        val id = repository.create(
                            document = NoteDocument(text = prepared.text),
                            audioPath = prepared.file.absolutePath,
                        )
                        if (prepared.text.isBlank()) {
                            toast("Аудио сохранено, но модель не вернула текст")
                        }
                        openEditor(id)
                    }
                    AudioImport.Outcome.Busy -> {
                        toast("Сначала завершите запись")
                    }
                    AudioImport.Outcome.Failed -> toast("Не удалось прочитать аудио")
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                AppLog.e(TAG, "import failed", error)
                toast("Не удалось прочитать аудио")
            } finally {
                _importing.value = false
            }
        }
    }

    fun toast(message: String) {
        _toast.value = message
    }

    fun dismissToast() {
        _toast.value = null
    }

    fun acceptInfo(id: Int) {
        infoNotices.markSeen(id, TermsOfUse.VERSION)
        AppLog.i(TAG, "info accepted id=$id terms=${TermsOfUse.VERSION}")
    }

    fun acceptTerms() {
        infoNotices.acceptTerms(TermsOfUse.VERSION)
        AppLog.i(TAG, "terms accepted ${TermsOfUse.VERSION}")
    }

    fun toggleRecording() {
        if (session.phase.value == MicPhase.RECORDING) {
            val stop = Intent(context, RecordingService::class.java).setAction(RecordingService.ACTION_STOP)
            context.startService(stop)
        } else if (!session.isBusy) {
            val start = Intent(context, RecordingService::class.java).setAction(RecordingService.ACTION_START)
            ContextCompat.startForegroundService(context, start)
        }
    }

    fun play(noteId: Long, path: String, title: String) {
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_PLAY)
            .putExtra(PlaybackService.EXTRA_NOTE_ID, noteId)
            .putExtra(PlaybackService.EXTRA_PATH, path)
            .putExtra(PlaybackService.EXTRA_TITLE, title)
        ContextCompat.startForegroundService(context, intent)
    }

    fun onNoteReady(id: Long?) {
        if (id != null && session.phase.value == MicPhase.DONE) openEditor(id)
    }

    private companion object {
        const val TAG = "Shell"
    }
}
