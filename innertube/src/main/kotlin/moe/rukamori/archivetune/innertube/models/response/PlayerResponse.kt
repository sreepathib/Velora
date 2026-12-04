/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

// Adapted for Velora on 2026-12-02. Uses Gson and the fields needed by the native player.
package moe.rukamori.archivetune.innertube.models.response

import com.google.gson.JsonElement

data class PlayerResponse(
    val playabilityStatus: PlayabilityStatus?,
    val streamingData: StreamingData?,
) {
    data class PlayabilityStatus(val status: String?, val reason: String?)

    data class StreamingData(val adaptiveFormats: List<Format?>?) {
        data class Format(
            val url: String?,
            val mimeType: String?,
            val bitrate: Long?,
            val drmFamilies: JsonElement?,
            val drmTrackType: JsonElement?,
        )
    }
}
