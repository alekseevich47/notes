package com.alekseevich47.notes.ui.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alekseevich47.notes.player.PlaybackSnapshot
import com.alekseevich47.notes.player.PlayerUi
import com.alekseevich47.notes.ui.components.AppGlassIconButton
import com.alekseevich47.notes.ui.components.AppGlassSlider
import com.alekseevich47.notes.ui.theme.NotesFont

@Composable
fun MiniPlayer(
    state: PlayerUi,
    active: Boolean,
    onToggle: () -> Unit,
    onSeek: (Float) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!active && state.noteId == null) return
    // A new note must not keep the previous drag position.
    key(state.noteId) {
        var dragging by remember { mutableStateOf(false) }
        var drag by remember { mutableFloatStateOf(0f) }
        val fraction = PlaybackSnapshot.fraction(state.positionMs, state.durationMs)
        Column(modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AppGlassIconButton(
                    icon = if (state.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    label = if (state.playing) "Пауза" else "Слушать",
                    onClick = onToggle,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    PlaybackSnapshot.clock(state.positionMs) + "  /  " + PlaybackSnapshot.clock(state.durationMs),
                    fontFamily = NotesFont,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                AppGlassIconButton(
                    icon = Icons.Outlined.Share,
                    label = "Поделиться",
                    onClick = onShare,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            AppGlassSlider(
                value = if (dragging) drag else fraction,
                onValueChange = {
                    dragging = true
                    drag = it
                    onSeek(it)
                },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
