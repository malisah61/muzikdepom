package com.mehmetalisahin.muzikdepom.data

import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.JsonElement

/** Internet Archive: taş plaklar, konser kayıtları ve net etiketleri. */
class Archive(private val http: Http) {

    suspend fun search(query: String): List<Album> {
        val words = query.replace(Regex("[^\\p{L}\\p{N} ]"), " ").trim().replace(Regex("\\s+"), " ")
        if (words.isEmpty()) return emptyList()
        return find("($words) AND mediatype:audio AND collection:(78rpm OR netlabels OR etree)", 20)
    }

    /** Türkçe taş plaklar. Her kayıt tek parçadır; ses dosyasının adresi çalınacağı an bulunur ([resolve]). */
    suspend fun turkishRecords(): List<Track> = find(
        "collection:78rpm AND mediatype:audio AND (language:(Turkish OR tur) OR subject:Turkish)",
        150,
    ).map(::record)

    /** "arsiv:kimlik" adresini gerçek ses dosyasına çevirir. Oynatıcının yükleme iş parçacığından çağrılır. */
    suspend fun resolve(identifier: String): String = resolved.getOrPut(identifier) {
        val album = Album("archive:$identifier", Source.ARCHIVE, identifier)
        tracks(album).firstOrNull()?.stream ?: throw IOException("Kayıtta ses dosyası yok: $identifier")
    }

    private val resolved = ConcurrentHashMap<String, String>()

    private suspend fun find(query: String, rows: Int): List<Album> = albums(
        http.json(
            "https://archive.org/advancedsearch.php",
            "q" to query,
            "fl[]" to "identifier",
            "fl[]" to "title",
            "fl[]" to "creator",
            "sort[]" to "downloads desc",
            "rows" to rows.toString(),
            "page" to "1",
            "output" to "json",
        ),
    )

    suspend fun tracks(album: Album): List<Track> {
        val id = album.id.substringAfter(':')
        return tracks(http.json("https://archive.org/metadata/$id"), id, album)
    }

    companion object {
        const val SCHEME = "arsiv"

        internal fun record(album: Album): Track {
            // Sanatçı alanı boşsa ad çoğu zaman "Katibim - Safiye Ayla" biçimindedir.
            val split = album.title.split(" - ", limit = 2)
            val named = album.artist.isEmpty() && split.size == 2
            val identifier = album.id.substringAfter(':')
            return Track(
                id = album.id,
                source = Source.ARCHIVE,
                title = if (named) split[0].trim() else album.title,
                artist = if (named) split[1].trim() else album.artist,
                artwork = album.artwork,
                stream = "$SCHEME:$identifier",
                page = "https://archive.org/details/$identifier",
            )
        }

        internal fun albums(root: JsonElement): List<Album> = root.at("response").list("docs").mapNotNull { doc ->
            val id = doc.text("identifier") ?: return@mapNotNull null
            Album(
                id = "archive:$id",
                source = Source.ARCHIVE,
                title = doc.text("title")?.plain() ?: id,
                artist = doc.text("creator")?.plain().orEmpty(),
                artwork = "https://archive.org/services/img/$id",
            )
        }.distinctBy { it.id }

        internal fun tracks(root: JsonElement, id: String, album: Album): List<Track> {
            val best = LinkedHashMap<String, Pair<Int, JsonElement>>()
            for (file in root.list("files")) {
                val name = file.text("name") ?: continue
                val rank = quality(name, file.text("format").orEmpty())
                if (rank == 0) continue
                val key = name.substringBeforeLast('.').removeSuffix("_64kb").removeSuffix("_vbr")
                val current = best[key]
                if (current == null || rank > current.first) best[key] = rank to file
            }
            return best.entries
                .sortedWith(compareBy({ trackNumber(it.value.second) }, { it.key }))
                .map { (key, value) ->
                    val file = value.second
                    val name = file.text("name")!!
                    Track(
                        id = "archive:$id/$name",
                        source = Source.ARCHIVE,
                        title = file.text("title")?.plain() ?: if (best.size == 1) album.title else tidy(key),
                        artist = (file.text("creator") ?: file.text("artist"))?.plain() ?: album.artist,
                        artwork = album.artwork,
                        stream = "https://archive.org/download/$id/" + encodePath(name),
                        durationMs = duration(file.text("length")),
                        page = "https://archive.org/details/$id",
                        album = album.title,
                    )
                }
        }

        /** Aynı kaydın birkaç sıkıştırması olur; en iyi dinlenebilir olanı seç. */
        private fun quality(name: String, format: String): Int {
            val lower = name.lowercase()
            return when {
                lower.endsWith(".mp3") && (lower.endsWith("_64kb.mp3") || format.startsWith("64Kbps")) -> 1
                lower.endsWith(".mp3") -> 3
                lower.endsWith(".ogg") -> 2
                else -> 0
            }
        }

        private fun trackNumber(file: JsonElement): Int =
            file.text("track")?.substringBefore('/')?.trim()?.toIntOrNull() ?: Int.MAX_VALUE

        private fun tidy(name: String): String = name.substringAfterLast('/').replace('_', ' ').trim()

        /** "215.34", "3:35" veya "1:02:09" → milisaniye. */
        internal fun duration(text: String?): Long {
            if (text == null) return 0L
            val seconds = if (':' in text) {
                text.split(':').fold(0.0) { total, part -> total * 60 + (part.toDoubleOrNull() ?: return 0L) }
            } else {
                text.toDoubleOrNull() ?: return 0L
            }
            return (seconds * 1000).toLong()
        }

        private fun encodePath(name: String): String =
            name.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    }
}
