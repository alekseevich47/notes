package com.alekseevich47.notes.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.alekseevich47.notes.ui.theme.NotesFont
import com.alekseevich47.notes.ui.theme.NotesPurple
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.alekseevich47.notes.R
import com.alekseevich47.notes.domain.MicPhase
import com.alekseevich47.notes.player.WaveformAmplitudes
import com.alekseevich47.notes.log.AppLog
import com.alekseevich47.notes.ui.components.AppDialog
import com.alekseevich47.notes.ui.components.AppWallpaper
import com.alekseevich47.notes.ui.components.liquidGlass
import com.alekseevich47.notes.ui.components.rememberAppBackdrop
import com.alekseevich47.notes.ui.components.DateRangeModal
import com.alekseevich47.notes.ui.components.GlassBottomBar
import com.alekseevich47.notes.ui.components.ShellTab
import com.alekseevich47.notes.ui.components.ToastHost
import com.alekseevich47.notes.service.PlaybackService
import com.alekseevich47.notes.ui.legal.InfoDialog
import com.alekseevich47.notes.ui.legal.InfoNotices
import com.alekseevich47.notes.ui.legal.TermsDialog
import com.alekseevich47.notes.ui.legal.TermsOfUse
import com.alekseevich47.notes.ui.legal.TermsUpdateDialog
import com.alekseevich47.notes.ui.reminders.RemindersViewModel
import com.alekseevich47.notes.ui.notes.AiConsentDialog
import com.alekseevich47.notes.ui.notes.EditorScreen
import com.alekseevich47.notes.ui.notes.EditorViewModel
import com.alekseevich47.notes.ui.notes.NotesListScreen
import com.alekseevich47.notes.ui.notes.NotesViewModel
import com.alekseevich47.notes.ui.player.StickyPlayer
import java.io.File
import com.alekseevich47.notes.ui.record.RecordSheet
import com.alekseevich47.notes.ui.settings.SettingsScreen
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import androidx.compose.runtime.CompositionLocalProvider
import com.alekseevich47.notes.ui.components.LocalAppBackdrop
import com.styropyr0.prismal.sources.prismalGlassLayer

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun NotesRoot(
    pendingNoteId: Long?,
    askForMic: Boolean,
    onPendingConsumed: () -> Unit,
    onMicPromptConsumed: () -> Unit,
    openRecording: Boolean = false,
    onOpenRecordingConsumed: () -> Unit = {},
    pendingAudio: Uri? = null,
    pendingAudioToken: Int = 0,
    onPendingAudioConsumed: () -> Unit = {},
    shell: ShellViewModel = hiltViewModel(),
    notesVm: NotesViewModel = hiltViewModel(),
    editorVm: EditorViewModel = hiltViewModel(),
) {
    val ui by shell.ui.collectAsStateWithLifecycle()
    val phase by shell.session.phase.collectAsStateWithLifecycle()
    val lastNote by shell.session.lastNoteId.collectAsStateWithLifecycle()
    val toast by shell.toast.collectAsStateWithLifecycle()
    val importing by shell.importing.collectAsStateWithLifecycle()
    val acceptedTerms by shell.acceptedTerms.collectAsStateWithLifecycle()
    // Playback drives the sticky player, which sits outside the list.
    val playback by editorVm.playerUi.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    var stickyPx by remember { mutableIntStateOf(0) }
    val showSticky = ui.screen != Screen.EDITOR && playback.engaged && playback.noteId != null
    val playbackPath = editorVm.player.loadedPath()
    val amplitudes by produceState(emptyList<Int>(), playback.noteId, playbackPath) {
        value = if (playbackPath == null) emptyList() else WaveformAmplitudes.amplitudes(File(playbackPath))
    }
    val insetTarget = if (showSticky) with(density) { stickyPx.toDp() } + 8.dp else 0.dp
    val listInset by animateDpAsState(insetTarget, tween(240), label = "sticky-inset")
    val backdrop = rememberAppBackdrop()
    val chromeBackdrop = rememberAppBackdrop()
    var openedDone by remember { mutableStateOf<Long?>(null) }
    var explainPermissions by remember { mutableStateOf(false) }
    val micDenied = stringResource(R.string.permission_mic_denied)

    val permissions = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }
    val permissionState = rememberMultiplePermissionsState(permissions) { result ->
        val micGranted = result[Manifest.permission.RECORD_AUDIO] == true
        val notifications = result[Manifest.permission.POST_NOTIFICATIONS]
        val notificationText = when (notifications) {
            true -> "granted"
            false -> "denied"
            null -> "n/a"
        }
        AppLog.i("Permissions", "mic ${if (micGranted) "granted" else "denied"} notifications $notificationText")
        if (micGranted) shell.toggleRecording()
        else shell.toast(micDenied)
    }

    LaunchedEffect(pendingNoteId) {
        val id = pendingNoteId ?: return@LaunchedEffect
        shell.openEditor(id)
        onPendingConsumed()
    }
    LaunchedEffect(askForMic) {
        if (askForMic) {
            explainPermissions = true
            onMicPromptConsumed()
        }
    }
    LaunchedEffect(pendingAudioToken) {
        val uri = pendingAudio ?: return@LaunchedEffect
        shell.importShared(uri)
        onPendingAudioConsumed()
    }
    LaunchedEffect(openRecording) {
        if (!openRecording) return@LaunchedEffect
        val live = shell.session.phase.value == MicPhase.RECORDING ||
            shell.session.phase.value == MicPhase.PROCESSING
        if (live && shell.ui.value.screen != Screen.LIST) shell.showList()
        onOpenRecordingConsumed()
    }
    LaunchedEffect(phase, lastNote) {
        val readyId = lastNote
        if (phase == MicPhase.DONE && readyId != null && openedDone != readyId) {
            openedDone = readyId
            shell.openEditor(readyId)
        }
    }

    BackHandler(enabled = phase == MicPhase.RECORDING || phase == MicPhase.PROCESSING) {
        if (phase == MicPhase.RECORDING) shell.toggleRecording()
    }

    Surface(color = Color.Transparent, modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
        Box(Modifier.fillMaxSize()) {
            if (ui.screen == Screen.EDITOR) {
                AppWallpaper()
                ui.editorId?.let { id ->
                    key(id) {
                        EditorScreen(
                            noteId = id,
                            onBack = {
                                shell.showList()
                            },
                            onToast = shell::toast,
                        )
                    }
                }
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .prismalGlassLayer(chromeBackdrop),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .prismalGlassLayer(backdrop),
                    ) {
                        AppWallpaper()
                    }
                    if (ui.screen == Screen.SETTINGS) {
                        SettingsScreen(
                            onToast = shell::toast,
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding(),
                        )
                    } else {
                        NotesListPage(
                            notesVm = notesVm,
                            playingNoteId = playback.noteId,
                            onOpen = shell::openEditor,
                            onCreate = shell::createManual,
                            onToast = shell::toast,
                            bottomInset = listInset,
                            modifier = Modifier.statusBarsPadding(),
                        )
                    }
                }
            }
            val recording = phase == MicPhase.RECORDING || phase == MicPhase.PROCESSING
            CompositionLocalProvider(
                LocalAppBackdrop provides if (ui.screen == Screen.EDITOR) backdrop else chromeBackdrop,
            ) {
            if (recording) {
                RecordSheet(
                    visible = true,
                    phase = phase,
                    text = shell.session.liveText,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (showSticky) {
                StickyPlayer(
                    state = playback,
                    amplitudes = amplitudes,
                    onToggle = {
                        context.startService(
                            Intent(context, PlaybackService::class.java).setAction(PlaybackService.ACTION_TOGGLE),
                        )
                    },
                    onSeek = editorVm.player::seekFraction,
                    onShare = {
                        editorVm.player.share(context) { ok ->
                            if (!ok) shell.toast("Не удалось подготовить запись")
                        }
                    },
                    onVolume = editorVm.player::setVolume,
                    onDismiss = {
                        context.startService(
                            Intent(context, PlaybackService::class.java).setAction(PlaybackService.ACTION_STOP),
                        )
                    },
                    modifier = Modifier
                        .align(androidx.compose.ui.Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 104.dp)
                        .onSizeChanged { stickyPx = it.height },
                )
            }
            if (ui.screen != Screen.EDITOR) {
                GlassBottomBar(
                    tab = if (ui.screen == Screen.SETTINGS) ShellTab.SETTINGS else ShellTab.NOTES,
                    phase = phase,
                    level = shell.session.level,
                    onTab = { tab ->
                        when (tab) {
                            ShellTab.NOTES -> shell.showList()
                            ShellTab.SETTINGS -> shell.showSettings()
                        }
                    },
                    onMic = {
                        val micGranted = permissionState.permissions.any { permission ->
                            permission.permission == Manifest.permission.RECORD_AUDIO && permission.status.isGranted
                        }
                        if (phase == MicPhase.RECORDING || micGranted) {
                            shell.toggleRecording()
                        } else {
                            explainPermissions = true
                        }
                    },
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
                )
            }
            ToastHost(message = toast, onDismiss = shell::dismissToast)
            if (explainPermissions) {
                AppDialog(
                    title = stringResource(R.string.permission_mic_title),
                    body = stringResource(R.string.permission_mic_rationale),
                    confirm = stringResource(R.string.permission_continue),
                    onConfirm = {
                        explainPermissions = false
                        permissionState.launchMultiplePermissionRequest()
                    },
                    onDismiss = { explainPermissions = false },
                )
            }
            InfoNoticeOverlay(shell)
            val termsStale = !acceptedTerms.isNullOrBlank() && acceptedTerms != TermsOfUse.VERSION
            var showUpdatedTerms by remember { mutableStateOf(false) }
            if (termsStale) {
                TermsUpdateDialog(
                    onOpenTerms = { showUpdatedTerms = true },
                    onAccept = shell::acceptTerms,
                )
            }
            if (showUpdatedTerms) {
                TermsDialog(onClose = { showUpdatedTerms = false })
            }
            if (importing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .liquidGlass(RoundedCornerShape(24.dp))
                            .padding(horizontal = 28.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(color = NotesPurple)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Расшифровка аудио…",
                            fontFamily = NotesFont,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            }
        }
        }
    }
}

/**
 * Own subscription so showing or hiding the notice does not recompose the note list.
 * The accepted flag is written only from «Продолжить».
 */
@Composable
private fun InfoNoticeOverlay(shell: ShellViewModel) {
    val pending by shell.infoPending.collectAsStateWithLifecycle()
    var showTerms by rememberSaveable { mutableStateOf(false) }
    val id = pending
    if (id != null) {
        val notice = remember(id) { InfoNotices.byId(id) { showTerms = true } }
        if (notice != null) {
            InfoDialog(
                notice = notice,
                onAction = { shell.acceptInfo(notice.id) },
            )
        }
    }
    if (showTerms) {
        TermsDialog(onClose = { showTerms = false })
    }
}

/**
 * List-only subscription. Search results must not recompose the editor or the mic.
 */
@Composable
private fun NotesListPage(
    notesVm: NotesViewModel,
    playingNoteId: Long?,
    onOpen: (Long) -> Unit,
    onCreate: () -> Unit,
    onToast: (String) -> Unit,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val notes by notesVm.notes.collectAsStateWithLifecycle()
    val aiNotes by notesVm.aiNotes.collectAsStateWithLifecycle()
    val query by notesVm.search.collectAsStateWithLifecycle()
    val range by notesVm.dateRange.collectAsStateWithLifecycle()
    val aiSearch by notesVm.aiSearchOn.collectAsStateWithLifecycle()
    val searchBusy by notesVm.searchBusy.collectAsStateWithLifecycle()
    val searchPrompt by notesVm.searchPrompt.collectAsStateWithLifecycle()
    val searchMessage by notesVm.searchMessage.collectAsStateWithLifecycle()
    var showCalendar by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(searchMessage) {
        val message = searchMessage ?: return@LaunchedEffect
        onToast(message)
        notesVm.consumeSearchMessage()
    }
    NotesListScreen(
        notes = notes,
        aiNotes = aiNotes,
        query = query,
        range = range,
        aiSearch = aiSearch,
        searchBusy = searchBusy,
        onQuery = notesVm::setQuery,
        onAiSearch = notesVm::setAiSearch,
        onCalendar = { showCalendar = true },
        onClearRange = { notesVm.setRange(null) },
        onOpen = onOpen,
        onCreate = onCreate,
        onDeleteSelected = { ids ->
            if (playingNoteId != null && playingNoteId in ids) {
                context.startService(
                    Intent(context, PlaybackService::class.java).setAction(PlaybackService.ACTION_STOP),
                )
            }
            notesVm.deleteMany(ids)
        },
        bottomInset = bottomInset,
        modifier = modifier,
    )
    if (showCalendar) {
        val remindersVm: RemindersViewModel = hiltViewModel()
        val reminders by remindersVm.items.collectAsStateWithLifecycle()
        DateRangeModal(
            initial = range,
            reminders = reminders,
            onConfirm = {
                notesVm.setRange(it)
                showCalendar = false
            },
            onClear = {
                notesVm.setRange(null)
                showCalendar = false
            },
            onDismiss = { showCalendar = false },
            onAdd = remindersVm::add,
            onUpdate = remindersVm::update,
            onDelete = remindersVm::delete,
            onOpenNote = { id ->
                showCalendar = false
                onOpen(id)
            },
        )
    }
    val prompt = searchPrompt
    if (prompt != null) {
        AiConsentDialog(
            needKey = prompt == NotesViewModel.AiPrompt.KEY,
            body = "Поиск AI отправит ваш запрос и видимый текст заметок в DeepSeek (api.deepseek.com). Скрытый текст не отправляется. Серверы сервиса могут находиться за пределами России, в том числе в КНР. Ключ хранится только на устройстве.",
            onSubmit = notesVm::submitSearchPrompt,
            onDismiss = notesVm::dismissSearchPrompt,
        )
    }
}
