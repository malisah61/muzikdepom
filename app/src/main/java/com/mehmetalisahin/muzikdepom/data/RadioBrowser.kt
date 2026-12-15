package com.mehmetalisahin.muzikdepom.data

import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement

/** radio-browser.info: gönüllülerin tuttuğu, herkese açık dünya radyo rehberi. */
class RadioBrowser(private val http: Http) {

    @Volatile
    private var hosts: List<String> = emptyList()

    /** Türkiye'den yayın yapan bütün radyolar, en çok dinlenenden başlayarak. */
    suspend fun turkish(): List<Track> = find("countrycode" to "TR", "limit" to "1000")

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
                val name = item.text("name")?.plain()?.replace(Regex("\\s+"), " ")?.let(::tidy) ?: return@mapNotNull null
                val tags = item.text("tags").orEmpty()
                Track(
                    id = "radio:" + (item.text("stationuuid") ?: return@mapNotNull null),
                    source = Source.RADIO,
                    title = name,
                    artist = describe(item, name, tags),
                    artwork = item.text("favicon")?.takeIf { it.startsWith("http") },
                    stream = stream,
                    page = item.text("homepage")?.takeIf { it.startsWith("http") },
                    hls = item.flag("hls") == true || ".m3u8" in stream,
                    genres = RadioGenre.of(name, tags).map { it.name },
                )
            }.distinctBy { sameStation(it.title) }
        }

        /** "Metro fm turkey" → "Metro fm" */
        private fun tidy(name: String): String =
            name.replace(Regex("\\s+turkey$", RegexOption.IGNORE_CASE), "").ifBlank { name }

        /** Aynı radyo rehberde birkaç kez kayıtlı olabiliyor: "Damar Türk FM" ile "DamarTurk FM" aynıdır. */
        private fun sameStation(name: String): String {
            val plain = RadioGenre.fold(name)
            return plain.replace(Regex("\\b(fm|radyo|radio|turkiye|\\d{2,3}[.,]\\d)\\b"), "")
                .filter { it.isLetterOrDigit() }
                .ifEmpty { plain }
        }

        private fun describe(item: JsonElement, name: String, tags: String): String {
            val genre = RadioGenre.of(name, tags).firstOrNull()?.label
                ?: tags.lowercase().split(',').firstNotNullOfOrNull { GENRES[it.trim()] }
            val place = item.text("state")?.takeIf { it.length in 3..24 && it.none(Char::isDigit) }
            return listOfNotNull(genre, place).distinct().joinToString(", ")
        }

        /** Türk radyolarına özgü olmayan türlerin Türkçesi. */
        private val GENRES = mapOf(
            "pop" to "Pop", "pop music" to "Pop", "pop rock" to "Pop rock", "top 40" to "Pop", "hits" to "Pop",
            "folk" to "Halk müziği", "folk music" to "Halk müziği", "world music" to "Dünya müziği",
            "alternative" to "Alternatif", "indie" to "Indie", "jazz" to "Caz", "blues" to "Blues",
            "classical" to "Klasik", "classical music" to "Klasik", "dance" to "Dans", "electronic" to "Elektronik",
            "house" to "House", "techno" to "Techno", "r&b" to "R&B", "lounge" to "Lounge", "chillout" to "Chillout",
            "oldies" to "Nostalji", "talk" to "Sohbet", "children" to "Çocuk", "culture" to "Kültür",
        )
    }
}
