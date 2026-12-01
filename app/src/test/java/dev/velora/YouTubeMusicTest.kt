package dev.velora

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import uniffi.velora_native.*

class YouTubeMusicTest {
    @Test fun missingRevisionReturnsTypedErrorBeforeNetwork() = runBlocking {
        try { musicCatalog(MusicView.SEARCH, "piano", "", ""); fail("Expected provider configuration error") }
        catch (e: CatalogException.Request) { assertTrue(e.detail.contains("not configured")) }
    }
    @Test fun invalidTrackFailsBeforeResolution() = runBlocking {
        try { resolveMusicAudio("https://example.org", true, ""); fail("Expected invalid ID") }
        catch (e: CatalogException.Request) { assertTrue(e.detail.contains("track ID")) }
    }
}
