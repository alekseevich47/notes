package com.alekseevich47.notes.ui.notes

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.alekseevich47.notes.log.AppLog
import com.alekseevich47.notes.domain.BlockCaret
import com.alekseevich47.notes.domain.BlockKind
import com.alekseevich47.notes.domain.EditKind
import com.alekseevich47.notes.domain.NoteBlock
import com.alekseevich47.notes.domain.NoteDocuments
import com.alekseevich47.notes.domain.TextMark
import com.alekseevich47.notes.player.PlaybackSnapshot
import com.alekseevich47.notes.player.WaveformAmplitudes
import com.alekseevich47.notes.service.PlaybackService
import com.alekseevich47.notes.R
import com.alekseevich47.notes.ui.components.AppDialog
import com.alekseevich47.notes.ui.components.AppWallpaper
import com.alekseevich47.notes.ui.components.LiquidGlassPlate
import com.alekseevich47.notes.ui.components.LocalAppBackdrop
import com.alekseevich47.notes.ui.components.liquidGlass
import com.alekseevich47.notes.ui.components.rememberAppBackdrop
import com.styropyr0.prismal.components.PrismalTextMagnifierHost
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.alekseevich47.notes.ui.components.PinDialog
import com.alekseevich47.notes.ui.components.TableSizeDialog
import com.alekseevich47.notes.ui.editor.EditorFormatBar
import com.alekseevich47.notes.ui.editor.HideSystemMagnifier
import com.alekseevich47.notes.ui.editor.LocalSelectionViewport
import com.alekseevich47.notes.ui.editor.VisibleViewport
import com.alekseevich47.notes.ui.editor.caretHandlePx
import com.alekseevich47.notes.ui.editor.caretHiddenBelowViewport
import com.alekseevich47.notes.ui.editor.coveredHandleColors
import com.alekseevich47.notes.ui.editor.autoScrollVelocity
import com.alekseevich47.notes.ui.editor.ListAutoFormat
import com.alekseevich47.notes.ui.editor.NoteEditorController
import com.alekseevich47.notes.ui.editor.NoteSurfaceBridge
import com.alekseevich47.notes.ui.editor.RichNoteEditor
import com.alekseevich47.notes.ui.editor.TableBlock
import com.alekseevich47.notes.ui.editor.observeSelectionTaps
import com.alekseevich47.notes.ui.player.NotePlayerBar
import com.alekseevich47.notes.ui.theme.NotesFont
import com.alekseevich47.notes.ui.theme.NotesMuted
import com.alekseevich47.notes.ui.theme.NotesPurple
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import java.time.ZoneId

private enum class HiddenPinStage { UNLOCK, CREATE, CONFIRM }

private data class CaretRequest(val token: Int = 0, val blockIndex: Int = 0, val offset: Int = 0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    noteId: Long,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditorViewModel = hiltViewModel(),
    remindersVm: com.alekseevich47.notes.ui.reminders.RemindersViewModel = hiltViewModel(),
) {
    val note by viewModel.note.collectAsStateWithLifecycle()
    val unreadable by viewModel.unreadable.collectAsStateWithLifecycle()
    val unlocked by viewModel.unlocked.collectAsStateWithLifecycle()
    val player by viewModel.playerUi.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val aiBusy by viewModel.aiBusy.collectAsStateWithLifecycle()
    val proposal by viewModel.proposal.collectAsStateWithLifecycle()
    val aiPrompt by viewModel.aiPrompt.collectAsStateWithLifecycle()
    val aiMessage by viewModel.aiMessage.collectAsStateWithLifecycle()
    val allReminders by remindersVm.items.collectAsStateWithLifecycle()
    var showAi by remember(noteId) { mutableStateOf(false) }
    LaunchedEffect(aiMessage) {
        val message = aiMessage ?: return@LaunchedEffect
        onToast(message)
        viewModel.consumeAiMessage()
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var askPin by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var askTable by remember { mutableStateOf(false) }
    var pinStage by remember { mutableStateOf(HiddenPinStage.UNLOCK) }
    var pinLockedUntil by remember { mutableLongStateOf(0L) }
    var draftPin by remember { mutableStateOf<String?>(null) }
    val formats = remember { NoteEditorController() }
    var titleFocused by remember { mutableStateOf(false) }
    var titleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var titleCovered by remember { mutableStateOf(false) }
    val titleHandlePx = caretHandlePx()
    var headerPx by remember { mutableIntStateOf(0) }
    var formatBarPx by remember { mutableIntStateOf(0) }
    var playerPx by remember { mutableIntStateOf(0) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scroll = rememberScrollState()
    var insertBlock by remember { mutableIntStateOf(0) }
    var insertCursor by remember { mutableIntStateOf(0) }
    var caretRequest by remember { mutableStateOf(CaretRequest()) }
    val caretJump by viewModel.caretJump.collectAsStateWithLifecycle()
    LaunchedEffect(caretJump?.token) {
        val jump = caretJump ?: return@LaunchedEffect
        caretRequest = CaretRequest(
            token = caretRequest.token + 1,
            blockIndex = jump.caret.blockIndex,
            offset = jump.caret.offset,
        )
    }
    val surface = remember { NoteSurfaceBridge() }
    var bodyCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var bodyBounds by remember { mutableStateOf<Rect?>(null) }
    SideEffect {
        surface.toRoot = { local ->
            val coords = bodyCoords
            if (coords != null && coords.isAttached) coords.localToRoot(local) else null
        }
    }
    val context = LocalContext.current

    val selectionViewport = remember { VisibleViewport() }
    val density = LocalDensity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.flush()
        formats.dragging = false
        formats.autoScrolling = false
    }
    LaunchedEffect(noteId) {
        formats.bodyFocused = false
        caretRequest = CaretRequest()
        viewModel.bind(noteId)
        askPin = false
        pinError = null
        draftPin = null
        viewModel.player.onEditorNote(noteId)
    }
    LaunchedEffect(noteId, note?.id, note?.audioPath) {
        val shown = note ?: return@LaunchedEffect
        if (shown.id != noteId) return@LaunchedEffect
        viewModel.player.followOpenNote(shown.id, shown.audioPath, shown.title)
    }
    LaunchedEffect(noteId, note?.id, unreadable) {
        if (unreadable && note?.id == noteId) onToast("Не удалось открыть заметку")
    }
    fun openPinPrompt() {
        if (askPin) return
        pinStage = if (viewModel.hasPin()) HiddenPinStage.UNLOCK else HiddenPinStage.CREATE
        draftPin = null
        pinError = null
        pinLockedUntil = viewModel.pinLockDeadline()
        askPin = true
    }

    // bind() runs after the first frame, and this ViewModel still holds the note
    // that was open before. Paint nothing until the loaded note is the one requested.
    val current = note?.takeIf { it.id == noteId }
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importAudio(uri, onToast)
    }
    val backdrop = rememberAppBackdrop()
    val editingChrome = formats.bodyFocused || formats.editingCell || titleFocused
    val expand by animateFloatAsState(
        targetValue = if (editingChrome) 1f else 0f,
        animationSpec = tween(320),
        label = "note-expand",
    )
    val headerDp = with(density) { headerPx.toDp() }.coerceAtLeast(60.dp)
    val imePx = WindowInsets.ime.getBottom(density)
    val overlayPx = when {
        formats.bodyFocused || formats.editingCell || formats.aiEditing -> formatBarPx + imePx
        titleFocused -> imePx
        current?.audioPath != null -> playerPx
        else -> 0
    }
    SideEffect {
        val bounds = bodyBounds ?: return@SideEffect
        selectionViewport.top = bounds.top.toInt()
        selectionViewport.bottom = (bounds.bottom - overlayPx).toInt().coerceAtLeast(selectionViewport.top)
    }
    val cardTop by animateDpAsState(
        targetValue = if (editingChrome) 0.dp else headerDp,
        animationSpec = tween(320),
        label = "note-card-top",
    )
    val playerDp = with(density) { playerPx.toDp() }
    val cardBottomTarget = when {
        editingChrome -> 0.dp
        current?.audioPath != null -> playerDp + 8.dp
        else -> 14.dp
    }
    val noteTopPad by animateDpAsState(
        targetValue = if (editingChrome) 36.dp else 12.dp,
        animationSpec = tween(320),
        label = "note-top-pad",
    )
    val cardBottom by animateDpAsState(
        targetValue = cardBottomTarget,
        animationSpec = tween(320),
        label = "note-card-bottom",
    )
    val audioPath = current?.audioPath
    val amplitudes by produceState(emptyList<Int>(), audioPath) {
        value = if (audioPath == null) emptyList() else WaveformAmplitudes.amplitudes(File(audioPath))
    }
    fun leaveEditing() {
        titleFocused = false
        formats.bodyFocused = false
        formats.editingCell = false
        focusManager.clearFocus()
        keyboard?.hide()
    }
    BackHandler {
        if (editingChrome) leaveEditing() else viewModel.close(onBack)
    }
    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
    Box(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.navigationBars),
            ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .prismalGlassLayer(backdrop),
        ) {
            AppWallpaper()
        }
        if (current == null) {
            Text("Открываю…", modifier = Modifier.padding(20.dp).align(Alignment.Center), fontFamily = NotesFont)
        } else {
            PrismalTextMagnifierHost(backdrop = backdrop, modifier = Modifier.fillMaxSize()) {
            HideSystemMagnifier(active = true)
            val flow = remember(current.document) { NoteDocuments.flow(current.document) }
            val structure = remember(flow) { flow.count { it.kind == BlockKind.TABLE } to flow.size }
            val lastText = remember(flow) { flow.indexOfLast { it.kind == BlockKind.TEXT } }
            val requesters = remember(current.id, structure) { List(flow.size) { FocusRequester() } }
            val focusLastTextBlockAtEnd = {
                if (lastText >= 0) {
                    val length = flow.getOrNull(lastText)?.text?.length ?: 0
                    caretRequest = CaretRequest(
                        token = caretRequest.token + 1,
                        blockIndex = lastText,
                        offset = length,
                    )
                    formats.caretToken++
                    runCatching { requesters.getOrNull(lastText)?.requestFocus() }
                    keyboard?.show()
                }
            }
            SideEffect {
                surface.onEmptyTap = {
                    AppLog.i("EditorFocus", "empty tap")
                    focusLastTextBlockAtEnd()
                }
            }
            val focusFirstTextBlock = {
                val index = flow.indexOfFirst { it.kind == BlockKind.TEXT }
                if (index >= 0) {
                    caretRequest = CaretRequest(
                        token = caretRequest.token + 1,
                        blockIndex = index,
                        offset = 0,
                    )
                    runCatching { requesters[index].requestFocus() }
                }
            }
            CompositionLocalProvider(LocalSelectionViewport provides selectionViewport) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = cardTop)
                    .padding(horizontal = 14.dp)
                    .padding(bottom = cardBottom)
                    .liquidGlass(
                        RoundedCornerShape(28.dp),
                        surface = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                    )
                    .padding(horizontal = 16.dp)
                    .padding(top = noteTopPad, bottom = 12.dp),
            ) {
            AnimatedVisibility(
                visible = !editingChrome,
                enter = fadeIn(tween(280)) + expandVertically(tween(320)),
                exit = fadeOut(tween(220)) + shrinkVertically(tween(320)),
            ) {
                Text(
                    noteStampCaption(current.createdAt, current.updatedAt),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelMedium,
                    color = NotesMuted,
                    fontFamily = NotesFont,
                    maxLines = 1,
                )
            }
            val titleSelection = LocalTextSelectionColors.current
            SideEffect {
                val coords = titleCoords
                val viewport = selectionViewport
                titleCovered = coords != null && coords.isAttached &&
                    caretHiddenBelowViewport(
                        coords.boundsInWindow().bottom,
                        viewport.bottom,
                        titleHandlePx,
                    )
            }
            CompositionLocalProvider(
                LocalTextSelectionColors provides coveredHandleColors(titleCovered, titleSelection),
            ) {
            BasicTextField(
                value = current.title,
                onValueChange = { raw ->
                    val stripped = raw.replace("\n", "")
                    viewModel.setTitle(stripped)
                    if ('\n' in raw) focusFirstTextBlock()
                },
                readOnly = unreadable,
                singleLine = true,
                maxLines = 1,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    autoCorrectEnabled = true,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(onNext = { focusFirstTextBlock() }),
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = NotesFont,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(if (titleCovered) Color.Transparent else NotesPurple),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .onGloballyPositioned { titleCoords = it }
                    .onFocusChanged { titleFocused = it.isFocused },
            )
            }
            Spacer(Modifier.height(8.dp))
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coordinates ->
                        bodyBounds = coordinates.boundsInWindow()
                    },
            ) {
                if (showAi && current.ai != null) {
                    AiNotePane(
                        view = current.ai,
                        reminders = allReminders.filter { it.noteId == current.id },
                        onTodo = viewModel::setTodoDone,
                        onSave = viewModel::saveAi,
                        onUpdateReminder = remindersVm::update,
                        onDeleteReminder = remindersVm::delete,
                        onEditing = { formats.aiEditing = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                val minBody = maxHeight
                val noteNow = rememberUpdatedState(current)
                val viewModelNow = rememberUpdatedState(viewModel)
                val toastNow = rememberUpdatedState(onToast)
                val onNeedSelection = remember { { toastNow.value("Выделите фрагмент") } }
                val unlockNow = rememberUpdatedState<() -> Unit>(::openPinPrompt)
                val onRequestUnlock = remember { { unlockNow.value() } }
                val onAskTable = remember {
                    {
                        insertBlock = formats.tableBlock
                        insertCursor = formats.tableCursor
                        askTable = true
                    }
                }
                val onBlockText = remember {
                    {
                            index: Int,
                            text: String,
                            marks: List<TextMark>,
                            kind: EditKind,
                            before: Int,
                            after: Int,
                        ->
                        viewModelNow.value.setBlockText(
                            index,
                            text,
                            marks,
                            kind,
                            BlockCaret(index, before),
                            BlockCaret(index, after),
                        )
                    }
                }
                val onDeleteTableAbove = remember { { index: Int ->
                    val note = noteNow.value
                    val blocks = NoteDocuments.flow(note.document)
                    val above = blocks.getOrNull(index - 1)
                    val table = above?.table
                    if (above?.kind == BlockKind.TABLE && table != null) {
                        val caret = NoteDocuments.caretAfterRemovingTable(note.document, index)
                        viewModelNow.value.removeTable(table.id)
                        if (caret != null) {
                            caretRequest = CaretRequest(
                                token = caretRequest.token + 1,
                                blockIndex = caret.blockIndex,
                                offset = caret.offset,
                            )
                        }
                    }
                } }
                val updateTable = remember(viewModel) { viewModel::updateTable }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                        .heightIn(min = minBody)
                        .onGloballyPositioned { bodyCoords = it }
                        .observeSelectionTaps(surface)
                        .semantics {
                            onClick(label = "Ваш текст") {
                                focusLastTextBlockAtEnd()
                                true
                            }
                        },
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        flow.forEachIndexed { index, block ->
                            key(current.id, index, structure) {
                                when (block.kind) {
                                    BlockKind.TEXT -> NoteTextBlock(
                                        noteId = current.id,
                                        text = block.text,
                                        marks = block.marks,
                                        readOnly = unreadable,
                                        placeholder = textPlaceholder(flow, index),
                                        hiddenUnlocked = unlocked,
                                        blockIndex = index,
                                        focusRequester = requesters[index],
                                        formats = formats,
                                        pinDialogVisible = askPin,
                                        surface = surface,
                                        onText = onBlockText,
                                        onNeedSelection = onNeedSelection,
                                        onRequestUnlock = onRequestUnlock,
                                        onAskTable = onAskTable,
                                        hasTableAbove = flow.getOrNull(index - 1)?.kind == BlockKind.TABLE,
                                        onDeleteTableAbove = onDeleteTableAbove,
                                        caretToken = if (caretRequest.blockIndex == index) caretRequest.token else 0,
                                        caretOffset = if (caretRequest.blockIndex == index) caretRequest.offset else 0,
                                        listStart = listStartFor(flow, index),
                                    )
                                    BlockKind.TABLE -> {
                                        val table = block.table
                                        if (table != null) {
                                            val tableId = table.id
                                            val onDelete = remember(tableId) {
                                                { viewModelNow.value.removeTable(tableId) }
                                            }
                                            TableBlock(
                                                table = table,
                                                blockIndex = index,
                                                readOnly = unreadable,
                                                hiddenUnlocked = unlocked,
                                                formats = formats,
                                                onChange = updateTable,
                                                onDelete = onDelete,
                                                onAskTable = onAskTable,
                                                onRequestUnlock = onRequestUnlock,
                                                pinDialogVisible = askPin,
                                                surface = surface,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        val imeDp = with(density) { imePx.toDp() }
                        val scrollTail = when {
                            formats.bodyFocused || formats.editingCell ->
                                with(density) { formatBarPx.toDp() } + imeDp + 16.dp
                            titleFocused -> imeDp + 16.dp
                            else -> 24.dp
                        }
                        Spacer(Modifier.height(scrollTail))
                    }
                }
                }
            }
            AnimatedVisibility(
                visible = current.audioPath != null &&
                    !showAi &&
                    !formats.bodyFocused &&
                    !formats.editingCell,
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(top = 8.dp),
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(120)),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(NotesPurple.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Mic,
                        contentDescription = null,
                        tint = NotesPurple,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Голосовая заметка",
                        color = NotesPurple,
                        fontFamily = NotesFont,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            AnimatedVisibility(
                visible = showAi &&
                    current.ai != null &&
                    !formats.bodyFocused &&
                    !formats.editingCell,
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(top = 8.dp),
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(120)),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(NotesPurple.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = NotesPurple,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Распознано ИИ",
                        color = NotesPurple,
                        fontFamily = NotesFont,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            }
            }
        }
        if (current != null && current.audioPath != null && !formats.bodyFocused && !formats.editingCell) {
            val playback = if (player.noteId == current.id) {
                player
            } else {
                PlaybackSnapshot.opening(current.id, current.title)
            }
            NotePlayerBar(
                state = playback,
                amplitudes = amplitudes,
                onToggle = {
                    val path = current.audioPath ?: return@NotePlayerBar
                    val sameSession = playback.engaged && playback.noteId == current.id
                    if (sameSession) {
                        val intent = Intent(context, PlaybackService::class.java).setAction(PlaybackService.ACTION_TOGGLE)
                        context.startService(intent)
                    } else {
                        val intent = Intent(context, PlaybackService::class.java)
                            .setAction(PlaybackService.ACTION_PLAY)
                            .putExtra(PlaybackService.EXTRA_NOTE_ID, current.id)
                            .putExtra(PlaybackService.EXTRA_PATH, path)
                            .putExtra(PlaybackService.EXTRA_TITLE, current.title)
                        ContextCompat.startForegroundService(context, intent)
                    }
                },
                onSeek = { fraction ->
                    if (playback.engaged && playback.noteId == current.id) {
                        viewModel.player.seekFraction(fraction)
                    }
                },
                onShare = {
                    val path = current.audioPath ?: return@NotePlayerBar
                    viewModel.player.share(context, path) { ok ->
                        if (!ok) onToast("Не удалось подготовить запись")
                    }
                },
                onVolume = viewModel.player::setVolume,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { playerPx = it.height }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        AnimatedVisibility(
            visible = formats.bodyFocused || formats.editingCell,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding(),
            enter = slideInVertically(animationSpec = tween(180)) { it } + fadeIn(tween(160)),
            exit = slideOutVertically(animationSpec = tween(140)) { it } + fadeOut(tween(120)),
        ) {
            EditorFormatBar(
                formats,
                modifier = Modifier.onSizeChanged { formatBarPx = it.height },
            )
        }
        EditorHeader(
            showAi = showAi,
            aiBusy = aiBusy,
            onBack = {
                if (editingChrome) leaveEditing() else viewModel.close(onBack)
            },
            onText = { showAi = false },
            onAi = {
                if (current?.ai != null) showAi = true else viewModel.askAi()
            },
            onDelete = { confirmDelete = true },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { headerPx = it.height },
            chromeProgress = 1f - expand,
            showHistory = formats.bodyFocused || formats.editingCell,
            canUndo = canUndo,
            canRedo = canRedo,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
        )
        val showAudioButton = current != null &&
            current.audioPath == null &&
            !importing &&
            !showAi &&
            !formats.bodyFocused &&
            !formats.editingCell
        if (showAudioButton) {
            ImportAudioButton(
                onClick = { audioPicker.launch("audio/*") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 22.dp),
            )
        }
        if (importing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = NotesPurple)
                    Spacer(Modifier.height(12.dp))
                    Text("Расшифровка аудио…", fontFamily = NotesFont)
                }
            }
            }
        }
    }
    }
    val offered = proposal
    if (offered != null) {
        AiProposalDialog(
            actions = offered,
            onApply = {
                showAi = true
                viewModel.applyProposal()
            },
            onDismiss = viewModel::dismissProposal,
        )
    }
    val prompt = aiPrompt
    if (prompt != null) {
        AiConsentDialog(
            needKey = prompt == EditorViewModel.AiPrompt.KEY,
            onSubmit = viewModel::submitAiPrompt,
            onDismiss = viewModel::dismissAiPrompt,
        )
    }
    if (confirmDelete) {
        AppDialog(
            title = "Удалить заметку?",
            body = "Аудио тоже будет удалено с устройства.",
            confirm = "Удалить",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                viewModel.delete(onBack)
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (askPin) {
        PinDialog(
            title = when (pinStage) {
                HiddenPinStage.UNLOCK -> "PIN"
                HiddenPinStage.CREATE -> "Новый PIN"
                HiddenPinStage.CONFIRM -> "Повторите PIN"
            },
            subtitle = when (pinStage) {
                HiddenPinStage.UNLOCK -> "Четыре цифры, чтобы открыть скрытый текст"
                HiddenPinStage.CREATE -> "PIN не задан. Придумайте 4 цифры — они откроют скрытый текст"
                HiddenPinStage.CONFIRM -> "Введите те же 4 цифры ещё раз"
            },
            error = pinError,
            lockedUntilElapsed = if (pinStage == HiddenPinStage.UNLOCK) pinLockedUntil else 0L,
            onSubmit = { pin ->
                when (pinStage) {
                    HiddenPinStage.CREATE -> {
                        draftPin = pin
                        pinStage = HiddenPinStage.CONFIRM
                        pinError = null
                    }
                    HiddenPinStage.CONFIRM -> {
                        when (viewModel.saveCreatedPin(draftPin.orEmpty(), pin)) {
                            EditorViewModel.PinSetup.SAVED -> {
                                askPin = false
                                pinError = null
                                draftPin = null
                                onToast("PIN сохранён")
                            }
                            EditorViewModel.PinSetup.MISMATCH -> {
                                draftPin = null
                                pinStage = HiddenPinStage.CREATE
                                pinError = "Не совпало, начните снова"
                            }
                            EditorViewModel.PinSetup.RESET -> {
                                askPin = false
                                pinError = null
                                draftPin = null
                                onToast("PIN сброшен")
                            }
                        }
                    }
                    HiddenPinStage.UNLOCK -> {
                        when (viewModel.unlock(pin)) {
                            EditorViewModel.PinResult.OK -> {
                                askPin = false
                                pinError = null
                            }
                            EditorViewModel.PinResult.RESET -> {
                                askPin = false
                                pinError = null
                                onToast("PIN сброшен")
                            }
                            EditorViewModel.PinResult.WRONG -> {
                                pinError = "Неверный PIN"
                                pinLockedUntil = viewModel.pinLockDeadline()
                            }
                            EditorViewModel.PinResult.LOCKED -> {
                                pinLockedUntil = viewModel.pinLockDeadline()
                            }
                            EditorViewModel.PinResult.MISSING -> {
                                draftPin = null
                                pinStage = HiddenPinStage.CREATE
                                pinError = null
                            }
                        }
                    }
                }
            },
            onDismiss = {
                askPin = false
                pinError = null
                draftPin = null
            },
        )
    }
    if (askTable) {
        TableSizeDialog(
            onCreate = { rows, cols ->
                viewModel.addTable(rows, cols, insertBlock, insertCursor)
                askTable = false
            },
            onDismiss = { askTable = false },
        )
    }
    val screenDialog = askPin || askTable || confirmDelete
    if (formats.screenDialogOpen != screenDialog) formats.screenDialogOpen = screenDialog
    val imeBottomPx = remember { mutableIntStateOf(0) }
    val imeNow = WindowInsets.ime.getBottom(density)
    if (imeBottomPx.intValue != imeNow) imeBottomPx.intValue = imeNow
    val dialogOpen = rememberUpdatedState(formats.dialogOpen)
    val imeVisible = WindowInsets.isImeVisible
    var imeWasShown by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible, formats.tableMenuOpen) {
        val menuOpen = formats.tableMenuOpen
        val clear = shouldClearFocusAfterImeHide(
            wasShown = imeWasShown,
            visible = imeVisible,
            dialogOpen = dialogOpen.value,
            tableMenuOpen = menuOpen,
            aiEditing = formats.aiEditing,
        )
        val closeMenu = shouldDismissTableMenuOnImeHide(
            wasShown = imeWasShown,
            visible = imeVisible,
            dialogOpen = dialogOpen.value,
            tableMenuOpen = menuOpen,
        )
        if (imeVisible) imeWasShown = true
        if (closeMenu) {
            formats.requestCloseTableMenu()
            formats.restoreImeForCell()
        }
        if (clear) {
            AppLog.i("EditorFocus", "ime hide clears focus")
            focusManager.clearFocus()
        }
        if (!imeVisible) imeWasShown = false
    }
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.isScrollInProgress }.distinctUntilChanged().collect { formats.bodyScrolling = it }
    }
    LaunchedEffect(formats.dragging) {
        if (!formats.dragging) return@LaunchedEffect
        val zone = with(density) { 56.dp.toPx() }
        val minSpeed = with(density) { 80.dp.toPx() }
        val maxSpeed = with(density) { 900.dp.toPx() }
        var lastFrame = 0L
        var heldStart = 0L
        while (isActive && formats.dragging) {
            val frame = withFrameNanos { it }
            if (heldStart == 0L) heldStart = frame
            val dt = if (lastFrame == 0L) 0f else (frame - lastFrame) / 1_000_000_000f
            lastFrame = frame
            val rect = formats.activeEdgeRectInWindow()
            if (rect == null) {
                formats.autoScrolling = false
                continue
            }
            val velocity = autoScrollVelocity(
                edgeY = rect.center.y,
                viewportTop = selectionViewport.top.toFloat(),
                viewportBottom = selectionViewport.bottom.toFloat(),
                zonePx = zone,
                minPxPerSec = minSpeed,
                maxPxPerSec = maxSpeed,
                heldMillis = (frame - heldStart) / 1_000_000L,
            )
            if (velocity == 0f || dt == 0f) {
                formats.autoScrolling = false
                continue
            }
            formats.autoScrolling = true
            val dy = velocity * dt
            scroll.scrollBy(dy)
            formats.extendActiveEdge(dy)
        }
        formats.autoScrolling = false
    }
    LaunchedEffect(Unit) {
        snapshotFlow {
            Triple(
                imeBottomPx.intValue,
                formats.bodyFocused || formats.editingCell,
                formats.caretToken,
            )
        }.distinctUntilChanged().collectLatest {
            if (formats.dragging) return@collectLatest
            val started = android.os.SystemClock.uptimeMillis()
            var last = imeBottomPx.intValue
            var stable = 0
            while (android.os.SystemClock.uptimeMillis() - started < 400L) {
                delay(16)
                val now = imeBottomPx.intValue
                stable = if (now == last) stable + 1 else 0
                last = now
                if (stable >= 2) break
            }
            val rect = formats.caretRectInWindow() ?: return@collectLatest
            val viewTop = selectionViewport.top
            val viewBottom = selectionViewport.bottom
            val viewport = (viewBottom - viewTop).coerceAtLeast(0)
            val marginPx = with(density) { 48.dp.roundToPx() }
            val caretBottom = (rect.bottom - viewTop).toInt()
            val down = revealCaretDelta(
                scrollValue = 0,
                viewport = viewport,
                caretBottom = caretBottom,
                marginPx = marginPx,
            )
            val up = revealCaretUpDelta(
                caretTop = (rect.top - viewTop).toInt(),
                marginPx = marginPx,
            )
            val delta = if (down > 0) down else -up
            AppLog.i("EditorFocus", "reveal caret delta=$delta")
            if (down > 0) scroll.animateScrollBy(down.toFloat(), tween(200))
            else if (up > 0) scroll.animateScrollBy(-up.toFloat(), tween(200))
        }
    }
}

internal fun shouldClearFocusAfterImeHide(
    wasShown: Boolean,
    visible: Boolean,
    dialogOpen: Boolean,
    tableMenuOpen: Boolean = false,
    aiEditing: Boolean = false,
): Boolean = wasShown && !visible && !dialogOpen && !tableMenuOpen && !aiEditing

/** First back while a table menu is open closes the menu and keeps the keyboard. */
internal fun shouldDismissTableMenuOnImeHide(
    wasShown: Boolean,
    visible: Boolean,
    dialogOpen: Boolean,
    tableMenuOpen: Boolean,
): Boolean = wasShown && !visible && tableMenuOpen && !dialogOpen

/**
 * How far to scroll up so a caret that sits above the viewport comes back
 * inside it, with [marginPx] of room under the header.
 */
internal fun revealCaretUpDelta(caretTop: Int, marginPx: Int): Int {
    return (marginPx - caretTop).coerceAtLeast(0)
}

private fun textPlaceholder(flow: List<NoteBlock>, index: Int): String {
    val block = flow[index]
    val followedByTable = flow.getOrNull(index + 1)?.kind == BlockKind.TABLE
    return when {
        block.text.isEmpty() && followedByTable -> ""
        flow.any { it.kind == BlockKind.TABLE } -> "Ваш текст..."
        else -> "Начните писать…"
    }
}

@Composable
private fun NoteTextBlock(
    noteId: Long,
    text: String,
    marks: List<TextMark>,
    readOnly: Boolean = false,
    placeholder: String,
    hiddenUnlocked: Boolean,
    blockIndex: Int,
    focusRequester: FocusRequester,
    formats: NoteEditorController,
    pinDialogVisible: Boolean,
    surface: NoteSurfaceBridge,
    onText: (Int, String, List<TextMark>, EditKind, Int, Int) -> Unit,
    onNeedSelection: () -> Unit,
    onRequestUnlock: () -> Unit,
    onAskTable: () -> Unit,
    hasTableAbove: Boolean,
    onDeleteTableAbove: (Int) -> Unit,
    caretToken: Int = 0,
    caretOffset: Int = 0,
    listStart: Int = 1,
) {
    val publishText = rememberUpdatedState(onText)
    val onDocument = remember(noteId, blockIndex) {
        { nextText: String, nextMarks: List<TextMark>, kind: EditKind, before: Int, after: Int ->
            publishText.value(blockIndex, nextText, nextMarks, kind, before, after)
        }
    }
    RichNoteEditor(
        text = text,
        marks = marks,
        readOnly = readOnly,
        hiddenUnlocked = hiddenUnlocked,
        onDocument = onDocument,
        onNeedSelection = onNeedSelection,
        onRequestUnlock = onRequestUnlock,
        onAskTable = onAskTable,
        focusRequester = focusRequester,
        formats = formats,
        pinDialogVisible = pinDialogVisible,
        surface = surface,
        modifier = Modifier,
        blockIndex = blockIndex,
        placeholder = placeholder,
        hasTableAbove = hasTableAbove,
        onDeleteTableAbove = onDeleteTableAbove,
        caretToken = caretToken,
        caretOffset = caretOffset,
        listStart = listStart,
    )
}

/** First number under a table that sits inside a numbered list. */
private fun listStartFor(flow: List<NoteBlock>, index: Int): Int {
    if (flow.getOrNull(index - 1)?.kind != BlockKind.TABLE) return 1
    var previous = index - 1
    while (previous >= 0 && flow[previous].kind != BlockKind.TEXT) previous--
    val text = flow.getOrNull(previous)?.text ?: return 1
    return ListAutoFormat.continuationStart(text)
}

internal fun noteStampCaption(
    createdAt: Long,
    updatedAt: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    nowMillis: Long = System.currentTimeMillis(),
): String {
    val edited = updatedAt > createdAt + 1_500L
    val stamp = formatNoteStamp(if (edited) updatedAt else createdAt, zone, nowMillis)
    return if (edited) "последнее изменение: $stamp" else "создано: $stamp"
}

internal fun lastEditedCaption(
    createdAt: Long,
    updatedAt: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    nowMillis: Long = System.currentTimeMillis(),
): String? {
    if (updatedAt <= createdAt + 1_500L) return null
    return "последнее изменение: ${formatNoteStamp(updatedAt, zone, nowMillis)}"
}

/** Caret bottom inside the scroll content: field top, padding above the text, then the cursor. */
internal fun trailingCaretBottom(fieldTopPx: Int, topInsetPx: Int, cursorBottomPx: Int): Int =
    fieldTopPx + topInsetPx + cursorBottomPx

/** Caret after a local edit. A long tail rewrite (list renumber) keeps the caret at the start of the span. */
internal fun inferCaretAfterEdit(before: String, after: String): Int {
    if (after.isEmpty()) return 0
    val prefix = sharedPrefix(before, after)
    var suffix = 0
    val maxSuffix = minOf(before.length - prefix, after.length - prefix)
    while (
        suffix < maxSuffix &&
        before[before.length - 1 - suffix] == after[after.length - 1 - suffix]
    ) {
        suffix++
    }
    val insertedStart = prefix
    val insertedEnd = (after.length - suffix).coerceAtLeast(insertedStart)
    val removedLen = before.length - prefix - suffix
    val insertedLen = insertedEnd - insertedStart
    if (removedLen > 24 && insertedLen > 24) return insertedStart.coerceIn(0, after.length)
    return insertedEnd.coerceIn(0, after.length)
}

/**
 * How far [scrollValue] must move down so [caretBottom] sits [marginPx] above
 * the bottom of [viewport]. Zero when the caret is already inside that window,
 * including when it is above the viewport.
 */
internal fun revealCaretDelta(
    scrollValue: Int,
    viewport: Int,
    caretBottom: Int,
    marginPx: Int,
): Int {
    if (viewport <= 0) return 0
    val hidden = caretBottom + marginPx - (scrollValue + viewport)
    return hidden.coerceAtLeast(0)
}

@Composable
private fun TextAiSwitch(showAi: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        Modifier
            .padding(end = 2.dp)
            .width(116.dp)
            .height(32.dp)
            .border(2.dp, NotesPurple, CircleShape)
            .padding(3.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val half = maxWidth / 2
            val slide by animateDpAsState(
                targetValue = if (showAi) half else 0.dp,
                animationSpec = tween(300),
                label = "text-ai",
            )
            Box(
                Modifier
                    .offset(x = slide)
                    .width(half)
                    .fillMaxHeight()
                    .background(NotesPurple, CircleShape),
            )
            Row(Modifier.fillMaxSize()) {
                TextAiHalf("Текст", selected = !showAi, Modifier.weight(1f)) { onChange(false) }
                TextAiHalf("ИИ", selected = showAi, Modifier.weight(1f)) { onChange(true) }
            }
        }
    }
}

@Composable
private fun TextAiHalf(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            fontFamily = NotesFont,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun ImportAudioButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassPlate(
        modifier = modifier.size(60.dp),
        shape = CircleShape,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add_audio),
                contentDescription = "Добавить аудио",
                tint = Color.Black,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

private fun sharedPrefix(left: String, right: String): Int {
    val limit = minOf(left.length, right.length)
    var index = 0
    while (index < limit && left[index] == right[index]) index++
    return index
}
