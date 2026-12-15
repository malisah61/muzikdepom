package com.mehmetalisahin.muzikdepom

import com.mehmetalisahin.muzikdepom.data.*
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import org.junit.Assume.assumeTrue
import org.junit.Test

class KesifTest {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS)
        .addInterceptor { it.proceed(it.request().newBuilder().header("User-Agent", USER_AGENT).build()) }.build()
    private val http = Http(client)
    private val out = StringBuilder()
    private suspend fun part(name: String, block: suspend () -> Unit) {
        out.appendLine("\n## $name")
        try { block() } catch (e: Exception) { out.appendLine("HATA ${e.message}") }
    }

    @Test
    fun kesif() = runBlocking {
        assumeTrue(System.getenv("KESIF") == "1")
        part("TR radyolar") {
            val all = (http.json("https://de1.api.radio-browser.info/json/stations/search", "countrycode" to "TR", "hidebroken" to "true", "order" to "clickcount", "reverse" to "true", "limit" to "2000") as JsonArray)
            out.appendLine("toplam ${all.size}")
            val tags = HashMap<String, Int>()
            for (s in all) s.text("tags")?.lowercase()?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.forEach { tags.merge(it, 1, Int::plus) }
            out.appendLine("etiketler: " + tags.entries.sortedByDescending { it.value }.take(140).joinToString { "${it.key}=${it.value}" })
            for (s in all.take(260)) out.appendLine("- ${s.text("name")} | ${s.text("tags")?.take(90)} | ${s.text("clickcount")} | ${s.text("codec")} ${s.text("bitrate")} hls=${s.text("hls")}")
        }
        for (q in listOf("türkçe pop", "türkçe", "türkçe rap", "arabesk", "türkü", "anadolu rock", "bağlama", "ilahi", "sanat müziği", "turkish", "anatolian", "halay", "oyun havası", "sezen", "karadeniz", "saz")) {
            part("Audius: $q") {
                val r = http.json("https://api.audius.co/v1/tracks/search", "query" to q, "limit" to "40", "app_name" to "MuzikDepom")
                r.list("data").take(14).forEach { out.appendLine("- ${it.text("title")} | ${it.at("user").text("name")} | ${it.text("genre")} | çalınma ${it.text("play_count")} | ${it.text("tags")?.take(60)}") }
            }
        }
        part("Audius etiket") {
            val r = http.json("https://api.audius.co/v1/search/tags", "query" to "turkish", "limit" to "30", "app_name" to "MuzikDepom")
            out.appendLine(r.toString().take(600))
        }
        for ((k, v) in listOf("tags" to "turkish", "tags" to "turkey", "tags" to "anatolian", "q" to "turkish", "q" to "anatolia", "q" to "bağlama", "q" to "saz", "q" to "ney", "q" to "türkü")) {
            part("Openverse $k=$v") {
                val r = http.json("https://api.openverse.org/v1/audio/", k to v, "source" to "jamendo", "page_size" to "20")
                out.appendLine("toplam ${r.text("result_count")}")
                r.list("results").take(14).forEach { out.appendLine("- ${it.text("title")} | ${it.text("creator")} | ${(it.number("duration") ?: 0.0) / 1000} sn | ${it.list("tags").take(6).joinToString { t -> t.text("name").orEmpty() }}") }
            }
        }
        for (q in listOf(
            "collection:78rpm AND mediatype:audio AND (language:(Turkish OR tur) OR subject:(Turkish OR Turkey))",
            "collection:(georgeblood) AND (language:(Turkish OR tur) OR subject:(Turkish))",
            "mediatype:audio AND collection:(netlabels OR etree) AND (turkish OR turkey OR türkiye OR anatolian)",
        )) {
            part("Arşiv: $q") {
                val r = http.json("https://archive.org/advancedsearch.php", "q" to q, "fl[]" to "identifier", "fl[]" to "title", "fl[]" to "creator", "fl[]" to "collection", "fl[]" to "downloads", "sort[]" to "downloads desc", "rows" to "400", "output" to "json")
                out.appendLine("toplam ${r.at("response").text("numFound")}")
                val docs = r.at("response").list("docs")
                val who = HashMap<String, Int>()
                docs.forEach { d -> who.merge(d.text("creator") ?: "?", 1, Int::plus) }
                out.appendLine("sanatçılar: " + who.entries.sortedByDescending { it.value }.take(60).joinToString { "${it.key}=${it.value}" })
                docs.take(45).forEach { out.appendLine("- ${it.text("identifier")} | ${it.text("title")} | ${it.text("creator")} | ${it.text("downloads")}") }
            }
        }
        File("build/kesif.md").writeText(out.toString())
    }
}
