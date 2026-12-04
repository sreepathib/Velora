package dev.velora.online

import moe.rukamori.archivetune.innertube.models.body.BrowseBody
import moe.rukamori.archivetune.innertube.models.body.NextBody
import moe.rukamori.archivetune.innertube.models.body.PlayerBody
import moe.rukamori.archivetune.innertube.models.body.SearchBody
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

enum class MusicView { SEARCH, DISCOVER, PLAYLIST, RELATED }
data class MusicEntry(val id: String, val title: String, val subtitle: String, val playlist: Boolean)
data class MusicPage(val entries: List<MusicEntry>, val next: String)

internal val videoIdPattern = Regex("[A-Za-z0-9_-]{11}")
internal val catalogIdPattern = Regex("[A-Za-z0-9_-]{1,128}")

/** Blocking calls for the catalog IO dispatcher and the Media3 loading thread. */
class MusicBackend internal constructor(version: String, http: OkHttpClient) {
    constructor(version: String) : this(version, InnerTube.client())

    private val api = InnerTube(version, http)
    private data class PageKey(val view: MusicView, val input: String, val token: String)
    private data class CachedPage(val page: MusicPage, val saved: Long)
    private val pages = LinkedHashMap<PageKey, CachedPage>()

    fun catalog(view: MusicView, input: String, token: String): MusicPage {
        val query = input.trim()
        val ctx = api.context()
        if (token.length > 8192) throw IOException("Invalid page token")
        val continuation = token.ifEmpty { null }
        val key = PageKey(view, query, token)
        val request = when (view) {
            MusicView.SEARCH -> {
                if (query.codePointCount(0, query.length) !in 2..120) throw IOException("Invalid music search")
                "search" to SearchBody(ctx, query.takeIf { continuation == null }, null)
            }
            MusicView.DISCOVER -> "browse" to BrowseBody(ctx, "FEmusic_home".takeIf { continuation == null }, null, continuation)
            MusicView.PLAYLIST -> {
                if (!query.startsWith("VL") || !catalogIdPattern.matches(query)) throw IOException("Invalid playlist ID")
                "browse" to BrowseBody(ctx, query.takeIf { continuation == null }, null, continuation)
            }
            MusicView.RELATED -> {
                if (!videoIdPattern.matches(query)) throw IOException("Invalid track ID")
                "next" to NextBody(ctx, query.takeIf { continuation == null }, continuation)
            }
        }
        synchronized(pages) {
            pages[key]?.takeIf { System.nanoTime() - it.saved < TimeUnit.MINUTES.toNanos(5) }?.let { return it.page }
        }
        val searchContinuation = continuation.takeIf { view == MusicView.SEARCH }
        val page = parseCatalog(api.post(request.first, request.second, searchContinuation))
        synchronized(pages) {
            pages[key] = CachedPage(page, System.nanoTime())
            if (pages.size > 8) pages.remove(pages.keys.first())
        }
        return page
    }

    fun resolveAudio(id: String, economy: Boolean): String {
        if (!videoIdPattern.matches(id)) throw IOException("Invalid track ID")
        return selectDirectAudio(api.post("player", PlayerBody(api.context(), id)), economy)
    }
}
