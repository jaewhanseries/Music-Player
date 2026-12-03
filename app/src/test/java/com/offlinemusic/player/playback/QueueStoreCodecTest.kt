package com.offlinemusic.player.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pure half of [QueueStore]: what goes into SharedPreferences must come back out unchanged. */
class QueueStoreCodecTest {

    private fun item(id: Long, title: String = "Song $id") =
        QueueStore.Item(id, title, "Artist $id", "Album", 200_000L + id, 7L)

    private val snapshot = QueueStore.Snapshot(
        items = listOf(item(16, "Blinding Lights"), item(20, "Cover Test"), item(4, "'Till")),
        index = 1,
        positionMs = 182_000L,
        shuffle = true,
        repeatMode = 2 // REPEAT_MODE_ONE
    )

    @Test
    fun `encode then decode returns the same snapshot`() {
        val decoded = QueueStore.decode(QueueStore.encode(snapshot))
        assertEquals(snapshot, decoded)
    }

    @Test
    fun `decode rejects garbage, other versions and empty queues`() {
        assertNull(QueueStore.decode(""))
        assertNull(QueueStore.decode("not json"))
        assertNull(QueueStore.decode("""{"v":2,"i":0,"q":[]}"""))
        assertNull(QueueStore.decode("""{"v":1,"i":0,"p":0,"s":false,"r":0,"q":[]}"""))
    }

    @Test
    fun `decode clamps an out-of-range index and drops rows without an id`() {
        val raw = """{"v":1,"i":99,"p":-5,"s":false,"r":9,"q":[{"id":5,"t":"A"},{"t":"no id"},{"id":"x"}]}"""
        val decoded = QueueStore.decode(raw)!!
        assertEquals(0, decoded.index)
        assertEquals(0L, decoded.positionMs)
        assertEquals(listOf(5L), decoded.items.map { it.id })
        assertEquals(0, decoded.repeatMode) // unknown repeat modes fall back to OFF
    }

    @Test
    fun `prune keeps the current song and removes the deleted ones`() {
        val pruned = QueueStore.prune(snapshot, existingIds = setOf(16L, 20L))!!
        assertEquals(listOf(16L, 20L), pruned.items.map { it.id })
        assertEquals(1, pruned.index) // still "Cover Test"
        assertEquals(snapshot.positionMs, pruned.positionMs)
    }

    @Test
    fun `prune shifts the index when a song before the current one is gone`() {
        val pruned = QueueStore.prune(snapshot, existingIds = setOf(20L, 4L))!!
        assertEquals(listOf(20L, 4L), pruned.items.map { it.id })
        assertEquals(0, pruned.index)
    }

    @Test
    fun `prune lands on the neighbour when the current song itself is gone`() {
        val pruned = QueueStore.prune(snapshot, existingIds = setOf(16L, 4L))!!
        assertEquals(listOf(16L, 4L), pruned.items.map { it.id })
        assertEquals(1, pruned.index) // what took its place
    }

    @Test
    fun `prune returns null when nothing is left`() {
        assertNull(QueueStore.prune(snapshot, existingIds = emptySet()))
        assertNull(QueueStore.prune(snapshot, existingIds = setOf(99L)))
    }

    @Test
    fun `encode writes a stable, compact shape`() {
        val json = QueueStore.encode(QueueStore.Snapshot(listOf(item(7)), 0, 1_000L, false, 0))
        assertTrue(json.contains("\"v\":1"))
        assertTrue(json.contains("\"id\":7"))
        assertTrue(json.contains("\"d\":200007"))
        assertTrue(json.contains("\"ts\":")) // written at — lets a future version expire stale queues
    }
}
