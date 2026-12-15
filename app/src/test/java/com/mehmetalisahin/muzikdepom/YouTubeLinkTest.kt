package com.mehmetalisahin.muzikdepom

import com.mehmetalisahin.muzikdepom.data.YouTube
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeLinkTest {

    private val id = "dQw4w9WgXcQ"

    @Test
    fun `her bicimdeki video baglantisi taninir`() {
        listOf(
            "https://www.youtube.com/watch?v=$id",
            "https://m.youtube.com/watch?v=$id&pp=ygUG",
            "https://music.youtube.com/watch?v=$id&si=abc",
            "https://youtu.be/$id?si=Zk3",
            "youtu.be/$id",
            "https://www.youtube.com/shorts/$id?feature=share",
            "https://www.youtube.com/live/$id",
            "https://www.youtube.com/embed/$id",
            "https://www.youtube.com/watch?app=desktop&v=$id#t=10",
            "Şuna bak: https://youtu.be/$id süper",
        ).forEach { assertEquals(it, id, YouTube.parse(it)?.videoId) }
    }

    @Test
    fun `liste baglantisi ayri okunur`() {
        val list = "PLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI"
        assertEquals(list, YouTube.parse("https://www.youtube.com/playlist?list=$list")?.listId)
        assertNull(YouTube.parse("https://www.youtube.com/playlist?list=$list")?.videoId)
        val both = YouTube.parse("https://www.youtube.com/watch?v=$id&list=$list&index=2")
        assertEquals(id, both?.videoId)
        assertEquals(list, both?.listId)
    }

    @Test
    fun `gecici liste kimligi varilan adresten okunur`() {
        assertEquals("TLGGyc5oTGfqXdswNjEwMjAyMA", YouTube.listIn("https://www.youtube.com/watch?v=$id&list=TLGGyc5oTGfqXdswNjEwMjAyMA"))
        assertEquals(
            "TLGGabc_-1",
            YouTube.listIn("https://consent.youtube.com/m?continue=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3D$id%26list%3DTLGGabc_-1%26x%3D1"),
        )
        assertNull(YouTube.listIn("https://www.youtube.com/watch?v=$id"))
    }

    @Test
    fun `karisim listesi ve baska adresler sayilmaz`() {
        assertNull(YouTube.parse("https://www.youtube.com/watch?v=$id&list=RD$id&start_radio=1")?.listId)
        assertNull(YouTube.parse("https://www.youtube.com/@kanal"))
        assertNull(YouTube.parse("https://example.com/watch?v=$id"))
        assertNull(YouTube.parse("tarkan kuzu kuzu"))
        assertNull(YouTube.parse("https://www.youtube.com/watch?v=kisa"))
    }
}
