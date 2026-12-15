package com.mehmetalisahin.muzikdepom.player

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.core.net.toUri
import com.mehmetalisahin.muzikdepom.data.Track
import com.mehmetalisahin.muzikdepom.data.YouTubePlace

/**
 * YouTube parçalarını YouTube'un kendi uygulamalarına devreder.
 *
 * Arka planda ve ekran kapalıyken çalma, YouTube Premium'un yalnızca bu uygulamalarda geçen hakkıdır. Burada yapılan,
 * herkese açık bağlantıyı o uygulamada açmaktan ibarettir; hesaba veya akışa dokunulmaz.
 */
class YouTubeApps(private val context: Context) {

    fun installed(place: YouTubePlace): Boolean {
        val app = place.packageName ?: return false
        return context.packageManager.getLaunchIntentForPackage(app) != null
    }

    /** Parçayı, [listId] verilirse onunla başlayan geçici listeyi açar. Uygulama yoksa false döner. */
    fun open(place: YouTubePlace, track: Track, listId: String?): Boolean {
        val host = if (place == YouTubePlace.MUSIC) "music.youtube.com" else "www.youtube.com"
        val address = "https://$host/watch?v=${track.stream}" + if (listId != null) "&list=$listId" else ""
        return launch(Intent(Intent.ACTION_VIEW, address.toUri()).setPackage(place.packageName))
    }

    /**
     * Adı bilinen şarkıyı YouTube Music'te arayıp çalar. Android'in ortak "şunu çal" isteğini kullanır;
     * uygulama desteklemiyorsa arama sayfasını açar.
     */
    fun playByName(place: YouTubePlace, query: String, title: String? = null, artist: String? = null): Boolean {
        if (place == YouTubePlace.MUSIC) {
            val ask = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                .setPackage(place.packageName)
                .putExtra(SearchManager.QUERY, query)
            if (title != null) {
                ask.putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/audio")
                    .putExtra(MediaStore.EXTRA_MEDIA_TITLE, title)
                    .putExtra(MediaStore.EXTRA_MEDIA_ARTIST, artist)
            } else {
                ask.putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            }
            if (launch(ask)) return true
        }
        val page = if (place == YouTubePlace.MUSIC) {
            "https://music.youtube.com/search".toUri().buildUpon().appendQueryParameter("q", query)
        } else {
            "https://www.youtube.com/results".toUri().buildUpon().appendQueryParameter("search_query", query)
        }
        return launch(Intent(Intent.ACTION_VIEW, page.build()).setPackage(place.packageName))
    }

    private fun launch(intent: Intent): Boolean =
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}
