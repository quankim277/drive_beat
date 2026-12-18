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

## 2026-12-15 — Sau Phase 0b (xem docs/poc/PHASE0B-REPORT.md)
- **Probe chỉ nằm trong source set `debug`**; release manifest không có quyền overlay/listener của probe.
- **Overlay dùng ComposeView** (service tự làm LifecycleOwner + SavedStateRegistryOwner), kéo bằng toạ độ raw.
- **External session định danh bằng token/package**, không theo vị trí (thứ tự thay đổi khi app khác phát); lọc session của chính DriveBeat; debounce metadata khi chuyển bài.
- **Không dựa vào BOOT_COMPLETED để khôi phục nhanh** (trễ ~122 s sau boot); snapshot ghi định kỳ.
- Audio chỉ có route SPEAKER (firmware chuyển qua CarPlay) → không cần UI chọn output.

## 2026-12-15 — Phase 1 (user đã chốt)
- **Nút Play (Smart mode) ưu tiên app ngoài đang tạm dừng** hơn queue local.
- **Ngôn ngữ**: Tiếng Việt mặc định (kể cả khi hệ thống là English), English chuyển được trong Cài đặt.
  API 33+: LocaleManager (per-app locale); API < 33: attachBaseContext. `values/` = vi, `values-en/` = en.
- *(đã thay ở Phase 1b)* **Bảng màu "Night Cabin"**: tông trầm, độ bão hòa thấp (nền #0F1214, accent sage-teal #6E9C96, chữ #DCE1E4).
  Chỉ sửa trong `ui/theme/Color.kt`. User có thể đổi sau.
- **Icon**: bộ icon tự build từ path Material (`ui/icons/DbIcons.kt`), không thêm material-icons-extended.
- **Artwork placeholder**: gradient trầm theo seed, không cần ảnh mạng.
- Phase 1 dùng `AppState` (mock, UI-only); Phase 2 thay bằng ViewModel + repository.

## 2026-12-15 — Phase 1b: áp dụng thiết kế Google Stitch (user đã chốt)
- Nguồn: project Stitch "DriveBeat Automotive Music Player" (Player online/offline, mini player nổi, design system).
- **Màu: giữ nguyên Stitch** — nền #0B0F14, lime #C6FF00 (phát/chọn/có sẵn offline), cyan #22D3EE (online/app ngoài). Thay "Night Cabin".
  Màu sáng chỉ dùng cho control nhỏ, mảng lớn luôn tối.
- **Font**: Commissioner (OFL, đóng gói trong `res/font`) cho toàn bộ chữ; không dùng Red Hat Display vì thiếu tiếng Việt.
- **Rail 64dp chỉ có icon**; giữ "Đã lưu" trên rail, nút Hàng chờ nằm trong Player.
- **Khác Stitch có chủ đích**: touch target ≥ 48dp (thiết kế vẽ theo px); badge mạng chỉ hiển thị, không bấm;
  không có nút Tải cho YouTube/Zing; Lưu bài dùng được offline.
- **Không có chip chọn nguồn trong Player** (user chốt): app không chọn nguồn phát, chỉ cho biết bài đang phát
  thuộc nguồn nào qua nhãn trên ảnh bìa. Badge mạng nằm cùng hàng với nhãn trạng thái bài.
- **Mini player nổi (Phase 4)**: bubble 72dp theo Stitch; bản mở rộng gom về một hàng, nút ≥ 48dp (bản Stitch cao ~137dp, che bản đồ).

## 2026-12-15 — Phase 2: phát nhạc trên máy
- **Dependency (user đã duyệt)**: Media3 1.11.1 (exoplayer, session), Room 2.8.5 + KSP 2.3.15, DataStore 1.3.0, lifecycle-viewmodel-compose.
- **PlaybackService** giữ ExoPlayer; controller chỉ gửi id bài, service tự tra uri trong thư viện (app khác không ép mở uri lạ được).
- **PlaybackCoordinator chưa tạo**: hiện chỉ có một nguồn (`LocalPlaybackController`). Thêm ở Phase 5/6 khi có nguồn thứ hai.
- **Thư viện**: MediaStore quét tự động mỗi lần mở app; "Nhập nhạc" chọn thư mục qua SAF, bỏ file trùng tên + dung lượng với MediaStore.
  File biến mất (rút USB) chỉ bị ẩn, giữ yêu thích và playlist.
- **Thẻ tiếng Việt**: bộ đọc thẻ của Android đoán sai bảng mã ("Bùa Yêu" → "Bůa Yęu") dù file đúng chuẩn.
  `Id3TagReader` đọc lại bằng Id3Decoder của Media3, chỉ với bài đáng ngờ.
- **Tìm kiếm không dấu**: "hoa le" ra "Ngắm Hoa Lệ Rơi".
- **Ảnh bìa** lấy từ file bằng `ArtworkLoader` (LruCache), chưa cần Coil.
- **ConnectivityMonitor** làm sớm (từ Phase 6) để badge mạng hiển thị trạng thái thật.
- Đã bỏ dữ liệu mẫu và mục "Mô phỏng"; Đã lưu / Tải về hiện trạng thái trống đến Phase 5 / 7.
- Công tắc chế độ phát mới chỉ được lưu, chưa có tác dụng (Phase 6).

## 2026-12-15 — Phase 3: phát nền và khôi phục
- **PlaybackSnapshot** (hàng chờ, bài, vị trí, shuffle, lặp lại) lưu bằng DataStore: vị trí ghi mỗi 5 giây khi đang phát và mỗi lần dừng/tua/đổi bài.
  Hàng chờ và vị trí nằm ở hai file riêng để file ghi liên tục luôn nhỏ. DataStore ghi atomic nên mất điện giữa chừng không hỏng dữ liệu.
- Mở app: khôi phục ở trạng thái dừng. File đã mất thì chuyển sang bài kế tiếp còn tồn tại.
- **Tự phát khi khởi động** (mặc định tắt): firmware giao BOOT_COMPLETED trễ ~100 giây, nên nhạc cũng chỉ tự phát sau chừng đó. Không phát nếu app khác đang có nhạc.
- **Phím media** đánh thức được app qua `MediaButtonReceiver`; chưa có hàng chờ cũ thì phát cả thư viện.

## 2026-12-15 — Bộ icon thương hiệu (Stitch "Brand Icon Set")
- Dùng cho launcher (adaptive + đơn sắc), logo trên rail, thông báo, nguồn phát và các nút có trong bộ. Bỏ icon webp của template vì minSdk 26 luôn dùng adaptive icon.
- Nguồn phát trên ảnh bìa chỉ còn icon, không chữ (user chọn); tên nguồn vẫn có trong contentDescription.
- Icon "Mini Bubble" để dành cho Phase 4.

## 2026-12-15 — Phase 4: nút nổi và mini player
- `OverlayService` riêng (FGS `specialUse`), một cửa sổ đổi kích thước giữa bubble 72dp và thanh 480×72dp. Tự ẩn khi DriveBeat đang trên màn hình.
- Cỡ nút nổi chọn được trong Cài đặt: Nhỏ 56dp hoặc Lớn 72dp (mặc định). Thanh mở rộng giữ nguyên cỡ để nút vẫn ≥ 48dp.
- Kéo được cả bubble lẫn thanh (`DragFrame` chặn cử chỉ khi vượt touch slop); vị trí lưu trong DataStore và luôn được kẹp trong màn hình.
- Vị trí mặc định: mép phải, phía trên giữa; không che rail của launcher và nút +/- của bản đồ.
- Bubble chỉ có ảnh bìa và viền (lime = đang phát), không có chấm mạng như Stitch vì trạng thái mạng phải có chữ + icon; mini player có badge đầy đủ.
- Không có nút Lưu / Tải về trên thanh: nhạc trên máy không cần; thêm nút Lưu ở Phase 5 cho nguồn ngoài.
- Tắt bằng công tắc trong Cài đặt hoặc nút trong thông báo. Sau khi khởi động box, nút nổi hiện lại sau ~90 giây (BOOT_COMPLETED giao trễ).

## 2026-12-16 — Phase 5: ứng dụng nhạc khác và bài đã lưu
- `MediaListenerService` chỉ để có quyền đọc media session; manifest khai báo `disabled_filter_types` nên hệ thống không giao thông báo nào cho DriveBeat.
- `ExternalSessionController` theo dõi session theo token, mỗi app một mục; giữ metadata cũ khi app báo tên rỗng lúc chuyển bài. Nút bật/tắt theo `PlaybackState.actions` tại thời điểm đó (YouTube chỉ có nút lùi khi có bài trước).
- Khi chuyển bài, YouTube báo STOPPED (~1,3 giây) rồi NONE (~0,7 giây hoặc hơn) trước khi phát bài mới. `TrackGap` giữ nguyên nguồn trong khoảng trống này, tối đa 10 giây; quá hạn mới coi là app đã ngừng.
- `PlaybackCoordinator` + hàm thuần `SourceSelection.next`: nguồn vừa bắt đầu phát được hiển thị; khi dừng thì giữ nguồn phát gần nhất; chưa nguồn nào phát thì app đang tạm dừng đứng trước hàng chờ trên máy (theo lựa chọn của user).
  Coordinator không bao giờ tự phát hay tự dừng nguồn khác: audio focus đã lo việc đó. App ngoài bị đóng thì quay về hàng chờ, không tự phát.
- **Lưu bài**: chỉ lưu chữ (tên, nghệ sĩ, nguồn, id/link nếu có). Trùng = cùng tên + nghệ sĩ, không phân biệt hoa thường và khoảng trắng, tính chung cho mọi app. Bấm lần nữa để bỏ lưu.
- **Liên kết file** do user chọn; danh sách gợi ý theo số từ trùng trong tên. File tạm mất (rút USB) thì bài về "Chờ nguồn", có lại thì tự nối lại.
- Room lên version 2 bằng auto-migration, không mất thư viện.
- Bản debug: quyền xét theo package nên listener của DB Probe cũng đủ để app thấy session; tắt nó khi thử luồng cấp quyền.
- CarLauncher có lỗi riêng: có thể crash khi một media session biến mất đột ngột (gặp 1 lần khi `kill -9` DriveBeat); nó tự khởi động lại.

## 2026-12-16 — Mini player đóng khi chạm ra ngoài
- Bỏ nút đóng (user chọn): chạm bất kỳ đâu ngoài thanh là thu về nút nổi, như bong bóng chat. Dùng `FLAG_WATCH_OUTSIDE_TOUCH` nên cú chạm vẫn tới app bên dưới. Vẫn tự thu gọn theo số giây trong Cài đặt.
- Thanh hẹp lại còn 448dp (nhạc trên máy) / 500dp (app ngoài); tên bài rộng hơn trước.

## 2026-12-16 — Phase 6: chế độ phát và mất mạng
- Mọi quy tắc nằm trong `SourceSelection.next` (hàm thuần, unit test theo bảng §4 của DriveBeat.md). Mất mạng hay có mạng lại chỉ đổi thứ được hiển thị, không bao giờ tự phát hay tự dừng nhạc.
- **Thông minh**: mất mạng khi app ngoài đang hiển thị thì giữ nguyên và hiện nút "Phát nhạc offline" (thay chỗ nút Mở ứng dụng; trên mini player thay nút Lưu). Không tự chuyển vì app ngoài thường còn phần đã tải sẵn: trên box, Zing vẫn phát tiếp khi không có mạng.
  Chưa nguồn nào phát mà không có mạng thì hàng chờ trên máy đứng trước app đang tạm dừng.
- **Chỉ offline**: bỏ qua mọi app khác (không dừng chúng). **Điều khiển ứng dụng khác**: bỏ qua hàng chờ trên máy, trừ khi user tự bấm phát một bài trong Thư viện; không tự phát khi khởi động.
- Đổi chế độ có hiệu lực ngay và quên nguồn phát gần nhất.
- Đo trên box: YouTube đang phát, tắt Wi-Fi → nút hiện trong 5 s, YouTube phát tiếp phần đã tải; bấm nút → nhạc trên máy phát, YouTube dừng. Bật Wi-Fi lại, kể cả khi mạng chập chờn liên tục → nhạc trên máy không bị ngắt.
- Wi-Fi của box có lúc tự ngắt sau vài giây khi nối hotspot điện thoại: log là `IpReachabilityMonitor ... LOST_PROVISIONING` với một địa chỉ IPv6. Do Android và hotspot, không phải DriveBeat.
- Hàng chờ đã phát hết: nút Play và "Phát nhạc offline" phát lại từ bài đầu (Media3 mặc định chỉ lặp lại bài cuối).

## 2026-12-16 — Phase 8: bản release và khởi động
- Box chạy bản **release** (R8 toàn app), ký bằng khóa debug để cài đè không mất dữ liệu/quyền. Bỏ `packageScope` của template: tối ưu một phần làm app crash khi mở (`IllegalAccessError kotlin.sequences`).

  | Đo trên box | debug | release |
  |---|---|---|
  | APK | 17,5 MB | 2,8 MB |
  | Mở app (cold start, trung vị 5 lần) | 1317 ms | 406 ms |
  | RAM khi đang mở / chỉ còn nút nổi | 109 / 93 MB | 56 / 50 MB |
  | Cuộn Thư viện, frame p50 / p90 | 26 / 57 ms | 20 / 36 ms |

- Không làm Baseline Profile: biên dịch toàn bộ app bằng `cmd package compile -m speed` chỉ giảm còn 357 ms, không đáng thêm module và dependency.
- Khôi phục sau reboot chạy từ `MediaListenerService` (hệ thống bind sớm) thay vì chờ `BOOT_COMPLETED`: nút nổi hiện ở giây 28 thay vì 126. `BOOT_COMPLETED` giữ làm dự phòng khi chưa cấp quyền đọc thông báo. Tự phát tối đa một lần mỗi lần khởi động (`BOOT_COUNT`).
- Trợ lý Kiki nói lời chào lúc khởi động và giành audio focus tạm thời; DriveBeat nhường rồi tự phát tiếp.
- Không viết log/crash riêng: Android đã giữ qua reboot, đọc bằng `tools/health.ps1`.
- Chưa đo: thư viện 1.000+ bài (box đang có 11 bài).

## 2026-12-16 — Đo: phát tiếp bài của app ngoài sau khi khởi động lại box
Công cụ: `ResumeProbe` (bản debug).

| | YouTube ReVanced | Zing MP3 |
|---|---|---|
| Mã bài / link trong metadata | không có (chỉ tên, nghệ sĩ, thời lượng) | không có |
| Sau reboot | chưa chạy, không có session | tiến trình chạy, không có session |
| Phím Play gửi riêng cho app | đã gửi, không phát | bị chặn (receiver yêu cầu quyền riêng) |
| Gọi qua MediaBrowserService | kết nối được, danh sách rỗng, `play()` → state lỗi | từ chối kết nối |
| `MEDIA_PLAY_FROM_SEARCH` | chỉ mở trang chủ | chưa thử |
| Mở app | trang chủ, không phát lại | tự phát lại bài cũ, từ đầu bài |
| Link tìm kiếm `youtube.com/results?search_query=` | mở kết quả, phải chạm chọn video | — |

→ Không có cách phát tiếp chạy ngầm cho cả hai. Khả thi: nhớ bài và vị trí, mở app (YouTube: trang kết quả tìm kiếm), khi session đúng tên bài xuất hiện thì tua tới vị trí đã nhớ.
Zing bị `force-stop` sẽ tự khởi động lại và có thể tự phát: khi test nên pause, đừng force-stop.

## 2026-12-16 — "Nghe tiếp" sau khi nổ máy
- DriveBeat nhớ bài cuối của app ngoài (tên, nghệ sĩ, app). Lần chạy sau, khi mạng ổn định 8 giây, hiện chấm trên nút nổi và nút "Nghe tiếp: <bài>" ở mini player và Player. Không cần nhớ vị trí (user chốt: phát lại từ đầu cũng được).
- Bấm: YouTube mở kết quả tìm kiếm theo tên (chạm thêm một lần để chọn), Zing mở lên và tự phát. Bài đã liên kết file thì phát file ngay, không chờ mạng.
- Không bao giờ tự mở app. Lời mời ẩn sau 5 phút, hoặc khi có app nhạc khác xuất hiện. Chế độ Chỉ offline không hiện.
- Không tích hợp Kiki: Kiki bỏ qua câu lệnh bằng chữ (`WEB_SEARCH`), chỉ bật được micro (`VOICE_ASSIST`), mà user đã có nút Kiki trên vô lăng. Bài mở bằng Kiki vẫn được hiển thị và điều khiển như mọi app ngoài.

## 2026-12-17 — Phase 7: đồng bộ nhạc từ Google Drive (user chốt)
- Nguồn online của Phase 7 là thư mục Google Drive của user, đồng bộ một chiều về box. User chọn tự tích hợp thay vì app đồng bộ bên thứ ba (FolderSync/Autosync): tránh phụ thuộc app ngoài và thêm tiến trình nền.
- App Drive chính thức trên Android không dùng được: file offline nằm trong vùng riêng của nó, app khác không đọc được.
- Đăng nhập bằng service account (`drive.readonly`), JWT ký bằng `java.security`; HTTP bằng `HttpURLConnection` + `org.json`. Không thêm dependency, chỉ thêm quyền `INTERNET`.
- Khóa nằm trong `no_backup/`; nhạc trong `files/drive/` (loại khỏi bản sao lưu), tên file là id Drive. Room 2 → 3 thêm bảng `drive_file`.
- Chi tiết và các bước: `docs/PHASE7-DRIVE-SYNC.md`.

## 2026-12-18 — Phase 7b: nhạc Drive trong Thư viện
- Tag (tên bài, ca sĩ, album, thời lượng) đọc một lần ngay sau khi tải và lưu trong `drive_file`; quét Thư viện chỉ đọc cơ sở dữ liệu, không mở lại file.
- Mỗi thư mục con có nhạc là một playlist, xếp theo tên file và so số theo giá trị; thư mục lồng nhau tên "Cha / Con". Nhạc ở thư mục gốc chỉ có trong tab Bài hát.
- Playlist từ Drive chỉ đọc trong app (không xóa, không thêm/bỏ bài): sửa trên máy tính. Có icon đám mây và dòng "Từ Google Drive".
- Bài đã có trong Thư viện từ nguồn khác (cùng tên file và dung lượng) không thêm lần nữa; playlist dùng luôn bản đó, giữ yêu thích.
- Room 3 sửa thẳng (chưa từng cài lên box): thêm cột tag vào `drive_file`, cột `driveFolderId` cho `playlist`.

## 2026-12-18 — Phase 7c: màn hình Drive và tự đồng bộ
- Kết nối, chọn thư mục, tiến độ và tự đồng bộ nằm chung trong tab Tải xuống (thay mock cũ) thay vì tách sang Cài đặt: một chỗ duy nhất cho mọi thứ về Drive. Model mock `Download`/`DownloadStatus` đã bỏ.
- Tự đồng bộ chạy trong tiến trình app (khởi động cùng `AppContainer`), không thêm service hay WorkManager. Mặc định "Mọi mạng" vì hotspot điện thoại hay được báo là không giới hạn; lần nào cần tải trên 500 MB thì dừng chờ user bấm "Tải ngay".
- Quy tắc tự chạy là hàm thuần `shouldAutoSync` có unit test.

## Dữ liệu thiết bị đã đo (2026-12-15)
- Box báo cáo: Doro DSB-0230 / S10A, `trinket` (SM6125), Android 13 / API 33, build user/test-keys 2023-12-30.
- Màn hình 800×480 @178 dpi, **30 fps**. RAM 3.7 GB, MemAvailable ~1.3 GB.
- `dumpsys media_session`: YouTube ReVanced actions=8615 (không có SKIP_TO_PREVIOUS); Zing MP3 actions=823 (đủ prev/next/seek, custom action Favorite).
- Firmware đã cho phép NotificationListener (carlauncher, Kiki, ...) và SYSTEM_ALERT_WINDOW cho app bên thứ ba.
