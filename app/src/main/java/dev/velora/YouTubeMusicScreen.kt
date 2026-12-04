package dev.velora

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import kotlinx.coroutines.*
import dev.velora.online.MusicEntry
import dev.velora.online.MusicPage
import dev.velora.online.MusicView

private fun MusicEntry.toPlayerItem() = MediaItem.Builder().setMediaId("ytmusic:" + id)
    .setUri("ytmusic://track/$id")
    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(subtitle).build()).build()

private data class PageRequest(val view: MusicView, val input: String = "", val token: String = "")

@Composable
internal fun YouTubeMusicScreen(player: MediaController?, modifier: Modifier = Modifier) {
    val version = BuildConfig.INNERTUBE_CLIENT_VERSION
    if (version.isEmpty()) {
        Column(modifier) {
            Text("YouTube Music", style = MaterialTheme.typography.titleLarge)
            Text("This build has no configured InnerTube access. Your device library is available offline.")
        }
        return
    }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("music", Context.MODE_PRIVATE) }
    var query by rememberSaveable { mutableStateOf("") }
    var request by remember { mutableStateOf<PageRequest?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var page by remember { mutableStateOf<MusicPage?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var quality by rememberSaveable { mutableStateOf(prefs.getString("quality", "Auto") ?: "Auto") }
    fun load(value: PageRequest) { request = value; revision++ }
    LaunchedEffect(revision) {
        val current = request ?: return@LaunchedEffect
        loading = true
        message = ""
        page = null
        try {
            page = withContext(Dispatchers.IO) { onlineMusic.catalog(current.view, current.input, current.token) }
            if (page?.entries?.isEmpty() == true) message = "No playable tracks or playlists in this response."
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { message = e.localizedMessage.orEmpty() }
        finally { loading = false }
    }
    fun play(entry: MusicEntry) {
        val controller = player ?: return
        val tracks = page?.entries.orEmpty().filter { !it.playlist }
        val index = tracks.indexOfFirst { it.id == entry.id }
        if (index >= 0) {
            controller.setMediaItems(tracks.map { it.toPlayerItem() }, index, 0)
            controller.prepare()
            controller.play()
        }
    }
    LazyColumn(modifier) {
        item {
            OutlinedTextField(query, { query = it.take(120) }, label = { Text("Search YouTube Music") }, singleLine = true)
            Row {
                TextButton(onClick = { load(PageRequest(MusicView.SEARCH, query)) }, enabled = !loading && query.trim().length >= 2) { Text("Search") }
                TextButton(onClick = { load(PageRequest(MusicView.DISCOVER)) }, enabled = !loading) { Text("Discover") }
                TextButton(onClick = { quality = when (quality) { "Auto" -> "Economy"; "Economy" -> "High"; else -> "Auto" }; prefs.edit().putString("quality", quality).apply() }) { Text("Quality · $quality") }
            }
            if (loading) LinearProgressIndicator()
            if (message.isNotEmpty()) Text(message)
        }
        items(page?.entries.orEmpty(), key = { it.id }) { entry ->
            MusicListItem(
                entry.title, if (entry.playlist) "Playlist" else entry.subtitle, entry.playlist || player != null,
                player?.currentMediaItem?.mediaId == "ytmusic:" + entry.id, player?.isPlaying == true,
                onClick = { if (entry.playlist) load(PageRequest(MusicView.PLAYLIST, entry.id)) else play(entry) },
            ) {
                if (!entry.playlist) TextButton(onClick = { load(PageRequest(MusicView.RELATED, entry.id)) }) { Text("Related") }
            }
        }
        page?.next?.takeIf { it.isNotEmpty() }?.let { token ->
            item { TextButton(onClick = { request?.let { load(it.copy(token = token)) } }) { Text("Next page") } }
        }
    }
}
