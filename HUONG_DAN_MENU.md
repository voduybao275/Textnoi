# Thêm menu hamburger — Text Nổi

## Đã thêm gì
- Nút hamburger ☰ ở góc trên bên phải, ngay cạnh tiêu đề "Text Nổi".
- Bấm 1 lần mở menu, bấm lại (hoặc bấm nút Back) đóng menu. Khi menu mở, icon đổi thành ✕. Chọn mục nào menu vẫn còn mở.
- Menu hiện ra ngay dưới header, là 1 thẻ trắng nổi lên trên nội dung.
- Menu là phần chung, có giống hệt ở cả màn hình chính và màn hình Từ vựng.

## Danh sách menu (11 mục)
1. ⌂ Trang chủ — quay về màn hình chính (đang ở màn hình chính thì ở nguyên đó)
2. ＋ Thêm nội dung mới — thêm 1 nội dung mới và chọn nó để sửa
3. Từ vựng — mở màn hình Từ vựng Nhật — Việt riêng: danh sách từ + cách đọc + nghĩa, tìm kiếm (theo từ, cách đọc hoặc nghĩa), thêm/xoá, bấm Hiện nổi để hiện từ đó lên màn hình (từ đang hiện nổi thì nút thành Tắt nổi để tắt); đồng bộ bảng vocabulary riêng trong D1 textnoi (nút Tải về / Lưu lên trong màn hình Từ vựng). 10 từ Nhật mẫu đã có sẵn trên máy chủ. Màn hình chính cũng có mục Từ vựng chung hiện 5 từ mới nhất (nội dung tự cập nhật khi quay lại màn hình chính); bấm vào 1 từ để hiện nổi từ đó, bấm Xem tất cả để mở màn hình Từ vựng.
4. ▤ Danh mục — mở màn hình Danh mục: danh sách Bài 1–Bài 25, bấm vào 1 bài sẽ mở màn hình Từ vựng của bài đó.
5. ⬇ Tải về từ máy chủ — gọi `pullFromServer()` có sẵn
6. ⬆ Lưu lên máy chủ — gọi `pushToServer()` có sẵn
7. Chạy chữ liên tục: Bật / Tắt — đảo trạng thái checkbox marquee
8. Đặt lại mặc định — cỡ chữ 30, độ đậm nền 72%, tốc độ 8, marquee tắt, chữ trắng trên nền đen
9. Hướng dẫn sử dụng — mở hộp thoại AlertDialog
10. Giới thiệu Text Nổi — mở hộp thoại AlertDialog (Text Nổi 1.1)
11. ⇪ Cập nhật ứng dụng — kiểm tra thủ công có bản mới trên GitHub không; nếu có thì hiện hộp thoại và tải APK về để cài đặt.

## Cập nhật ứng dụng (mới ở 1.1)

- Mở app là tự kiểm tra: app đọc file `version.json` ở thư mục gốc repo GitHub (`raw.githubusercontent.com/voduybao275/Textnoi/main/version.json`), so sánh `versionCode` với bản đang cài. Có bản mới hơn thì hiện hộp thoại "Có phiên bản mới X.Y" kèm nội dung thay đổi, bấm "Cập nhật" để tải APK về và cài đặt, bấm "Để sau" thì tạm không nhắc lại bản đó trong 1 ngày.
- Lần đầu cài app không qua CH Play, Android sẽ hỏi bật quyền "Cho phép cài đặt ứng dụng không xác định" cho Text Nổi — bật lên rồi quay lại app, app tự tải tiếp.
- Kiểm tra thủ công: menu → "⇪ Cập nhật ứng dụng" (có ở cả 3 màn hình). Nếu đã là bản mới nhất thì báo "Đã là bản mới nhất".
- An toàn: sau khi tải xong, app kiểm tra `versionCode` của file APK tải về — chỉ cài khi đúng là bản mới hơn; nếu APK trên GitHub chưa phải bản mới (quên tải APK mới lên) thì báo "File trên GitHub chưa phải bản mới" và xoá file tải về.

### Phát hành bản mới (quy trình)
1. Tăng `versionCode` (+1) và `versionName` trong `app/build.gradle`.
2. Build lại: chạy `tools/build-apk.bat`, file APK mới ra ở `TextNoi.apk` tại thư mục gốc.
3. Tải APK mới lên thư mục gốc repo GitHub (ghi đè file `TextNoi.apk` cũ).
4. Sửa file `version.json` trên GitHub cho khớp: `versionCode`, `versionName` mới và `changelog` (nội dung thay đổi).
5. Xong: điện thoại nào đang chạy bản cũ, mở app lên sẽ tự báo cập nhật.

## File đã sửa / thêm
- `app/src/main/res/layout/activity_main.xml` — thêm `btn_menu` + `menu_panel` (mặc định `visibility="gone"`)
- `app/src/main/java/com/textnoi/app/MainActivity.java` — thêm `toggleMenu()`, `closeMenu()`, `resetDefaults()`, `showHelp()`, `showAbout()`, xử lý Back để đóng menu trước
- `app/src/main/res/values/strings.xml` — thêm các chuỗi `menu_*`
- `app/src/main/res/drawable/ic_menu.xml` — **file mới**, icon 3 gạch ngang, màu #1B1630
- `app/src/main/java/com/textnoi/app/CategoryActivity.java` — **file mới**, màn hình Danh mục (Bài 1–Bài 25)
- `app/src/main/res/layout/activity_category.xml` — **file mới**, layout màn hình Danh mục
- `AndroidManifest.xml` — đăng ký thêm `CategoryActivity`
- `app/src/main/java/com/textnoi/app/UpdateChecker.java` — **file mới**, kiểm tra `version.json` trên GitHub, tải APK bằng DownloadManager, cài đặt bản mới (bản 1.1)
- `version.json` — **file mới** ở thư mục gốc repo GitHub: `versionCode`, `versionName`, `apkUrl`, `changelog` (bản 1.1)
- `app/build.gradle` — `versionCode` 1 → 2, `versionName` "1.0" → "1.1"

## Cài đặt vào dự án trên Drive
1. Chép `activity_main.xml` đè lên `Python/textnoiandroid/app/src/main/res/layout/activity_main.xml`
2. Chép `MainActivity.java` đè lên `Python/textnoiandroid/app/src/main/java/com/textnoi/app/MainActivity.java`
3. Chép `strings.xml` đè lên `Python/textnoiandroid/app/src/main/res/values/strings.xml`
4. Chép `ic_menu.xml` vào `Python/textnoiandroid/app/src/main/res/drawable/ic_menu.xml`
5. Build lại: chạy `tools/build-apk.bat` (hoặc `gradlew.bat assembleDebug`), file APK mới ra ở `TextNoi.apk` tại thư mục gốc.

## Kiểm tra đã làm
- Cả 3 file XML đều parse được (XML well-formed).
- Các id trong layout (`btn_menu`, `menu_panel`, `menu_home`, `menu_add`, `menu_pull`, `menu_push`, `menu_marquee`, `menu_reset`, `menu_help`, `menu_about`) đều có code `findViewById` tương ứng trong MainActivity.java.
- Chưa build APK thật trên máy này — cần build trên máy Windows của bạn bằng `build-apk.bat`.

## Menu chung

Menu hamburger là phần chung, có giống hệt ở cả màn hình chính và màn hình Từ vựng. Chọn mục nào menu vẫn còn mở — chỉ đóng khi bấm lại nút ☰ hoặc bấm Back. Ở màn hình Từ vựng, chọn mục của màn hình chính (thêm nội dung, tải về/lưu lên, chạy chữ, đặt lại, hướng dẫn, giới thiệu) sẽ quay về màn hình chính và thực hiện mục đó, menu vẫn còn mở ở bên đó; chọn Từ vựng khi đang ở màn hình Từ vựng thì ở nguyên đó. Mở Từ vựng từ menu thì menu vẫn còn mở sẵn ở màn hình Từ vựng.
## Từ vựng theo bài

Bấm vào 1 bài trong màn hình Danh mục sẽ mở màn hình Từ vựng của bài đó (tiêu đề đổi thành "Bài X"): danh sách từ + cách đọc + nghĩa riêng của bài, thêm/xoá, bấm Hiện nổi, tìm kiếm — giống hệt màn hình Từ vựng chung. Nút Tải về / Lưu lên trong màn hình bài chỉ đồng bộ từ của bài đó; 10 từ chung vẫn ở màn hình Từ vựng chính (không gán bài nào). Máy chủ: bảng vocabulary có thêm cột lesson (0 = chung, 1–25 = theo bài), API /vocab nhận thêm ?lesson=N.
