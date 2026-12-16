package com.drivebeat.player.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SavedTrackTest {
    private fun saved(title: String, artist: String?) = SavedTrack(1, title, artist, "App", 0, null)
    private fun file(id: Long, title: String, artist: String? = null) = Track(id, title, artist, null, 1_000)

    @Test fun `key ignores case and stray spaces`() =
        assertEquals(songKey("Bùa Yêu", "Bích Phương"), songKey(" BÙA  YÊU ", "Bích Phương "))

    @Test fun `key separates artists and accents`() {
        assertNotEquals(songKey("Má", "A"), songKey("Mạ", "A"))
        assertNotEquals(songKey("Một", "A"), songKey("Một", "B"))
        assertNotEquals(songKey("Một", null), songKey("Một", "B"))
    }

    @Test fun `finds the file behind a video title`() {
        val files = listOf(file(1, "Cùng Anh", "Ngọc Dolil"), file(2, "Bùa Yêu", "Bích Phương"))
        assertEquals(listOf(2L), suggestFiles(saved("BÍCH PHƯƠNG - Bùa Yêu (Official M/V)", "Bích Phương Official"), files).map { it.id })
    }

    @Test fun `same artist sorts first`() {
        val files = listOf(file(1, "Có Em", "Khác"), file(2, "Có Em", "Madihu"))
        assertEquals(listOf(2L, 1L), suggestFiles(saved("Có Em", "Madihu"), files).map { it.id })
    }

    @Test fun `an artist alone is no match`() =
        assertEquals(emptyList<Track>(), suggestFiles(saved("Bùa Yêu", "Bích Phương"), listOf(file(1, "Đi Đu Đưa Đi", "Bích Phương"))))
}
