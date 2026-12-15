package com.mehmetalisahin.muzikdepom.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Audius: sanatçıların kendilerinin yüklediği, tam uzunlukta ve ücretsiz dinlenen parçalar. */
class Audius(private val http: Http) {

    suspend fun search(query: String): List<Track> =
        get("tracks/search", "query" to query, "limit" to "30") { root, host -> tracks(root, host) }

    suspend fun trending(genre: String? = null): List<Track> =
        get("tracks/trending", "time" to "week", "genre" to genre, "limit" to "40") { root, host -> tracks(root, host) }

    suspend fun popularLists(): List<Album> =
        get("playlists/trending", "time" to "week", "limit" to "20") { root, host -> albums(root, host) }

    suspend fun searchLists(query: String): List<Album> =
        get("playlists/search", "query" to query, "limit" to "10") { root, host -> albums(root, host) }

    suspend fun listTracks(id: String): List<Track> =
        get("playlists/${id.substringAfter(':')}/tracks") { root, host -> tracks(root, host) }

    private suspend fun <T> get(
        path: String,
        vararg params: Pair<String, String?>,
        read: (JsonElement, String) -> T,
    ): T = firstWorking(HOSTS) { host ->
        read(http.json("$host/v1/$path", *params, "app_name" to APP_NAME), host)
    }

    companion object {
        private val HOSTS = listOf("https://api.audius.co", "https://discoveryprovider.audius.co")

        internal fun tracks(root: JsonElement, host: String): List<Track> = root.list("data").mapNotNull { item ->
            val id = item.text("id") ?: return@mapNotNull null
            val locked = item.flag("is_streamable") == false ||
                item.flag("is_stream_gated") == true ||
                item.flag("is_delete") == true ||
                item.at("access").flag("stream") == false
            if (locked) return@mapNotNull null
            Track(
                id = "audius:$id",
                source = Source.AUDIUS,
                title = item.text("title") ?: return@mapNotNull null,
                artist = item.at("user").text("name").orEmpty(),
                artwork = cover(item),
                spareArtwork = spareCovers(item),
                stream = "$host/v1/tracks/$id/stream?app_name=$APP_NAME",
                durationMs = ((item.number("duration") ?: 0.0) * 1000).toLong(),
                page = item.text("permalink")?.let { if (it.startsWith("http")) it else "https://audius.co$it" },
            )
        }.distinctBy { it.id }

        internal fun albums(root: JsonElement, host: String): List<Album> = root.list("data").mapNotNull { item ->
            Album(
                id = "audius:" + (item.text("id") ?: return@mapNotNull null),
                source = Source.AUDIUS,
                title = item.text("playlist_name") ?: return@mapNotNull null,
                artist = item.at("user").text("name").orEmpty(),
                artwork = cover(item),
                spareArtwork = spareCovers(item),
                trackCount = item.number("track_count")?.toInt() ?: 0,
            )
        }.distinctBy { it.id }

        private fun cover(item: JsonElement): String? = item.at("artwork").let { art ->
            art.text("480x480") ?: art.text("1000x1000") ?: art.text("150x150")
        }

        /** Kapaklar birkaç sunucuda birden durur; ilki kapalıysa aynı dosya diğerlerinden istenir. */
        private fun spareCovers(item: JsonElement): List<String> {
            val path = cover(item)?.substringAfter("://", "")?.substringAfter('/', "")?.takeIf { it.isNotEmpty() } ?: return emptyList()
            return item.at("artwork").list("mirrors")
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trimEnd('/') }
                .filter { it.startsWith("https://") }
                .take(3)
                .map { "$it/$path" }
        }
    }
}
