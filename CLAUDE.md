# DriveBeat — hướng dẫn cho AI agent

Nguồn yêu cầu: `DriveBeat.md` (đọc trước khi sửa). Trạng thái phase: `docs/ROADMAP.md`. Quyết định kỹ thuật: `docs/DECISIONS.md`.
Trả lời user bằng tiếng Việt.

## Môi trường
- Windows native, PowerShell 5.1 (không có `&&`; dùng `; if ($?) { ... }`). Gradle wrapper: `.\gradlew.bat`.
- Thiết bị: box Carlinkit (báo cáo là Doro DSB-0230 / S10A), SM6125 (`trinket`), Android 13 / API 33, arm64.
  Màn hình 800x480 @178dpi (~719x431 dp), landscape, **30 fps**. RAM 3.7 GB (MemAvailable ~1.3 GB). Serial ADB: `4e982bb5`.
- scrcpy chỉ dùng `--no-audio`. Không verify được âm thanh qua laptop — phải test trong xe (đỗ xe).

## Lệnh
- Build: `.\gradlew.bat assembleDebug`
- Unit test: `.\gradlew.bat testDebugUnitTest`
- Lint: `.\gradlew.bat lintDebug`
- Deploy bản release (build + install + launch): `.\tools\deploy.ps1` (`-SkipBuild` để chỉ cài lại, `-DebugBuild` cho bản debug).
  Box dùng bản release; hai bản cùng khóa nên cài đè không mất dữ liệu. Sửa code xong phải thử bản release (R8).
- Sức khỏe app sau chuyến đi (crash, lý do thoát, RAM): `.\tools\health.ps1`
- Logcat theo process app: `.\tools\logcat.ps1`
- Screenshot: `.\tools\screenshot.ps1 -Name <phase>-<screen>` → `docs\screens\`
- Probe: `adb shell dumpsys media_session`, `adb shell dumpsys activity services com.drivebeat.player`
- DB Probe (chỉ có trong bản debug, `app/src/debug/.../probe/`): `adb shell am start -n com.drivebeat.player/.probe.ProbeActivity`;
  lấy log: `.\tools\probe-log.ps1` (log nằm trong `docs\poc\logs\`, bị gitignore)
- Test DB trên box: `.\gradlew.bat assembleDebugAndroidTest`, `adb install -r -t <apk>`, rồi `adb shell am instrument -w com.drivebeat.player.test/androidx.test.runner.AndroidJUnitRunner`.
  Không dùng `connectedAndroidTest` (gỡ app, mất dữ liệu và quyền). Instrument sẽ tắt app: mở lại app trước khi `input tap`.
- Lưu ý `uiautomator dump` có thể treo khi UI đang chạy animation; khi bấm tọa độ, chờ list cuộn xong.

## Kiến trúc
- 1 module `:app`, package `com.drivebeat.player`, MVVM + Repository, DI thủ công qua `AppContainer`.
  Không thêm Hilt / multi-module khi chưa được duyệt.
- `PlaybackCoordinator` là nguồn trạng thái duy nhất; logic routing là hàm thuần có unit test.
- ExoPlayer chỉ sống trong `PlaybackService` (Media3 `MediaSessionService`); UI dùng `MediaController`.
- External session (YouTube ReVanced, Zing...) KHÔNG được mô hình hóa như ExoPlayer nội bộ;
  chỉ bật control theo `PlaybackState.actions` (YouTube ReVanced không có SKIP_TO_PREVIOUS).
- Layout package: `core/ data/ domain/ playback/ service/ feature/ ui/` (xem DriveBeat.md §6).

## Quy tắc
- Offline-first, performance-first, landscape-first. Touch target ≥ 48 dp (ưu tiên 56 dp).
  Trạng thái ONLINE/OFFLINE luôn có chữ + icon. Animation nhẹ (màn hình 30 fps).
- Thêm dependency mới phải nêu lý do và hỏi user trước.
- Không root, không sửa firmware, không bypass DRM, không tải nhạc từ YouTube/Zing.
- Không log token / đường dẫn nhạy cảm. Không commit `local.properties`, keystore, build output.
- Build sau mỗi thay đổi; cài lên box khi thiết bị kết nối. Không bao giờ báo đã test phần cứng nếu chưa chạy thật.
- Commit nhỏ. Dừng sau mỗi phase để user review.
