package com.mehmetalisahin.muzikdepom.player

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SilenceMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.mehmetalisahin.muzikdepom.data.DepoJson
import com.mehmetalisahin.muzikdepom.data.Track
import java.util.concurrent.ConcurrentHashMap

private const val TRACK_EXTRA = "parca"
private const val YOUTUBE_SCHEME = "youtube"

/** Aynı parçayı her seferinde JSON'dan çözmemek için. */
private val known = ConcurrentHashMap<String, Track>()

fun Track.toMediaItem(): MediaItem {
    known[id] = this
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(if (isYouTube) "$YOUTUBE_SCHEME:$stream" else stream)
        .setMimeType(if (hls) MimeTypes.APPLICATION_M3U8 else null)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist.ifEmpty { source.label })
                .setAlbumTitle(album)
                .setArtworkUri(artwork?.toUri())
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .setMediaType(if (isLive) MediaMetadata.MEDIA_TYPE_RADIO_STATION else MediaMetadata.MEDIA_TYPE_MUSIC)
                .setExtras(Bundle().apply { putString(TRACK_EXTRA, DepoJson.encodeToString(Track.serializer(), this@toMediaItem)) })
                .build(),
        )
        .build()
}

fun MediaItem.track(): Track? {
    known[mediaId]?.let { return it }
    val json = mediaMetadata.extras?.getString(TRACK_EXTRA) ?: return null
    return runCatching { DepoJson.decodeFromString(Track.serializer(), json) }.getOrNull()?.also { known[mediaId] = it }
}

/**
 * YouTube parçaları sırada yerini tutar ama ExoPlayer onları çalmaz: yerlerine kısa bir sessizlik konur,
 * çalma işini resmî YouTube oynatıcısı üstlenir ([QueuePlayer]).
 */
@UnstableApi
class QueueSourceFactory(private val streams: MediaSource.Factory) : MediaSource.Factory {

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        if (mediaItem.localConfiguration?.uri?.scheme != YOUTUBE_SCHEME) return streams.createMediaSource(mediaItem)
        return SilenceMediaSource.Factory()
            .setDurationUs(2_000_000L)
            .createMediaSource()
            .apply { updateMediaItem(mediaItem) }
    }

    override fun getSupportedTypes(): IntArray = streams.supportedTypes

    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider): MediaSource.Factory = apply {
        streams.setDrmSessionManagerProvider(provider)
    }

    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy): MediaSource.Factory = apply {
        streams.setLoadErrorHandlingPolicy(policy)
    }
}
