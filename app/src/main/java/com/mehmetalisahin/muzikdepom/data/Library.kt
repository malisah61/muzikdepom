package com.mehmetalisahin.muzikdepom.data

import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val tracks: List<Track> = emptyList(),
)

@Serializable
data class LibraryData(
    val liked: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val history: List<Track> = emptyList(),
    val searches: List<String> = emptyList(),
) {
    val likedSongs: List<Track> get() = liked.filter { !it.isLive }
    val stations: List<Track> get() = liked.filter { it.isLive }
    fun isLiked(id: String): Boolean = liked.any { it.id == id }
    fun playlist(id: String): Playlist? = playlists.find { it.id == id }
}

/** Beğenilenler, çalma listeleri ve geçmiş. Tek bir JSON dosyasında durur; yedek de aynı dosyadır. */
class Library(private val file: File, scope: CoroutineScope) {

    private val state = MutableStateFlow(read(file) ?: LibraryData())
    val data: StateFlow<LibraryData> = state.asStateFlow()

    init {
        val loaded = state.value
        scope.launch(Dispatchers.IO) {
            state.debounce(300).collect { if (it !== loaded) write(it) }
        }
    }

    fun toggleLike(track: Track) = state.update { now ->
        if (now.isLiked(track.id)) {
            now.copy(liked = now.liked.filterNot { it.id == track.id })
        } else {
            now.copy(liked = listOf(track) + now.liked)
        }
    }

    /** Yeni listeyi oluşturur ve kimliğini döndürür. */
    fun createPlaylist(name: String, tracks: List<Track> = emptyList()): String {
        val id = UUID.randomUUID().toString()
        state.update { it.copy(playlists = it.playlists + Playlist(id, name.trim(), tracks.distinctBy(Track::id))) }
        return id
    }

    fun renamePlaylist(id: String, name: String) = edit(id) { it.copy(name = name.trim()) }

    fun deletePlaylist(id: String) =
        state.update { now -> now.copy(playlists = now.playlists.filterNot { it.id == id }) }

    /** Parça listede zaten varsa false döner. */
    fun addToPlaylist(id: String, track: Track): Boolean {
        if (state.value.playlist(id)?.tracks?.any { it.id == track.id } == true) return false
        edit(id) { it.copy(tracks = it.tracks + track) }
        return true
    }

    fun removeFromPlaylist(id: String, trackId: String) =
        edit(id) { list -> list.copy(tracks = list.tracks.filterNot { it.id == trackId }) }

    /** Parçayı listede bir sıra yukarı (-1) veya aşağı (+1) taşır. */
    fun moveInPlaylist(id: String, trackId: String, step: Int) = edit(id) { list ->
        val from = list.tracks.indexOfFirst { it.id == trackId }
        val to = from + step
        if (from < 0 || to !in list.tracks.indices) return@edit list
        list.copy(tracks = list.tracks.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun remember(track: Track) = state.update { now ->
        now.copy(history = (listOf(track) + now.history.filterNot { it.id == track.id }).take(HISTORY_LIMIT))
    }

    fun clearHistory() = state.update { it.copy(history = emptyList()) }

    fun rememberSearch(query: String) = state.update { now ->
        now.copy(searches = (listOf(query) + now.searches.filterNot { it.equals(query, ignoreCase = true) }).take(8))
    }

    fun forgetSearch(query: String) = state.update { now -> now.copy(searches = now.searches - query) }

    fun export(): String = DepoJson.encodeToString(LibraryData.serializer(), state.value)

    /** Yedeği mevcut depoya katar: hiçbir şey silinmez, eksikler eklenir. Kaç parça geldiğini döndürür. */
    fun import(text: String): Int {
        val backup = DepoJson.decodeFromString(LibraryData.serializer(), text)
        var added = 0
        state.update { now ->
            added = 0
            val liked = (now.liked + backup.liked).distinctBy(Track::id)
            added += liked.size - now.liked.size
            val merged = now.playlists.map { mine ->
                val theirs = backup.playlist(mine.id) ?: return@map mine
                val tracks = (mine.tracks + theirs.tracks).distinctBy(Track::id)
                added += tracks.size - mine.tracks.size
                mine.copy(tracks = tracks)
            }
            val fresh = backup.playlists.filter { now.playlist(it.id) == null }
            added += fresh.sumOf { it.tracks.size }
            now.copy(
                liked = liked,
                playlists = merged + fresh,
                history = (now.history + backup.history).distinctBy(Track::id).take(HISTORY_LIMIT),
            )
        }
        return added
    }

    private fun edit(id: String, change: (Playlist) -> Playlist) = state.update { now ->
        now.copy(playlists = now.playlists.map { if (it.id == id) change(it) else it })
    }

    private fun write(value: LibraryData) {
        val draft = File(file.parentFile, file.name + ".yeni")
        draft.writeText(DepoJson.encodeToString(LibraryData.serializer(), value))
        if (!draft.renameTo(file)) {
            file.delete()
            draft.renameTo(file)
        }
    }

    private companion object {
        const val HISTORY_LIMIT = 100

        fun read(file: File): LibraryData? {
            if (!file.exists()) return null
            return runCatching { DepoJson.decodeFromString(LibraryData.serializer(), file.readText()) }
                // Okunamayan dosyanın üstüne yazılmasın; kurtarılabilsin diye kenara ayrılır.
                .onFailure { runCatching { file.copyTo(File(file.parentFile, "${file.name}.bozuk"), overwrite = true) } }
                .getOrNull()
        }
    }
}

@Serializable
data class SavedQueue(
    val tracks: List<Track>,
    val index: Int = 0,
    val positionMs: Long = 0L,
    val from: String = "",
)

/** Uygulama kapansa da kaldığı yerden devam edebilmek için son sıra. */
class QueueStore(private val file: File, private val scope: CoroutineScope) {

    fun load(): SavedQueue? = runCatching {
        if (!file.exists()) return null
        DepoJson.decodeFromString(SavedQueue.serializer(), file.readText())
            .takeIf { it.tracks.isNotEmpty() && it.index in it.tracks.indices }
    }.getOrNull()

    fun save(queue: SavedQueue) {
        scope.launch(Dispatchers.IO) {
            synchronized(this@QueueStore) {
                runCatching { file.writeText(DepoJson.encodeToString(SavedQueue.serializer(), queue)) }
            }
        }
    }
}
