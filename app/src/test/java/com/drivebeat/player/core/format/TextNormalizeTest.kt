package com.drivebeat.player.core.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextNormalizeTest {
    @Test fun `search ignores Vietnamese accents and case`() {
        assertEquals("bua yeu", searchKey("Bùa Yêu"))
        assertEquals("duong dai", searchKey("ĐƯỜNG DÀI"))
        assertTrue(searchKey("Ngắm Hoa Lệ Rơi").contains(searchKey("hoa le")))
    }

    @Test fun `unreadable tags are dropped`() {
        assertNull(cleanTag(null))
        assertNull(cleanTag("  "))
        assertNull(cleanTag("<unknown>"))
        assertNull(cleanTag("ab�c"))
        assertEquals("Châu Khải Phong", cleanTag(" Châu Khải Phong "))
    }

    @Test fun `wrongly decoded Vietnamese is detected`() {
        assertTrue(looksMisdecoded("Bůa Yęu"))
        assertTrue(looksMisdecoded("Huy, Tůng Viu"))
        listOf("Bùa Yêu", "Đừng Như Thói Quen", "NGẮM HOA LỆ RƠI", "Cô Gái M52 (Single)", "Người Lạ Ơi · ÃĨŨ")
            .forEach { assertFalse(it, looksMisdecoded(it)) }
    }

    @Test fun `file name becomes a readable title`() {
        assertEquals("Ngam Hoa Le Roi", titleFromFileName("Ngam-Hoa-Le-Roi.mp3"))
        assertEquals("a.b", titleFromFileName("a.b.flac"))
    }
}
