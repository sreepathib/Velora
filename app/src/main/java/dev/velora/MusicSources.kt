package dev.velora

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import android.os.SystemClock
import java.io.IOException
import dev.velora.online.MusicBackend

internal val onlineMusic by lazy { MusicBackend(BuildConfig.INNERTUBE_CLIENT_VERSION) }

/** Media3 calls this resolver on its loading thread when it opens a source.
 * Keep only the active rendition for short-range reopens and seeks.
 */
internal class MusicSources(private val context: Context) {
    private val cache = MusicStreamCache(SystemClock::elapsedRealtime)

    val factory = ResolvingDataSource.Factory(DefaultDataSource.Factory(context)) { spec ->
        if (spec.uri.scheme != "ytmusic") spec else {
            val id = spec.uri.lastPathSegment ?: throw IOException("Missing track ID")
            val mode = context.getSharedPreferences("music", Context.MODE_PRIVATE).getString("quality", "Auto")
            val economy = mode == "Economy" || (mode == "Auto" && context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered)
            val url = try {
                cache.getOrResolve(id, economy) {
                    val resolved = onlineMusic.resolveAudio(id, economy)
                    val expiry = Uri.parse(resolved).getQueryParameter("expire")?.toLongOrNull()
                    val ttl = expiry?.let { (it - System.currentTimeMillis() / 1000 - 5).coerceIn(0, 30) } ?: 30L
                    MusicStreamCache.Stream(resolved, ttl * 1000)
                }
            } catch (e: Exception) { throw IOException(e.localizedMessage ?: "Track unavailable", e) }
            spec.withUri(Uri.parse(url))
        }
    }
}
