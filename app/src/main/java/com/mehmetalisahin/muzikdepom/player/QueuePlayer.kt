package com.mehmetalisahin.muzikdepom.player

import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.mehmetalisahin.muzikdepom.data.Track

/**
 * Tek sıra, iki oynatıcı.
 *
 * Sıra her zaman ExoPlayer'da durur. Sıradaki parça YouTube'dan değilse ExoPlayer çalar ve ekran kapalıyken de
 * sürer. YouTube parçasına gelince ExoPlayer susar, [YouTubeStage] ekrandaki resmî oynatıcıyı açar. Uygulama
 * ekranda değilken YouTube parçaları atlanır; o parçalar görünmeden çalınmaz.
 */
@UnstableApi
class QueuePlayer(private val exo: ExoPlayer, private val stage: YouTubeStage) : ForwardingPlayer(exo) {

    /** "Bu parça bitince dur" seçiliyse true. */
    var stopAfterTrack = false
        set(value) {
            field = value
            exo.pauseAtEndOfMediaItems = value
        }

    private val track: Track? get() = exo.currentMediaItem?.track()
    private val onYouTube: Boolean get() = track?.isYouTube == true
    private val wanted: Boolean get() = if (onYouTube) stage.wanted else exo.playWhenReady

    init {
        stage.onEnded = { youTubeEnded() }
        exo.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val next = mediaItem?.track()
                when {
                    next?.isYouTube != true -> stage.stop()
                    exo.playWhenReady -> startYouTube()
                    // Duraklatılmışken başka bir YouTube parçasına geçildi: eski video sahnede kalmasın.
                    stage.state.value.track?.id != next.id && !stage.wanted -> stage.stop()
                }
            }
        })
    }

    override fun play() {
        if (!onYouTube) {
            if (exo.playbackState == Player.STATE_IDLE) exo.prepare()
            exo.play()
        } else if (stage.isPlaying) {
            // Kulaklık düğmesi: oturum YouTube'un çaldığını bilmez, hep "çal" gönderir.
            stage.pause()
        } else {
            startYouTube()
        }
    }

    override fun pause() {
        stage.pause()
        exo.pause()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) = if (playWhenReady) play() else pause()

    override fun stop() {
        stage.pause()
        exo.stop()
    }

    override fun seekTo(positionMs: Long) = if (onYouTube) stage.seekTo(positionMs) else exo.seekTo(positionMs)

    override fun seekTo(mediaItemIndex: Int, positionMs: Long) = moving { exo.seekTo(mediaItemIndex, positionMs) }

    override fun seekToDefaultPosition(mediaItemIndex: Int) = moving { exo.seekToDefaultPosition(mediaItemIndex) }

    override fun seekToNext() = moving { exo.seekToNext() }

    override fun seekToNextMediaItem() = moving { exo.seekToNextMediaItem() }

    override fun seekToPreviousMediaItem() = moving { exo.seekToPreviousMediaItem() }

    override fun seekToPrevious() =
        if (onYouTube && stage.state.value.positionMs > 3_000L) stage.seekTo(0L) else moving { exo.seekToPrevious() }

    /** Uygulama ekrandan gidince: YouTube susar; ekran kapandıysa sıradaki arka plan parçasına geçilir. */
    fun leftScreen(screenOff: Boolean) {
        stage.visible = false
        if (!onYouTube || !stage.wanted) return
        stage.pause()
        if (screenOff) skipYouTube()
    }

    fun backOnScreen() {
        stage.visible = true
    }

    private fun startYouTube() {
        val track = track ?: return
        if (exo.playbackState != Player.STATE_IDLE) exo.stop()
        exo.playWhenReady = false
        if (stage.visible) stage.play(track) else skipYouTube()
    }

    /** Arka plandayken sıradaki ilk YouTube olmayan parçaya atlar. Yoksa sessizce bekler. */
    private fun skipYouTube() {
        val next = nextBackgroundIndex() ?: return
        exo.seekTo(next, 0L)
        exo.prepare()
        exo.play()
    }

    private fun nextBackgroundIndex(): Int? {
        val timeline = exo.currentTimeline
        val repeat = if (exo.repeatMode == Player.REPEAT_MODE_ALL) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        var index = exo.currentMediaItemIndex
        repeat(timeline.windowCount) {
            index = timeline.getNextWindowIndex(index, repeat, exo.shuffleModeEnabled)
            if (index == C.INDEX_UNSET) return null
            if (exo.getMediaItemAt(index).track()?.isYouTube == false) return index
        }
        return null
    }

    private fun youTubeEnded() {
        when {
            stopAfterTrack -> {
                stopAfterTrack = false
                stage.pause()
            }
            exo.repeatMode == Player.REPEAT_MODE_ONE -> stage.restart()
            exo.hasNextMediaItem() -> {
                exo.seekToNextMediaItem()
                start()
            }
            else -> stage.pause()
        }
    }

    private inline fun moving(step: () -> Unit) {
        val playing = wanted
        step()
        if (playing) start()
    }

    /** Sıradaki parça hangi oynatıcınınsa onu başlatır. */
    private fun start() {
        if (onYouTube) {
            startYouTube()
        } else {
            if (exo.playbackState == Player.STATE_IDLE) exo.prepare()
            exo.play()
        }
    }
}
