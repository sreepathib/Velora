package dev.velora

import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MusicStreamCacheTest {
    @Test fun concurrentOpensShareTheResolvedStream() {
        val cache = MusicStreamCache { 0L }
        val workers = Executors.newFixedThreadPool(2)
        val ready = CountDownLatch(2)
        val calls = AtomicInteger()
        try {
            val results = List(2) {
                workers.submit<String> {
                    ready.countDown()
                    assertTrue(ready.await(5, SECONDS))
                    cache.getOrResolve("track", true) {
                        MusicStreamCache.Stream("url-${calls.incrementAndGet()}", 1000)
                    }
                }
            }
            assertEquals(listOf("url-1", "url-1"), results.map { it.get(5, SECONDS) })
            assertEquals(1, calls.get())
        } finally {
            workers.shutdownNow()
        }
    }

    @Test fun expiryQualityTrackAndFailureAllowFreshResolution() {
        var now = 0L
        val cache = MusicStreamCache { now }
        var calls = 0
        fun open(id: String, economy: Boolean) = cache.getOrResolve(id, economy) {
            MusicStreamCache.Stream("url-${++calls}", 1000)
        }
        assertEquals("url-1", open("one", true))
        now = 999L
        assertEquals("url-1", open("one", true))
        now = 1000L
        try {
            cache.getOrResolve("one", true) { throw IOException("unavailable") }
            fail("Expected resolution to fail")
        } catch (e: IOException) {
            assertEquals("unavailable", e.message)
        }
        assertEquals("url-2", open("one", true))
        assertEquals("url-3", open("one", false))
        assertEquals("url-4", open("two", false))
    }
}
