/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

// Adapted for Velora on 2026-12-04 for API 24 and the offline library.
package dev.velora

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.ListeningExecutorService
import java.util.concurrent.Callable

internal open class LibraryBrowser(
    private val context: Context,
    private val executor: ListeningExecutorService,
) : MediaLibrarySession.Callback {
    private val root = MediaItem.Builder().setMediaId("library").setMediaMetadata(
        MediaMetadata.Builder().setTitle("Velora").setIsPlayable(false).setIsBrowsable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED).build()
    ).build()

    override fun onGetLibraryRoot(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?,
    ) = Futures.immediateFuture(LibraryResult.ofItem(root, params))

    private fun canReadAudio(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    override fun onGetChildren(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String,
        page: Int, pageSize: Int, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = executor.submit(Callable {
        when {
            parentId != root.mediaId || page < 0 || pageSize < 1 ->
                LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
            !canReadAudio() -> LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED)
            else -> {
                val tracks = DeviceLibrary.core(context).search("", false, false, null)
                val start = (page.toLong() * pageSize).coerceAtMost(tracks.size.toLong()).toInt()
                val end = (start.toLong() + pageSize).coerceAtMost(tracks.size.toLong()).toInt()
                LibraryResult.ofItemList(tracks.subList(start, end).map { it.item() }, params)
            }
        }
    })

    override fun onGetItem(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> = executor.submit(Callable {
        when {
            mediaId == root.mediaId -> LibraryResult.ofItem(root, null)
            !canReadAudio() -> LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED)
            else -> DeviceLibrary.core(context).search("", false, false, null)
                .firstOrNull { it.uri == mediaId }?.let { LibraryResult.ofItem(it.item(), null) }
                ?: LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
        }
    })
}
