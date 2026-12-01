package dev.velora

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import android.os.SystemClock
import java.io.IOException
import kotlinx.coroutines.runBlocking
import uniffi.velora_native.resolveMusicAudio

/** Media3 calls this resolver on its loading thread when it opens a source.
 * Keep only the active rendition for short-range reopens and seeks.
 */
internal class MusicSources(private val context: Context) {
    private data class Rendition(val id: String, val economy: Boolean, val uri: Uri, val until: Long)
    @Volatile private var recent: Rendition? = null

    val factory = ResolvingDataSource.Factory(DefaultDataSource.Factory(context)) { spec ->
        if (spec.uri.scheme != "ytmusic") spec else {
            val id = spec.uri.lastPathSegment ?: throw IOException("Missing track ID")
            val mode = context.getSharedPreferences("music", Context.MODE_PRIVATE).getString("quality", "Auto")
            val economy = mode == "Economy" || (mode == "Auto" && context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered)
            val now = SystemClock.elapsedRealtime()
            val hit = recent?.takeIf { it.id == id && it.economy == economy && now < it.until }
            val uri = hit?.uri ?: try {
                val resolved = Uri.parse(runBlocking { resolveMusicAudio(id, economy, BuildConfig.INNERTUBE_CLIENT_VERSION) })
                val expiry = resolved.getQueryParameter("expire")?.toLongOrNull()
                val ttl = expiry?.let { (it - System.currentTimeMillis() / 1000 - 5).coerceIn(0, 30) } ?: 30L
                recent = Rendition(id, economy, resolved, now + ttl * 1000)
                resolved
            } catch (e: Exception) { throw IOException(e.localizedMessage ?: "Track unavailable", e) }
            spec.withUri(uri)
        }
    }
}
