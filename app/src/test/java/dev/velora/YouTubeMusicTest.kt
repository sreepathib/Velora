package dev.velora

import dev.velora.online.MusicBackend
import dev.velora.online.MusicView
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class YouTubeMusicTest {
    private val backend = MusicBackend("")

    @Test fun missingRevisionFailsBeforeNetwork() {
        val error = assertThrows(IOException::class.java) { backend.catalog(MusicView.SEARCH, "piano", "") }
        assertTrue(error.message.orEmpty().contains("not configured"))
    }

    @Test fun invalidTrackFailsBeforeResolution() {
        val error = assertThrows(IOException::class.java) { backend.resolveAudio("https://example.org", true) }
        assertTrue(error.message.orEmpty().contains("track ID"))
    }
}
