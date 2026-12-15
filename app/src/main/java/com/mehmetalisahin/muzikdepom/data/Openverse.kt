package com.mehmetalisahin.muzikdepom.data

import kotlinx.serialization.json.JsonElement

/** Openverse üzerinden Jamendo: Creative Commons lisanslı parçalar, anahtar gerektirmez. */
class Openverse(private val http: Http) {

    suspend fun search(query: String): List<Track> = tracks(
        http.json(
            "https://api.openverse.org/v1/audio/",
            "q" to query,
            "source" to "jamendo",
            "page_size" to "20",
        ),
    )

    companion object {
        internal fun tracks(root: JsonElement): List<Track> = root.list("results").mapNotNull { item ->
            Track(
                id = "jamendo:" + (item.text("id") ?: return@mapNotNull null),
                source = Source.JAMENDO,
                title = item.text("title")?.plain() ?: return@mapNotNull null,
                artist = item.text("creator")?.plain().orEmpty(),
                artwork = item.text("thumbnail"),
                stream = item.text("url")?.replace("http://", "https://") ?: return@mapNotNull null,
                durationMs = item.number("duration")?.toLong() ?: 0L,
                page = item.text("foreign_landing_url"),
                album = item.at("audio_set").text("title")?.plain(),
            )
        }.distinctBy { it.id }
    }
}
