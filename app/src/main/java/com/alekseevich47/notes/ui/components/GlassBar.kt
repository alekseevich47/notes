package com.alekseevich47.notes.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alekseevich47.notes.domain.MicPhase
import com.alekseevich47.notes.ui.theme.NotesFont
import com.alekseevich47.notes.ui.theme.NotesPurple
import com.styropyr0.prismal.components.LocalPrismalBottomTabHighlightedIndex
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import kotlinx.coroutines.flow.StateFlow

enum class ShellTab { NOTES, SETTINGS }

/** Rest positions of the bottom slider. Index 1 is the microphone and is tap-only. */
internal fun bottomTabTarget(index: Int): ShellTab? = when (index) {
    0 -> ShellTab.NOTES
    2 -> ShellTab.SETTINGS
    else -> null
}

@Composable
fun GlassBottomBar(
    tab: ShellTab,
    phase: MicPhase,
    level: StateFlow<Float>,
    onTab: (ShellTab) -> Unit,
    onMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val levelState = level.collectAsStateWithLifecycle()
    GlassBottomBar(
        tab = tab,
        phase = phase,
        level = { levelState.value },
        onTab = onTab,
        onMic = onMic,
        modifier = modifier,
    )
}

@Composable
fun GlassBottomBar(
    tab: ShellTab,
    phase: MicPhase,
    level: () -> Float,
    onTab: (ShellTab) -> Unit,
    onMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backdrop = LocalAppBackdrop.current
    val selected = if (tab == ShellTab.SETTINGS) 2 else 0
    val selectedState = rememberUpdatedState(selected)
    // Prismal parks the droplet on the mic slot. Remounting the bar restores
    // the only two rest positions: Notes and Settings.
    var sliderEpoch by remember { mutableIntStateOf(0) }
    val selectedTabIndex = remember { { selectedState.value } }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(104.dp)
            .padding(horizontal = 18.dp),
    ) {
        if (backdrop != null) {
            key(sliderEpoch) {
                PrismalGlassBottomTabs(
                    selectedTabIndex = selectedTabIndex,
                    onTabSelected = { index ->
                        when (bottomTabTarget(index)) {
                            ShellTab.NOTES -> onTab(ShellTab.NOTES)
                            ShellTab.SETTINGS -> onTab(ShellTab.SETTINGS)
                            null -> sliderEpoch++
                        }
                    },
                    backdrop = backdrop,
                    tabsCount = 3,
                    tintDropletContent = false,
                    dropletContentTint = NotesPurple,
                    adaptiveLuminance = true,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(),
                ) {
                    TabItem(0, Icons.Outlined.StickyNote2, "Заметки") { onTab(ShellTab.NOTES) }
                    PrismalGlassBottomTab(onClick = onMic) {
                        Box(Modifier.size(22.dp))
                        Text("", fontFamily = NotesFont)
                    }
                    TabItem(2, Icons.Outlined.Settings, "Настройки") { onTab(ShellTab.SETTINGS) }
                }
            }
        }
        MicButton(
            phase = phase,
            level = level,
            onClick = onMic,
            modifier = Modifier
                .align(Alignment.Center)
                .size(88.dp),
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabItem(
    index: Int,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val highlighted = LocalPrismalBottomTabHighlightedIndex.current()
    val selected = highlighted == index
    PrismalGlassBottomTab(onClick = onClick) {
        Icon(
            icon,
            contentDescription = label,
            modifier = Modifier.size(22.dp),
            tint = if (selected) NotesPurple else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            label,
            color = if (selected) NotesPurple else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = NotesFont,
        )
    }
}
