package com.alekseevich47.notes

import com.alekseevich47.notes.data.secure.NotesPrefs
import org.junit.Assert.assertEquals
import org.junit.Test

class RecognizerChoiceTest {
    @Test
    fun legacyChoicesBecomeV3AndOnlyV4Stays() {
        assertEquals(NotesPrefs.STACK_V3, NotesPrefs.stackOf(null))
        assertEquals(NotesPrefs.STACK_V3, NotesPrefs.stackOf("tone"))
        assertEquals(NotesPrefs.STACK_V3, NotesPrefs.stackOf("system"))
        assertEquals(NotesPrefs.STACK_V3, NotesPrefs.stackOf("other"))
        assertEquals(NotesPrefs.STACK_V4, NotesPrefs.stackOf("v4"))
        assertEquals(NotesPrefs.STACK_V4, NotesPrefs.stackOf("V4"))
    }
}
