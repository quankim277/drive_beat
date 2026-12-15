package com.drivebeat.player.data.mock

import com.drivebeat.player.domain.model.Download
import com.drivebeat.player.domain.model.DownloadStatus
import com.drivebeat.player.domain.model.Playlist
import com.drivebeat.player.domain.model.ResolutionStatus
import com.drivebeat.player.domain.model.SavedTrack
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.domain.model.Track

/** Phase 1 placeholder content (invented titles). Replaced by Room data in Phase 2. */
object MockData {
    private fun t(id: Long, title: String, artist: String, album: String, sec: Int, offline: Boolean = true) =
        Track(id, title, artist, album, sec * 1000L, localUri = if (offline) "content://mock/$id" else null,
            sourceType = if (offline) SourceType.LOCAL else SourceType.ONLINE)

    val tracks = listOf(
        t(1, "Chiều Phố Cũ", "Ban Nhạc Gió Mùa", "Đường Về", 214),
        t(2, "Mưa Trên Cao Tốc", "Linh Sa", "Đường Về", 241),
        t(3, "Đèn Vàng Ngã Tư", "Nhóm Ký Ức", "Thành Phố Đêm", 198),
        t(4, "Hà Nội Mùa Heo May", "Thu Trang", "Bốn Mùa", 263),
        t(5, "Biển Gọi Tên Anh", "Minh Khang", "Miền Trung", 229),
        t(6, "Một Chuyến Xe Đêm", "Ban Nhạc Gió Mùa", "Thành Phố Đêm", 305, offline = false),
        t(7, "Lặng Im Đèo Hải Vân", "Quốc Bảo Trần", "Miền Trung", 276),
        t(8, "Sáng Thứ Hai", "Lam Phương Vy", "Bốn Mùa", 187),
        t(9, "Con Đường Không Tên", "Nhóm Ký Ức", "Đường Về", 252),
        t(10, "Gió Qua Sông Hàn", "Minh Khang", "Miền Trung", 233, offline = false),
        t(11, "Khúc Nhạc Đường Dài — bản phối mới rất dài để kiểm tra tràn chữ", "Nghệ Sĩ Có Tên Rất Dài Để Thử Ellipsis", "Thử Nghiệm", 3725),
        t(12, "Trở Về", "Thu Trang", "Bốn Mùa", 201),
    )

    val playlists = listOf(
        Playlist(1, "Đi làm buổi sáng", 18),
        Playlist(2, "Đường dài cuối tuần", 42),
        Playlist(3, "Thư giãn khi kẹt xe", 12),
        Playlist(4, "Offline mặc định", 25),
    )

    private const val DAY = 86_400_000L
    private val now = System.currentTimeMillis()

    val saved = listOf(
        SavedTrack(1, "Podcast: Chuyện Cà Phê Sáng", "Kênh Đường Dài", "YouTube ReVanced", now - DAY, null, ResolutionStatus.AWAITING_SOURCE),
        SavedTrack(2, "Hoàng Hôn Phía Tây", "Lan Anh", "Zing MP3", now - 2 * DAY, 4, ResolutionStatus.LINKED),
        SavedTrack(3, "Đêm Trên Quốc Lộ", "Nhóm Ký Ức", "Zing MP3", now - 3 * DAY, null, ResolutionStatus.AWAITING_SOURCE),
        SavedTrack(4, "Live Session #12", "Kênh Acoustic", "YouTube ReVanced", now - 6 * DAY, 2, ResolutionStatus.LINKED),
    )

    val downloads = listOf(
        Download(1, "Một Chuyến Xe Đêm", "Ban Nhạc Gió Mùa", DownloadStatus.DOWNLOADING, progress = 0.42f),
        Download(2, "Gió Qua Sông Hàn", "Minh Khang", DownloadStatus.PENDING),
        Download(3, "Chiều Phố Cũ", "Ban Nhạc Gió Mùa", DownloadStatus.COMPLETED, progress = 1f),
        Download(4, "Bài Hát Lỗi Mạng", "Không Rõ", DownloadStatus.FAILED, error = "timeout"),
    )

    /** What an external session typically exposes (see Phase 0b: YouTube has no PREV). */
    data class ExternalNowPlaying(
        val appName: String,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val canPrevious: Boolean,
        val canSeek: Boolean,
    )

    val externalYouTube = ExternalNowPlaying(
        appName = "YouTube",
        title = "Podcast: Chuyện Cà Phê Sáng",
        artist = "Kênh Đường Dài",
        durationMs = 1_691_000,
        canPrevious = false,
        canSeek = true,
    )

    val externalZing = ExternalNowPlaying(
        appName = "Zing MP3",
        title = "Hoàng Hôn Phía Tây",
        artist = "Lan Anh",
        durationMs = 216_000,
        canPrevious = true,
        canSeek = true,
    )
}
