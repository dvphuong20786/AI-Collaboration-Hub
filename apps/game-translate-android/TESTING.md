# Kiểm thử GameTranslate VI — ưu tiên Samsung Galaxy A04s

Tài liệu này mô tả các bước **phải kiểm chứng trên máy thật**. Chưa mục nào được
đánh dấu đạt khi chỉ mới đọc mã nguồn hoặc kiểm tra cú pháp.

## 1. Windows — tạo APK

- [ ] Máy có JDK 17–22, Android SDK Platform 35 và SDK Build-Tools: nhấn đúp
  `build-apk.cmd`, xác nhận Gradle trả mã 0 và xuất
  `dist/GameTranslateVI-debug.apk`.
- [ ] Khi `JAVA_HOME` trỏ JDK không tương thích nhưng Android Studio có JDK 17/21,
  script chọn được JDK thay thế.
- [ ] Khi thiếu SDK, script báo lỗi và không báo build thành công.
- [ ] Máy tải Gradle lần đầu: xác minh SHA-256; lần sau dùng bản đã tải.
- [ ] Tắt mạng sau khi đã có Gradle và dependency cache: xác nhận trường hợp
  offline được xử lý đúng, không báo thành công giả.

## 2. Samsung A04s — quyền và vòng đời

- [ ] Cài APK debug, mở app, cấp quyền Xuất hiện trên cùng.
- [ ] Bấm Bắt đầu, đồng ý chụp toàn màn hình; Android 14+ chỉ chọn màn hình
  mặc định nếu One UI hỗ trợ tùy chọn API.
- [ ] Chế độ **Phụ đề nổi** được chọn mặc định khi cài mới. Vào game, thấy bản dịch trong khung nhỏ; kéo tiêu đề để tránh che chữ gốc.
- [ ] Chế độ **Đúng vị trí**: bản dịch đè ngay góc trên-trái của chữ tiếng Anh, không tự đẩy nhãn để tránh chồng lấn, có nút nổi **⟳ Dịch**; chạm nút hoặc **Làm mới** trong thông báo mới quét lại.
- [ ] Đổi chế độ trong app rồi **Dừng → Bắt đầu**: service dùng đúng chế độ đã chọn; cài lại bản cập nhật không làm mất lựa chọn.
- [ ] Thử chạm/liên tục kéo, vuốt và bấm nút game **ngay dưới chữ dịch**:
  không bị lớp phủ chặn.
- [ ] Xoay ngang/dọc nhiều lần; OCR không bị lệch vùng chữ, không crash.
- [ ] Bấm Dừng từ thông báo, sau đó khởi động lại phiên chụp mới.
- [ ] Tắt quyền chụp màn hình từ hệ thống; service dừng và gỡ overlay.
- [ ] Từ chối quyền thông báo; vẫn có thể quay lại app để dừng dịch.
- [ ] Tắt Wi-Fi khi chưa có mô hình dịch; hiển thị lỗi hoặc chờ rõ ràng,
  không giả vờ đã dịch. Khi mô hình đã tải, thử dịch offline.

## 3. Hiệu năng, lỗi và hồi quy

- [ ] Với game nhiều chữ tiếng Anh, đo thời gian từ khi đổi hội thoại đến lúc
  xuất hiện bản dịch; thử ít nhất 20 lượt liên tiếp.
- [ ] Để game chạy 10–15 phút: theo dõi CPU, RAM, pin, nhiệt độ, FPS.
- [ ] **Phụ đề nổi 5 phút trên A04s:** lớp phủ không biến mất mỗi 1,8 giây (không gọi `View.INVISIBLE`), OCR không tự nhận/dịch lại chữ trong khung phụ đề.
- [ ] Kéo khung phụ đề từ góc này sang góc khác khi game đang chạy; OCR bỏ vùng mới, không dịch lại chính chữ Việt trong khung. Thử xoay ngang/dọc và kéo sát cạnh màn hình.
- [ ] Chạm các nút game ngoài khung phụ đề vẫn được; chạm bên trong khung để kéo không vô tình điều khiển game.
- [ ] Khi khung dịch che chữ tiếng Anh, thử kéo khung đi: OCR nhận lại được chữ ở vùng vừa được giải phóng.
- [ ] **Đúng vị trí:** để yên 15 giây sau lần quét không có đợt nhấp nháy tự động; bấm **⟳ Dịch** 3 lần nhanh không crash và tiếp tục làm mới sau khi lần trước kết thúc.
- [ ] Với màn hình game đứng yên ít nhất 30 giây: nhãn ở chế độ đúng vị trí không bị xóa/tạo lại do OCR lệch vài pixel; quay video để đo nháy chỉ lúc làm mới (khoảng 50 ms).
- [ ] OCR không nhận ra chữ ở đúng một chu kỳ: bản dịch cũ vẫn hiển thị. Sau hai chu kỳ OCR rỗng liên tiếp, nhãn cũ được gỡ.
- [ ] Kiểm tra nhiều nhãn dịch và khi dịch từng dòng trả kết quả khác thời điểm: nhãn đã có không bị xóa rồi tạo lại.
- [ ] Nhãn dịch không nhấp nháy quá mức và không nhân đôi khi game đứng yên.
- [ ] Đo khi màn hình game có hơn 12 dòng: ưu tiên được câu thoại quan trọng.
- [ ] Kiểm tra các dòng dịch giống nhau xuất hiện ở nhiều vị trí.
- [ ] Chuyển game ra nền rồi mở lại; thử khóa/mở máy, thu hồi quyền chụp.
- [ ] Khi ML Kit trả lỗi, log có thông tin và màn hình chính cho biết lỗi gần nhất.
- [ ] Với game chặn chụp/overlay bằng `FLAG_SECURE`, app xử lý an toàn
  và không tiếp tục tốn tài nguyên vô ích.

## 4. Cách lấy log khi có lỗi

Kết nối điện thoại với ADB trên Windows, bật USB debugging rồi chạy:

```bat
adb logcat -v time -s GameTranslateVI:E AndroidRuntime:E
```

Gửi log, phiên bản Android/One UI, dung lượng RAM của A04s, tên game và mô tả
thao tác gây lỗi vào PR để AI tiếp tục xử lý. Không đăng ảnh màn hình chứa
dữ liệu cá nhân hoặc thông tin đăng nhập.
