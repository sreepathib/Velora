/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Adapted for Velora on 2026-12-02 from YTPlayerUtils.playerResponseForPlayback.
 * Use Media3 loading threads and retain only the most recent rendition.
 */
package dev.velora

internal class MusicStreamCache(private val elapsedMillis: () -> Long) {
    data class Stream(val url: String, val reuseMillis: Long)

    private data class Entry(val id: String, val economy: Boolean, val url: String, val until: Long)
    @Volatile private var recent: Entry? = null
    private val locks = Array(32) { Any() }

    fun getOrResolve(id: String, economy: Boolean, resolve: () -> Stream): String {
        fun cachedUrl(): String? = recent?.takeIf {
            it.id == id && it.economy == economy && elapsedMillis() < it.until
        }?.url

        cachedUrl()?.let { return it }
        val lock = locks[(id.hashCode() and Int.MAX_VALUE) % locks.size]
        return synchronized(lock) {
            cachedUrl() ?: resolve().let { stream ->
                recent = Entry(id, economy, stream.url, elapsedMillis() + stream.reuseMillis)
                stream.url
            }
        }
    }
}
