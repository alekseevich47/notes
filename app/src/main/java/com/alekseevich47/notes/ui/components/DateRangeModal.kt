package com.alekseevich47.notes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.alekseevich47.notes.domain.Reminder
import com.alekseevich47.notes.ui.theme.NotesFont
import com.alekseevich47.notes.ui.theme.NotesPurple
import com.alekseevich47.notes.ui.theme.NotesPurpleSoft
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class DayRange(val start: LocalDate, val end: LocalDate)

private val ReminderDot = Color(0xFFE53935)

@Composable
fun DateRangeModal(
    initial: DayRange?,
    reminders: List<Reminder>,
    onConfirm: (DayRange) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    onAdd: (LocalDate, Int, Int, String) -> Unit,
    onUpdate: (Long, LocalDate, Int, Int, String) -> Unit,
    onDelete: (Long) -> Unit,
    onOpenNote: (Long) -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    var month by remember { mutableStateOf(YearMonth.from(initial?.start ?: LocalDate.now())) }
    var start by remember { mutableStateOf(initial?.start) }
    var end by remember { mutableStateOf(initial?.end) }
    var focus by remember { mutableStateOf(initial?.end ?: initial?.start ?: LocalDate.now()) }
    var drag by remember { mutableFloatStateOf(0f) }
    var draft by remember { mutableStateOf<ReminderDraft?>(null) }
    var draftError by remember { mutableStateOf<String?>(null) }
    val locale = remember { Locale.forLanguageTag("ru") }
    val marked = remember(reminders, zone) {
        reminders.map { Instant.ofEpochMilli(it.triggerAt).atZone(zone).toLocalDate() }.toSet()
    }
    val dayItems = reminders
        .filter { Instant.ofEpochMilli(it.triggerAt).atZone(zone).toLocalDate() == focus }
        .sortedBy { it.triggerAt }
    val clock = remember { DateTimeFormatter.ofPattern("HH:mm") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxSize()
                .liquidGlass(RoundedCornerShape(28.dp))
                .padding(14.dp),
        ) {
            Column(
                Modifier.pointerInput(month) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (drag > 48f) month = month.minusMonths(1)
                            if (drag < -48f) month = month.plusMonths(1)
                            drag = 0f
                        },
                        onHorizontalDrag = { _, amount -> drag += amount },
                    )
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        monthTitle(month, locale),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = NotesFont,
                    )
                    AppGlassIconButton(
                        icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        label = "Назад",
                        onClick = { month = month.minusMonths(1) },
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                    AppGlassIconButton(
                        icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        label = "Вперёд",
                        onClick = { month = month.plusMonths(1) },
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    hint(start, end),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = NotesFont,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс").forEach { day ->
                        Text(
                            day,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = NotesFont,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val cells = remember(month) { monthCells(month) }
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            DayCell(
                                day = day,
                                start = start,
                                end = end,
                                marked = day != null && day in marked,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val picked = day ?: return@DayCell
                                    focus = picked
                                    when {
                                        start == null || (start != null && end != null) -> {
                                            start = picked
                                            end = null
                                        }
                                        picked.isBefore(start) -> {
                                            end = start
                                            start = picked
                                        }
                                        else -> end = picked
                                    }
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (start != null) {
                val lastDay = month.lengthOfMonth().toFloat()
                val rangeStart = (start?.takeIf { YearMonth.from(it) == month }?.dayOfMonth ?: 1).toFloat()
                val rangeEnd = (end?.takeIf { YearMonth.from(it) == month }?.dayOfMonth
                    ?: start?.takeIf { YearMonth.from(it) == month }?.dayOfMonth
                    ?: 1).toFloat()
                AppGlassRangeSlider(
                    value = rangeStart.coerceAtMost(rangeEnd)..rangeEnd.coerceAtLeast(rangeStart),
                    onValueChange = { picked ->
                        val fromDay = picked.start.toInt().coerceIn(1, month.lengthOfMonth())
                        val toDay = picked.endInclusive.toInt().coerceIn(1, month.lengthOfMonth())
                        start = month.atDay(fromDay)
                        end = month.atDay(toDay)
                        focus = end ?: start ?: focus
                    },
                    valueRange = 1f..lastDay,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Напоминания · ${formatDay(focus)}",
                        modifier = Modifier.weight(1f),
                        fontFamily = NotesFont,
                        fontWeight = FontWeight.SemiBold,
                    )
                    AppGlassIconButton(
                        icon = Icons.Outlined.Add,
                        label = "Добавить напоминание",
                        onClick = {
                            val now = LocalTime.now()
                            draftError = null
                            draft = ReminderDraft(id = null, text = "", hour = now.hour, minute = 0)
                        },
                    )
                }
                Column(
                    Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (dayItems.isEmpty()) {
                        Text(
                            "На этот день напоминаний нет",
                            fontFamily = NotesFont,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    dayItems.forEach { item ->
                        val stamp = clock.format(Instant.ofEpochMilli(item.triggerAt).atZone(zone))
                        val whenDay = Instant.ofEpochMilli(item.triggerAt).atZone(zone)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clickable(enabled = item.noteId != null) {
                                        val note = item.noteId ?: return@clickable
                                        onOpenNote(note)
                                    }
                                    .padding(vertical = 6.dp),
                            ) {
                                Text(stamp, fontFamily = NotesFont, color = NotesPurple, fontWeight = FontWeight.SemiBold)
                                Text(item.text, fontFamily = NotesFont)
                                if (item.noteId != null) {
                                    Text(
                                        "Открыть заметку",
                                        fontFamily = NotesFont,
                                        color = NotesPurple,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                            AppGlassIconButton(
                                icon = Icons.Outlined.Edit,
                                label = "Изменить",
                                onClick = {
                                    draftError = null
                                    draft = ReminderDraft(
                                        id = item.id,
                                        text = item.text,
                                        hour = whenDay.hour,
                                        minute = whenDay.minute,
                                    )
                                },
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                            AppGlassIconButton(
                                icon = Icons.Outlined.Delete,
                                label = "Удалить",
                                onClick = { onDelete(item.id) },
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                AppGlassAction("Сбросить", {
                    onClear()
                    onDismiss()
                }, emphasized = false)
                AppGlassAction("Показать", {
                    val from = start ?: return@AppGlassAction
                    onConfirm(DayRange(from, end ?: from))
                }, enabled = start != null)
            }
        }
    }
    val editing = draft
    if (editing != null) {
        ReminderDraftDialog(
            draft = editing,
            error = draftError,
            onChange = { draft = it },
            onDismiss = { draft = null },
            onSave = {
                val text = editing.text.trim()
                if (text.isEmpty()) {
                    draftError = "Введите текст"
                    return@ReminderDraftDialog
                }
                val at = focus.atTime(editing.hour, editing.minute).atZone(zone).toInstant()
                if (!at.isAfter(Instant.now())) {
                    draftError = "Это время уже прошло"
                    return@ReminderDraftDialog
                }
                val id = editing.id
                if (id == null) onAdd(focus, editing.hour, editing.minute, text)
                else onUpdate(id, focus, editing.hour, editing.minute, text)
                draft = null
            },
        )
    }
}

private data class ReminderDraft(val id: Long?, val text: String, val hour: Int, val minute: Int)

@Composable
private fun ReminderDraftDialog(
    draft: ReminderDraft,
    error: String?,
    onChange: (ReminderDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .liquidGlass(RoundedCornerShape(28.dp))
                .padding(20.dp),
        ) {
            Text(
                if (draft.id == null) "Новое напоминание" else "Изменить напоминание",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = NotesFont,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = draft.text,
                onValueChange = { onChange(draft.copy(text = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Текст", fontFamily = NotesFont) },
            )
            Spacer(Modifier.height(10.dp))
            Text("Час", fontFamily = NotesFont, style = MaterialTheme.typography.labelMedium)
            AppGlassRuler(
                value = draft.hour,
                onValueChange = { onChange(draft.copy(hour = it)) },
                valueRange = 0..23,
            )
            Spacer(Modifier.height(8.dp))
            Text("Мин", fontFamily = NotesFont, style = MaterialTheme.typography.labelMedium)
            AppGlassStepper(
                value = draft.minute,
                onValueChange = { onChange(draft.copy(minute = it)) },
                valueRange = 0..59,
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error, color = MaterialTheme.colorScheme.error, fontFamily = NotesFont)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AppGlassAction("Отмена", onDismiss, emphasized = false)
                AppGlassAction("Сохранить", onSave)
            }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontFamily = NotesFont, style = MaterialTheme.typography.labelMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("−", modifier = Modifier.clickable { onChange((value - 1).coerceIn(range)) }.padding(8.dp), fontFamily = NotesFont)
            Text(value.toString().padStart(2, '0'), fontFamily = NotesFont, fontWeight = FontWeight.SemiBold)
            Text("+", modifier = Modifier.clickable { onChange((value + 1).coerceIn(range)) }.padding(8.dp), fontFamily = NotesFont)
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate?,
    start: LocalDate?,
    end: LocalDate?,
    marked: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val inRange = day != null && start != null && end != null && !day.isBefore(start) && !day.isAfter(end)
    val endpoint = day != null && (day == start || day == end)
    Box(
        modifier = modifier
            .height(40.dp)
            .padding(2.dp)
            .clip(if (endpoint) CircleShape else RoundedCornerShape(10.dp))
            .background(
                when {
                    endpoint -> NotesPurple
                    inRange -> NotesPurpleSoft
                    else -> Color.Transparent
                },
            )
            .clickable(enabled = day != null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (day != null) {
            Text(
                day.dayOfMonth.toString(),
                fontFamily = NotesFont,
                fontWeight = if (endpoint) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    endpoint -> Color.White
                    day == LocalDate.now() -> NotesPurple
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (marked) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 3.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(ReminderDot),
                )
            }
        }
    }
}

private fun monthCells(month: YearMonth): List<LocalDate?> {
    val first = month.atDay(1)
    val lead = (first.dayOfWeek.value + 6) % 7
    val days = month.lengthOfMonth()
    return buildList {
        repeat(lead) { add(null) }
        for (day in 1..days) add(month.atDay(day))
        while (size % 7 != 0) add(null)
    }
}

private fun monthTitle(month: YearMonth, locale: Locale): String {
    val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    val titled = name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    return "$titled ${month.year}"
}

private fun hint(start: LocalDate?, end: LocalDate?): String {
    if (start == null) return "Выберите день или период"
    if (end == null || end == start) return formatDay(start)
    return formatDay(start) + "  —  " + formatDay(end)
}

fun formatDay(day: LocalDate): String {
    val locale = Locale.forLanguageTag("ru")
    val month = day.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale).replace(".", "")
    return "${day.dayOfMonth} $month"
}
