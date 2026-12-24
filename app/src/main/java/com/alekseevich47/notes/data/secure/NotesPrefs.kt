package com.alekseevich47.notes.data.secure

import android.content.Context
import android.content.SharedPreferences

/**
 * Plain preferences the widget process can read without Hilt.
 * [SecureSettingsStore] mirrors the warmup switch and the recognizer choice here.
 * The theme and the first-run notice live here as well, so the first frame does not open the keystore.
 */
object NotesPrefs {
    const val FILE = "notes_widget_prefs"
    const val WARMUP_ON_BOOT = "warmup_on_boot"
    const val RECOGNIZER = "recognizer"
    const val STACK_V3 = "v3"
    const val STACK_V4 = "v4"
    const val SEARCH_INDEX_V2 = "search_index_v2"
    const val THEME_MODE = "theme_mode"
    const val WALLPAPER_LIGHT = "wallpaper_light"
    const val WALLPAPER_DARK = "wallpaper_dark"
    const val LOG_SESSION = "log_session"
    const val LAST_EXIT_LOGGED_TS = "last_exit_logged_ts"
    const val INFO_SEEN_ID = "info_seen_id"
    const val TERMS_ACCEPTED_AT = "terms_accepted_at"
    const val TERMS_VERSION = "terms_version"
    const val AI_SEARCH = "ai_search"

    fun open(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    /**
     * Stored stack. Legacy values (`tone`, `system`, anything unknown) are v3:
     * T-one for live text and GigaAM v3 for the final pass.
     */
    fun stackOf(raw: String?): String {
        return if (raw.equals(STACK_V4, ignoreCase = true)) STACK_V4 else STACK_V3
    }
}
