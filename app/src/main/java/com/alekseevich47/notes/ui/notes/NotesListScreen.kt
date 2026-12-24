package com.alekseevich47.notes.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alekseevich47.notes.domain.NoteListItem
import com.alekseevich47.notes.ui.components.AppDialog
import com.alekseevich47.notes.ui.components.AppGlassToggle
import com.alekseevich47.notes.ui.components.AppWallpaper
import com.alekseevich47.notes.ui.components.ModelActivityBadge
import com.alekseevich47.notes.ui.components.DayRange
import com.alekseevich47.notes.ui.components.AppGlassIconButton
import com.alekseevich47.notes.ui.components.LiquidGlassPlate
import com.alekseevich47.notes.ui.components.LocalAppBackdrop
import com.alekseevich47.notes.ui.components.liquidGlass
import com.alekseevich47.notes.ui.components.rememberAppBackdrop
import com.styropyr0.prismal.components.PrismalTextMagnifierHost
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.alekseevich47.notes.ui.components.formatDay
import com.alekseevich47.notes.ui.editor.HideSystemMagnifier
import com.alekseevich47.notes.ui.editor.SpoilerPreview
import com.alekseevich47.notes.ui.editor.noteCardContentDescription
import com.alekseevich47.notes.ui.theme.NotesDangerDeep
import com.alekseevich47.notes.ui.theme.NotesFont
import com.alekseevich47.notes.ui.theme.NotesMuted
import com.alekseevich47.notes.ui.theme.NotesPurple
@Composable
fun NotesListScreen(
    notes: List<NoteListItem>,
    query: String,
    range: DayRange?,
    onQuery: (String) -> Unit,
    onCalendar: () -> Unit,
    onClearRange: () -> Unit,
    onOpen: (Long) -> Unit,
    onCreate: () -> Unit,
    onDeleteSelected: (Set<Long>) -> Unit = {},
    bottomInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
    aiNotes: List<NoteListItem> = emptyList(),
    aiSearch: Boolean = false,
    searchBusy: Boolean = false,
    onAiSearch: (Boolean) -> Unit = {},
) {
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler(enabled = selecting) {
        selecting = false
        selected = emptySet()
    }
    val fabBottom by animateDpAsState(134.dp + bottomInset, tween(240), label = "list-fab")
    val listState = rememberLazyListState()
    val underFab = rememberAppBackdrop()
    val searching = query.isNotBlank()
    val empty = notes.isEmpty() && aiNotes.isEmpty() && !searchBusy
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .prismalGlassLayer(underFab),
        ) {
        AppWallpaper()
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (selecting) {
                    AppGlassIconButton(
                        icon = Icons.Outlined.Close,
                        label = "Отменить выбор",
                        onClick = {
                            selecting = false
                            selected = emptySet()
                        },
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    "Заметки",
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = NotesFont,
                    modifier = Modifier.weight(1f),
                )
                ModelActivityBadge()
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val searchBackdrop = LocalAppBackdrop.current
                if (searchBackdrop != null) {
                    PrismalTextMagnifierHost(backdrop = searchBackdrop, modifier = Modifier.weight(1f)) {
                        HideSystemMagnifier(active = true)
                        SearchField(
                            query = query,
                            onQuery = onQuery,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                SearchField(
                    query = query,
                    onQuery = onQuery,
                    modifier = Modifier.weight(1f),
                )
                }
                Spacer(Modifier.size(8.dp))
                AppGlassIconButton(
                    icon = Icons.Outlined.CalendarMonth,
                    label = "Календарь",
                    onClick = onCalendar,
                    tint = if (range == null) MaterialTheme.colorScheme.onSurface else NotesPurple,
                    size = 48.dp,
                )
            }
            if (range != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onClearRange)
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(rangeLabel(range), fontFamily = NotesFont, color = NotesPurple, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Outlined.Close, contentDescription = "Сбросить", tint = NotesPurple, modifier = Modifier.padding(start = 4.dp).size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = NotesPurple,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    "Поиск AI",
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = NotesFont,
                )
                AppGlassToggle(
                    checked = aiSearch,
                    onCheckedChange = onAiSearch,
                )
            }
            Spacer(Modifier.height(8.dp))
            if (empty) {
                Column(Modifier.fillMaxSize().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (searching) {
                        Text(
                            "Ничего не найдено.\nПроверьте опечатки или воспользуйтесь умным поиском",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = NotesFont,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Text("Пока пусто", style = MaterialTheme.typography.titleMedium, fontFamily = NotesFont)
                        Text(
                            "Нажмите микрофон или плюс",
                            color = NotesMuted,
                            fontFamily = NotesFont,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 140.dp + bottomInset),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(notes, key = { it.id }, contentType = { "note" }) { note ->
                        NoteCard(
                            note = note,
                            selecting = selecting,
                            checked = note.id in selected,
                            onClick = {
                                if (selecting) {
                                    selected = if (note.id in selected) selected - note.id else selected + note.id
                                } else {
                                    onOpen(note.id)
                                }
                            },
                            onLongClick = {
                                selecting = true
                                selected = selected + note.id
                            },
                        )
                    }
                    if (aiNotes.isNotEmpty()) {
                        item(key = "ai-search-header", contentType = { "header" }) {
                            Text(
                                "Результаты поиска AI",
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = NotesFont,
                                color = NotesMuted,
                            )
                        }
                        items(aiNotes, key = { "ai-${it.id}" }, contentType = { "note" }) { note ->
                            NoteCard(
                                note = note,
                                selecting = selecting,
                                checked = note.id in selected,
                                onClick = {
                                    if (selecting) {
                                        selected = if (note.id in selected) selected - note.id else selected + note.id
                                    } else {
                                        onOpen(note.id)
                                    }
                                },
                                onLongClick = {
                                    selecting = true
                                    selected = selected + note.id
                                },
                            )
                        }
                    }
                    if (searchBusy) {
                        item(key = "ai-search-spinner", contentType = { "spinner" }) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = NotesPurple, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
            }
        }
        }
        CompositionLocalProvider(LocalAppBackdrop provides underFab) {
        LiquidGlassPlate(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = fabBottom)
                .size(60.dp),
            shape = CircleShape,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(onClick = {
                        if (selecting) {
                            if (selected.isNotEmpty()) confirmDelete = true
                        } else {
                            onCreate()
                        }
                    }),
                contentAlignment = Alignment.Center,
            ) {
                if (selecting) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                } else {
                    Icon(Icons.Outlined.Add, contentDescription = "Новая заметка", tint = NotesPurple)
                }
            }
        }
        }
        if (confirmDelete) {
            AppDialog(
                title = if (selected.size == 1) "Удалить заметку?" else "Удалить заметки?",
                body = "Аудио тоже будет удалено с устройства.",
                confirm = "Удалить",
                destructive = true,
                onConfirm = {
                    val ids = selected
                    confirmDelete = false
                    selecting = false
                    selected = emptySet()
                    onDeleteSelected(ids)
                },
                onDismiss = { confirmDelete = false },
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .liquidGlass(RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val clear = query.isNotEmpty()
        AnimatedContent(
            targetState = clear,
            transitionSpec = {
                (fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.55f)) togetherWith
                    (fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.55f))
            },
            label = "search-clear",
        ) { showClear ->
            if (showClear) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Очистить поиск",
                    tint = NotesDangerDeep,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable { onQuery("") }
                        .semantics { contentDescription = "Очистить поиск" },
                )
            } else {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = NotesMuted)
            }
        }
        androidx.compose.foundation.text.BasicTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = NotesFont,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            singleLine = true,
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text("Поиск", color = NotesMuted, fontFamily = NotesFont)
                    }
                    inner()
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteCard(
    note: NoteListItem,
    selecting: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(22.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onClick() },
                colors = CheckboxDefaults.colors(checkedColor = NotesPurple),
                modifier = Modifier.padding(end = 4.dp),
            )
        }
        Column(
            Modifier
                .weight(1f)
                .clearAndSetSemantics {
                    contentDescription = noteCardContentDescription(note.title, note.preview)
                },
        ) {
        Text(note.title, style = MaterialTheme.typography.titleMedium, fontFamily = NotesFont, maxLines = 1, overflow = TextOverflow.Ellipsis)
        SpoilerPreview(
            parts = note.preview,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = NotesFont),
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            formatStamp(note.createdAt),
            style = MaterialTheme.typography.labelMedium,
            color = NotesMuted,
            modifier = Modifier.padding(top = 6.dp),
        )
        }
    }
}

private fun rangeLabel(range: DayRange): String {
    return if (range.start == range.end) formatDay(range.start) else formatDay(range.start) + " — " + formatDay(range.end)
}
