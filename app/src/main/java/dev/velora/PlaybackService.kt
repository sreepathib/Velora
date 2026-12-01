package dev.velora

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.*
import java.util.concurrent.Executors

class PlaybackService : MediaSessionService() {
    private lateinit var session: MediaSession
    private val writer = Executors.newSingleThreadExecutor()
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this).setMediaSourceFactory(
            androidx.media3.exoplayer.source.DefaultMediaSourceFactory(MusicSources(this).factory)
        ).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setHandleAudioBecomingNoisy(true)
            addListener(object : Player.Listener {
                private var recorded: String? = null
                override fun onMediaItemTransition(item: MediaItem?, reason: Int) { recorded = null }
                override fun onEvents(player: Player, events: Player.Events) {
                    val id = player.currentMediaItem?.mediaId ?: return
                    if (player.isPlaying && id.startsWith("content://") && id != recorded) {
                        recorded = id
                        writer.execute { runCatching { DeviceLibrary.core(applicationContext).played(id) }
                            .onFailure { Log.e("Velora", "Could not record playback", it) } }
                    }
                }
            })
        }
        val activity = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val callback = object : MediaSession.Callback {
            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: List<MediaItem>
            ): ListenableFuture<List<MediaItem>> {
                val localItems = mediaItems.map { item ->
                    if (item.mediaId.startsWith("ytmusic:")) {
                        val id = item.mediaId.removePrefix("ytmusic:")
                        if (BuildConfig.INNERTUBE_CLIENT_VERSION.isEmpty() || controller.packageName != packageName ||
                            !id.matches(Regex("[A-Za-z0-9_-]{11}"))) {
                            return Futures.immediateFailedFuture(IllegalArgumentException("Invalid online queue item"))
                        }
                        return@map MediaItem.Builder().setMediaId(item.mediaId).setUri("ytmusic://track/$id")
                            .setMediaMetadata(item.mediaMetadata).build()
                    }
                    val uri = Uri.parse(item.mediaId)
                    if (uri.scheme != "content" || uri.authority != "media") {
                        return Futures.immediateFailedFuture(IllegalArgumentException("Expected a MediaStore audio URI"))
                    }
                    MediaItem.Builder().setMediaId(item.mediaId).setUri(uri)
                        .setMediaMetadata(item.mediaMetadata).build()
                }
                return Futures.immediateFuture(localItems)
            }
        }
        session = MediaSession.Builder(this, player).setCallback(callback).setSessionActivity(activity).build()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        if (controllerInfo.packageName == packageName || controllerInfo.isTrusted) session else null

    override fun onDestroy() {
        session.player.release()
        session.release()
        writer.shutdown()
        super.onDestroy()
    }
}
