package com.mehmetalisahin.muzikdepom.data

import kotlinx.serialization.json.JsonElement

/** Apple Music'in herkese açık listesi: Türkiye'de en çok dinlenen şarkılar. Yalnızca ad ve kapak verir. */
class Charts(private val http: Http) {

    suspend fun turkey(): List<ChartSong> = firstWorking(HOSTS) { host ->
        songs(http.json("$host/api/v2/tr/music/most-played/50/songs.json"))
    }

    companion object {
        private val HOSTS = listOf("https://rss.marketingtools.apple.com", "https://rss.applemarketingtools.com")

        internal fun songs(root: JsonElement): List<ChartSong> =
            root.at("feed").list("results").mapIndexedNotNull { index, item ->
                ChartSong(
                    rank = index + 1,
                    title = item.text("name")?.plain() ?: return@mapIndexedNotNull null,
                    artist = item.text("artistName")?.plain().orEmpty(),
                    artwork = item.text("artworkUrl100")?.replace("100x100bb", "300x300bb"),
                )
            }
    }
}
