package dev.velora.online

import com.google.gson.JsonParser
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class MusicBackendTest {
    private val id = "abcdefghijk"
    private val catalog = """{"responseContext":{"visitorData":"issued"},
        "contents":[{"musicResponsiveListItemRenderer":{"flexColumns":[
        {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song",
        "navigationEndpoint":{"watchEndpoint":{"videoId":"abcdefghijk"}}}]}}},
        {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Artist"}]}}}]}},
        {"musicTwoRowItemRenderer":{"title":{"simpleText":"Mix"},"navigationEndpoint":{"browseEndpoint":{"browseId":"VLmix"}}}},
        {"continuationCommand":{"token":"next"}}]}"""
    private val player = """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[
        {"url":"https://a.googlevideo.com/high","bitrate":128000,"mimeType":"audio/mp4"},
        {"url":"https://a.googlevideo.com/low","bitrate":64000,"mimeType":"audio/mp4"}]}}"""

    private fun backend(version: String = "1.0", respond: (HttpUrl, String) -> Pair<Int, String>): MusicBackend {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val body = Buffer().apply { request.body!!.writeTo(this) }.readUtf8()
            val (code, data) = respond(request.url, body)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("fixture")
                .body(data.toResponseBody()).build()
        }.build()
        return MusicBackend(version, client)
    }

    @Test fun catalogAndMedia3ResolutionShareProviderSession() {
        val calls = mutableListOf<String>()
        val backend = backend { url, raw ->
            val endpoint = url.encodedPath.substringAfterLast('/')
            calls += endpoint
            val body = JsonParser.parseString(raw).asJsonObject
            val client = body.getAsJsonObject("context").getAsJsonObject("client")
            assertEquals("WEB_REMIX", client["clientName"].asString)
            if (endpoint == "search" && url.query == null) {
                assertEquals("piano", body["query"].asString)
                assertFalse(client.has("visitorData"))
            } else {
                assertEquals("issued", client["visitorData"].asString)
            }
            when (endpoint) {
                "player" -> {
                    assertEquals(id, body["videoId"].asString)
                    assertEquals(setOf("context", "videoId"), body.keySet())
                }
                "browse" -> assertTrue(body["browseId"].asString in listOf("VLmix", "FEmusic_home"))
                "next" -> assertEquals(id, body["videoId"].asString)
                "search" -> if (url.query != null) {
                    assertEquals("next", url.queryParameter("continuation"))
                    assertEquals("next", url.queryParameter("ctoken"))
                    assertFalse(body.has("continuation"))
                    assertFalse(body.has("query"))
                }
            }
            200 to if (endpoint == "player") player else catalog
        }
        val page = backend.catalog(MusicView.SEARCH, "piano", "")
        assertEquals(listOf(MusicEntry(id, "Song", "Artist", false), MusicEntry("VLmix", "Mix", "", true)), page.entries)
        assertEquals(page, backend.catalog(MusicView.SEARCH, "piano", ""))
        backend.catalog(MusicView.SEARCH, "piano", page.next)
        backend.catalog(MusicView.PLAYLIST, "VLmix", "")
        backend.catalog(MusicView.DISCOVER, "", "")
        backend.catalog(MusicView.RELATED, id, "")
        assertEquals("https://a.googlevideo.com/low", backend.resolveAudio(id, true))
        assertEquals("https://a.googlevideo.com/high", backend.resolveAudio(id, false))
        assertEquals(listOf("search", "search", "browse", "browse", "next", "player", "player"), calls)
    }

    @Test fun providerFailuresStopAtTheFirstResponse() {
        val denied = """{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in"}}"""
        for ((code, data, expected) in listOf(
            Triple(403, "", "403"), Triple(200, denied, "LOGIN_REQUIRED"), Triple(200, "bad json", "Invalid"),
            Triple(200, " ".repeat(2 * 1024 * 1024 + 1), "size limit"),
        )) {
            var calls = 0
            val backend = backend { _, _ -> calls++; code to data }
            val error = assertThrows(IOException::class.java) { backend.resolveAudio(id, false) }
            assertTrue(error.message.orEmpty(), error.message.orEmpty().contains(expected))
            assertEquals(1, calls)
        }
    }

    @Test fun protectedAndNonProviderFormatsAreIneligible() {
        val formats = listOf(
            """"signatureCipher":"opaque"""", """"cipher":"opaque"""",
            """"url":"https://a.googlevideo.com/a","drmFamilies":["widevine"]""",
            """"url":"https://a.googlevideo.com/a","drmTrackType":"protected"""",
            """"url":"http://a.googlevideo.com/a"""", """"url":"https://googlevideo.com.example.org/a"""",
            """"url":"https://user@a.googlevideo.com/a"""",
        )
        for (fields in formats) {
            val body = """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[
                {"mimeType":"audio/mp4","bitrate":128000,$fields}]}}"""
            val backend = backend { _, _ -> 200 to body }
            assertThrows(IOException::class.java) { backend.resolveAudio(id, false) }
        }
    }

    @Test fun missingRevisionAndInvalidIdsNeverContactProvider() {
        val backend = backend("") { _, _ -> throw AssertionError("unexpected request") }
        assertThrows(IOException::class.java) { backend.catalog(MusicView.SEARCH, "piano", "") }
        assertThrows(IOException::class.java) { backend.resolveAudio(id, false) }
        assertThrows(IOException::class.java) { backend.resolveAudio("../song", true) }
    }
}
