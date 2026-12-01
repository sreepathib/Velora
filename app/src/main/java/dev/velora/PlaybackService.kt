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
        val player = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setHandleAudioBecomingNoisy(true)
            addListener(object : Player.Listener {
                private var recorded: String? = null
                override fun onMediaItemTransition(item: MediaItem?, reason: Int) { recorded = null }
                override fun onEvents(player: Player, events: Player.Events) {
                    val id = player.currentMediaItem?.mediaId ?: return
                    if (player.isPlaying && id != recorded) {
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
