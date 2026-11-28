# GameTranslate VI — thử nghiệm dịch Anh → Việt khi chơi game

Ứng dụng Android hiển thị bản dịch tiếng Việt phía trên dòng chữ tiếng Anh trong game.
Không sửa APK của game và không cần root.

**Tác giả/phụ trách sản phẩm:** `phuongdv` — **Liên hệ:** `0855550200`.

## Tính năng bản thử nghiệm

- Chụp nội dung màn hình qua MediaProjection sau khi người dùng chấp thuận.
- Nhận dạng chữ Latin bằng ML Kit Text Recognition (mô hình OCR đóng gói trong app).
- Dịch **English → Vietnamese** trên thiết bị bằng ML Kit Translation. Lần dùng đầu tiên cần mạng để tải gói ngôn ngữ; các lần sau hoạt động offline với mô hình đã tải.
- Phủ từng dòng dịch ở đúng vùng chữ nhận dạng (nền tối, chữ trắng, không nhận thao tác chạm).
- Quét khoảng 2 giây/lượt và cache những câu đã dịch để không dịch lặp.
- Hiện thông báo dịch đang chạy, có nút **Dừng**; không thu thập hoặc tải ảnh màn hình lên server riêng.

## Quyền truy cập và giới hạn

- Cần quyền "Hiển thị trên ứng dụng khác" (SYSTEM_ALERT_WINDOW) và xác nhận chụp màn hình cho **mỗi phiên**.
- Android 8.0+ (minSdk 26), nên dùng Android 10+; chưa thử trên thiết bị thật.
- Game dùng FLAG_SECURE hoặc chặn overlay có thể khiến OCR/overlay không hoạt động.
- Độ trễ phụ thuộc điện thoại, thường ít nhất một chu kỳ quét + OCR + dịch, không phải dịch tức thời từng khung hình.
- Bản này chỉ nhận chữ **tiếng Anh dạng Latin**; game có font cách điệu hoặc chữ rất nhỏ sẽ giảm chất lượng.
- Khi điện thoại xoay ngang/dọc, app cố gắng resize luồng chụp; cần kiểm tra trên thiết bị thật.
- ML Kit Translation English → Vietnamese dùng bản dịch trên máy, không gọi API dịch trả phí.
- Dòng chữ phủ có thể đè lên phần nút/tương tác của game; overlay được đặt không nhận chạm.

## Build ra APK trên Windows bằng một file `.cmd`

1. Cài Android Studio và Android SDK Platform 35 trong SDK Manager. Máy cần JDK 17 trở lên.
2. Nhấn đúp **`build-apk.cmd`** ngay trong thư mục này.
3. Script tìm JDK và Android SDK; tự tải Gradle **8.9** chính thức nếu chưa có bản đã tải, kiểm SHA-256 và chạy Gradle build debug. Lần đầu cần Internet để tải Gradle và thư viện ML Kit.
4. Khi build thành công, APK nằm tại **`dist/GameTranslateVI-debug.apk`**. Không dùng APK debug để phát hành lên Play Store.

Script không tự bỏ qua lỗi build và không in thông báo thành công nếu Gradle thất bại.

## Build bằng Android Studio / Gradle (cách thay thế)

Mở thư mục `android-game-translate` bằng Android Studio có Android SDK 35, Java 17 và Gradle 8.9; để IDE đồng bộ Gradle (AGP 8.7.3). Chọn `Build > Build APK(s)` hoặc chạy:

```sh
gradle --no-daemon assembleDebug
```

APK debug sẽ ở `app/build/outputs/apk/debug/app-debug.apk` sau khi **build thành công**. Dự án này chưa được biên dịch hoặc chạy trên thiết bị trong môi trường tạo tệp.

## Cách dùng

1. Cài APK và mở **GameTranslate VI**.
2. Chọn **Cho phép hiển thị trên ứng dụng khác**, sau đó quay về app.
3. Bấm **Bắt đầu dịch** rồi cấp quyền **Chia sẻ toàn bộ màn hình**.
4. Chờ tải model dịch lần đầu (kết nối Wi-Fi), sau đó mở game.
5. Muốn dừng: kéo thanh thông báo và chọn **Dừng dịch**, hoặc quay về app và bấm **Dừng**.

## Thiết bị ưu tiên: Samsung Galaxy A04s (SM-A047)

- Galaxy A04s dùng Exynos 850 và màn hình HD+ 720 × 1600. Dự án đặt `minSdk 26`, không giới hạn ABI, nên có thể tạo APK debug để cài thử trên A04s đang chạy Android 12/13/14. **Chưa xác nhận chạy thực tế trên A04s**.
- Trên điện thoại: vào **Cài đặt → Ứng dụng → GameTranslate VI**, cấp quyền **Xuất hiện trên cùng** (hoặc mục **Truy cập đặc biệt → Xuất hiện trên cùng**). Khi bấm Bắt đầu, chọn chia sẻ **toàn màn hình** nếu điện thoại hỏi.
- Nếu hệ thống dừng app khi chuyển sang game, kiểm tra cài đặt Pin của GameTranslate VI và cho phép chạy nền. Việc này có thể tăng hao pin.
- Chu kỳ quét mặc định ~1,9 giây **cộng** thời gian OCR/dịch. Với chip Exynos 850, cần đo độ giật game, RAM và nhiệt độ; có thể tăng `SCAN_INTERVAL_MS` trong `GameTranslateService.java` để giảm tải.
- `.cmd` chạy trên **Windows có Android Studio/SDK**, không chạy trực tiếp trên A04s. Sau khi build, chuyển file `dist/GameTranslateVI-debug.apk` sang điện thoại rồi cài.

## Quyền riêng tư

Ảnh màn hình được xử lý trong bộ nhớ thiết bị để OCR. Ứng dụng không lưu ảnh và không có chức năng upload ảnh. Mô hình dịch do ML Kit tải từ dịch vụ Google lần đầu; xem điều khoản ML Kit khi phân phối sản phẩm.

## Lộ trình cần kiểm thử trước khi phát hành

- Xác nhận overlay không chặn thao tác chạm trên Android 12–16.
- Test quyền MediaProjection, chuyển app, xoay màn hình, kết thúc phiên, thu hồi quyền.
- Test font game, co giãn bounding box, định dạng màn hình 16:9/20:9.
- Đo CPU, RAM, pin, độ trễ OCR/translate; tùy chỉnh chu kỳ quét và giới hạn số dòng dịch.

