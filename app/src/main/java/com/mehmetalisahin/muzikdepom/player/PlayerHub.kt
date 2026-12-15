package com.mehmetalisahin.muzikdepom.player

import android.app.Application
import android.content.ComponentName
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mehmetalisahin.muzikdepom.Depo
import com.mehmetalisahin.muzikdepom.data.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Arayüzün gördüğü oynatma durumu (YouTube dışındaki parçalar için). */
data class PlayerState(
    val queue: List<Track> = emptyList(),
    val index: Int = 0,
    /** Sıradaki parçaların çalınma sırasıyla [queue] içindeki yerleri. Karışık çalmayı da hesaba katar. */
    val upcoming: List<Int> = emptyList(),
    val playing: Boolean = false,
    val loading: Boolean = false,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
) {
    val track: Track? get() = queue.getOrNull(index)
}

sealed interface Sleep {
    data class At(val elapsedRealtime: Long) : Sleep
    data object EndOfTrack : Sleep
}

/** Arayüz ile [PlaybackService] arasındaki köprü. Bütün çağrılar ana iş parçacığındadır. */
class PlayerHub(private val app: Application, private val depo: Depo) {

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    /** Radyoda o an çalan şarkı. */
    val onAir = MutableStateFlow<String?>(null)

    /** Sıranın nereden geldiği: liste adı, "Arama" gibi. */
    val from = MutableStateFlow("")

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _sleep = MutableStateFlow<Sleep?>(null)
    val sleep: StateFlow<Sleep?> = _sleep.asStateFlow()
    private var sleepJob: Job? = null

    private var connection: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val waiting = ArrayDeque<(MediaController) -> Unit>()
    private var leaving: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refresh(
                player,
                queueChanged = events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED,
                ),
            )
        }
    }

    init {
        depo.scope.launch {
            depo.stage.state.map { if (it.playing) it.track else null }
                .distinctUntilChanged()
                .collect { track -> if (track != null) started(track) }
        }
    }

    fun connect() {
        leaving?.cancel()
        leaving = null
        if (connection != null) return
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        connection = future
        future.addListener({
            if (connection !== future) return@addListener
            val ready = runCatching { future.get() }.getOrNull()
            if (ready == null) {
                connection = null
                return@addListener
            }
            controller = ready
            ready.addListener(listener)
            if (ready.mediaItemCount == 0 && waiting.isEmpty()) restoreLastQueue(ready)
            refresh(ready, queueChanged = true)
            while (waiting.isNotEmpty()) waiting.removeFirst().invoke(ready)
        }, ContextCompat.getMainExecutor(app))
    }

    /**
     * Uygulama ekrandan gidince bağlantıyı bırakır. Biraz bekler: ekran kapanırken arka plan parçasına
     * geçildiyse servisin ön plana çıkmasına zaman tanınmalı, yoksa sistem onu kapatır.
     */
    fun disconnectSoon() {
        leaving?.cancel()
        leaving = depo.scope.launch {
            delay(3_000)
            disconnect()
        }
    }

    private fun disconnect() {
        controller?.removeListener(listener)
        controller = null
        connection?.let { MediaController.releaseFuture(it) }
        connection = null
    }

    private fun use(action: (MediaController) -> Unit) {
        val ready = controller
        if (ready != null) action(ready) else {
            waiting += action
            connect()
        }
    }

    /** Uygulama açılınca son sıra hazır bekler, kendiliğinden çalmaz. */
    private fun restoreLastQueue(player: MediaController) {
        val saved = depo.queueStore.load() ?: return
        from.value = saved.from
        player.setMediaItems(saved.tracks.map { it.toMediaItem() }, saved.index, saved.positionMs)
    }

    fun play(tracks: List<Track>, index: Int = 0, from: String = "") {
        if (tracks.isEmpty()) return
        // Yüzlerce radyoluk listeyi olduğu gibi sıraya koyma; dokunulan yerin çevresi yeter.
        val start = index.coerceIn(tracks.indices)
        val first = (start - 50).coerceAtLeast(0)
        val part = tracks.subList(first, (start + 150).coerceAtMost(tracks.size))
        use { player ->
            this.from.value = from
            player.setMediaItems(part.map { it.toMediaItem() }, start - first, C.TIME_UNSET)
            player.prepare()
            player.play()
        }
    }

    fun shuffle(tracks: List<Track>, from: String = "") {
        if (tracks.isEmpty()) return
        use { it.shuffleModeEnabled = true }
        play(tracks, tracks.indices.random(), from)
    }

    fun toggle() = use { player ->
        if (_state.value.track?.isYouTube == true) {
            if (depo.stage.state.value.track != null) depo.stage.toggle() else player.play()
        } else if (player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }

    /** Parça YouTube uygulamasına devredilirken buradaki müzik sussun. */
    fun pause() {
        depo.queue?.pause()
    }

    fun next() = use { it.seekToNext() }

    fun previous() = use { it.seekToPrevious() }

    fun jumpTo(index: Int) = use { player ->
        val running = if (_state.value.track?.isYouTube == true) depo.stage.wanted else player.playWhenReady
        player.seekToDefaultPosition(index)
        if (!running) player.play()
    }

    fun seekTo(positionMs: Long) = use { player ->
        if (_state.value.track?.isYouTube == true) depo.stage.seekTo(positionMs) else player.seekTo(positionMs)
    }

    fun positionMs(): Long =
        if (_state.value.track?.isYouTube == true) depo.stage.state.value.positionMs
        else controller?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun playNext(track: Track) = use { player ->
        if (player.mediaItemCount == 0) play(listOf(track)) else {
            player.addMediaItem(player.currentMediaItemIndex + 1, track.toMediaItem())
            say("Sıradaki: ${track.title}")
        }
    }

    fun addToQueue(track: Track) = use { player ->
        if (player.mediaItemCount == 0) play(listOf(track)) else {
            player.addMediaItem(track.toMediaItem())
            say("Sıraya eklendi: ${track.title}")
        }
    }

    fun removeFromQueue(index: Int) = use { it.removeMediaItem(index) }

    fun toggleShuffle() = use { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = use { player ->
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun say(message: String) {
        _messages.tryEmit(message)
    }

    /** Parça gerçekten çalmaya başlayınca: geçmişe yaz, radyoysa rehbere haber ver. */
    fun started(track: Track) {
        if (depo.library.data.value.history.firstOrNull()?.id == track.id) return
        depo.library.remember(track)
        if (track.isLive) depo.scope.launch { runCatching { depo.radio.countClick(track) } }
    }

    fun sleepIn(minutes: Int) {
        cancelSleep()
        val length = minutes * 60_000L
        _sleep.value = Sleep.At(SystemClock.elapsedRealtime() + length)
        sleepJob = depo.scope.launch {
            delay(length)
            depo.queue?.pause()
            _sleep.value = null
        }
    }

    fun sleepAtEndOfTrack() {
        cancelSleep()
        depo.queue?.stopAfterTrack = true
        _sleep.value = Sleep.EndOfTrack
    }

    fun cancelSleep() {
        sleepJob?.cancel()
        sleepJob = null
        depo.queue?.stopAfterTrack = false
        _sleep.value = null
    }

    private fun refresh(player: Player, queueChanged: Boolean) {
        val queue = if (queueChanged) {
            List(player.mediaItemCount) { player.getMediaItemAt(it).track() }.filterNotNull()
        } else {
            _state.value.queue
        }
        _state.update { old ->
            PlayerState(
                queue = queue,
                index = player.currentMediaItemIndex,
                upcoming = if (queueChanged) upcoming(player) else old.upcoming,
                playing = player.isPlaying,
                loading = player.playWhenReady && player.playbackState == Player.STATE_BUFFERING,
                durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L,
                shuffle = player.shuffleModeEnabled,
                repeat = player.repeatMode,
            )
        }
    }

    private fun upcoming(player: Player): List<Int> {
        val timeline = player.currentTimeline
        val order = ArrayList<Int>()
        var index = player.currentMediaItemIndex
        while (order.size < timeline.windowCount) {
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
            if (index == C.INDEX_UNSET) break
            order += index
        }
        return order
    }
}
