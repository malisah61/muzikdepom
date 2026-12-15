package com.mehmetalisahin.muzikdepom.data

import java.net.URLEncoder
import kotlinx.serialization.json.JsonElement

/** Bağlantının gösterdiği şey: tek video veya bütün bir liste. */
data class YouTubeLink(val videoId: String?, val listId: String?)

/**
 * YouTube: ad ve kapak bilgisi YouTube'un herkese açık uçlarından gelir, parça resmî oynatıcıda çalar.
 * Video veya ses dosyasının adresi hiçbir yerde çıkarılmaz.
 */
class YouTube(private val http: Http, private val key: () -> String) {

    val hasKey: Boolean get() = key().isNotBlank()

    /** Bağlantıdaki videonun adını, kanalını ve kapağını getirir. Anahtar gerekmez. */
    suspend fun describe(videoId: String): Track {
        val info = http.json(
            "https://www.youtube.com/oembed",
            "url" to "https://www.youtube.com/watch?v=$videoId",
            "format" to "json",
        )
        return track(
            id = videoId,
            title = info.text("title")?.plain() ?: "YouTube videosu",
            channel = info.text("author_name")?.plain().orEmpty(),
        )
    }

    suspend fun search(query: String): List<Track> {
        val found = data(
            "search",
            "part" to "snippet",
            "type" to "video",
            "videoCategoryId" to "10",
            "videoEmbeddable" to "true",
            "videoSyndicated" to "true",
            "maxResults" to "25",
            "regionCode" to "TR",
            "relevanceLanguage" to "tr",
            "q" to query,
        ).list("items").mapNotNull { item ->
            snippetTrack(item.at("id").text("videoId"), item.at("snippet"))
        }.distinctBy { it.id }
        if (found.isEmpty()) return found
        val lengths = runCatching {
            durations(data("videos", "part" to "contentDetails", "id" to found.joinToString(",") { it.stream }))
        }.getOrDefault(emptyMap())
        return found.map { it.copy(durationMs = lengths[it.stream] ?: 0L) }
    }

    suspend fun listTracks(listId: String): List<Track> {
        val all = ArrayList<Track>()
        var page: String? = null
        do {
            val root = data(
                "playlistItems",
                "part" to "snippet",
                "maxResults" to "50",
                "playlistId" to listId,
                "pageToken" to page,
            )
            root.list("items").mapNotNullTo(all) { item ->
                val snippet = item.at("snippet")
                val title = snippet.text("title")
                if (title == "Private video" || title == "Deleted video") return@mapNotNullTo null
                snippetTrack(snippet.at("resourceId").text("videoId"), snippet, snippet.text("videoOwnerChannelTitle"))
            }
            page = root.text("nextPageToken")
        } while (page != null && all.size < 300)
        return all
    }

    suspend fun listTitle(listId: String): String =
        data("playlists", "part" to "snippet", "id" to listId)
            .list("items").firstOrNull().at("snippet").text("title")?.plain() ?: "YouTube listesi"

    /**
     * Videolardan YouTube'un kendi geçici listesini oluşturur ("Adsız liste", en çok 50 video) ve kimliğini verir.
     * Böylece bir çalma listesinin tamamı YouTube uygulamasında art arda çalabilir.
     */
    suspend fun temporaryList(videoIds: List<String>): String? =
        listIn(http.destination("https://www.youtube.com/watch_videos", "video_ids" to videoIds.take(50).joinToString(",")))

    private suspend fun data(path: String, vararg params: Pair<String, String?>): JsonElement =
        http.json("https://www.googleapis.com/youtube/v3/$path", *params, "key" to key().trim())

    companion object {
        private val ID = Regex("[A-Za-z0-9_-]{11}")

        fun track(id: String, title: String, channel: String, durationMs: Long = 0L) = Track(
            id = "youtube:$id",
            source = Source.YOUTUBE,
            title = title,
            artist = channel.removeSuffix(" - Topic"),
            artwork = "https://i.ytimg.com/vi/$id/mqdefault.jpg",
            stream = id,
            durationMs = durationMs,
            page = "https://www.youtube.com/watch?v=$id",
        )

        internal fun snippetTrack(id: String?, snippet: JsonElement?, channel: String? = null): Track? {
            if (id == null || !ID.matches(id)) return null
            return track(
                id = id,
                title = snippet.text("title")?.plain() ?: return null,
                channel = (channel ?: snippet.text("channelTitle"))?.plain().orEmpty(),
            )
        }

        internal fun durations(root: JsonElement): Map<String, Long> = root.list("items").mapNotNull { item ->
            val id = item.text("id") ?: return@mapNotNull null
            id to isoDuration(item.at("contentDetails").text("duration"))
        }.toMap()

        /** "PT3M45S" → milisaniye. */
        internal fun isoDuration(text: String?): Long {
            val match = Regex("P(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?").matchEntire(text ?: return 0L) ?: return 0L
            val (days, hours, minutes, seconds) = match.destructured
            fun String.value() = toLongOrNull() ?: 0L
            return (((days.value() * 24 + hours.value()) * 60 + minutes.value()) * 60 + seconds.value()) * 1000
        }

        /** Metnin içindeki ilk YouTube bağlantısını bulur: watch, youtu.be, shorts, live, embed, music ve listeler. */
        fun parse(text: String): YouTubeLink? {
            val url = Regex("(?:https?://)?(?:www\\.|m\\.|music\\.)?(?:youtube\\.com|youtube-nocookie\\.com|youtu\\.be)/\\S*", RegexOption.IGNORE_CASE)
                .find(text)?.value ?: return null
            val path = url.substringAfter("://").substringAfter('/')
            val query = path.substringAfter('?', "").substringBefore('#')
                .split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") }
            val segments = path.substringBefore('?').substringBefore('#').split('/').filter { it.isNotEmpty() }
            val candidate = when {
                url.contains("youtu.be/", ignoreCase = true) -> segments.firstOrNull()
                segments.firstOrNull() in setOf("shorts", "live", "embed", "v") -> segments.getOrNull(1)
                else -> query["v"]
            }
            val video = candidate?.take(11)?.takeIf { ID.matches(it) }
            // "Karışım" listeleri (RD…) kişiye özel üretilir, dışarıdan okunamaz.
            val list = query["list"]?.takeIf { it.length > 11 && !it.startsWith("RD") }
            return if (video == null && list == null) null else YouTubeLink(video, list)
        }

        /** Adresteki geçici liste kimliği; arada onay sayfası olsa da içinden bulunur. */
        internal fun listIn(address: String): String? =
            Regex("list(?:=|%3D)(TLGG[A-Za-z0-9_-]+)").find(address)?.groupValues?.get(1)

        fun searchPage(query: String): String =
            "https://m.youtube.com/results?search_query=" + URLEncoder.encode(query, "UTF-8")
    }
}
