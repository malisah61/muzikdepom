package com.mehmetalisahin.muzikdepom.data

import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement

/** radio-browser.info: gönüllülerin tuttuğu, herkese açık dünya radyo rehberi. */
class RadioBrowser(private val http: Http) {

    @Volatile
    private var hosts: List<String> = emptyList()

    suspend fun turkish(tag: String? = null, limit: Int = 60): List<Track> =
        find("countrycode" to "TR", "tag" to tag, "limit" to limit.toString())

    suspend fun search(query: String): List<Track> = find("name" to query, "limit" to "30")

    /** Rehberin isteği: dinlenen istasyonu bildir ki sıralama herkes için doğru kalsın. */
    suspend fun countClick(track: Track) {
        val uuid = track.id.substringAfter(':')
        firstWorking(servers()) { http.json("$it/json/url/$uuid") }
    }

    private suspend fun find(vararg params: Pair<String, String?>): List<Track> = firstWorking(servers()) { host ->
        stations(
            http.json(
                "$host/json/stations/search",
                *params,
                "hidebroken" to "true",
                "order" to "clickcount",
                "reverse" to "true",
            ),
        )
    }

    /** Sunucular değişebildiği için liste DNS'ten alınır; olmazsa bilinenler denenir. */
    private suspend fun servers(): List<String> {
        if (hosts.isNotEmpty()) return hosts
        val found = withContext(Dispatchers.IO) {
            runCatching {
                InetAddress.getAllByName("all.api.radio-browser.info")
                    .mapNotNull { it.canonicalHostName }
                    .filter { it.endsWith(".api.radio-browser.info") }
                    .distinct()
                    .shuffled()
                    .map { "https://$it" }
            }.getOrDefault(emptyList())
        }
        hosts = (found + KNOWN).distinct()
        return hosts
    }

    companion object {
        private val KNOWN = listOf(
            "https://de1.api.radio-browser.info",
            "https://de2.api.radio-browser.info",
            "https://fi1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info",
            "https://at1.api.radio-browser.info",
        )

        internal fun stations(root: JsonElement): List<Track> {
            val items = root as? List<*> ?: return emptyList()
            return items.filterIsInstance<JsonElement>().mapNotNull { item ->
                val stream = item.text("url_resolved") ?: item.text("url") ?: return@mapNotNull null
                val name = item.text("name")?.plain()?.replace(Regex("\\s+"), " ") ?: return@mapNotNull null
                Track(
                    id = "radio:" + (item.text("stationuuid") ?: return@mapNotNull null),
                    source = Source.RADIO,
                    title = name,
                    artist = describe(item),
                    artwork = item.text("favicon")?.takeIf { it.startsWith("http") },
                    stream = stream,
                    page = item.text("homepage")?.takeIf { it.startsWith("http") },
                    hls = item.flag("hls") == true || ".m3u8" in stream,
                )
            }.distinctBy { it.title.lowercase() }
        }

        private fun describe(item: JsonElement): String {
            val tags = item.text("tags")?.lowercase()?.split(',')?.map { it.trim() }.orEmpty()
            val genre = tags.firstNotNullOfOrNull { GENRES[it] }
            val place = item.text("state")?.takeIf { it.length in 3..24 && it.none(Char::isDigit) }
            return listOfNotNull(genre, place).distinct().joinToString(", ")
        }

        /** Rehberdeki etiketler gönüllülerden gelir ve dağınıktır; yalnızca tanıdıklarımız Türkçesiyle gösterilir. */
        private val GENRES = mapOf(
            "turkish pop" to "Türkçe pop", "türkçe pop" to "Türkçe pop", "turkce pop" to "Türkçe pop",
            "pop" to "Pop", "pop music" to "Pop", "pop rock" to "Pop rock", "top 40" to "Pop",
            "arabesk" to "Arabesk", "arabesque" to "Arabesk", "arabesk fantazi" to "Arabesk", "damar" to "Arabesk",
            "türkü" to "Türkü", "turku" to "Türkü", "folk" to "Halk müziği", "folk music" to "Halk müziği",
            "turkish folk" to "Halk müziği", "halk müziği" to "Halk müziği",
            "slow" to "Slow", "love songs" to "Slow", "romantic" to "Slow",
            "rock" to "Rock", "alternative rock" to "Alternatif rock", "alternative" to "Alternatif", "metal" to "Metal",
            "jazz" to "Caz", "blues" to "Blues", "classical" to "Klasik", "classical music" to "Klasik",
            "dance" to "Dans", "electronic" to "Elektronik", "house" to "House", "techno" to "Techno",
            "hip hop" to "Hip hop", "hip-hop" to "Hip hop", "rap" to "Rap", "r&b" to "R&B", "lounge" to "Lounge",
            "chillout" to "Chillout", "oldies" to "Nostalji", "nostalgic" to "Nostalji", "nostalji" to "Nostalji",
            "news" to "Haber", "haber" to "Haber", "talk" to "Sohbet", "sports" to "Spor", "sport" to "Spor", "spor" to "Spor",
            "religious" to "Dini", "islamic" to "Dini", "islam" to "Dini", "dini" to "Dini", "quran" to "Kur’an",
            "children" to "Çocuk", "culture" to "Kültür", "world music" to "Dünya müziği",
        )
    }
}
