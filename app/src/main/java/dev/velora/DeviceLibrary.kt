package dev.velora

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore.Audio.Media
import uniffi.velora_native.MusicLibrary
import uniffi.velora_native.Track

object DeviceLibrary {
    @Volatile private var instance: MusicLibrary? = null
    fun core(context: Context): MusicLibrary = instance ?: synchronized(this) {
        instance ?: MusicLibrary.open(context.getDatabasePath("library.sqlite").also { it.parentFile?.mkdirs() }.absolutePath)
            .also { instance = it }
    }

    fun scan(context: Context) {
        val fields = mutableListOf(Media._ID, Media.TITLE, Media.ARTIST, Media.ALBUM, Media.DURATION, Media.DISPLAY_NAME)
        if (Build.VERSION.SDK_INT >= 29) fields.add(Media.VOLUME_NAME)
        val music = Media.EXTERNAL_CONTENT_URI
        val tracks = context.contentResolver.query(music, fields.toTypedArray(), "${Media.IS_MUSIC} != 0", null, null)?.use { rows ->
            buildList<Track> {
                while (rows.moveToNext()) {
                    val collection = if (Build.VERSION.SDK_INT >= 29) Media.getContentUri(rows.getString(6)) else music
                    add(Track(
                        ContentUris.withAppendedId(collection, rows.getLong(0)).toString(),
                        rows.getString(1)?.takeIf { it.isNotBlank() } ?: rows.getString(5).orEmpty(),
                        rows.getString(2).orEmpty(), rows.getString(3).orEmpty(), rows.getLong(4)
                    ))
                }
            }
        } ?: error("Android could not read the music library")
        core(context).sync(tracks)
    }
}
