package com.drivebeat.player.core.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NaturalOrderTest {
    private fun sorted(vararg names: String) = names.sortedWith(NaturalOrder)

    @Test fun `numbers compare by value`() {
        assertEquals(
            listOf("1 - Mở đầu.mp3", "2 - B.mp3", "10 - A.mp3"),
            sorted("10 - A.mp3", "2 - B.mp3", "1 - Mở đầu.mp3"),
        )
        assertEquals(listOf("Track 9.mp3", "Track 10.mp3"), sorted("Track 10.mp3", "Track 9.mp3"))
    }

    @Test fun `leading zeros and case do not matter`() {
        assertEquals(listOf("01 b.mp3", "2 a.mp3"), sorted("2 a.mp3", "01 b.mp3"))
        assertEquals(listOf("apple.mp3", "Banana.mp3"), sorted("Banana.mp3", "apple.mp3"))
    }

    @Test fun `accents sort with their base letter`() {
        assertEquals(listOf("Anh.mp3", "Đêm.mp3", "Em.mp3"), sorted("Em.mp3", "Đêm.mp3", "Anh.mp3"))
    }

    @Test fun `shorter prefix first and different names never tie`() {
        assertEquals(listOf("Bai", "Bai 2"), sorted("Bai 2", "Bai"))
        assertNotEquals(0, NaturalOrder.compare("Bùa.mp3", "Bua.mp3"))
        assertNotEquals(0, NaturalOrder.compare("1.mp3", "01.mp3"))
    }
}
