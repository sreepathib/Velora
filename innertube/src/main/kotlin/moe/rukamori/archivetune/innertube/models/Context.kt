/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

// Adapted for Velora on 2026-12-02. Uses Gson and the fields needed by the native player.
package moe.rukamori.archivetune.innertube.models

data class Context(val client: Client) {
    data class Client(
        val clientName: String,
        val clientVersion: String,
        val hl: String,
        val visitorData: String?,
    )
}
