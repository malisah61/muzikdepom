package com.mehmetalisahin.muzikdepom.player

import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.mehmetalisahin.muzikdepom.Depo
import com.mehmetalisahin.muzikdepom.MainActivity
import com.mehmetalisahin.muzikdepom.data.Archive
import com.mehmetalisahin.muzikdepom.data.SavedQueue
import com.mehmetalisahin.muzikdepom.depo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Müziği uygulama kapalıyken, ekran kilitliyken de çalan servis.
 *
 * Bildirim, kilit ekranı, kulaklık ve araç düğmeleri [MediaSession] üzerinden buraya bağlanır.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val main = Handler(Looper.getMainLooper())
    private lateinit var depo: Depo
    private lateinit var exo: ExoPlayer
    private lateinit var queue: QueuePlayer
    private var session: MediaSession? = null

    private var failures = 0
    private var waitingForNetwork = false

    private val networkWatcher = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            main.post {
                if (!waitingForNetwork) return@post
                waitingForNetwork = false
                exo.prepare()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        depo = applicationContext.depo

        val network = DefaultDataSource.Factory(this, OkHttpDataSource.Factory(depo.streamClient))
        val streams = DefaultMediaSourceFactory(this).setDataSourceFactory(
            ResolvingDataSource.Factory(network) { request ->
                if (request.uri.scheme != Archive.SCHEME) return@Factory request
                val address = runBlocking { depo.archive.resolve(request.uri.schemeSpecificPart) }
                request.withUri(address.toUri())
            },
        )

        exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(QueueSourceFactory(streams))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        exo.addListener(Watcher())

        queue = QueuePlayer(exo, depo.stage)
        depo.queue = queue

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).putExtra(MainActivity.OPEN_PLAYER, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, queue)
            .setCallback(SessionCallback())
            .setSessionActivity(openApp)
            .setMediaButtonPreferences(likeButton())
            .build()

        scope.launch {
            depo.library.data.map { it.isLiked(exo.currentMediaItem?.mediaId.orEmpty()) }
                .distinctUntilChanged()
                .collect { refreshLikeButton() }
        }
        getSystemService<ConnectivityManager>()?.registerDefaultNetworkCallback(networkWatcher)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        runCatching { getSystemService<ConnectivityManager>()?.unregisterNetworkCallback(networkWatcher) }
        saveQueue()
        depo.queue = null
        session?.release()
        session = null
        exo.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun saveQueue() {
        val tracks = List(exo.mediaItemCount) { exo.getMediaItemAt(it).track() }
        if (tracks.isEmpty() || tracks.any { it == null }) return
        depo.queueStore.save(
            SavedQueue(
                tracks = tracks.filterNotNull(),
                index = exo.currentMediaItemIndex,
                positionMs = if (exo.currentMediaItem?.track()?.isLive == true) 0L else exo.currentPosition.coerceAtLeast(0L),
                from = depo.hub.from.value,
            ),
        )
    }

    private fun likeButton(): ImmutableList<CommandButton> {
        val liked = depo.library.data.value.isLiked(exo.currentMediaItem?.mediaId.orEmpty())
        return ImmutableList.of(
            CommandButton.Builder(if (liked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED)
                .setDisplayName(if (liked) "Beğenilenlerden çıkar" else "Beğen")
                .setSessionCommand(LIKE)
                .build(),
        )
    }

    private fun refreshLikeButton() {
        session?.setMediaButtonPreferences(likeButton())
    }

    private inner class Watcher : Player.Listener {

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            depo.hub.onAir.value = null
            refreshLikeButton()
            saveQueue()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) saveQueue()
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (!events.containsAny(Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION)) return
            if (!player.isPlaying) return
            failures = 0
            waitingForNetwork = false
            player.currentMediaItem?.track()?.takeUnless { it.isYouTube }?.let(depo.hub::started)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) depo.hub.cancelSleep()
        }

        /** Radyolar çalan şarkının adını akışın içinde gönderir. */
        override fun onMetadata(metadata: Metadata) {
            val station = exo.currentMediaItem?.track()?.takeIf { it.isLive } ?: return
            for (i in 0 until metadata.length()) {
                val title = (metadata[i] as? IcyInfo)?.title?.trim() ?: continue
                val song = title.takeIf { it.length > 2 && it != "-" && !it.equals(station.title, ignoreCase = true) }
                if (song == depo.hub.onAir.value) continue
                depo.hub.onAir.value = song
                showOnLockScreen(station.title, song)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val track = exo.currentMediaItem?.track()
            val offline = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
            if (offline && getSystemService<ConnectivityManager>()?.activeNetwork == null) {
                waitingForNetwork = true
                depo.hub.say("İnternet yok. Bağlantı gelince devam edecek.")
                return
            }
            failures++
            val name = track?.title ?: "Parça"
            if (track?.isLive != true && exo.hasNextMediaItem() && failures < 4) {
                depo.hub.say("“$name” açılamadı, sıradakine geçildi.")
                exo.seekToNextMediaItem()
                exo.prepare()
            } else {
                depo.hub.say(if (track?.isLive == true) "$name şu an yayında değil." else "“$name” açılamadı.")
                exo.playWhenReady = false
            }
        }

        private fun showOnLockScreen(station: String, song: String?) {
            val item = exo.currentMediaItem ?: return
            val text = item.mediaMetadata.buildUpon()
                .setTitle(song ?: station)
                .setArtist(if (song == null) "Canlı radyo" else station)
                .build()
            exo.replaceMediaItem(exo.currentMediaItemIndex, item.buildUpon().setMediaMetadata(text).build())
        }
    }

    private inner class SessionCallback : MediaSession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult =
            MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(LIKE).build(),
                )
                .setMediaButtonPreferences(likeButton())
                .build()

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction != LIKE.customAction) {
                return super.onCustomCommand(session, controller, customCommand, args)
            }
            exo.currentMediaItem?.track()?.let(depo.library::toggleLike)
            refreshLikeButton()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(mediaItems.map { it.track()?.toMediaItem() ?: it }.toMutableList())

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val saved = depo.queueStore.load()
                ?: return Futures.immediateFailedFuture(UnsupportedOperationException("Kayıtlı sıra yok"))
            // Uygulama ekranda değilken başlıyor: YouTube parçalarını baştan ele.
            val current = saved.tracks[saved.index]
            val tracks = saved.tracks.filterNot { it.isYouTube }
            if (tracks.isEmpty()) {
                return Futures.immediateFailedFuture(UnsupportedOperationException("Arka planda çalınacak parça yok"))
            }
            val index = tracks.indexOf(current)
            depo.hub.from.value = saved.from
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(
                    tracks.map { it.toMediaItem() },
                    index.coerceAtLeast(0),
                    if (index >= 0) saved.positionMs else 0L,
                ),
            )
        }
    }

    private companion object {
        val LIKE = SessionCommand("com.mehmetalisahin.muzikdepom.BEGEN", Bundle.EMPTY)
    }
}
