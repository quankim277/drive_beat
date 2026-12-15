# Quyết định kỹ thuật

Mỗi mục: ngày · quyết định · lý do. Ghi thêm khi có thay đổi.

## 2026-12-15 — Khởi tạo
- **Single module `:app`**, MVVM + Repository, DI thủ công (`AppContainer`). Lý do: dự án nhỏ, ưu tiên đơn giản.
- **Toolchain**: AGP 9.5.3, Gradle 9.6.0, Kotlin 2.2.10 (built-in Kotlin của AGP 9), Compose BOM 2026.02.01.
- **SDK**: compileSdk/targetSdk 37, minSdk 26. Chỉ cam kết test trên API 33 (thiết bị thật). Khai báo FGS type ngay từ đầu.
- **Java 17** cho `compileOptions` (trước là 11).
- **Orientation**: `sensorLandscape`, Activity `singleTask`, xử lý config change trong Compose.
- **Theme**: dark-only, tắt dynamic color ở MVP; theme automotive thật làm ở Phase 1.
- **Navigation**: không dùng navigation-compose; NavigationRail + state-based routing (Phase 1).
- **Playback**: Media3 ExoPlayer chỉ trong `PlaybackService`; external sessions qua platform `MediaController`.

## Dữ liệu thiết bị đã đo (2026-12-15)
- Box báo cáo: Doro DSB-0230 / S10A, `trinket` (SM6125), Android 13 / API 33, build user/test-keys 2023-12-30.
- Màn hình 800×480 @178 dpi, **30 fps**. RAM 3.7 GB, MemAvailable ~1.3 GB.
- `dumpsys media_session`: YouTube ReVanced actions=8615 (không có SKIP_TO_PREVIOUS); Zing MP3 actions=823 (đủ prev/next/seek, custom action Favorite).
- Firmware đã cho phép NotificationListener (carlauncher, Kiki, ...) và SYSTEM_ALERT_WINDOW cho app bên thứ ba.
