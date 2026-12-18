package com.drivebeat.player.data.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPlanTest {
    private fun remote(id: String, name: String = "$id.mp3", folder: String = "root", path: String = "", md5: String? = "m$id", size: Long = 100) =
        RemoteFile(id, name, folder, path, md5, size)

    private fun local(r: RemoteFile) =
        DriveFileEntity(r.id, r.name, r.folderId, r.folderPath, r.md5, r.sizeBytes, localFileName(r), r.name, null, null, 1000)

    @Test fun `first sync downloads everything in folder then name order`() {
        val plan = planSync(
            listOf(remote("c", "b.mp3", path = "Pop"), remote("a", "z.mp3"), remote("b", "a.mp3", path = "Pop")),
            emptyList(),
        )
        assertEquals(listOf("a", "b", "c"), plan.download.map { it.id })
        assertEquals(300, plan.downloadBytes)
        assertTrue(plan.delete.isEmpty() && plan.moved.isEmpty())
    }

    @Test fun `unchanged files are left alone`() {
        val files = listOf(remote("a"), remote("b"))
        val plan = planSync(files, files.map(::local))
        assertTrue(plan.download.isEmpty() && plan.moved.isEmpty() && plan.delete.isEmpty())
        assertFalse(plan.remoteLooksEmpty)
    }

    @Test fun `changed content is downloaded again`() {
        val old = remote("a")
        val plan = planSync(listOf(old.copy(md5 = "other"), remote("b", size = 5)), listOf(local(old), local(remote("b"))))
        assertEquals(listOf("a", "b"), plan.download.map { it.id })
    }

    @Test fun `md5 case and a missing md5 do not force a download`() {
        val old = remote("a", md5 = "abc")
        assertTrue(planSync(listOf(old.copy(md5 = "ABC")), listOf(local(old))).download.isEmpty())
        assertTrue(planSync(listOf(old.copy(md5 = null)), listOf(local(old))).download.isEmpty())
    }

    @Test fun `rename or move only updates the record`() {
        val old = remote("a", "old.mp3")
        val plan = planSync(listOf(old.copy(name = "new.mp3", folderId = "f2", folderPath = "Bolero")), listOf(local(old)))
        assertTrue(plan.download.isEmpty())
        assertEquals("Bolero", plan.moved.single().folderPath)
    }

    @Test fun `files gone from Drive are deleted`() {
        val keep = remote("a")
        val gone = remote("b")
        val plan = planSync(listOf(keep), listOf(local(keep), local(gone)))
        assertEquals(listOf("b"), plan.delete.map { it.driveId })
    }

    @Test fun `an empty Drive listing deletes nothing`() {
        val plan = planSync(emptyList(), listOf(local(remote("a"))))
        assertTrue(plan.remoteLooksEmpty)
        assertTrue(plan.delete.isEmpty())
        assertFalse(planSync(emptyList(), emptyList()).remoteLooksEmpty)
    }

    @Test fun `audio is recognised by type or extension`() {
        assertTrue(isAudio("a.mp3", "audio/mpeg"))
        assertTrue(isAudio("a.FLAC", "application/octet-stream"))
        assertTrue(isAudio("noext", "audio/mp4"))
        assertFalse(isAudio("cover.jpg", "image/jpeg"))
        assertFalse(isAudio("notes.txt", "text/plain"))
    }

    @Test fun `local name is the Drive id plus a clean extension`() {
        assertEquals("id1.mp3", localFileName(remote("id1", "Bài hát.MP3")))
        assertEquals("id2", localFileName(remote("id2", "no extension")))
        assertEquals("id3.flac", localFileName(remote("id3", "x.fl/ac")))
    }
}
