/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Adapted for Velora on 2026-12-02 from YTPlayerUtils.selectAudioFormatCandidates.
 * Honor Velora's quality settings and consider only provider-supplied direct audio.
 */
package dev.velora.online

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import moe.rukamori.archivetune.innertube.models.response.PlayerResponse
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException

private val gson = Gson()

private fun directUrl(value: String?): Boolean {
    if (value == null) return false
    val uri = try { URI(value) } catch (_: URISyntaxException) { return false }
    return uri.scheme.equals("https", ignoreCase = true) && uri.rawUserInfo == null &&
        (uri.port == -1 || uri.port == 443) && uri.host?.endsWith(".googlevideo.com", ignoreCase = true) == true
}

internal fun selectDirectAudio(data: JsonObject, economy: Boolean): String {
    val status = data.obj("playabilityStatus")
    if (status?.string("status") != "OK") {
        throw IOException("Playback status: ${status?.string("status") ?: "UNKNOWN"} — ${status?.string("reason") ?: "No reason supplied"}")
    }
    val response = try {
        gson.fromJson(data, PlayerResponse::class.java)
    } catch (e: JsonParseException) {
        throw IOException("Invalid player response", e)
    }
    val formats = response.streamingData?.adaptiveFormats ?: throw IOException("No audio formats supplied")
    val eligible = formats.filterNotNull().filter {
        it.mimeType?.startsWith("audio/") == true && (it.bitrate ?: 0) > 0 &&
            (it.drmFamilies == null || it.drmFamilies.isJsonNull) &&
            (it.drmTrackType == null || it.drmTrackType.isJsonNull) && directUrl(it.url)
    }
    val selected = if (economy) eligible.minByOrNull { it.bitrate!! } else eligible.maxByOrNull { it.bitrate!! }
    return selected?.url ?: throw IOException("No directly playable audio was supplied")
}
