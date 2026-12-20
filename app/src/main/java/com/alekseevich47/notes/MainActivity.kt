package com.alekseevich47.notes

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.alekseevich47.notes.data.secure.ThemeStore
import com.alekseevich47.notes.data.secure.WallpaperStore
import com.alekseevich47.notes.domain.ThemeMode
import com.alekseevich47.notes.log.AppLog
import com.alekseevich47.notes.ui.NotesRoot
import com.alekseevich47.notes.ui.theme.NotesTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var themeStore: ThemeStore
    @Inject lateinit var wallpaperStore: WallpaperStore

    private var openNoteId by mutableLongStateOf(-1L)
    private var askMic by mutableStateOf(false)
    private var openRecording by mutableStateOf(false)
    private var sharedAudio by mutableStateOf<Uri?>(null)
    private var shareToken by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLog.i(TAG, "onCreate restored=${savedInstanceState != null}")
        enableEdgeToEdge()
        consumeIntent(intent)
        setContent {
            val theme by themeStore.themeMode.collectAsStateWithLifecycle()
            val lightWallpaper by wallpaperStore.light.collectAsStateWithLifecycle()
            val darkWallpaper by wallpaperStore.dark.collectAsStateWithLifecycle()
            val wallpaperId = if (theme == ThemeMode.DARK) darkWallpaper else lightWallpaper
            NotesTheme(themeMode = theme, wallpaperId = wallpaperId) {
                NotesRoot(
                    pendingNoteId = openNoteId.takeIf { it > 0 },
                    askForMic = askMic,
                    openRecording = openRecording,
                    pendingAudio = sharedAudio,
                    pendingAudioToken = shareToken,
                    onPendingConsumed = { openNoteId = -1L },
                    onMicPromptConsumed = { askMic = false },
                    onOpenRecordingConsumed = { openRecording = false },
                    onPendingAudioConsumed = { sharedAudio = null },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppLog.i(TAG, "onStart")
    }

    override fun onResume() {
        super.onResume()
        AppLog.i(TAG, "onResume")
    }

    override fun onPause() {
        AppLog.i(TAG, "onPause")
        super.onPause()
    }

    override fun onStop() {
        AppLog.i(TAG, "onStop")
        super.onStop()
    }

    override fun onDestroy() {
        AppLog.i(TAG, "onDestroy")
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        AppLog.i(TAG, "onNewIntent")
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent)
    }

    private fun consumeIntent(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_NOTE_ID, -1L) ?: -1L
        val needMic = intent?.getBooleanExtra(EXTRA_NEED_MIC, false) == true
        val openRec = intent?.getBooleanExtra(EXTRA_OPEN_RECORDING, false) == true
        val audio = sharedAudio(intent)
        AppLog.i(TAG, "intent hasNote=${id > 0} needMic=$needMic openRecording=$openRec shared=${audio != null}")
        if (id > 0) openNoteId = id
        if (needMic) askMic = true
        if (openRec) openRecording = true
        if (audio != null && intent != null) {
            sharedAudio = audio
            shareToken += 1
            intent.action = Intent.ACTION_MAIN
            intent.removeExtra(Intent.EXTRA_STREAM)
            intent.clipData = null
        }
    }

    private fun sharedAudio(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_SEND && intent?.action != Intent.ACTION_SEND_MULTIPLE) return null
        val stream = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (stream != null) return stream
        val clip = intent.clipData ?: return null
        for (index in 0 until clip.itemCount) {
            val uri = clip.getItemAt(index).uri ?: continue
            return uri
        }
        return null
    }

    companion object {
        private const val TAG = "MainActivity"
        const val EXTRA_NOTE_ID = "note_id"
        const val EXTRA_NEED_MIC = "need_mic"
        const val EXTRA_OPEN_RECORDING = "open_recording"
    }
}
