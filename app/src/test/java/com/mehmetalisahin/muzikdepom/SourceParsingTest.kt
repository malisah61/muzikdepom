package com.mehmetalisahin.muzikdepom

import com.mehmetalisahin.muzikdepom.data.Album
import com.mehmetalisahin.muzikdepom.data.Archive
import com.mehmetalisahin.muzikdepom.data.Audius
import com.mehmetalisahin.muzikdepom.data.Charts
import com.mehmetalisahin.muzikdepom.data.DepoJson
import com.mehmetalisahin.muzikdepom.data.Openverse
import com.mehmetalisahin.muzikdepom.data.RadioBrowser
import com.mehmetalisahin.muzikdepom.data.RadioGenre
import com.mehmetalisahin.muzikdepom.data.Source
import com.mehmetalisahin.muzikdepom.data.YouTube
import com.mehmetalisahin.muzikdepom.data.plain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceParsingTest {

    private fun json(text: String) = DepoJson.parseToJsonElement(text)

    @Test
    fun `audius kilitli parcalari eler, gerisini okur`() {
        val tracks = Audius.tracks(
            json(
                """{"data":[
                {"id":"D7KyD","title":"Gece Yolu","duration":215,"permalink":"/dj/gece-yolu","is_streamable":true,
                 "user":{"name":"DJ Ekin"},"artwork":{"150x150":"https://bir/x/150.jpg","480x480":"https://bir/x/480.jpg","mirrors":["https://iki/","http://uc","https://dort"]},"access":{"stream":true}},
                {"id":"kilit","title":"Ücretli","duration":100,"access":{"stream":false}},
                {"id":"silik","title":"Silinmiş","is_delete":true},
                {"title":"Kimliksiz"}
                ]}""",
            ),
            "https://api.audius.co",
        )
        assertEquals(1, tracks.size)
        val track = tracks.single()
        assertEquals("audius:D7KyD", track.id)
        assertEquals("DJ Ekin", track.artist)
        assertEquals("https://bir/x/480.jpg", track.artwork)
        assertEquals(listOf("https://iki/x/480.jpg", "https://dort/x/480.jpg"), track.spareArtwork)
        assertEquals(215_000L, track.durationMs)
        assertEquals("https://audius.co/dj/gece-yolu", track.page)
        assertTrue(track.stream.startsWith("https://api.audius.co/v1/tracks/D7KyD/stream"))
    }

    @Test
    fun `audius kapaksiz ve listesiz yanitta cokmez`() {
        assertTrue(Audius.tracks(json("""{"data":null}"""), "h").isEmpty())
        assertTrue(Audius.albums(json("""{}"""), "h").isEmpty())
        assertNull(Audius.tracks(json("""{"data":[{"id":"x","title":"t","artwork":null}]}"""), "h").single().artwork)
    }

    @Test
    fun `openverse sureyi milisaniye, adresi https verir`() {
        val track = Openverse.tracks(
            json("""{"results":[{"id":"u-1","title":"Rock &amp; Roll","creator":"Grup","url":"http://mp3.example/1","duration":270000,"audio_set":{"title":"İlk"}}]}"""),
        ).single()
        assertEquals("Rock & Roll", track.title)
        assertEquals("https://mp3.example/1", track.stream)
        assertEquals(270_000L, track.durationMs)
        assertEquals("İlk", track.album)
    }

    @Test
    fun `arsiv ayni kaydin en iyi dosyasini secer ve siralar`() {
        val album = Album("archive:plak", Source.ARCHIVE, "Plak", "Safiye Ayla")
        val tracks = Archive.tracks(
            json(
                """{"files":[
                {"name":"02 B yüzü.mp3","format":"VBR MP3","title":"B yüzü","track":"2","length":"3:05"},
                {"name":"02 B yüzü_64kb.mp3","format":"64Kbps MP3","track":"2","length":"185"},
                {"name":"01 A yüzü.flac","format":"Flac","track":"1"},
                {"name":"01 A yüzü.ogg","format":"Ogg Vorbis","track":"1","length":"200.5"},
                {"name":"01 A yüzü.mp3","format":"VBR MP3","track":"1/2","length":"200.5","creator":["Safiye Ayla","Orkestra"]},
                {"name":"kapak.jpg","format":"JPEG"}
                ]}""",
            ),
            "plak", album,
        )
        assertEquals(listOf("01 A yüzü", "B yüzü"), tracks.map { it.title })
        assertEquals("https://archive.org/download/plak/01%20A%20y%C3%BCz%C3%BC.mp3", tracks[0].stream)
        assertEquals(200_500L, tracks[0].durationMs)
        assertEquals(185_000L, tracks[1].durationMs)
        assertEquals("Safiye Ayla", tracks[0].artist)
    }

    @Test
    fun `sure bicimleri`() {
        assertEquals(3_729_000L, Archive.duration("1:02:09"))
        assertEquals(0L, Archive.duration("bilinmiyor"))
        assertEquals(225_000L, YouTube.isoDuration("PT3M45S"))
        assertEquals(3_600_000L, YouTube.isoDuration("PT1H"))
        assertEquals(0L, YouTube.isoDuration("P0D"))
        assertEquals(0L, YouTube.isoDuration(null))
    }

    @Test
    fun `radyo listesi tekrarlari eler`() {
        val stations = RadioBrowser.stations(
            json(
                """[
                {"stationuuid":"1","name":"  DamarTurk   FM ","url":"http://a","url_resolved":"http://a/stream","favicon":"","tags":"","state":"İstanbul"},
                {"stationuuid":"2","name":"Damar Türk FM","url":"http://b"},
                {"stationuuid":"3","name":"Metro fm turkey","url":"http://c","favicon":"https://c/logo.png","tags":"jazz","hls":1},
                {"stationuuid":"4","name":"Adressiz"}
                ]""",
            ),
        )
        assertEquals(listOf("DamarTurk FM", "Metro fm"), stations.map { it.title })
        assertEquals("http://a/stream", stations[0].stream)
        assertEquals("Arabesk, İstanbul", stations[0].artist)
        assertEquals(listOf("ARABESK"), stations[0].genres)
        assertNull(stations[0].artwork)
        assertTrue(stations.all { it.isLive })
        assertEquals("Caz", stations[1].artist)
        assertEquals(listOf(false, true), stations.map { it.hls })
    }

    @Test
    fun `radyolar adindan ve etiketinden turune ayrilir`() {
        fun first(name: String, tags: String = "") = RadioGenre.of(name, tags).firstOrNull()
        mapOf(
            "POWER TÜRK FM" to RadioGenre.POP, "KRAL FM" to RadioGenre.POP, "JOY TÜRK" to RadioGenre.POP, "TRT FM" to RadioGenre.POP,
            "Süper FM" to RadioGenre.POP, "Radyo 7" to RadioGenre.POP,
            "Arabesk FM" to RadioGenre.ARABESK, "Harbi Damar FM" to RadioGenre.ARABESK, "91.8 İstanbul'un Sesi" to RadioGenre.ARABESK,
            "TRT Türkü" to RadioGenre.TURKU, "Türkülerle Türkiye" to RadioGenre.TURKU, "Radyo 7 Türkü" to RadioGenre.TURKU,
            "TRT NAĞME" to RadioGenre.SANAT, "Kalp FM" to RadioGenre.SLOW, "ALTIN ŞARKILAR" to RadioGenre.NOSTALGIA,
            "Radyo 45'lik" to RadioGenre.NOSTALGIA, "Türk Rock FM" to RadioGenre.RAP, "Radyo Karadeniz" to RadioGenre.BLACK_SEA,
            "Ankara Havaları" to RadioGenre.DANCE, "EGE HAVALARI" to RadioGenre.DANCE, "Radyo İlahi" to RadioGenre.HYMN,
            "Diyanet Kur'an Radyo" to RadioGenre.HYMN, "TRT Radyo Kurdî" to RadioGenre.KURDISH, "NTV Radyo" to RadioGenre.NEWS,
        ).forEach { (name, genre) -> assertEquals(name, genre, first(name)) }
        assertTrue(RadioGenre.SLOW in RadioGenre.of("SlowTürk", "ballads,turkish pop"))
        assertTrue(RadioGenre.NOSTALGIA in RadioGenre.of("90'lar Türkçe Pop", ""))
        assertTrue(RadioGenre.TURKU in RadioGenre.of("101.4 HATAY TEMPO FM", "anadolu rock,folk,halk müziği,thm,türkü"))
        assertNull(first("Virgin Radio Türkiye", "pop rock".replace("rock", "")))
        assertNull(first("Metro FM"))
    }

    @Test
    fun `tas plak adindan sanatci ayrilir`() {
        val named = Archive.record(Album("archive:k1", Source.ARCHIVE, "Katibim (Üsküdar'a Gider iken) - Safiye Ayla"))
        assertEquals("Katibim (Üsküdar'a Gider iken)", named.title)
        assertEquals("Safiye Ayla", named.artist)
        assertEquals("arsiv:k1", named.stream)
        val plain = Archive.record(Album("archive:k2", Source.ARCHIVE, "GEL GEL - NAZ ETME", "Müşerref"))
        assertEquals("GEL GEL - NAZ ETME", plain.title)
        assertEquals("Müşerref", plain.artist)
    }

    @Test
    fun `liste sarkilari sirayla okunur`() {
        val songs = Charts.songs(
            json("""{"feed":{"results":[{"name":"Şarkı","artistName":"Sanatçı","artworkUrl100":"https://x/100x100bb.jpg"}]}}"""),
        )
        assertEquals(1, songs.single().rank)
        assertEquals("Sanatçı Şarkı", songs.single().query)
        assertEquals("https://x/300x300bb.jpg", songs.single().artwork)
    }

    @Test
    fun `html kodlari duz metne doner`() {
        assertEquals("Ahmet & Mehmet'in \"şarkısı\"", "Ahmet &amp; Mehmet&#39;in &quot;şarkısı&quot;".plain())
        assertEquals("a &bilinmeyen; b", "a &bilinmeyen; b".plain())
    }
}
