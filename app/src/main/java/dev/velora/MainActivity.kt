package dev.velora

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.*
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import uniffi.velora_native.*

class MainActivity : ComponentActivity() {
    private var controller by mutableStateOf<MediaController?>(null)
    private var connection by mutableStateOf("")
    private var future: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Surface { Screen() } } }
    }

    override fun onStart() {
        super.onStart()
        val request = MediaController.Builder(this, SessionToken(this, ComponentName(this, PlaybackService::class.java))).buildAsync()
        future = request
        request.addListener({
            if (future === request) runCatching { request.get() }
                .onSuccess { controller = it; connection = "" }
                .onFailure { connection = "Playback service unavailable" }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        val request = future
        future = null
        controller = null
        request?.let { MediaController.releaseFuture(it) }
        super.onStop()
    }

    @Composable
    private fun Screen() {
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        var allowed by remember { mutableStateOf(checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) }
        var scan by remember { mutableIntStateOf(0) }
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
        var version by remember { mutableIntStateOf(0) }
        var message by remember { mutableStateOf("") }
        var scanning by remember { mutableStateOf(false) }
        var query by rememberSaveable { mutableStateOf("") }
        var view by rememberSaveable { mutableStateOf("Library") }
        var playlist by rememberSaveable { mutableStateOf<String?>(null) }
        var name by rememberSaveable { mutableStateOf("") }
        var tracks by remember { mutableStateOf(emptyList<Track>()) }
        var lists by remember { mutableStateOf(emptyList<String>()) }
        val scope = rememberCoroutineScope()
        fun edit(action: (MusicLibrary) -> Unit) {
            scope.launch {
                try { withContext(Dispatchers.IO) { action(DeviceLibrary.core(applicationContext)) }; version++ }
                catch (e: Exception) { message = e.localizedMessage.orEmpty() }
            }
        }
        LaunchedEffect(allowed, scan) {
            if (allowed) {
                scanning = true
                try { withContext(Dispatchers.IO) { DeviceLibrary.scan(applicationContext) }; version++; message = "" }
                catch (e: Exception) { message = e.localizedMessage.orEmpty() }
                finally { scanning = false }
            }
        }
        val player = controller
        var revision by remember { mutableIntStateOf(0) }
        DisposableEffect(player) {
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) { revision++ }
                override fun onPlayerError(error: PlaybackException) { message = error.localizedMessage.orEmpty() }
            }
            player?.addListener(listener)
            onDispose { player?.removeListener(listener) }
        }
        LaunchedEffect(allowed, query, view, playlist, version, if (view == "History") revision else 0) {
            if (!allowed) return@LaunchedEffect
            try {
                val (rows, names) = withContext(Dispatchers.IO) {
                    val core = DeviceLibrary.core(applicationContext)
                    core.search(query, view == "Favorites", view == "History", playlist) to core.playlists()
                }
                tracks = rows
                lists = names
            } catch (e: Exception) { message = e.localizedMessage.orEmpty() }
        }
        var playlistMenu by remember { mutableStateOf(false) }
        var editing by remember { mutableStateOf<Track?>(null) }
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp)) {
            var online by rememberSaveable { mutableStateOf(false) }
            var about by rememberSaveable { mutableStateOf(false) }
            NavigationTitle(title = "Velora", onClick = { about = true })
            if (about) {
                val uri = LocalUriHandler.current
                val license = remember { assets.open("ArchiveTune.txt").bufferedReader().use { it.readText() } }
                AlertDialog(onDismissRequest = { about = false }, title = { Text("About Velora") },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Text("Version " + BuildConfig.VERSION_NAME)
                            Text("Adapted from ArchiveTune. Copyright © Rukamori and the ArchiveTune contributors.")
                            Text("Velora is free software under GPLv3 and comes without warranty.")
                            TextButton(onClick = { uri.openUri("https://github.com/sreepathib/Velora/tree/" + BuildConfig.SOURCE_REVISION) }) {
                                Text("Corresponding source")
                            }
                            Text(license)
                        }
                    }, confirmButton = { TextButton(onClick = { about = false }) { Text("Close") } })
            }
            ChipsRow(listOf(false to "Device library", true to "YouTube Music"), online, { online = it })
            if (online) YouTubeMusicScreen(player, Modifier.weight(1f))
            else if (!allowed) {
                Text("Allow audio access to discover songs on this device.")
                Button(onClick = { ask.launch(permission) }) { Text("Allow audio access") }
            } else {
                val tabs = listOf("Library", "Favorites", "History", "Queue")
                ChipsRow(tabs.map { it to it }, view, { view = it; playlist = null })
                Row {
                    Box {
                        TextButton(onClick = { playlistMenu = true }, enabled = lists.isNotEmpty()) {
                            Text(playlist ?: "Playlists")
                        }
                        DropdownMenu(playlistMenu, { playlistMenu = false }) {
                            for (list in lists) DropdownMenuItem({ Text(list) }, {
                                playlist = list; view = "Playlist"; playlistMenu = false
                            })
                        }
                    }
                    TextButton(onClick = { scan++ }, enabled = !scanning) { Text(if (scanning) "Scanning…" else "Rescan") }
                    playlist?.let { list ->
                        TextButton(onClick = { edit { it.deletePlaylist(list) }; playlist = null; view = "Library" }) { Text("Delete list") }
                    }
                }
                if (view == "Queue") {
                    val queue = remember(player, revision) { List(player?.mediaItemCount ?: 0) { player!!.getMediaItemAt(it) } }
                    LazyColumn(Modifier.weight(1f)) {
                        items(queue.size) { i -> Row {
                            TextButton(onClick = { player?.seekToDefaultPosition(i); player?.play() }, modifier = Modifier.weight(1f)) {
                                Text(queue[i].mediaMetadata.title?.toString().orEmpty())
                            }
                            TextButton(onClick = { player?.editQueueItem(queue[i], QueueAction.MOVE_EARLIER) }, enabled = i > 0) { Text("Up") }
                            TextButton(onClick = { player?.editQueueItem(queue[i], QueueAction.REMOVE) }) { Text("Remove") }
                        } }
                    }
                } else {
                    OutlinedTextField(query, { query = it }, label = { Text("Search title, artist or album") }, singleLine = true)
                    if (tracks.isEmpty() && !scanning) Text("No matching tracks")
                    LazyColumn(Modifier.weight(1f)) {
                        items(tracks, key = { it.uri }) { track ->
                            MusicListItem(
                                track.title, track.artist, player != null, player?.currentMediaItem?.mediaId == track.uri,
                                player?.isPlaying == true, onClick = {
                                    val byUri = tracks.associateBy { it.uri }
                                    val order = playbackOrder(tracks.map { it.uri }, track.uri, false)
                                    player?.setMediaItems(order.map { byUri.getValue(it).item() }, order.indexOf(track.uri), 0)
                                    player?.prepare()
                                    player?.play()
                                },
                            ) {
                                TextButton(onClick = { editing = track; name = playlist.orEmpty() }) { Text("Options") }
                            }
                        }
                    }
                }
            }
            if (connection.isNotEmpty()) Text(connection)
            if (message.isNotEmpty()) Text(message)
            PlaybackControls(player, revision)
        }
        editing?.let { track ->
            AlertDialog(onDismissRequest = { editing = null }, title = { Text(track.title) }, text = {
                Column {
                    TextButton(onClick = { edit { it.toggleFavorite(track.uri) }; editing = null }) { Text("Toggle favorite") }
                    TextButton(onClick = {
                        player?.editQueueItem(track.item(), QueueAction.APPEND)
                        editing = null
                    }, enabled = player != null) { Text("Add to queue") }
                    OutlinedTextField(name, { name = it }, label = { Text("Playlist name") }, singleLine = true)
                    TextButton(onClick = { val list = name; edit { it.addToPlaylist(list, track.uri) }; editing = null }, enabled = name.isNotBlank()) { Text("Add to playlist") }
                    playlist?.let { list -> TextButton(onClick = { edit { it.removeFromPlaylist(list, track.uri) }; editing = null }) { Text("Remove from playlist") } }
                }
            }, confirmButton = { TextButton(onClick = { editing = null }) { Text("Close") } })
        }
    }
}

private fun MediaController.editQueueItem(item: MediaItem, action: QueueAction) {
    val ids = List(mediaItemCount) { getMediaItemAt(it).mediaId }
    val updated = editQueue(ids, item.mediaId, action)
    if (ids == updated) return
    when (action) {
        QueueAction.APPEND -> { addMediaItem(item); prepare() }
        QueueAction.MOVE_EARLIER -> moveMediaItem(ids.indexOf(item.mediaId), updated.indexOf(item.mediaId))
        QueueAction.REMOVE -> removeMediaItem(ids.indexOf(item.mediaId))
    }
}

internal fun Track.item() = MediaItem.Builder().setMediaId(uri).setUri(uri)
    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).setIsBrowsable(false).setIsPlayable(true).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).build()).build()

@Composable
private fun PlaybackControls(player: MediaController?, revision: Int) {
    val current = remember(player, revision) { player?.currentMediaItem } ?: return
    val duration = player?.duration?.coerceAtLeast(0) ?: 0
    var pos by remember(current) { mutableLongStateOf(0L) }
    var dragging by remember(current) { mutableStateOf<Float?>(null) }
    LaunchedEffect(player, current, revision) {
        if (player == null) return@LaunchedEffect
        pos = player.currentPosition
        while (player.isPlaying) {
            delay(750)
            pos = player.currentPosition
        }
    }
    if (player == null) return
    MiniPlayer(player, current.mediaMetadata, player.isPlaying, player.playbackState == Player.STATE_ENDED, player.hasNextMediaItem())
    Slider(value = dragging ?: (pos.toFloat() / duration.coerceAtLeast(1)).coerceIn(0f, 1f),
        onValueChange = { dragging = it }, enabled = duration > 0,
        onValueChangeFinished = { dragging?.let { player?.seekTo((it * duration).toLong()) }; dragging = null })
    Row {
        TextButton(onClick = {
            val items = List(player.mediaItemCount) { player.getMediaItemAt(it) }.associateBy { it.mediaId }
            val order = playbackOrder(items.keys.toList(), current.mediaId, true)
            player.setMediaItems(order.map { items.getValue(it) }, 0, player.currentPosition)
        }) { Text("Shuffle queue") }
        TextButton(onClick = { player.repeatMode = (player.repeatMode + 1) % 3 }) {
            Text("Repeat " + listOf("off", "one", "all")[player.repeatMode])
        }
    }
}
