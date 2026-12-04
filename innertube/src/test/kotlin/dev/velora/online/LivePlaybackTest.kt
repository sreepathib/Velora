package dev.velora.online

import okhttp3.Request
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class LivePlaybackTest {
    @Test fun permittedRecordingSuppliesAudioBytes() {
        val id = System.getenv("VELORA_TEST_VIDEO_ID").orEmpty()
        assumeTrue("Set a permitted recording ID to opt in to live playback verification", id.isNotEmpty())
        val revision = System.getenv("VELORA_INNERTUBE_CLIENT_VERSION").orEmpty()
        require(revision.isNotEmpty()) { "Set the authorized WEB_REMIX client revision" }
        val http = InnerTube.client()
        val backend = MusicBackend(revision, http)
        System.getenv("VELORA_TEST_SEARCH")?.let { backend.catalog(MusicView.SEARCH, it, "") }
        val url = backend.resolveAudio(id, true)
        val request = Request.Builder().url(url).header("Range", "bytes=0-1023").build()
        http.newCall(request).execute().use { response ->
            assertTrue("Media server returned HTTP ${response.code}", response.isSuccessful)
            assertTrue("Media server supplied no bytes", response.body?.source()?.request(1) == true)
        }
    }
}
