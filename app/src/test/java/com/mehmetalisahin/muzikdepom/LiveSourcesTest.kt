package com.mehmetalisahin.muzikdepom

import com.mehmetalisahin.muzikdepom.data.Archive
import com.mehmetalisahin.muzikdepom.data.Audius
import com.mehmetalisahin.muzikdepom.data.Charts
import com.mehmetalisahin.muzikdepom.data.Http
import com.mehmetalisahin.muzikdepom.data.Openverse
import com.mehmetalisahin.muzikdepom.data.RadioBrowser
import com.mehmetalisahin.muzikdepom.data.RadioGenre
import com.mehmetalisahin.muzikdepom.data.Track
import com.mehmetalisahin.muzikdepom.data.USER_AGENT
import com.mehmetalisahin.muzikdepom.data.YouTube
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Kaynakların gerçekten yanıt verdiğini ve seslerin açıldığını sınar. İnternet ister, yalnızca CANLI=1 iken çalışır:
 * CANLI=1 ./gradlew testReleaseUnitTest --tests '*LiveSources*'
 */
class LiveSourcesTest {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { it.proceed(it.request().newBuilder().header("User-Agent", USER_AGENT).build()) }
        .build()
    private val http = Http(client)
    private val report = StringBuilder()

    @Test
    fun `butun kaynaklar yanit verir`() = runBlocking {
        assumeTrue(System.getenv("CANLI") == "1")
        val failed = ArrayList<String>()

        suspend fun <T> check(name: String, show: (T) -> String, ask: suspend () -> List<T>): List<T> {
            val start = System.currentTimeMillis()
            val result = runCatching { ask() }
            val took = System.currentTimeMillis() - start
            val items = result.getOrDefault(emptyList())
            val error = result.exceptionOrNull()?.let { " HATA: ${it.message}" }.orEmpty()
            report.appendLine("## $name: ${items.size} ($took ms)$error")
            items.take(5).forEach { report.appendLine("- " + show(it)) }
            if (items.isEmpty()) failed += name
            return items
        }

        val track: (Track) -> String = { "${it.title} | ${it.artist} | ${it.durationMs / 1000} sn | kapak=${it.artwork != null}" }

        val audius = Audius(http)
        val trending = check("Audius haftalık", track) { audius.trending() }
        check("Audius arama", track) { audius.search("istanbul") }
        check("Audius tür", track) { audius.trending("Lo-Fi") }
        val lists = check("Audius listeler", { "${it.title} (${it.trackCount})" }) { audius.popularLists() }
        lists.firstOrNull()?.let { list -> check("Audius liste içi", track) { audius.listTracks(list.id) } }

        val jamendo = check("Jamendo arama", track) { Openverse(http).search("istanbul") }

        val archive = Archive(http)
        val records = check("Taş plak", track) { archive.turkishRecords() }
        check("Arşiv arama", { "${it.title} | ${it.artist}" }) { archive.search("anatolian") }
        val plates = records.take(6).map { item ->
            val address = runCatching { archive.resolve(item.stream.substringAfter(':')) }
            report.appendLine("- ${item.title}: ${address.getOrElse { "HATA ${it.message}" }}")
            item.copy(stream = address.getOrDefault(""))
        }

        val radio = RadioBrowser(http)
        val stations = check("TR radyo", track) { radio.turkish() }
        for (genre in RadioGenre.entries) {
            val found = stations.filter { genre.name in it.genres }
            report.appendLine("- ${genre.label} (${found.size}): " + found.take(14).joinToString { it.title })
            if (found.size < 3) failed += "radyo türü ${genre.label}"
        }
        report.appendLine("- türsüz ilk 40: " + stations.filter { it.genres.isEmpty() }.take(40).joinToString { it.title })
        check("Radyo arama", track) { radio.search("power") }

        check("Türkiye listesi", { "${it.rank}. ${it.artist} - ${it.title} kapak=${it.artwork != null}" }) { Charts(http).turkey() }
        for (host in listOf("https://rss.marketingtools.apple.com", "https://rss.applemarketingtools.com")) {
            val start = System.currentTimeMillis()
            val answer = opens("$host/api/v2/tr/music/most-played/50/songs.json")
            report.appendLine("- $host: $answer, ${System.currentTimeMillis() - start} ms")
        }
        check("YouTube bilgi", track) { listOf(YouTube(http) { "" }.describe("jNQXAC9IVRw")) }

        val list = runCatching { YouTube(http) { "" }.temporaryList(listOf("dQw4w9WgXcQ", "jNQXAC9IVRw", "9bZkp7q19f0")) }
        report.appendLine("## YouTube geçici liste: ${list.getOrElse { "HATA ${it.message}" }}")

        report.appendLine("## Audius kapakları")
        for (item in trending.take(10)) {
            report.appendLine("- ${item.title}: ${opens(item.artwork.orEmpty())} | yedek ${item.spareArtwork.map { opens(it) }}")
        }

        report.appendLine("## Ses akışları")
        val best = RadioGenre.entries.mapNotNull { genre -> stations.firstOrNull { genre.name in it.genres } }
        val streams = listOfNotNull(trending.firstOrNull(), jamendo.firstOrNull()) + plates + (stations.take(8) + best).distinct()
        for (item in streams) report.appendLine("- ${item.source} ${item.title}: ${opens(item.stream)}")

        File("build/canli-kaynaklar.md").writeText(report.toString())
        println(report)
        assertTrue("Yanıt vermeyen: $failed", failed.isEmpty())
    }

    private fun opens(url: String): String = runCatching {
        client.newCall(Request.Builder().url(url).header("Range", "bytes=0-2047").build()).execute().use {
            "${it.code} ${it.header("Content-Type")} ilk=${it.body!!.source().let { s -> s.request(512); s.buffer.size }} bayt"
        }
    }.getOrElse { "HATA ${it.message}" }
}
