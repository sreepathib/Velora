package dev.velora

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.velora_native.*

class LibraryIntegrationTest {
    @Test fun androidClientCanReopenItsLibraryThroughGeneratedBindings() {
        val db = File.createTempFile("velora", ".sqlite")
        val song = Track("content://media/external/audio/media/7", " Track ", "Artist", "", 2000)
        try {
            MusicLibrary.open(db.path).use { library ->
                library.sync(listOf(song))
                library.toggleFavorite(song.uri)
                library.addToPlaylist("Drive", song.uri)
                library.played(song.uri)
            }
            MusicLibrary.open(db.path).use { library ->
                val rows = library.search("track", true, true, "Drive")
                assertEquals(listOf(song.copy(title = "Track")), rows)
                assertEquals(listOf(song.uri), playbackOrder(rows.map { it.uri }, song.uri, true))
            }
        } finally { db.delete() }
    }
}
