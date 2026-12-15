package com.mehmetalisahin.muzikdepom.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mehmetalisahin.muzikdepom.data.Album
import com.mehmetalisahin.muzikdepom.data.ChartSong
import com.mehmetalisahin.muzikdepom.data.HttpException
import com.mehmetalisahin.muzikdepom.data.Kept
import com.mehmetalisahin.muzikdepom.data.LibraryData
import com.mehmetalisahin.muzikdepom.data.RadioGenre
import com.mehmetalisahin.muzikdepom.data.Source
import com.mehmetalisahin.muzikdepom.data.Track
import com.mehmetalisahin.muzikdepom.data.YouTube
import com.mehmetalisahin.muzikdepom.data.YouTubePlace
import com.mehmetalisahin.muzikdepom.depo
import com.mehmetalisahin.muzikdepom.player.YouTubeStage
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.KSerializer

sealed interface Load<out T> {
    data object Busy : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val reason: String) : Load<Nothing>
}

/** Bir kez yükler, sonucu tutar, istenince yeniden dener. */
class Loader<T>(private val scope: CoroutineScope, private val fetch: suspend () -> T) {
    private val _state = MutableStateFlow<Load<T>>(Load.Busy)
    val state: StateFlow<Load<T>> = _state.asStateFlow()
    private var job: Job? = null

    fun load() {
        if (job?.isActive == true || _state.value is Load.Ready) return
        _state.value = Load.Busy
        job = scope.launch { _state.value = attempt(fetch) }
    }
}

/** Ana sayfa rafı: önce son bilinen hâliyle açılır, eskidiyse arkadan tazelenir. */
class ShelfLoader<T>(
    private val scope: CoroutineScope,
    private val kept: Kept,
    private val name: String,
    private val item: KSerializer<T>,
    private val fetch: suspend () -> List<T>,
) {
    private val _state = MutableStateFlow<Load<List<T>>>(Load.Busy)
    val state: StateFlow<Load<List<T>>> = _state.asStateFlow()
    private var job: Job? = null

    fun load() {
        if (job?.isActive == true) return
        job = scope.launch {
            val last = kept.read(name, item)
            if (last != null) {
                _state.value = Load.Ready(last.items)
                if (last.ageMs in 0..FRESH_FOR) return@launch
            } else {
                _state.value = Load.Busy
            }
            val result = attempt(fetch)
            if (result is Load.Ready) kept.write(name, item, result.value)
            if (result is Load.Ready || last == null) _state.value = result
        }
    }

    private companion object {
        const val FRESH_FOR = 3 * 60 * 60 * 1000L
    }
}

private suspend fun <T> attempt(fetch: suspend () -> T): Load<T> = try {
    Load.Ready(fetch())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Load.Failed(explain(e))
}

private fun explain(error: Exception): String = when {
    error is HttpException && error.code == 429 -> "Çok sık istek gönderildi. Bir dakika sonra yeniden dene."
    error is HttpException && error.code >= 500 -> "Kaynak şu an yanıt vermiyor."
    error is HttpException -> "Kaynak isteği kabul etmedi (${error.code})."
    error is IOException -> "Bağlantı kurulamadı. İnterneti kontrol et."
    else -> "Beklenmedik bir yanıt geldi."
}

sealed interface Screen {
    val key: String

    data object Home : Screen { override val key = "ana" }
    data object Search : Screen { override val key = "ara" }
    data object Shelf : Screen { override val key = "depo" }
    data object Liked : Screen { override val key = "begenilen" }
    data object Stations : Screen { override val key = "radyolarim" }
    data object History : Screen { override val key = "gecmis" }
    data object Records : Screen { override val key = "plaklar" }
    data object Settings : Screen { override val key = "ayarlar" }
    data class Radios(val genre: RadioGenre? = null) : Screen { override val key = "radyolar:${genre?.name}" }
    data class ListPage(val id: String) : Screen { override val key = "liste:$id" }
    data class AlbumPage(val album: Album) : Screen { override val key = "album:${album.id}" }
    data class GenrePage(val genre: Genre) : Screen { override val key = "tur:${genre.name}" }
    data class YouTubePage(val query: String) : Screen { override val key = "youtube:$query" }
}

/** Audius türleri: ekranda görünen ad ve kaynağın beklediği ad. */
data class Genre(val name: String, val code: String)

val Genres = listOf(
    Genre("Pop", "Pop"),
    Genre("Rock", "Rock"),
    Genre("Hip hop", "Hip-Hop/Rap"),
    Genre("Elektronik", "Electronic"),
    Genre("Lo-fi", "Lo-Fi"),
    Genre("Caz", "Jazz"),
    Genre("R&B", "R&B/Soul"),
    Genre("House", "House"),
    Genre("Akustik", "Acoustic"),
    Genre("Klasik", "Classical"),
    Genre("Ambient", "Ambient"),
    Genre("Dünya", "World"),
    Genre("Film müziği", "Soundtrack"),
    Genre("Blues", "Blues"),
    Genre("Metal", "Metal"),
    Genre("Techno", "Techno"),
)

sealed interface Sheet {
    data class ForTrack(val track: Track, val listId: String? = null) : Sheet
    data class AddToList(val track: Track) : Sheet
    data object Queue : Sheet
    data object SleepTimer : Sheet
}

/** Ad sorulan pencere: yeni liste ya da var olanın adını değiştirme. */
data class NameDialog(val listId: String? = null, val current: String = "", val track: Track? = null)

data class SearchState(
    val text: String = "",
    val ran: String = "",
    val linked: Load<Track>? = null,
    val youtube: Load<List<Track>>? = null,
    val songs: Load<List<Track>>? = null,
    val radios: Load<List<Track>>? = null,
    val albums: Load<List<Album>>? = null,
)

/** Arayüzün tek bakışta bildiği: ne çalıyor, hangi oynatıcıda. */
data class Now(
    val track: Track? = null,
    val playing: Boolean = false,
    val loading: Boolean = false,
    val durationMs: Long = 0L,
    val liked: Boolean = false,
    val onAir: String? = null,
    val from: String = "",
    val shuffle: Boolean = false,
    val repeat: Int = 0,
    val upcoming: List<Pair<Int, Track>> = emptyList(),
    val problem: YouTubeStage.Problem? = null,
)

class DepoModel(app: Application) : AndroidViewModel(app) {

    private val depo = app.depo
    val hub = depo.hub
    val stage = depo.stage
    val settings = depo.settings
    private val library = depo.library
    val shelf: StateFlow<LibraryData> = library.data

    // ---- Gezinme

    private val stack = mutableStateListOf<Screen>(Screen.Home)
    val screen: Screen get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    /** Alt çubukta hangi sekmenin yanacağı. */
    val tab: Screen get() = stack.last { it == Screen.Home || it == Screen.Search || it == Screen.Shelf }

    var playerOpen by mutableStateOf(false)
        private set
    var sheet by mutableStateOf<Sheet?>(null)
    var nameDialog by mutableStateOf<NameDialog?>(null)

    /** "YouTube şarkıları nerede çalsın?" sorusu. Yanıtlanınca bekleyen iş yapılır. */
    var youtubeQuestion by mutableStateOf<(() -> Unit)?>(null)
        private set

    /** YouTube oynatıcısının ekranda kapladığı yer (piksel). */
    var stageBounds by mutableStateOf<Rect?>(null)

    /** Ekran karartıldı mı? YouTube çalarken telefon masada dursun diye; dokununca açılır. */
    var dimmed by mutableStateOf(false)

    fun open(target: Screen) {
        if (stack.last() != target) stack += target
        playerOpen = false
    }

    fun openTab(target: Screen) {
        playerOpen = false
        if (stack.last() == target) return
        stack.clear()
        stack += Screen.Home
        if (target != Screen.Home) stack += target
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun openPlayer() {
        playerOpen = true
    }

    fun closePlayer() {
        playerOpen = false
    }

    // ---- Ana sayfa

    val charts = shelf("liste", ChartSong.serializer()) { depo.charts.turkey() }
    val radios = shelf("radyolar", Track.serializer()) { depo.radio.turkish() }
    val trending = shelf("haftalik", Track.serializer()) { depo.audius.trending() }
    val readyLists = shelf("hazir", Album.serializer()) { depo.audius.popularLists() }
    val records = shelf("plaklar", Track.serializer()) { depo.archive.turkishRecords() }

    private fun <T> shelf(name: String, item: KSerializer<T>, fetch: suspend () -> List<T>) =
        ShelfLoader(viewModelScope, depo.kept, name, item, fetch)

    private val pages = HashMap<String, Loader<List<Track>>>()

    fun album(album: Album): Loader<List<Track>> = pages.getOrPut(album.id) {
        Loader(viewModelScope) {
            if (album.source == Source.ARCHIVE) depo.archive.tracks(album) else depo.audius.listTracks(album.id)
        }
    }

    fun genre(genre: Genre): Loader<List<Track>> =
        pages.getOrPut("tur:${genre.code}") { Loader(viewModelScope) { depo.audius.trending(genre.code) } }

    // ---- Çalan parça

    /** Sahnenin yerleşimi. Saniyede iki kez değişen konum bilgisi bilerek dışarıda: bütün ekran yeniden çizilmesin. */
    data class StagePlace(val open: Boolean = false, val wanted: Boolean = false)

    val stagePlace: StateFlow<StagePlace> = stage.state
        .map { StagePlace(open = it.track != null && it.problem == null, wanted = it.wanted) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StagePlace())

    val now: StateFlow<Now> = combine(hub.state, stage.state, hub.onAir, hub.from, library.data) { player, video, onAir, from, data ->
        val track = player.track
        val onStage = track?.isYouTube == true
        val sameVideo = onStage && video.track?.id == track?.id
        Now(
            track = track,
            playing = if (onStage) sameVideo && video.playing else player.playing,
            loading = if (onStage) sameVideo && video.loading else player.loading,
            durationMs = when {
                onStage -> if (sameVideo && video.durationMs > 0) video.durationMs else track!!.durationMs
                player.durationMs > 0 -> player.durationMs
                else -> track?.durationMs ?: 0L
            },
            liked = track != null && data.isLiked(track.id),
            onAir = onAir.takeIf { track?.isLive == true },
            from = from,
            shuffle = player.shuffle,
            repeat = player.repeat,
            upcoming = player.upcoming.mapNotNull { index -> player.queue.getOrNull(index)?.let { index to it } },
            problem = video.problem.takeIf { sameVideo },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Now())

    /** Listeye dokununca: çalan parçaya dokunulduysa oynatıcıyı açar, değilse listeyi o parçadan başlatır. */
    fun play(tracks: List<Track>, index: Int, from: String) {
        val track = tracks.getOrNull(index) ?: return
        if (now.value.track?.id == track.id && (now.value.playing || now.value.loading)) {
            openPlayer()
            return
        }
        if (track.isYouTube) {
            withYouTubePlace { place ->
                if (place == YouTubePlace.HERE) playHere(tracks, index, from)
                else handOver(place, tracks.drop(index) + tracks.take(index)) { playHere(tracks, index, from) }
            }
            return
        }
        // YouTube parçaları başka uygulamada çalacaksa buradaki sıraya karışmasınlar.
        val mine = if (givesAway) tracks.filterNot { it.isYouTube } else tracks
        hub.play(mine, mine.indexOf(track), from)
    }

    fun shuffle(tracks: List<Track>, from: String) {
        val videos = tracks.filter { it.isYouTube }
        if (videos.isEmpty()) {
            hub.shuffle(tracks, from)
            return
        }
        withYouTubePlace { place ->
            when {
                place == YouTubePlace.HERE -> hub.shuffle(tracks, from)
                videos.size * 2 >= tracks.size -> handOver(place, videos.shuffled()) { hub.shuffle(tracks, from) }
                else -> hub.shuffle(tracks - videos.toSet(), from)
            }
        }
    }

    /** Parçayı, ayar ne olursa olsun, uygulamanın içindeki oynatıcıda açar. */
    fun playHere(tracks: List<Track>, index: Int, from: String) {
        openPlayer()
        hub.play(tracks, index, from)
    }

    // ---- YouTube parçaları nerede çalsın?

    private val givesAway: Boolean
        get() = settings.youtubePlace.value.let { it != null && it != YouTubePlace.HERE }

    /** Seçilebilecek yerler: kurulu olmayan uygulama gösterilmez. */
    val youtubePlaces: List<YouTubePlace>
        get() = YouTubePlace.entries.filter { it == YouTubePlace.HERE || depo.youtubeApps.installed(it) }

    private fun withYouTubePlace(action: (YouTubePlace) -> Unit) {
        val place = settings.youtubePlace.value?.takeIf { it in youtubePlaces }
        when {
            place != null -> action(place)
            youtubePlaces.size == 1 -> action(YouTubePlace.HERE)
            else -> youtubeQuestion = { settings.youtubePlace.value?.let(action) }
        }
    }

    /** Soru yanıtlandı (null: vazgeçildi). */
    fun answerYouTubePlace(place: YouTubePlace?) {
        val waiting = youtubeQuestion
        youtubeQuestion = null
        if (place == null) return
        settings.setYoutubePlace(place)
        waiting?.invoke()
    }

    /**
     * YouTube parçalarını YouTube'un uygulamasına devreder. Birden çok parça varsa geçici bir YouTube listesi
     * yapılır ki orada art arda çalsınlar; liste yapılamazsa yalnızca ilk parça açılır.
     */
    private fun handOver(place: YouTubePlace, tracks: List<Track>, otherwise: () -> Unit) {
        val videos = tracks.filter { it.isYouTube }.distinctBy { it.id }.take(50)
        val first = videos.firstOrNull() ?: return
        hub.pause()
        viewModelScope.launch {
            val listId = if (videos.size < 2) null else withTimeoutOrNull(4_000) {
                runCatching { depo.youtube.temporaryList(videos.map { it.stream }) }.getOrNull()
            }
            if (depo.youtubeApps.open(place, first, listId)) library.remember(first) else otherwise()
        }
    }

    /** Yalnızca adı bilinen şarkı: YouTube Music'te doğrudan çalar ya da YouTube'da aranır. */
    fun playByName(query: String, title: String? = null, artist: String? = null) = withYouTubePlace { place ->
        when {
            place == YouTubePlace.HERE -> searchYouTube(query)
            depo.youtubeApps.playByName(place, query, title, artist) -> hub.pause()
            else -> searchYouTube(query)
        }
    }

    private fun searchYouTube(query: String) {
        if (depo.youtube.hasKey) {
            openTab(Screen.Search)
            submitSearch(query)
        } else {
            open(Screen.YouTubePage(query))
        }
    }

    fun toggleLike(track: Track) {
        val liked = shelf.value.isLiked(track.id)
        library.toggleLike(track)
        hub.say(
            when {
                liked -> "Beğenilenlerden çıkarıldı"
                track.isLive -> "Radyolarına eklendi"
                else -> "Beğenilenlere eklendi"
            },
        )
    }


    // ---- Arama

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()
    private var searchJob: Job? = null

    fun type(text: String) {
        _search.update { it.copy(text = text) }
        searchJob?.cancel()
        if (text.isBlank()) {
            _search.value = SearchState()
            return
        }
        searchJob = viewModelScope.launch {
            delay(700)
            if (text.trim().length >= 2) runSearch(text.trim(), submitted = false)
        }
    }

    /** Klavyeden "Ara"ya basınca veya hazır bir aramaya dokununca. YouTube araması yalnızca burada harcanır. */
    fun submitSearch(text: String = _search.value.text) {
        val query = text.trim()
        if (query.isEmpty()) return
        _search.update { it.copy(text = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch { runSearch(query, submitted = true) }
        if (YouTube.parse(query) == null && "://" !in query) library.rememberSearch(query)
    }

    fun forgetSearch(query: String) = library.forgetSearch(query)

    private suspend fun runSearch(query: String, submitted: Boolean) = coroutineScope {
        val link = YouTube.parse(query)
        if (link != null && link.videoId == null && link.listId != null) {
            importYouTubeList(link.listId)
            return@coroutineScope
        }
        if (link != null || Regex("https?://\\S+").matches(query)) {
            _search.value = SearchState(text = query, ran = query, linked = Load.Busy)
            _search.update { it.copy(linked = attempt { resolveLink(query) }) }
            return@coroutineScope
        }
        val same = _search.value.ran == query
        if (!same) {
            _search.update {
                SearchState(text = it.text, ran = query, songs = Load.Busy, radios = Load.Busy, albums = Load.Busy)
            }
            launch {
                val result = attempt { searchSongs(query) }
                _search.update { it.copy(songs = result) }
            }
            launch {
                val result = attempt { depo.radio.search(query) }
                _search.update { it.copy(radios = result) }
            }
            launch {
                val result = attempt { searchAlbums(query) }
                _search.update { it.copy(albums = result) }
            }
        }
        if (submitted && depo.youtube.hasKey && _search.value.youtube !is Load.Ready) {
            _search.update { it.copy(youtube = Load.Busy) }
            val result = attempt { depo.youtube.search(query) }
            _search.update { it.copy(youtube = explainKey(result)) }
        }
    }

    private fun <T> explainKey(result: Load<T>): Load<T> =
        if (result is Load.Failed && "403" in result.reason) {
            Load.Failed("YouTube anahtarın bugünkü arama hakkını doldurdu ya da geçersiz.")
        } else if (result is Load.Failed && "400" in result.reason) {
            Load.Failed("YouTube anahtarın geçersiz. Ayarlardan kontrol et.")
        } else {
            result
        }

    /** İki şarkı kaynağını aynı anda sorar, sonuçları sırayla birleştirir. Biri çökerse diğeri yeter. */
    private suspend fun searchSongs(query: String): List<Track> = coroutineScope {
        val audius = async { runCatching { depo.audius.search(query) } }
        val jamendo = async { runCatching { depo.openverse.search(query) } }
        val first = audius.await()
        val second = jamendo.await()
        if (first.isFailure && second.isFailure) throw first.exceptionOrNull()!!
        val a = first.getOrDefault(emptyList())
        val b = second.getOrDefault(emptyList())
        buildList {
            for (i in 0 until maxOf(a.size, b.size)) {
                a.getOrNull(i)?.let(::add)
                b.getOrNull(i)?.let(::add)
            }
        }
    }

    private suspend fun searchAlbums(query: String): List<Album> = coroutineScope {
        val lists = async { runCatching { depo.audius.searchLists(query) } }
        val archive = async { runCatching { depo.archive.search(query) } }
        val first = lists.await()
        val second = archive.await()
        if (first.isFailure && second.isFailure) throw second.exceptionOrNull()!!
        second.getOrDefault(emptyList()).take(12) + first.getOrDefault(emptyList()).take(8)
    }

    // ---- Bağlantıyla ekleme

    private suspend fun resolveLink(text: String): Track {
        val video = YouTube.parse(text)?.videoId
        if (video != null) return depo.youtube.describe(video)
        val url = Regex("https?://\\S+").find(text)!!.value
        val type = depo.http.contentType(url)
        val hls = "mpegurl" in type
        if (!hls && !type.startsWith("audio/") && type != "application/ogg") throw IOException("Ses değil: $type")
        val name = url.substringBefore('?').substringAfterLast('/').let(Uri::decode).ifBlank { url.toUri().host.orEmpty() }
        return Track(
            id = "link:$url",
            source = Source.LINK,
            title = name,
            artist = url.toUri().host.orEmpty(),
            stream = url,
            page = url,
            hls = hls,
        )
    }

    /** YouTube uygulamasında Paylaş → Müzik Depom denince, ya da uygulama içi YouTube'da videoya dokununca. */
    fun openShared(text: String) {
        val link = YouTube.parse(text)
        when {
            link?.videoId != null -> viewModelScope.launch {
                when (val result = attempt { depo.youtube.describe(link.videoId) }) {
                    is Load.Ready -> sheet = Sheet.ForTrack(result.value)
                    is Load.Failed -> hub.say("Video bulunamadı. Gizli ya da kaldırılmış olabilir.")
                    Load.Busy -> Unit
                }
            }
            link?.listId != null -> importYouTubeList(link.listId)
            else -> {
                openTab(Screen.Search)
                submitSearch(text.take(100))
            }
        }
    }

    private fun importYouTubeList(listId: String) {
        if (!depo.youtube.hasKey) {
            hub.say("Bütün listeyi aktarmak için Ayarlar'dan YouTube anahtarı ekle.")
            return
        }
        hub.say("YouTube listesi aktarılıyor…")
        viewModelScope.launch {
            val result = attempt { depo.youtube.listTitle(listId) to depo.youtube.listTracks(listId) }
            if (result is Load.Ready && result.value.second.isNotEmpty()) {
                val (title, tracks) = result.value
                val id = library.createPlaylist(title, tracks)
                openTab(Screen.Shelf)
                open(Screen.ListPage(id))
                hub.say("${tracks.size} parça aktarıldı")
            } else {
                hub.say("Liste aktarılamadı. Gizli bir liste olabilir.")
            }
        }
    }

    /** Listede adı geçen şarkıyı YouTube'da bulur ve çalar. */
    fun findOnYouTube(song: ChartSong) = playByName(song.query, song.title, song.artist)

    val hasYouTubeKey: Boolean get() = depo.youtube.hasKey

    /** Aranan şarkı adıyla doğrudan çalınabiliyor mu? (YouTube Music seçili ve kurulu) */
    val playsByName: Boolean
        get() = settings.youtubePlace.value == YouTubePlace.MUSIC && depo.youtubeApps.installed(YouTubePlace.MUSIC)

    // ---- Listeler

    fun createList(name: String, track: Track?) {
        val id = library.createPlaylist(name, listOfNotNull(track))
        hub.say("“${name.trim()}” oluşturuldu")
        if (track == null) open(Screen.ListPage(id))
    }

    fun renameList(id: String, name: String) = library.renamePlaylist(id, name)

    fun deleteList(id: String) {
        if (stack.last() == Screen.ListPage(id)) back()
        library.deletePlaylist(id)
    }

    fun addToList(id: String, track: Track) {
        val name = shelf.value.playlist(id)?.name.orEmpty()
        hub.say(if (library.addToPlaylist(id, track)) "“$name” listesine eklendi" else "Zaten “$name” listesinde")
    }

    fun removeFromList(id: String, track: Track) = library.removeFromPlaylist(id, track.id)

    fun moveInList(id: String, track: Track, step: Int) = library.moveInPlaylist(id, track.id, step)

    fun clearHistory() = library.clearHistory()

    // ---- Yedek

    fun exportTo(target: Uri) {
        viewModelScope.launch {
            val done = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(target, "wt")!!
                        .use { it.write(library.export().toByteArray()) }
                }.isSuccess
            }
            hub.say(if (done) "Yedek kaydedildi" else "Yedek kaydedilemedi")
        }
    }

    fun importFrom(source: Uri) {
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
                runCatching {
                    val text = getApplication<Application>().contentResolver.openInputStream(source)!!
                        .use { it.readBytes().decodeToString() }
                    library.import(text)
                }.getOrNull()
            }
            hub.say(if (added == null) "Bu dosya bir Müzik Depom yedeği değil" else "Yedek yüklendi, $added parça eklendi")
        }
    }

    // ---- Dışarı açma

    fun share(track: Track): Intent? = track.page?.let { page ->
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${track.title}\n$page"),
            null,
        )
    }

    init {
        charts.load()
        radios.load()
        trending.load()
        readyLists.load()
        records.load()
    }
}
