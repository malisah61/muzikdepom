package com.mehmetalisahin.muzikdepom

import com.mehmetalisahin.muzikdepom.data.Library
import com.mehmetalisahin.muzikdepom.data.QueueStore
import com.mehmetalisahin.muzikdepom.data.SavedQueue
import com.mehmetalisahin.muzikdepom.data.Source
import com.mehmetalisahin.muzikdepom.data.Track
import com.mehmetalisahin.muzikdepom.data.YouTube
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LibraryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Job() + Dispatchers.Default)
    private val song = Track("audius:1", Source.AUDIUS, "Gece Yolu", "DJ Ekin", durationMs = 200_000)
    private val radio = Track("radio:1", Source.RADIO, "Radyo Bir")
    private val video = YouTube.track("dQw4w9WgXcQ", "Şarkı", "Kanal")

    private fun library(name: String = "depo.json") = Library(File(folder.root, name), scope)

    @After
    fun close() = scope.cancel()

    @Test
    fun `begenilen sarkilar ve radyolar ayrilir`() {
        val library = library()
        library.toggleLike(song)
        library.toggleLike(radio)
        assertEquals(listOf(song), library.data.value.likedSongs)
        assertEquals(listOf(radio), library.data.value.stations)
        library.toggleLike(song)
        assertFalse(library.data.value.isLiked(song.id))
    }

    @Test
    fun `listeye ayni parca iki kez eklenmez, sira degisir`() {
        val library = library()
        val id = library.createPlaylist(" Gece nöbeti ", listOf(song))
        assertEquals("Gece nöbeti", library.data.value.playlist(id)?.name)
        assertFalse(library.addToPlaylist(id, song))
        assertTrue(library.addToPlaylist(id, video))
        library.moveInPlaylist(id, video.id, -1)
        assertEquals(listOf(video.id, song.id), library.data.value.playlist(id)?.tracks?.map { it.id })
        library.moveInPlaylist(id, video.id, -1)
        assertEquals(video.id, library.data.value.playlist(id)?.tracks?.first()?.id)
        library.removeFromPlaylist(id, song.id)
        assertEquals(1, library.data.value.playlist(id)?.tracks?.size)
    }

    @Test
    fun `kaydedilen depo yeniden acilinca geri gelir`() {
        library().toggleLike(video)
        val file = File(folder.root, "depo.json")
        val limit = System.currentTimeMillis() + 5_000
        while (!file.exists() && System.currentTimeMillis() < limit) Thread.sleep(50)
        assertEquals(listOf(video), library().data.value.liked)
    }

    @Test
    fun `yedek var olanin ustune eklenir, hicbir sey silinmez`() {
        val old = library("eski.json")
        old.toggleLike(song)
        val shared = old.createPlaylist("Yol", listOf(song))
        val backup = old.export()

        val fresh = library("yeni.json")
        fresh.toggleLike(radio)
        assertEquals(2, fresh.import(backup))
        assertEquals(setOf(song.id, radio.id), fresh.data.value.liked.map { it.id }.toSet())
        assertEquals("Yol", fresh.data.value.playlist(shared)?.name)
        assertEquals(0, fresh.import(backup))
    }

    @Test
    fun `bozuk dosya uygulamayi dusurmez`() {
        File(folder.root, "bozuk.json").writeText("{yarım")
        assertTrue(library("bozuk.json").data.value.liked.isEmpty())
        assertEquals("{yarım", File(folder.root, "bozuk.json.bozuk").readText())
        File(folder.root, "sira.json").writeText("[]")
        assertNull(QueueStore(File(folder.root, "sira.json"), scope).load())
    }

    @Test
    fun `son sira saklanir`() {
        val store = QueueStore(File(folder.root, "sira.json"), scope)
        store.save(SavedQueue(listOf(song, video), index = 1, positionMs = 42_000, from = "Yol"))
        val limit = System.currentTimeMillis() + 5_000
        while (store.load() == null && System.currentTimeMillis() < limit) Thread.sleep(50)
        val saved = store.load()!!
        assertEquals(video, saved.tracks[saved.index])
        assertEquals(42_000L, saved.positionMs)
    }
}
