# Phase 0b — Báo cáo PoC (2026-12-15)

Thiết bị: box `4e982bb5` (Doro DSB-0230 / S10A, SM6125, Android 13 / API 33, 800×480 @178dpi, 30 fps).
Công cụ: màn hình **DB Probe** (chỉ có trong bản debug, `app/src/debug/.../probe/`), log `files/probe.log` (lấy bằng `.\tools\probe-log.ps1`).
Ký hiệu: ✅ đã verify trên box · ⚠️ verify một phần · ⏳ cần test trong xe / thời gian dài.

## Tóm tắt
| PoC | Kết quả | Ảnh hưởng thiết kế |
|---|---|---|
| P1 Overlay + service | ✅ Overlay Compose hiển thị trên CarLauncher (đè cả bản đồ và popup), kéo thả mượt, tap để mở rộng, tự thu gọn sau 7 s. FGS `specialUse` chạy được; process ở `oom adj 100` (visible). ⏳ Thời gian sống dài hạn chưa đo | Dùng **ComposeView** trong overlay (không cần View thuần). Có thể tách OverlayService riêng |
| P2 External sessions | ✅ Đọc metadata + artwork + actions của YouTube ReVanced và Zing; điều khiển play/pause/next hoạt động | Thiết kế như dự kiến; xem các lưu ý bên dưới |
| P3 Audio output/focus | ⚠️ Focus GRANTED, tone phát ra `SPEAKER`. Thiết bị chỉ có output EARPIECE/SPEAKER/TELEPHONY. ⏳ Chưa nghe trong xe, chưa test ducking với Waze/Vietmap | Âm thanh đi qua "speaker" nội bộ → firmware chuyển qua CarPlay. Không có route USB/BT để chọn |
| P4 Media buttons | ✅ (giả lập) DriveBeat trở thành "Media button session"; NEXT/PREV/PLAY_PAUSE/PAUSE đến đúng callback. ⏳ Phím vô lăng thật chưa test | Dùng Media3 MediaSession là đủ |
| P5 Boot | ✅ BOOT_COMPLETED **có** được giao nhưng **trễ ~122 s** sau boot (sys.boot_completed ở ~38 s). Start FGS từ boot receiver được phép. NotificationListener tự kết nối lại sau ~36 s. ⏳ Tắt máy xe (cắt điện) chưa test | Không dựa vào BOOT_COMPLETED để khôi phục nhanh; snapshot phải ghi định kỳ |
| P6 Storage | ✅ Chỉ có volume `external_primary` (không có USB/SD lúc test). MediaStore: 0 bài (máy chưa có nhạc). SAF picker hoạt động, persistable permission OK | Hỗ trợ cả MediaStore và SAF. Cần copy nhạc test lên box |
| P7 Connectivity | ✅ `WIFI · internet=true · VALIDATED`. ⏳ Chưa test hotspot không có Internet | Dùng NET_CAPABILITY_VALIDATED như kế hoạch |
| P8 Compose perf | ⚠️ Cold start: placeholder 1,9–2,5 s; Probe (debug) 3,8 s. PSS ~76 MB (debug) | Đo lại trên bản release ở Phase 1 |

## Chi tiết & phát hiện

### P1 Overlay
- Màn hình cấp quyền `ACTION_MANAGE_OVERLAY_PERMISSION` có trên firmware, nhưng mở **danh sách app** (không vào thẳng app). UI hướng dẫn phải nói rõ "tìm DriveBeat trong danh sách".
- Overlay vẫn hiện khi CarLauncher bật popup toàn màn hình → mini player thật cần vị trí mặc định không che nút của launcher/bản đồ.
- Kéo bằng toạ độ raw (`pointerInteropFilter`) không bị giật. Bản PoC chưa lưu vị trí (sau reboot về x=24,y=120); bản thật sẽ lưu vào DataStore.
- `onTrimMemory(level=5)` nhận ngay sau boot (RUNNING_MODERATE) → RAM thực sự eo hẹp lúc khởi động.

### P2 External sessions
| App | Actions | Metadata | Artwork |
|---|---|---|---|
| YouTube ReVanced (`app.revanced.android.youtube`) | STOP, PAUSE, PLAY, NEXT, SEEK, RATING, FROM_URI — **không có PREV, không có PLAY_PAUSE** | title, artist, album_artist, duration (không có album) | Bitmap `ALBUM_ART` 356×267, không có URI |
| Zing MP3 (`com.zing.mp3`) | STOP, PAUSE, PLAY, PLAY_PAUSE, PREV, NEXT, SEEK; custom action "Favorite" | title, artist (có dấu cách thừa ở cuối), album, duration, IS_EXPLICIT | Bitmap `ART` 320×320, không có URI |

- **Thứ tự session thay đổi** khi một app bắt đầu phát (app đang phát lên đầu). UI phải xác định session bằng token/package, không dựa vào vị trí.
- Khi YouTube bắt đầu phát, Zing tự chuyển sang PAUSED → audio focus giữa các app hoạt động; Coordinator chỉ cần theo dõi, không phải tự dừng app khác.
- `skipToNext()` trên YouTube đang pause → YouTube **tự phát**, metadata tạm thời rỗng (artist rỗng, chưa có art) trong khoảng 1 s → UI cần debounce / giữ metadata cũ.
- Session của chính DriveBeat cũng xuất hiện trong danh sách → phải lọc theo package của mình.
- Không session nào cung cấp URL audio (như đã dự đoán) → Save Track chỉ lưu metadata + package.
- Cần chuẩn hoá chuỗi (trim) trước khi chống trùng Saved Track.

### P3/P4 Audio
- Output devices: `EARPIECE, SPEAKER, TELEPHONY` — không có USB/BT. Tone routed `SPEAKER`, STREAM_MUSIC 15/15.
- Media key giả lập (`input keyevent`) có `deviceId=-1`; phím vô lăng thật có thể đến qua đường khác (CarPlay link) → **phải test trong xe**.

### P5 Boot/Power
- `adb reboot`: ADB trở lại sau 20 s, `sys.boot_completed=1` sau 38 s, BOOT_COMPLETED tới app sau 122 s.
- Không ghi nhận `ACTION_SHUTDOWN` trước reboot. Chưa kết luận được: `adb reboot` đi qua init và không phát broadcast shutdown. Cần test bằng cách tắt máy xe thật.

## Checklist cần chạy trong xe (đỗ xe, máy nổ)
1. Mở DB Probe → "Tone + focus": có nghe tone qua loa xe không? Âm lượng?
2. Bật Waze/Vietmap chỉ đường có giọng nói: log có `LOSS_TRANSIENT_CAN_DUCK` hoặc `LOSS_TRANSIENT` không?
3. Bấm phím Next/Prev/Play trên vô lăng: log `[P4] media button` có xuất hiện không? Tone có đổi cao độ không?
4. Phát YouTube ReVanced/Zing, điều khiển từ Probe; quan sát độ trễ.
5. Để overlay chạy suốt chuyến đi: lấy log và xem các dòng `heartbeat`.
6. Tắt máy xe rồi nổ lại: log có `ACTION_SHUTDOWN` không? Heartbeat cuối cùng là lúc nào? BOOT_COMPLETED trễ bao lâu?
7. Chuyển CarPlay ↔ Android: overlay/service còn sống không?
8. Hotspot điện thoại không có data: P7 có báo `NOT validated` không?

Sau mỗi lần test: `.\tools\probe-log.ps1` để lấy log về `docs\poc\logs\`.
