package com.alekseevich47.notes

import com.alekseevich47.notes.stt.LiveMode
import com.alekseevich47.notes.stt.LiveTranscriptRoute
import com.alekseevich47.notes.stt.MicRouting
import com.alekseevich47.notes.stt.ToneStartup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MicRoutingTest {
    @Test
    fun loadedToneNeverStartsSpeechRecognizer() {
        assertEquals(LiveTranscriptRoute.TONE_ON_RECORD, MicRouting.route(toneReady = true))
    }

    @Test
    fun withoutToneTheFileWriterStartsFirst() {
        assertEquals(LiveTranscriptRoute.FILE_ONLY, MicRouting.route(toneReady = false))
    }

    @Test
    fun missingOrDisabledToneDoesNotBlockTheMicrophone() {
        assertEquals(ToneStartup.PARALLEL, MicRouting.toneStartup(installed = true, enabled = true))
        assertEquals(ToneStartup.SKIP, MicRouting.toneStartup(installed = true, enabled = false))
        assertEquals(ToneStartup.SKIP, MicRouting.toneStartup(installed = false, enabled = true))
        assertEquals(ToneStartup.SKIP, MicRouting.toneStartup(installed = false, enabled = false))
    }

    @Test
    fun v4StreamsWithToneAndLegacySystemIsV3() {
        assertEquals(LiveMode.TONE_COLD, MicRouting.liveMode(stack = "v4", warmupOnBoot = false))
        assertEquals(LiveMode.TONE_WARM, MicRouting.liveMode(stack = "v4", warmupOnBoot = true))
        assertEquals(LiveMode.TONE_WARM, MicRouting.liveMode(stack = "system", warmupOnBoot = true))
        assertEquals(LiveMode.TONE_COLD, MicRouting.liveMode(stack = "system", warmupOnBoot = false))
    }

    @Test
    fun toneWithWarmupReusesOrLoads() {
        assertEquals(LiveMode.TONE_WARM, MicRouting.liveMode(stack = "v3", warmupOnBoot = true))
        assertEquals("речь", MicRouting.liveLine(LiveMode.TONE_WARM, "речь"))
        assertEquals("речь", MicRouting.liveLine(LiveMode.GIGA_V4, "речь"))
    }

    @Test
    fun toneWithoutWarmupKeepsTheHintAndDropsSpeech() {
        assertEquals(LiveMode.TONE_COLD, MicRouting.liveMode(stack = "v3", warmupOnBoot = false))
        assertEquals(LiveMode.TONE_COLD, MicRouting.liveMode(stack = "tone", warmupOnBoot = false))
        val said = "привет мир"
        val line = MicRouting.liveLine(LiveMode.TONE_COLD, said)
        assertEquals(
            "Чтобы видеть текст во время записи, включите в настройках автозагрузку моделей.",
            line,
        )
        assertEquals(MicRouting.COLD_TONE_TEXT, line)
        assertFalse(line.contains(said))
        assertFalse(line.contains("привет"))
    }

    @Test
    fun disabledGigaKeepsTheLiveTranscript() {
        assertTrue(MicRouting.useGiga(installed = true, enabled = true))
        assertFalse(MicRouting.useGiga(installed = true, enabled = false))
        assertFalse(MicRouting.useGiga(installed = false, enabled = true))
    }
}
