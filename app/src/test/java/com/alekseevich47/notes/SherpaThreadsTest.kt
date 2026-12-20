package com.alekseevich47.notes

import com.alekseevich47.notes.data.secure.NotesPrefs
import com.alekseevich47.notes.stt.sherpaNumThreads
import org.junit.Assert.assertEquals
import org.junit.Test

class SherpaThreadsTest {
    @Test
    fun usesAtLeastTwoAndAtMostFourThreads() {
        assertEquals(2, sherpaNumThreads(1))
        assertEquals(2, sherpaNumThreads(2))
        assertEquals(3, sherpaNumThreads(3))
        assertEquals(4, sherpaNumThreads(4))
        assertEquals(4, sherpaNumThreads(8))
    }
}

class NotesPrefsTest {
    @Test
    fun recognizerDefaultsToToneUnlessSystem() {
        assertEquals(NotesPrefs.STACK_V3, NotesPrefs.stackOf(null))
        assertEquals(NotesPrefs.STACK_V3, NotesPrefs.stackOf("tone"))
        assertEquals(NotesPrefs.STACK_V3, NotesPrefs.stackOf("system"))
        assertEquals(NotesPrefs.STACK_V4, NotesPrefs.stackOf("v4"))
        assertEquals("notes_widget_prefs", NotesPrefs.FILE)
        assertEquals("warmup_on_boot", NotesPrefs.WARMUP_ON_BOOT)
        assertEquals("recognizer", NotesPrefs.RECOGNIZER)
        assertEquals("theme_mode", NotesPrefs.THEME_MODE)
    }
}
