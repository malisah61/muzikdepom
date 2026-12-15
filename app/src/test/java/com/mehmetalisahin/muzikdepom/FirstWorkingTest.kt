package com.mehmetalisahin.muzikdepom

import com.mehmetalisahin.muzikdepom.data.firstWorking
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FirstWorkingTest {

    @Test
    fun `ilk sunucu calisiyorsa digerine gidilmez`() = runBlocking {
        val asked = ArrayList<String>()
        val answer = firstWorking(listOf("a", "b")) { host -> asked += host; "$host yanıtı" }
        assertEquals("a yanıtı", answer)
        assertEquals(listOf("a"), asked)
    }

    @Test
    fun `hata veren atlanir`() = runBlocking {
        assertEquals("c", firstWorking(listOf("a", "b", "c")) { if (it == "c") it else throw IOException("$it kapalı") })
    }

    @Test
    fun `yavas sunucu beklenmez`() = runBlocking {
        val start = System.currentTimeMillis()
        val answer = firstWorking(listOf("yavaş", "hızlı"), patience = 100) { if (it == "yavaş") delay(5_000); it }
        assertEquals("hızlı", answer)
        assertTrue(System.currentTimeMillis() - start < 2_000)
    }

    @Test
    fun `hepsi kapaliysa son hata gelir`() = runBlocking {
        try {
            firstWorking(listOf("a", "b")) { throw IOException("$it kapalı") }
            fail("hata bekleniyordu")
        } catch (e: IOException) {
            assertEquals("b kapalı", e.message)
        }
    }
}
