# Phase 7 — Đồng bộ nhạc từ Google Drive

Trạng thái: user duyệt 2026-12-17. 7a, 7b, 7c có code và unit test; đã chạy với Drive thật trên máy ảo `DriveBeat_Box` (800×480, bản release, 2026-12-21). Trên box (bản release, 2026-12-22): 7d xong phần trên bàn, xem dòng 7d; còn rút điện thật trong xe và thử đổi tên / chuyển / xóa (7b).

## Mục tiêu
User sắp xếp nhạc trong một thư mục trên máy tính, Drive for Desktop đẩy lên Google Drive, DriveBeat tự tải về khi có mạng và phát offline. Không cần app thứ ba trên box.
Đồng bộ một chiều, Drive → box. DriveBeat chỉ có quyền đọc nên không thể làm hỏng nhạc gốc.

## Thư mục trên máy tính
```text
DriveBeat/
  Nhạc trẻ/        → playlist "Nhạc trẻ"
    01 - Bài A.mp3
    02 - Bài B.mp3
  Bolero/          → playlist "Bolero"
  Bài lẻ.mp3       → chỉ có trong Thư viện
```
- Thứ tự trong playlist theo tên file, so số theo giá trị (2 đứng trước 10).
- Thư mục lồng sâu hơn: playlist tên "Cha / Con".
- Chỉ lấy file âm thanh; bỏ qua shortcut và mọi file khác.

## Quyết định kỹ thuật
| Việc | Cách làm | Lý do |
|---|---|---|
| Đăng nhập | Service account, scope `drive.readonly`; JWT ký bằng `java.security` | Thư mục vẫn riêng tư, không hết hạn đăng nhập, không cần Google Play services |
| Khóa JSON | Chọn file một lần trong Cài đặt, chép vào `noBackupFilesDir` | Không nằm trong APK, Git, log hay bản sao lưu Android |
| Chọn thư mục | App liệt kê các thư mục đã chia sẻ cho service account | Không phải gõ ID trên màn hình xe |
| Mạng | `HttpURLConnection` + `org.json`, thêm quyền `INTERNET` | Không thêm dependency |
| Nơi lưu | Thư mục riêng của app, tên file là `<driveFileId>.<đuôi>` | Đổi tên hay chuyển thư mục trên máy tính không phải tải lại, không mất yêu thích |
| Cơ sở dữ liệu | Bảng `drive_file`, thêm `TrackOrigin.DRIVE`, cột `driveFolderId` cho playlist; Room 2 → 3 | Giữ nguyên dữ liệu hiện có |
| Chạy nền | Coroutine trong tiến trình app, khởi động khi mạng ổn định | Nút nổi đã giữ tiến trình sống; không thêm service hay WorkManager. Nếu tắt nút nổi và không phát nhạc thì chỉ chắc chắn đồng bộ khi app đang mở |

Phần so sánh danh sách (tải / cập nhật / xóa / bỏ qua) là hàm thuần có unit test.

## Quy tắc an toàn
- Tải từng file một vào `.part`, đúng MD5 và đọc được như file âm thanh thì mới đổi tên và đưa vào thư viện.
- Mất điện hoặc mất mạng: lần sau tải tiếp từ phần dở bằng HTTP `Range`.
- Chỉ xóa file do đồng bộ tải về, và chỉ khi đã đọc trọn danh sách. Nếu Drive đột nhiên trả về thư mục rỗng thì không xóa, hiện thông báo.
- Không xóa bài đang phát; để lần đồng bộ sau.
- Luôn chừa 1 GB trống; không đủ chỗ thì dừng và báo.
- Đồng hồ box có thể sai lúc mới nổ máy làm JWT bị từ chối: lấy giờ từ header `Date` của máy chủ rồi thử lại một lần.
- Không ngắt nhạc đang phát. Không log khóa, token hay tên thư mục.

## Data di động
- Tự đồng bộ: Tắt / Chỉ mạng không giới hạn / Mọi mạng (mặc định). Hotspot điện thoại có thể được Android báo là Wi-Fi không giới hạn, nên không chỉ dựa vào phân loại này.
- Lần đồng bộ cần tải trên 500 MB thì chờ user bấm xác nhận.

## Giao diện
- **Tải xuống** (gom mọi thứ về Drive vào một chỗ, thay cho kế hoạch đặt phần kết nối trong Cài đặt):
  - Chưa kết nối: giới thiệu và nút "Chọn file khóa".
  - Có khóa: hiện email service account cần chia sẻ, danh sách thư mục được chia sẻ, nút Tải lại.
  - Đã kết nối: thẻ đồng bộ (trạng thái có chữ + icon, tiến độ, lần cuối, lỗi, "Đồng bộ ngay"/"Dừng", "Tải ngay" khi cần xác nhận, dung lượng trống), thẻ tự đồng bộ (Tắt / Mạng không giới hạn / Mọi mạng), thẻ kết nối (Đổi thư mục, Ngắt kết nối: giữ hoặc xóa nhạc đã tải).
- **Thư viện**: playlist từ Drive có icon đám mây và dòng "Từ Google Drive", không sửa trên box vì lần đồng bộ sau sẽ ghi đè.
- Tự đồng bộ: khi mạng ổn định 10 giây, sau đó 5 phút xét lại một lần; chạy khi lần trước đã cách 30 phút (hoặc đồng hồ box bị lùi). Lần cuối được lưu qua khởi động lại.

## Các bước (dừng sau mỗi bước để user review)
| Bước | Nội dung | Tiêu chí chấp nhận |
|---|---|---|
| 7a | Kết nối, đọc danh sách, tải và kiểm tra file | Tải đúng MD5 từ thư mục thật; unit test phần so sánh và JWT — code `data/drive/`, thử bằng `tools/drive-probe.ps1` (bản debug) |
| 7b | Thư viện và playlist theo thư mục | Thêm, đổi tên, chuyển, xóa trên máy tính đều phản ánh đúng; migration giữ dữ liệu cũ — code xong 2026-12-18; máy ảo: bài và playlist từ Drive hiện trong thư viện. Chưa thử đổi tên / chuyển / xóa, chưa thử trên box |
| 7c | Giao diện và tự đồng bộ | Vừa màn hình 800×480; tự chạy khi có mạng — code xong 2026-12-18; máy ảo: vừa 800×480, tự đồng bộ ngay sau khi nạp key, cài đè giữa chừng thì tải tiếp. Chưa xem trên box |
| 7d | Thử trên box, bản release | Rút điện giữa lúc tải, tắt mạng giữa chừng, phát khi tắt Wi-Fi, RAM và độ mượt khi vừa tải vừa phát — box 2026-12-22: nâng cấp từ bản 12-16 giữ nhạc cũ; 80 bài / 812 MB qua Wi-Fi nhà (~4,5 phút, PSS ~64 MB, CPU 3–4 %), có hỏi xác nhận khi trên 500 MB; đồng bộ lại tải 0. Tắt Wi-Fi giữa chừng: báo đúng, có mạng lại là tải tiếp ngay (sửa: trước đó đợi 30 phút). Giết tiến trình giữa lúc tải (thay cho mất điện): mở lại hiện "Sẽ tải tiếp" và tải tiếp sau ~15 s, đủ 80 bài (sửa: trước đó đợi 30 phút). Phát nhạc Drive khi tắt Wi-Fi OK. Độ mượt màn Đang phát như nhau khi có và không có tải. **Còn:** rút điện thật trong xe |

## Chưa biết
- Dung lượng trống của box (chưa kết nối khi viết kế hoạch).
- Tổng dung lượng nhạc của user và tốc độ tải thực tế trong xe.

## User cần chuẩn bị (một lần, trên máy tính)
Dùng tài khoản Google cá nhân: tài khoản công ty có thể chặn tạo khóa hoặc chia sẻ ra ngoài.
1. Vào console.cloud.google.com, tạo project, bật **Google Drive API**.
2. IAM & Admin → Service Accounts → tạo mới, không cần gán vai trò nào.
3. Mở service account → Keys → Add key → JSON. Giữ file này **ngoài** thư mục dự án và ngoài thư mục nhạc.
4. Trên Google Drive, chia sẻ thư mục `DriveBeat` cho email của service account, quyền **Viewer**.

Nếu khóa bị lộ: xóa khóa trong mục Keys, hoặc bỏ chia sẻ thư mục.

## Thử trên box
Cách nhanh nhất (bản release hoặc debug): khai báo một lần trong `local.properties` (không commit):
```properties
drivebeat.driveKey=C\:\\đường\\dẫn\\file-khóa.json
drivebeat.driveFolder=<id hoặc link thư mục>
```
rồi chạy `.\tools\deploy.ps1`. Sau khi cài, key được gửi thẳng vào bộ nhớ riêng của app qua adb (không qua APK, không qua /sdcard) và đồng bộ bắt đầu ngay; terminal in `Drive: ok ...` hoặc `Drive: error: ...`. Có thể dùng `-DriveKey` / `-DriveFolder` hoặc biến môi trường `DRIVEBEAT_DRIVE_KEY` / `DRIVEBEAT_DRIVE_FOLDER` thay cho `local.properties`; `-NoDrive` để bỏ qua.

Bằng màn hình:
```powershell
.\tools\deploy.ps1
adb push <file khóa> /sdcard/Download/drivebeat-key.json
```
Mở tab Tải xuống → Chọn file khóa → chọn thư mục. Xong thì xóa bản sao: `adb shell rm /sdcard/Download/drivebeat-key.json`.

Bằng script (chỉ bản debug), kết quả hiện trong terminal; tên thư mục và tên file chỉ được log ở bản debug:
```powershell
.\tools\deploy.ps1 -DebugBuild
.\tools\drive-probe.ps1 -Key <đường dẫn file khóa, ngoài repo>
.\tools\drive-probe.ps1 folders
.\tools\drive-probe.ps1 use -Id <id thư mục>
.\tools\drive-probe.ps1 sync      # chạy lại: không tải gì thêm
.\tools\drive-probe.ps1 status
```
Sau `sync`, mở tab Thư viện: bài và playlist từ Drive hiện ra (icon đám mây, dòng "Từ Google Drive").
Cần thử: đổi tên / chuyển / xóa một bài trên máy tính rồi `sync`; tắt Wi-Fi giữa lúc tải rồi `sync` lại (tải tiếp phần dở); `reset` xóa khóa và toàn bộ nhạc đã tải.
