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

- [ ] **0.3.7 — Đóng hẳn trong ⚙:** mở game, dịch ít nhất một nhãn, bấm ⚙ rồi **✕ Đóng hẳn** ở đầu bảng. Chữ dịch, toàn bộ nút ⚙/Dịch/Ẩn-Hiện, bảng cài đặt và thông báo dịch biến mất; quyền chụp màn hình của phiên được dừng; không còn quét OCR hay gọi Gemini. Bấm **×** trên cụm nút chỉ thu gọn bảng, không dừng service. Mở lại app, bấm **Bắt đầu dịch** và cấp quyền chụp mới phải hoạt động bình thường.
- [ ] **0.3.7 — dừng trong lúc đang xử lý:** bấm Đóng hẳn lúc OCR hoặc Gemini đang chờ phản hồi; kết quả muộn không được vẽ nhãn hay mở lại nút nổi. Chuyển ngang/dọc rồi thử lại; không crash và không di chuyển các nút khi chỉ mở/đóng ⚙.
- [ ] Cài APK debug, mở app, cấp quyền Xuất hiện trên cùng.
- [ ] Bấm Bắt đầu, đồng ý chụp toàn màn hình; Android 14+ chỉ chọn màn hình
  mặc định nếu One UI hỗ trợ tùy chọn API.
- [ ] Chế độ **Đúng vị trí** được chọn mặc định khi cài mới hoặc cập nhật từ v0.2.0. Nhấn nút nổi **⟳ Dịch** mới quét tiếp; không tự quét liên tục. Chọn **Phụ đề nổi** nếu muốn tự động và kéo tiêu đề để tránh che chữ gốc.
- [ ] Chế độ **Đúng vị trí**: bản dịch đè ngay góc trên-trái của chữ tiếng Anh, không tự đẩy nhãn và không che mất các nhãn khác (chỉ chấp nhận giao nhỏ tối đa 3dp mỗi chiều), có nút nổi **⟳ Dịch**; chạm nút hoặc **Làm mới** trong thông báo mới quét lại.
- [ ] Đổi chế độ trong app rồi **Dừng → Bắt đầu**: service dùng đúng chế độ đã chọn; sau lần chuyển mặc định của v0.2.1, bản cập nhật tiếp theo không làm mất lựa chọn.
- [ ] Thử chạm/liên tục kéo, vuốt và bấm nút game **ngay dưới chữ dịch**:
  không bị lớp phủ chặn.
- [ ] Xoay ngang/dọc nhiều lần; OCR không bị lệch vùng chữ, không crash.
- [ ] Kéo cụm nút nổi xuống sát đáy màn dọc, **không bấm Dịch**, rồi xoay ngang: nút vẫn nằm trong màn ngang và bấm được ngay. Lặp lại khi OCR đang chạy để kiểm tra kết quả cũ không vẽ sai tọa độ.
- [ ] Bấm Dịch ngay sau khi xoay máy/đổi Surface: nếu `ImageReader` trả `null` ở khung đầu, app thử nhận thêm tối đa 3 lượt, không báo OCR rỗng rồi dừng vĩnh viễn trong chế độ manual. Hủy lượt quét khi xoay không để lớp chữ vô hình mãi.
- [ ] Bấm Dừng từ thông báo, sau đó khởi động lại phiên chụp mới.
- [ ] Tắt quyền chụp màn hình từ hệ thống; service dừng và gỡ overlay.
- [ ] Từ chối quyền thông báo; vẫn có thể quay lại app để dừng dịch.
- [ ] Tắt Wi-Fi khi chưa có mô hình dịch; hiển thị lỗi hoặc chờ rõ ràng,
  không giả vờ đã dịch. Khi mô hình đã tải, thử dịch offline.

## 3. Hiệu năng, lỗi và hồi quy

- [ ] **0.3.6 — mặc định Online:** cài mới và cài đè từ 0.3.5 từng chọn Offline: radio **Online — Gemini Flash-Lite 3.1** được chọn đúng một lần đầu; chuyển Offline hoặc Flash 2.5 rồi đóng/mở lại vẫn giữ lựa chọn, không tự trở về Lite. Trước khi bấm Dịch không có request Gemini.
- [ ] **0.3.6 — thiếu key không khóa radio:** nâng cấp từ một APK cũ thiếu asset `gemini-key` (hoặc mô phỏng lỗi đọc danh sách); chạm Flash 2.5/Flash-Lite vẫn chọn Online; sau khi bấm Dịch không crash và tự dùng ML Kit Offline, báo thiếu key. Sau đó ▶ Run bản APK có key thì danh sách tự nạp và dịch Online được.
- [ ] **0.3.6 — Android Studio Run:** trên Windows chỉ bấm ▶ Run hoặc Build APK, kiểm tra `app/src/main/assets/gemini-key` được cập nhật từ `gemini-key` local, rồi `key.txt`, rồi GitHub nếu cả hai không có; mất mạng dùng asset cũ. Mỗi cách chạy chỉ có một luồng Gradle đóng gói key, không cần `.cmd` chạy trước. Không sửa file nguồn GitHub.
- [ ] **0.3.6 — callback cũ:** khi Gemini đang xử lý, đổi sang project hoặc model khác trước khi phản hồi; kết quả/lỗi/quota của project cũ không được áp lên lựa chọn mới; lượt hiện tại dùng ML Kit dự phòng và lần bấm Dịch kế tiếp mới dùng mode/key mới.
- [ ] **0.3.6 — tải model bằng dữ liệu di động:** khi chưa có model offline, bật 4G/5G và tắt Wi-Fi; app tải model ML Kit dự phòng và có thể bắt đầu dịch. Không bắt buộc Wi-Fi nữa.
- [ ] **0.3.5 — danh sách đúng mẫu:** màn chính và ⚙ trên game đều hiển thị mỗi project thành một dòng chữ kiểu `455597744440    0/500 lượt`, **không có radio tròn trước tên project**. Số bên phải thay theo model, tên dài được thu gọn thay vì đẩy số ra ngoài. Chạm vào hàng đổi project đang chọn bằng đổi màu; không gọi Gemini cho tới khi bấm Dịch. Kiểm tra Samsung A04s dọc/ngang với đủ 10 project và cuộn hết danh sách.
- [ ] **0.3.4 — giao diện theo ba ảnh:** màn chính chỉ có **3 radio** Flash 2.5 / Flash-Lite 3.1 / Offline, không còn tầng chọn Online rồi chọn model, khối cấu hình key, nhập key, hiện/ẩn key thô, nạp lại, xóa key, nút AI Studio hoặc ghi chú dài; bên dưới thấy từng **tên project và số lượt app đã dùng/ngày**. Trong ⚙ của game, thứ tự là **Flash 2.5 → Flash-Lite 3.1 → Offline**; bên dưới chỉ còn project và lượt đã dùng, không còn trạng thái hay “Đọc toàn bộ bản dịch”. Chọn project ngay ở cả hai nơi và kiểm tra đồng bộ.
- [ ] **0.3.4 — tự phục hồi và đồng bộ file key:** trên bản 0.3.3 đã bấm Xóa tất cả, cài đè 0.3.4 có key trong `assets/gemini-key`; mở app thấy danh sách tự hiện. Đổi file nguồn `key.txt` khi build bản kế tiếp; danh sách project tự đồng bộ (giữ project được chọn nếu vẫn còn). **Không xóa/sửa key.txt trên GitHub**. APK chỉ gửi Gemini nếu chủ động chọn Online rồi bấm Dịch; Offline vẫn mặc định trên cài mới.
- [ ] **0.3.4 — hạn mức hiển thị:** dùng một project ở Flash-Lite, quay lại màn app và ⚙ trên game để xem số lượt tăng; đổi sang Flash 2.5 thì hiển thị bộ đếm riêng của model. Số lượt là nội bộ app theo UTC, không khẳng định là quota còn lại trên Google; kiểm tra 429/chạm ngưỡng thì hàng tương ứng ghi “Chờ quota”.
- [ ] **0.3.3 — cập nhật APK:** cài 0.3.2 đang dùng danh sách đóng gói cũ, cài đè 0.3.3 với file key mới; app tự nhận project mới và vẫn giữ project được chọn nếu còn tồn tại. Nếu đã nhập file riêng/khóa riêng hoặc xóa key, cập nhật APK không được tự thay dữ liệu; nút **Nạp lại từ APK** vẫn khôi phục khi yêu cầu.
- [ ] **0.3.3 — nguồn key GitHub:** giữ nguyên `apps/game-translate-android/key.txt` trên GitHub, thay một dòng `project=key` (trong bản thử nghiệm riêng) và build; APK phải lấy nội dung hiện hành của file đó, không dùng bản cũ trong lịch sử. `build-apk.cmd` trên Windows ưu tiên `gemini-key`, rồi `key.txt`, rồi bản mới nhất từ GitHub.
- [ ] **0.3.3 — hiển thị trạng thái:** đổi project trong app khi đang dịch game thì bảng ⚙ cập nhật tên project ngay; chọn Offline thì không còn hiển thị nhầm tên project như nguồn đang dùng. Project hết ngưỡng phút/ngày hoặc bị HTTP 429 phải có ghi chú chờ quota trong danh sách.
- [ ] **0.3.2 — APK đóng gói key:** giải nén APK kiểm tra có `assets/gemini-key` (không ghi nội dung key vào log). Cài mới, mở app không cần chọn file; danh sách project và số lượt/tokens hiển thị, nút **Hiện/Ẩn key** cho xem từng key. Không gọi Gemini trước khi người dùng chọn Online và bấm Dịch.
- [ ] **0.3.2 — vòng đời key:** đóng/mở app không mã hóa lại key; xóa tất cả → trở về Offline và không tự nạp lại khi mở app; bấm **Nạp lại từ APK** thì khôi phục danh sách. Nhập file riêng không bị ghi đè khi mở lại app. Kiểm tra APK build bởi `.cmd` trên Windows có file `gemini-key` riêng ưu tiên key mới.
- [ ] **0.3.1 — chọn Gemini lần đầu:** từ Offline, chọn Online khi chưa có key: tự mở trình chọn `gemini-key`; hủy thì giữ Offline; nhập file hợp lệ thì Online được chọn ngay nhưng **chưa gọi Gemini**. Mở game và bấm Dịch mới gửi OCR. Nếu mở nhập file thủ công khi không hề chọn Online, phải giữ Offline mặc định.
- [ ] **0.3.1 — bảng ⚙ ngang:** trên Samsung A04s xoay ngang mở cài đặt nhanh: cuộn được đến ba radio Offline/Flash/Lite, trạng thái và Đọc toàn bộ bản dịch; không bị cắt nút cuối. Đóng bảng, bấm Ẩn/Hiện vẫn giữ nguyên tọa độ cả ba nút nổi.
- [ ] **0.3.1 — bỏ phụ đề tự động:** không còn radio Phụ đề nổi trong màn chính; sau nâng cấp từ bản từng chọn Caption, lần bắt đầu tiếp theo phải dùng Đúng vị trí, chỉ bấm Dịch mới quét lại, không tự OCR liên tục. Offline/Gemini vẫn chọn độc lập.
- [ ] **0.3.0 — import project list:** chọn file `gemini-key` dạng UTF-8 `project=key`, gồm tên project số như `296197027462` và tên chữ; app lưu ciphertext không hiện key. Nhập lại thay danh sách; file trùng tên, thiếu `=`, key ngắn, >64 KiB, >30 project bị từ chối không làm mất danh sách cũ. Không có API call khi import/chọn project.
- [ ] **0.3.0 — model:** online mặc định Flash-Lite 3.1, có thể chọn Flash 2.5 trong ⚙. Xác nhận endpoint đúng model whitelist, không cho URL ngoài. Mỗi project/model hiển thị requests + totalTokens theo ngày UTC do app ghi; không ghi nhận nhầm là quota Google. Ngưỡng app 15 RPM/500 RPD (Lite) và 5 RPM/20 RPD (Flash) + 20 lượt/phiên; đạt ngưỡng phải fallback offline. Test số lượt sát phút mới, qua ngày UTC, HTTP 429. Không gửi ảnh màn hình.
- [ ] **0.3.0 — khóa an toàn:** không đưa file chứa khóa vào APK/repo; xóa tất cả khóa thì trở về offline, import qua Android file picker không xin quyền đọc toàn bộ bộ nhớ, không lưu khóa plaintext vào logs. Mở lại app kiểm tra project/model đã chọn và thống kê; khi chạy bấm Dịch mới gửi lên mạng.
- [ ] **0.3.0 — cài đặt nhanh ba mode và chuyển key:** mở ⚙ ngay trong game, chọn Offline / Flash 2.5 / Flash-Lite 3.1; radio khớp đúng với app khi trở lại. Chọn Online không tự gửi API. Khi một project chạm ngưỡng RPM/RPD cục bộ hoặc Google trả HTTP 429, tự chọn **project còn hạn mức kế tiếp** trong file, không tự gửi API lần nữa trong cùng lượt; dòng Trạng thái nêu project chuyển đến, lượt hiện tại ML Kit fallback. Nếu không còn project hoặc đã dùng 20 lượt toàn phiên, radio chuyển Offline và ghi rõ lý do. Test danh sách chỉ một project, project cuối cần vòng về project đầu, project bị 429 tạm 60s, đủ/quá 20 lượt mỗi phiên; không dùng key mới nếu chưa được người dùng nhập/chọn online.
- [ ] **0.2.9 — mặc định offline:** cài mới/nâng cấp từ 0.2.8, phương thức dịch phải là ML Kit Offline nếu chưa chọn Gemini, không có khóa/API request tự phát. Chế độ phụ đề nổi tự động luôn dùng offline, kể cả khi app đang chọn Gemini cho chế độ thủ công.
- [ ] **0.2.9 — thiết lập khóa:** mở ⚙ Cấu hình khóa Gemini trong màn chính, lưu khóa nhập tay; sau khi lưu trường nhập rỗng và chỉ hiển thị đã lưu, không in khóa trong log hoặc APK. Tắt/bật app vẫn nhận khóa từ Android Keystore; xóa khóa phải chuyển về offline. Sai/mất khóa phải báo trạng thái và fallback offline.
- [ ] **0.2.9 — chỉ bấm Dịch mới dùng online:** cấp quyền và mở game nhưng không bấm Dịch, xác nhận không phát sinh request Gemini. Sau khi bấm, các dòng OCR Anh **chưa được Gemini dịch trong cache** được gửi **một batch** (kể cả từng có bản dịch offline; không có ảnh screenshot), kết quả hiện đúng tọa độ và tuân thủ Ẩn/Hiện. Bấm liên tục/đổi màn/xoay khi API đang chạy: response cũ không được vẽ vào trang game mới.
- [ ] **0.2.9 — lỗi mạng/quota/định dạng:** key sai, airplane mode, HTTP 429/503, JSON thiếu dòng, timeout: không crash/đơ giao diện, tự dùng ML Kit offline để dịch phần còn thiếu; không tự retry Gemini vô hạn. Sau 20 lượt online trong một phiên, không gửi thêm request và vẫn dịch offline. Không thể xác nhận chi phí bằng 0 nếu Google Cloud project có bật billing.
- [ ] **0.2.9 — đổi nguồn ngay trên game:** đã lưu khóa trong app, mở ⚙ → dòng Nguồn dịch, chuyển Offline ↔ Gemini. Không thay đổi vị trí cụm nút Ẩn/Hiện; chọn Online không tự gửi request, chỉ bấm Dịch mới gửi. Khi request Gemini đang chờ mà đổi Offline, callback online cũ không được ghi đè nhãn offline.

- [ ] Với game nhiều chữ tiếng Anh, đo thời gian từ khi đổi hội thoại đến lúc
  xuất hiện bản dịch; thử ít nhất 20 lượt liên tiếp.
- [ ] Để game chạy 10–15 phút: theo dõi CPU, RAM, pin, nhiệt độ, FPS.
- [ ] **Phụ đề nổi 5 phút trên A04s:** lớp phủ không biến mất mỗi 1,8 giây (không gọi `View.INVISIBLE`), OCR không tự nhận/dịch lại chữ trong khung phụ đề.
- [ ] Kéo khung phụ đề từ góc này sang góc khác khi game đang chạy; OCR bỏ vùng mới, không dịch lại chính chữ Việt trong khung. Thử xoay ngang/dọc và kéo sát cạnh màn hình.
- [ ] Chạm các nút game ngoài khung phụ đề vẫn được; chạm bên trong khung để kéo không vô tình điều khiển game.
- [ ] Khi khung dịch che chữ tiếng Anh, thử kéo khung đi: OCR nhận lại được chữ ở vùng vừa được giải phóng.
- [ ] **Đúng vị trí:** để yên 15 giây sau lần quét không có đợt nhấp nháy tự động; bấm **⟳ Dịch** 3 lần nhanh không crash và tiếp tục làm mới sau khi lần trước kết thúc.
- [ ] **Khung hình sạch khi bấm Dịch:** trên màn có nhiều nhãn Việt cũ, đổi trang game rồi bấm **⟳ Dịch**. Xác nhận toàn bộ nhãn cũ ẩn **trước khi chụp**, tiếp tục ẩn suốt lúc OCR xử lý ảnh mới, sau đó mới hiển thị kết quả cập nhật; không ló lại chữ cũ giữa lúc chờ OCR. Thử bấm liên tục, đổi trang nhanh, xoay màn, và khi game đứng yên để kiểm tra không dùng khung hình cũ. Độ trễ ẩn ban đầu khoảng 110 ms, tối đa thêm 3 × 65 ms khi thiếu khung mới, chưa gồm thời gian OCR.
- [ ] **Hồi quy 0.2.6, ảnh lá bài Secret/Attack ngày 28-11:** phần chữ `Deal 12 damage. Each Heretic ...` nằm trong một đoạn Việt có thể đọc liên tục, không tách thành nhiều hộp bé và **không bị cắt giữa câu**. Tiêu đề lá bài vẫn là một nhãn riêng. Đổi sang hai cột lá bài Sharp Will/Jumping Shot để chắc chắn không ghép nhầm mô tả của hai lá bài.
- [ ] **Giới hạn không gian:** tăng cỡ chữ lên 110%, dùng màn dọc hẹp nhiều nhãn, bảo đảm không có nhãn nào tràn/cắt dòng chữ Việt; nếu cả bản dịch không thể vừa vùng trống, không vẽ phần nửa câu và vào **⚙ → Đọc toàn bộ bản dịch** để đọc đủ nội dung. Thử chuyển lại 70%, nhãn đủ chỗ xuất hiện đầy đủ.
- [ ] Ba nút xếp dọc **⚙ → ⟳ Dịch → Ẩn**. Bấm **Ẩn**: toàn bộ nhãn Việt và ⚙ biến mất nhưng **Dịch luôn ở lại**, cạnh **Hiện**. Bấm **Dịch khi chữ đang ẩn**: OCR nhận ảnh sạch trước, sau khi nhận dạng xong tự hiện nhãn Việt mới và ⚙, nút đổi thành **Ẩn**; không cần bấm Hiện lần hai. Bấm Hiện đơn thuần vẫn trả nhãn có sẵn tức thì, không tự OCR.
- [ ] **Hồi quy 0.2.7, ảnh Ẩn/Hiện ngày 28-11:** sau ít nhất 10 lần bấm Ẩn → Hiện, nút **⟳ Dịch** và **Ẩn/Hiện** giữ nguyên tọa độ X/Y trên màn (đo screenshot, sai lệch mong đợi 0 px). ⚙ phải biến mất về mặt hình ảnh nhưng giữ nguyên ô bố cục. Kéo cụm nút khi đang ẩn rồi bấm Hiện, kiểm tra cả sát cạnh trên và sau xoay ngang/dọc.
- [ ] **Ảnh dự án mới:** icon GameTranslate VI trên màn hình Samsung, phần App info và hình tròn 96dp trên màn chính đều dùng đúng ảnh PNG Phương cung cấp (không kéo giãn méo hoặc mất khuôn mặt); icon xuất hiện khi cập nhật APK từ v0.2.6.
- [ ] **Làm mới từ thông báo cũ:** sau khi dừng phiên dịch, nếu một `ACTION_REFRESH` cũ được gửi lại, service không ở nền vô thời hạn và không báo đang chụp khi thiếu quyền MediaProjection.
- [ ] Thanh **Cỡ chữ dịch** mặc định 90%; kéo tới 70%, 110% và trở về 90% khi overlay đang hiển thị: kích thước nhãn đổi ngay, không bắt buộc Dừng/Bắt đầu lại; cài đặt được nhớ giữa các lần mở app.
- [ ] Kiểm tra phụ đề nổi cũng thay đổi cỡ chữ theo thanh chỉnh, và nhãn vẫn không chồng che nhau quá nhiều khi tăng cỡ.
- [ ] Đang Ẩn → bấm **⟳ Dịch**: nhãn cũ không được nháy hiện trước khi chụp; sau OCR mới tự Hiện và nút chuyển về **Ẩn**, kết quả dịch về muộn cũng xuất hiện. Nếu OCR lỗi hoặc không có ảnh mới, đừng tự hiện chữ cũ. Trong lúc OCR chạy, bấm Ẩn/Hiện thủ công thì lựa chọn vừa bấm phải có ưu tiên hơn tự hiện.
- [ ] Biểu tượng **⚙** nhỏ nằm **trên** nút Dịch; bấm để mở cài đặt trên game, bấm lại để đóng; kéo cả cụm vẫn hoạt động. Thanh **Nền nút trong suốt 0–85%** đổi nền **cả ba nút ⚙/Dịch/Ẩn-Hiện**, không làm mờ chữ/icon. Kiểm tra mặc định 40%, lưu lại sau khi Dừng/Bắt đầu, xoay màn hình không mất trạng thái.
- [ ] Thanh cỡ chữ trong ⚙ đồng bộ với thanh ở MainActivity: đổi lúc đang dịch thì overlay cập nhật ngay; quay về app hiển thị đúng mức đã chọn. Bấm Ẩn hoặc Dịch khi bảng cài đặt mở thì bảng tự thu gọn.
- [ ] Trong ⚙ bấm **Đọc toàn bộ bản dịch**, cuộn để đọc đoạn Việt dài bị ẩn vì không đủ chỗ (nhãn hiển thị không còn bị cắt giữa câu bằng `…`); đóng/mở ⚙ và Ẩn/Hiện vẫn đúng. Thử trên màn ngang nhỏ để kiểm tra bảng không tràn khỏi cạnh dưới.
- [ ] **Hai nút nhỏ gọn**: `⟳ Dịch` nằm trên `Ẩn/Hiện` với font 12sp, đệm 6dp ngang/4dp dọc, không che chữ `Default` hay nội dung game khi để gần góc trái; kéo cụm hai nút sang nơi khác, chạm riêng từng nút không nhầm thao tác, xoay ngang/dọc không mất nút.
- [ ] Với màn hình game đứng yên ít nhất 30 giây: nhãn ở chế độ đúng vị trí không bị xóa/tạo lại do OCR lệch vài pixel; quay video để đo nháy chỉ lúc làm mới (khoảng 110 ms nếu ảnh mới có sẵn).
- [ ] **Chỉ phụ đề nổi tự động:** OCR không nhận ra chữ ở đúng một chu kỳ thì bản dịch cũ vẫn hiển thị; sau hai chu kỳ OCR rỗng liên tiếp, nhãn cũ được gỡ. **Dịch thủ công:** đổi sang màn không có chữ Anh rồi bấm Dịch đúng một lần phải xóa sạch nhãn cũ, không cần bấm lần hai.
- [ ] **Hồi quy 0.2.8:** bấm Dịch khi đang hiện chữ, kiểm tra không có nhãn cũ ló lại giữa lúc giải mã và OCR; bấm Dịch khi đang Ẩn mà OCR rỗng, các nhãn vẫn ẩn và nút vẫn là Hiện; khi OCR có chữ Anh mới thì tự Hiện sau khi xử lý xong. Xoay máy trong lúc OCR để chắc chắn lỗi của khung ảnh đã hủy không bị tính vào phiên mới. Gửi Intent không hợp lệ khi service chưa chạy không được giữ service nền.
- [ ] **Cố định neo khi dùng ⚙:** kéo cụm nút sát cạnh phải và sát đáy; mở ⚙ để bảng rộng ra, sau đó bấm Ẩn, Dịch hoặc đóng ⚙: hai nút phải trở về tọa độ trước khi mở bảng. Kéo cụm nút khi bảng đang mở rồi đóng phải giữ vị trí mới, không nhảy lại vị trí cũ.
- [ ] Kiểm tra nhiều nhãn dịch và khi dịch từng dòng trả kết quả khác thời điểm: nhãn đã có không bị xóa rồi tạo lại.
- [ ] Nhãn dịch không nhấp nháy quá mức và không nhân đôi khi game đứng yên.
- [ ] Trên màn nhiều chữ, kiểm tra hai cột thẻ **Sharp Will** / **Jumping Shot**: nhãn xuống dòng và giảm font nếu thiếu chỗ; các nhãn không che nhau quá 3dp mỗi chiều. Khi không còn diện tích đọc được, nhãn ưu tiên thấp có thể tạm ẩn.
- [ ] Trên Samsung A04s xoay ngang, chụp màn hình trước/sau: nhãn Việt bắt đầu đúng góc trên-trái của chữ Anh (đặc biệt kiểm tra Outfits, Exclusive, Sharp Will, Unlock), không bị dịch ngang ~40 px.
- [ ] **Truyện nhiều dòng** trên màn `Cards / Story` (ảnh phản hồi ngày 28-11): tiếng Anh thành 1–2 đoạn liên tục; lớp Việt bắt đầu từ góc trên-trái đoạn gốc, không tạo 5–10 hộp nhỏ chồng nhau. Đoạn nhiều dòng bắt đầu bằng chữ hoa vẫn được ghép, không nuốt nhãn menu (`Outfits`, `Default`, `Unlock condition`).
- [ ] **Hồi quy OCR 0.2.4:** hai dòng căn giữa lệch lề trái 75 px vẫn thành một đoạn; dòng hoa sau khoảng cách 9 px vẫn ghép; hai cột và hai tiêu đề ngắn riêng biệt không bị ghép nhầm.
- [ ] **Hồi quy OCR 0.2.7:** tiêu đề thẻ bài dài như `Bloodthirst Slash of the Damned` (kể cả có dấu hai chấm) không bị gộp vào câu `Deal 12 damage`; nhãn `Secret` sát sau đoạn mô tả nhiều dòng không bị nuốt vào bản dịch lá bài; văn bản truyện bắt đầu dòng mới bằng `When` vẫn ghép như trước.
- [ ] **Dịch thủ công dùng ảnh OCR đầy đủ 100% kích thước**, phụ đề tự động 82%; so sánh chữ nhỏ trên A04s, ghi nhận thời gian phản hồi và kết quả.
- [ ] **Hàng đợi 4 slot**: đặt màn có >4 đoạn chưa cache; chỉ bấm ⟳ Dịch đúng 1 lần và đợi, tất cả đoạn ưu tiên phải lần lượt có dịch, không kẹt 4 đoạn đầu. Thử một request timeout; kết quả cũ trả muộn không ghi đè sau timeout.
- [ ] Khi một đoạn dịch lỗi trong chế độ thủ công, **không bấm Dịch thêm**, sau 12 giây app tự thử lại đúng một lần; nếu vẫn lỗi thì dừng retry để tránh hao pin. Bấm ⟳ Dịch để cấp lại lượt thử. Dừng service trước hạn chờ phải hủy timer.
- [ ] OCR nhận 2 dòng cho lá bài: `Deal 6 damage 2 times. Draw 2 cards` → `Gây 6 sát thương 2 lần. Rút 2 lá bài.`; `Deal 10 damage. Add 2 Stab to your hand` → `Gây 10 sát thương. Thêm 2 lá Stab vào tay.`.
- [ ] **Phản hồi ảnh ngày 28-11:** ở màn nhân vật/Outfits gần như không có câu tiếng Anh, không xuất hiện các đoạn Việt dài vô nghĩa nói về Root/Wi-Fi/ứng dụng. OCR confidence thấp phải bỏ qua; đoạn truyện Anh rõ trên `Cards / Story` và mô tả lá bài thật vẫn được dịch. Cần kiểm tra độ nhạy trên font game thực tế để không lọc nhầm chữ đúng.
- [ ] ML Kit trả bản dịch rỗng, bị hủy hoặc dài bất thường: không được chạy vòng lặp dịch vô hạn/che game; sau tối đa 2 lượt thất bại có thể bấm Dịch để thử lại.
- [ ] `Sharp Will`, `Jumping Shot`, `Outfits`, `Exclusive`, `Unlock` dùng thuật ngữ game; câu chưa có trong từ điển vẫn đi qua ML Kit và có thể cần sửa tiếp.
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
