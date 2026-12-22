# DriveBeat — Roadmap

Trạng thái: ⬜ chưa bắt đầu · 🟡 đang làm · ✅ xong (đã verify trên box) · ⛔ bị chặn

| Phase | Nội dung | Tiêu chí chấp nhận (trên box) | Trạng thái |
|---|---|---|---|
| 0a | Nền móng: Git, Java 17, landscape, bỏ template, CLAUDE.md, tools/*.ps1 | build + install + launch OK; commit đầu tiên | ✅ |
| 0b | PoC "Probe": overlay, external sessions, audio focus, boot receiver, connectivity | Báo cáo PoC có số liệu thật | 🟡 bàn làm việc xong, chờ test trong xe — `docs/poc/PHASE0B-REPORT.md` |
| 1 | UI shell: theme, NavigationRail, Full Player 40/60, các tab với mock data | Không clip tại 800×480 | ✅ đã áp dụng thiết kế Stitch — ảnh `docs/screens/phase1b-*.png` |
| 2 | Local playback: import MediaStore + SAF, Room, ExoPlayer, queue/seek/shuffle/repeat, playlist, favorite, search | Phát MP3/AAC/FLAC khi tắt Wi-Fi | ✅ trên box (2026-12-15); chưa nghe thử trong xe |
| 3 | Background: PlaybackService FGS, notification, audio focus, snapshot định kỳ, restore sau reboot | Sống sót 30 phút ở nền; restore đúng vị trí | ✅ trên box (2026-12-15): phát nền 49 phút liên tục, restore đúng sau kill và reboot; chưa test trong xe |
| 4 | Overlay: bubble kéo thả, mini player, auto-collapse, bật/tắt, xử lý thiếu quyền | Không che bản đồ; từ chối quyền không crash | ✅ trên box (2026-12-15), thêm chọn cỡ nút nổi; chưa test trong xe |
| 5 | External: Notification Access, điều khiển YouTube ReVanced & Zing, Save Track | Nút chỉ bật khi session hỗ trợ | ✅ trên box với YouTube ReVanced và Zing MP3 (2026-12-16); chưa test trong xe |
| 6 | Smart mode, ConnectivityMonitor, offline fallback | Unit test bảng Smart playback + test rút mạng thật | ✅ trên box, gồm cả tắt/bật Wi-Fi giữa bài (2026-12-16); chưa test trong xe |
| 7 | Đồng bộ nhạc của user từ Google Drive về box | File chỉ offline-ready khi decode được; chi tiết ở `docs/PHASE7-DRIVE-SYNC.md` | 🟡 7a–7c xong code (2026-12-18), nạp key qua `deploy.ps1` (2026-12-21); chạy với Drive thật trên máy ảo 800×480 bản release (2026-12-21): tải 30 bài, cài đè thì tải tiếp. Trên box (2026-12-22): tải 812 MB, tắt Wi-Fi và giết app giữa lúc tải đều tải tiếp được, phát offline OK. Còn: rút điện thật trong xe, thử đổi tên / chuyển / xóa trên Drive. Không tải từ YouTube/Zing |
| 8 | Hardening: reboot/autostart, CarPlay transition, perf, test trong xe | Checklist trong xe hoàn tất | 🟡 phần trên bàn xong (2026-12-16); chờ user chạy `docs/device-tests/in-car-checklist.md` |

MVP = Phase 0–4 + routing offline cơ bản.

## PoC cần làm (Phase 0b)
| PoC | Câu hỏi | Phase |
|---|---|---|
| P1 Overlay + service | Hiển thị trên carlauncher/Waze? Service sống bao lâu? Compose overlay mượt @30fps? | 4 |
| P2 External sessions | Metadata/artwork/actions thực tế của YouTube ReVanced, YT Music ReVanced, Zing, Spotify | 5 |
| P3 Audio output & focus | Đường ra loa xe; ducking với Waze/Vietmap | 3, 6 |
| P4 Media buttons | Phím vô lăng có tới session DriveBeat? | 3 |
| P5 Boot & power-cut | BOOT_COMPLETED; dữ liệu còn khi cắt điện | 3, 8 |
| P6 Storage import | MediaStore index USB/SD? SAF URI sống qua reboot? | 2 |
| P7 Connectivity | VALIDATED với hotspot điện thoại | 6 |
| P8 Compose perf | Cold start, jank Library 1.000+ bài | 1–2 |

## Câu hỏi mở (cần user chốt)
1. ~~Nguồn online hợp lệ cho Phase 7~~ → thư mục Google Drive của user (2026-12-17).
2. Nút Play khi có cả external session tạm dừng và queue local: ưu tiên nguồn nào?
3. Ngôn ngữ UI (đề xuất vi + en).
4. Accent color (lime/cyan), package ID cuối, icon.
5. Autoplay / tự mở app sau boot.
6. Quota download; chiến lược match Saved Track ↔ file local.
7. Keystore release & phân phối sideload.
8. Log/crash offline (đề xuất file log xoay vòng nội bộ).
9. Chỉ dark theme ở MVP?
10. Vị trí nhạc import mặc định (bộ nhớ trong / USB / thẻ nhớ).
