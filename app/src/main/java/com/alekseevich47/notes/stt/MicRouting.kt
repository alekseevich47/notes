package com.alekseevich47.notes.stt

import com.alekseevich47.notes.data.secure.NotesPrefs

/**
 * Where live text comes from while AudioRecord is writing the WAV.
 *
 * Both stacks use T-one on the same PCM buffer as the file, so the microphone
 * stays with one client. v4 still finalizes the WAV with GigaAM v4.
 * There is no system recognizer: a second capture client was taking the mic
 * on some phones and leaving the WAV silent.
 */
enum class LiveTranscriptRoute {
    TONE_ON_RECORD,
    FILE_ONLY,
}

/** Whether T-one may be constructed. Missing and disabled models never block the mic. */
enum class ToneStartup {
    PARALLEL,
    SKIP,
}

/**
 * Live-text policy for one recording.
 *
 * [GIGA_V4] is unused for live text: v4 finalizes the file, T-one streams.
 * [TONE_WARM] borrows or loads T-one.
 * [TONE_COLD] keeps the WAV and shows [MicRouting.COLD_TONE_TEXT].
 */
enum class LiveMode {
    GIGA_V4,
    TONE_WARM,
    TONE_COLD,
}

object MicRouting {
    const val COLD_TONE_TEXT =
        "Чтобы видеть текст во время записи, включите в настройках автозагрузку моделей."

    fun liveMode(stack: String, warmupOnBoot: Boolean): LiveMode {
        val active = NotesPrefs.stackOf(stack)
        val streamsWithTone = active == NotesPrefs.STACK_V3 || active == NotesPrefs.STACK_V4
        return if (streamsWithTone && warmupOnBoot) LiveMode.TONE_WARM else LiveMode.TONE_COLD
    }

    /** Cold T-one never grows with recognized speech. Other modes pass the text through. */
    fun liveLine(mode: LiveMode, recognized: String): String {
        return if (mode == LiveMode.TONE_COLD) COLD_TONE_TEXT else recognized
    }

    fun route(toneReady: Boolean): LiveTranscriptRoute {
        return if (toneReady) LiveTranscriptRoute.TONE_ON_RECORD else LiveTranscriptRoute.FILE_ONLY
    }

    fun toneStartup(installed: Boolean, enabled: Boolean): ToneStartup {
        return if (installed && enabled) ToneStartup.PARALLEL else ToneStartup.SKIP
    }

    /** Disabled GigaAM keeps the live transcript. The files stay on disk. */
    fun useGiga(installed: Boolean, enabled: Boolean): Boolean = installed && enabled
}
