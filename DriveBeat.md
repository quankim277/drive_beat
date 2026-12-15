# DriveBeat — Project Brief

> Offline-first music hub for Android car boxes.

## 1. Product vision
DriveBeat là trình phát nhạc và trung tâm điều khiển âm nhạc dành cho ô tô. Mục tiêu chính là có thể nghe nhạc ngay khi Android Box chưa kết nối Internet, đồng thời điều khiển ứng dụng nhạc khác và lưu bài yêu thích để bổ sung vào thư viện offline.

## 2. Target device
- Carlinkit TBox Plus X9-SC138-4, EAU, Snapdragon 6125.
- Android 13 (API 33), arm64-v8a, firmware 2023-12-30.
- Landscape 800 × 480 px, 178 dpi (~719 × 431 dp).
- Windows laptop: ADB USB đã hoạt động; scrcpy hoạt động với `--no-audio` do lỗi audio encoder của firmware.
- Không yêu cầu root, flash firmware hay backend trong MVP.

## 3. Functional requirements
### Local player
- Import file nhạc bằng Storage Access Framework hoặc MediaStore; hỗ trợ MP3, AAC, FLAC nếu decoder hỗ trợ.
- Thư viện, tìm kiếm, playlist, yêu thích, shuffle, repeat, seek, previous/next, play/pause.
- Phát nền, media notification, audio focus; lưu queue, track và vị trí phát qua lần khởi động.
- File tải hoàn chỉnh phải phát được khi mất mạng; không phụ thuộc artwork online.

### Online player
- Phát URL audio từ nguồn được phép; hỗ trợ lỗi mạng, buffering và retry.
- Download queue có trạng thái pending, downloading, completed, failed; retry, cancel, delete; kiểm tra dung lượng và file hoàn chỉnh.
- Chỉ đánh dấu offline-ready khi file thực sự đọc được.

### Floating player
- Nút nổi kéo thả, lưu vị trí, không chiếm toàn màn hình; bật/tắt từ Settings.
- Bấm để mở mini player: artwork, title, artist, source, online/offline, previous/play/pause/next, save, download nếu khả dụng.
- Tự thu gọn sau khoảng 5–10 giây (cấu hình được); có nút mở full player.
- Dùng WindowManager TYPE_APPLICATION_OVERLAY với quyền SYSTEM_ALERT_WINDOW do người dùng cấp; kiểm tra giới hạn firmware và vòng đời service.

### External media integration
- Đọc active media sessions qua MediaSessionManager và NotificationListenerService sau khi người dùng cấp Notification Access.
- Hỗ trợ YouTube ReVanced, Zing MP3 nếu các ứng dụng công bố metadata và transport actions.
- Hiển thị tên bài, nghệ sĩ, artwork, trạng thái và nguồn; chỉ bật control mà session hỗ trợ.
- Save Track lưu metadata, nguồn, media ID/link nếu có; chống trùng; cho phép liên kết thủ công với file local.
- MediaSession không mặc định cung cấp audio URL hoặc file nhạc. Download chỉ thực hiện từ nguồn có quyền tải; không bypass DRM, không giả định có API tải từ YouTube/Zing.
- Nếu chưa tìm được nguồn hợp lệ, giữ bài trong Saved Tracks với trạng thái awaiting source.

## 4. Smart playback behavior
| Situation | Expected behavior |
|---|---|
| Offline, bấm Play | Resume queue offline hoặc phát playlist offline mặc định |
| Offline, thư viện trống | Thông báo và hướng dẫn import nhạc |
| Online, external session đang phát | Hiển thị và điều khiển session đó |
| Online, không có external session | Resume nguồn DriveBeat được chọn |
| Mất mạng khi phát online | Hiển thị offline; cho phép fallback local; tránh hai nguồn phát đồng thời |
| Có mạng trở lại khi đang phát local | Không ngắt bài đang phát |
| External session biến mất | Cập nhật trạng thái; không tự phát nguồn khác ngoài quy tắc đã chọn |
| Box reboot | Khôi phục queue/vị trí; không tự phát nếu chưa bật tùy chọn autoplay |

Modes: Smart (default), Offline Only, External Control. Dùng ConnectivityManager và NET_CAPABILITY_VALIDATED; phân biệt mất Internet với Wi-Fi disconnected. Không coi mạng validated là bảo đảm mọi URL truy cập được.

## 5. UX / UI
- Landscape-first, premium automotive dark theme; accent lime hoặc cyan là đề xuất chưa chốt.
- Full Player: artwork bên trái (~40%), metadata, progress và controls bên phải (~60%).
- Navigation: Player, Library, Saved, Downloads, Settings; có thể gom tab để phù hợp chiều rộng thực tế.
- Trạng thái ONLINE/OFFLINE có chữ và icon, không chỉ màu sắc.
- Touch targets tối thiểu 48 dp, ưu tiên 56 dp; chữ dễ đọc, tương phản tốt, animation nhẹ.
- Mini player không che thao tác bản đồ; cho phép kéo, thu gọn, tắt.
- Các thao tác nhập liệu, tải và thiết lập phức tạp dành cho lúc xe dừng.

## 6. Technical architecture (proposed)
- Kotlin, Jetpack Compose, Material 3; AndroidX Media3 ExoPlayer + MediaSessionService.
- Room, DataStore, Coroutines/StateFlow, Coil; WorkManager hoặc Media3 DownloadManager tùy nguồn.
- MVVM + Repository; dependency injection đơn giản trước, Hilt nếu cần.
- Một Gradle app module ban đầu; minSdk 26 đề xuất, compile/target SDK theo bản ổn định tương thích; kiểm tra hành vi trên API 33.
- PlaybackCoordinator là nguồn trạng thái thống nhất, điều phối Local/Online/External; external playback không được coi là ExoPlayer nội bộ.
- MusicSourceProvider abstraction: resolve authorized source, stream, download capability. Không cần backend MVP.
- Quyền tối thiểu: INTERNET, ACCESS_NETWORK_STATE, POST_NOTIFICATIONS khi phù hợp, foreground service permissions/types theo target SDK, overlay và notification access qua Settings; READ_MEDIA_AUDIO nếu dùng MediaStore trên API 33.
- Không lưu token hoặc đường dẫn nhạy cảm trong log. Xử lý thu hồi quyền, process death và audio focus.

### Suggested package layout
```text
app/src/main/java/com/drivebeat/player/
  core/{network,permissions}
  data/{database,repository,source}
  domain/model/
  playback/{local,online,external,coordinator}
  service/
  feature/{player,library,saved,downloads,overlay,settings}
  ui/{components,theme}
```
Package name `com.drivebeat.player` là tạm thời.

### Data model (initial)
- Track: id, title, artist, album, duration, artwork, localUri, sourceType, sourceMediaId, sourceUrl.
- SavedTrack: id, metadata, source, savedAt, linkedTrackId, resolutionStatus.
- Download: id, trackId, status, progress, localUri, error.
- Playlist / PlaylistTrack; PlaybackSnapshot: queue, index, position, mode.

## 7. Milestones and acceptance criteria
| Phase | Deliverable / acceptance |
|---|---|
| 0 | Empty Compose app builds, installs and launches on Box; probe overlay and external sessions |
| 1 | Landscape UI with mock data; no clipping at 800×480 |
| 2 | Import local audio, playback, queue, seek, playlist; works without Internet |
| 3 | Background playback, audio focus, notification, state restoration |
| 4 | Draggable overlay and mini player; permission denied handled gracefully |
| 5 | Detect/control external sessions and save metadata; test YouTube/Zing separately |
| 6 | Smart mode, offline fallback, reconnect without interrupting local playback |
| 7 | Authorized online streaming/downloads; offline file validation and retry |
| 8 | Reboot behavior, firmware compatibility, performance and in-car audio tests |

MVP priority: phases 0–4 and basic offline routing. External download automation is not a blocker for MVP.

## 8. Windows development workflow
Use native Windows Android Studio, SDK/JDK and Git. Keep repo at e.g. `D:\Projects\DriveBeat` (not inside WSL for the initial workflow). Use PowerShell and Gradle wrapper.

```powershell
adb devices -l
scrcpy --no-audio
adb shell dumpsys media_session
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.drivebeat.player/.MainActivity
adb logcat
.\gradlew.bat testDebugUnitTest
```
Run external session probe while each external app is playing. Test audio on actual car hardware while parked; scrcpy audio is unavailable with current workaround. Test offline with network disconnected, not just simulated UI state.

## 9. Instructions for AI coding agents
- Read this brief before making changes. Treat proposed details as defaults, not immutable requirements.
- First inspect repository and environment; if empty, propose a minimal Android Studio/Gradle setup.
- Start Phase 0 only; report plan, assumptions, dependency versions and risks before proceeding to subsequent phases.
- Build after each change; install/test via ADB when device is available. Never claim hardware tests that were not run.
- Add unit tests for playback routing, source selection, and persistence; add UI/device tests as appropriate.
- Keep dependencies minimal, avoid premature multi-module architecture; no backend, root or firmware changes without approval.
- Do not bypass DRM or service restrictions; do not silently implement unsupported downloads.
- Document decisions and unresolved issues; keep Git commits small and avoid committing secrets, local.properties or build outputs.
- Stop after each milestone for user review.

## 10. Open questions / device risks
- Confirm overlay permission and background service survival on Carlinkit firmware.
- Verify metadata/actions actually exposed by YouTube ReVanced and Zing MP3.
- Decide authorized audio source(s), matching strategy and storage quota.
- Confirm reboot/autostart behavior and transition back to CarPlay mode.
- Decide final brand colors, package ID, and whether autoplay at boot is desirable.
- Validate audio output, audio focus, steering wheel controls and navigation prompts on the car; laptop mirroring alone cannot verify these.
