# GameTranslate VI — thử nghiệm dịch Anh → Việt khi chơi game

<img src="app/src/main/res/drawable/project_avatar.png" alt="Ảnh dự án GameTranslate VI" width="140" />

Ứng dụng Android dịch chữ tiếng Anh trong game sang tiếng Việt bằng chế độ
**dịch đúng vị trí theo yêu cầu** (chỉ quét khi người dùng bấm ⟳ Dịch).
Không sửa APK của game và không cần root.

**Tác giả/phụ trách sản phẩm:** `phuongdv` — **Liên hệ:** `0855550200`.

## Tính năng bản thử nghiệm

- **Bản 0.3.7 — nút Đóng hẳn trên game:** mở ⚙, bấm **✕ Đóng hẳn** ở đầu bảng để kết thúc phiên dịch ngay: gỡ toàn bộ chữ Việt, ba nút nổi và thông báo dịch đang chạy, đồng thời dừng chụp màn hình. Muốn dùng lại, mở GameTranslate VI và bấm **Bắt đầu dịch** để cấp quyền chụp cho phiên mới. Nút **×** trên cụm điều khiển vẫn chỉ thu gọn cài đặt.
- Chụp nội dung màn hình qua MediaProjection sau khi người dùng chấp thuận.
- Nhận dạng chữ Latin bằng ML Kit Text Recognition (mô hình OCR đóng gói trong app).
- Dịch **English → Vietnamese** trên thiết bị bằng ML Kit Translation. Lần dùng đầu tiên cần mạng để tải gói ngôn ngữ; các lần sau hoạt động offline với mô hình đã tải.
- **Phụ đề nổi (chế độ cũ, hiện đã bỏ khỏi giao diện):** mã còn lưu để tương thích, nhưng bản hiện tại chỉ khởi động dịch đúng vị trí, thủ công.
- **Đúng vị trí (mặc định, làm mới thủ công):** nhãn Việt đặt ngay vị trí chữ Anh, quy đổi từ tọa độ màn hình sang tọa độ cửa sổ nổi để tránh lệch do thanh hệ thống/tai thỏ khi xoay ngang. Chữ Việt **đè trực tiếp tại tọa độ góc trên-trái của chữ Anh**, không tự dạt khỏi chữ gốc. Nhãn được giới hạn theo cột chữ, xuống dòng hoặc giảm cỡ font nếu thiếu chỗ; nếu vẫn giao nhau quá khoảng 3dp mỗi chiều, chỉ giữ nhãn ưu tiên cao hơn. **Bản 0.2.6 không cắt chữ giữa câu bằng dấu `…`:** đo chiều cao thật, cho phép đoạn văn dùng thêm khoảng trống, và chỉ vẽ nhãn nếu có thể đọc hết. Nhãn không đủ chỗ sẽ không vẽ, nhưng vẫn xem được toàn văn qua ⚙. Chỉ quét lúc bắt đầu hoặc khi nhấn nút nổi **⟳ Dịch** / hành động **Làm mới** trong thông báo. Ba nút gọn xếp dọc: **⚙** trên cùng, **⟳ Dịch** ở giữa, **Ẩn** cuối. Bấm **Ẩn** chỉ ẩn chữ Việt và ⚙ cho gọn, **Dịch vẫn hiện** cạnh **Hiện**, ở **đúng vị trí cũ**, không nhảy lên/xuống. **Nếu đang ẩn mà bấm Dịch, app tự Hiện bản dịch mới sau OCR thành công**, nút đổi thành **Ẩn**; không cần bấm Hiện thêm lần nữa.
- **Ghép dòng thành đoạn văn theo vị trí** trước khi dịch: truyện nhiều dòng được dịch theo ngữ cảnh thay vì chia thành nhiều nhãn nhỏ che chồng nhau. Bản 0.2.4 xử lý thêm chữ căn giữa và dòng chữ hoa có khoảng cách dọc lớn hơn; 0.2.6 ghép thêm những câu mô tả tác dụng ngắn, viết hoa ở đầu như `Deal 12 damage. Each Heretic...`, nhưng vẫn giữ riêng tiêu đề thẻ bài, nhãn UI và hai cột văn bản. Quy tắc từ điển offline tiếp tục xử lý mô tả lá bài. Có từ điển nhỏ cho thuật ngữ và câu lệnh thường gặp như **Deal damage → Gây sát thương**, **Draw cards → Rút bài**, **Sharp Will → Ý chí sắc bén**; không khớp quy tắc thì vẫn dùng ML Kit offline, nên dịch game lạ có thể chưa chính xác.
- **Bản 0.2.7:** sửa lỗi OCR ghép nhầm tiêu đề dài hoặc nhãn UI ngắn vào đoạn mô tả tác dụng. Cụm **⚙ / Dịch / Ẩn-Hiện** có bố cục cố định: ẩn ⚙ bằng `INVISIBLE` để không làm hai nút còn lại đổi tọa độ, thay cho cách cộng/trừ vị trí cửa sổ của 0.2.6. Ảnh dự án do người dùng cung cấp được dùng nguyên bản làm biểu tượng ứng dụng và ảnh trên màn hình chính.
- **Bản 0.2.8:** khi bấm dịch thủ công, nhãn cũ giữ ẩn đến lúc OCR xử lý xong để tránh nháy chữ không còn đúng màn game; nếu ảnh mới không có chữ thì xóa nhãn cũ ngay thay vì để chúng tồn tại mãi (chỉ chế độ phụ đề tự động được bỏ qua một khung OCR rỗng). Đóng bảng ⚙ sát mép màn hình khôi phục tọa độ cụm nút trước khi bảng làm cửa sổ nở rộng; kéo chủ ý lúc bảng mở vẫn được giữ. Một Intent dịch vụ không hợp lệ cũng được tự dừng, và lỗi OCR từ khung ảnh cũ sau khi xoay màn hình không bị tính nhầm cho phiên quét mới.
- **Bản 0.2.9 — Gemini Online tùy chọn:** ML Kit offline vẫn mặc định. Trong màn chính, chọn **Gemini Online**, mở **⚙ Cấu hình khóa Gemini** và nhập khóa của chính người dùng (mã hóa bằng Android Keystore; không ghi vào APK/GitHub). Có thể chuyển **nguồn dịch ngay trên game** qua dòng “Nguồn dịch” trong bảng ⚙; không cần sang app sau lần lưu khóa đầu tiên. Chỉ chế độ **Đúng vị trí** và **chủ động bấm ⟳ Dịch** mới gửi các đoạn OCR tiếng Anh (không gửi ảnh game) tới `gemini-2.5-flash-lite` trong một yêu cầu JSON; không tự gọi API khi mở app hay quét phụ đề tự động. Tối đa **20 lượt online mỗi phiên**; phần bản dịch thiếu, lỗi/quota/mất mạng dùng ML Kit offline. Tọa độ nhãn, nút Ẩn/Hiện và bố cục giữ như trước.
- **Bản 0.3.0 — nhiều project Gemini:** vào màn chính → **⚙ Cấu hình khóa Gemini → Nhập danh sách project từ file gemini-key**, chọn một file UTF-8 trên điện thoại, mỗi dòng `project=key` (ví dụ `project-01=YOUR_GEMINI_API_KEY`). Tối đa 30 project, bỏ dòng trống và `#` chú thích. App mã hóa từng khóa bằng Android Keystore, chỉ giữ danh sách **tên project** và số liệu sử dụng, không hiển thị khóa. Bấm radio project để chuyển nguồn cho lần Dịch tiếp theo, **không tự gọi Gemini**; nếu project hết lượt, tự chọn project còn hạn mức tiếp theo theo yêu cầu người dùng, không tự gửi lại API cho đến lần bấm Dịch kế tiếp. Không đặt file plaintext `gemini-key` trong `src`, assets, APK hoặc GitHub; nên xóa bản plaintext khỏi điện thoại nếu không còn cần. Có thể tiếp tục nhập khóa thủ công như v0.2.9.
- **Hai model Gemini do người dùng chọn:** **Flash-Lite 3.1** (`gemini-3.1-flash-lite`, mặc định online) hoặc **Flash 2.5** (`gemini-2.5-flash`); offline vẫn là mặc định của toàn app. Ngưỡng bảo vệ ứng dụng theo con số người dùng cung cấp: Lite tối đa **15 lần/phút và 500 lần/ngày**, Flash **5 lần/phút và 20 lần/ngày**, đồng thời vẫn giới hạn **20 lần/phiên service**. Đây là giới hạn *cục bộ*, **không xác nhận hạn mức Google chính thức**. Trong app, mỗi project và model hiển thị số lượt gọi thử và tổng token phản hồi `usageMetadata` trong ngày UTC do **chính app này** ghi nhận; không bao gồm các ứng dụng khác hoặc quota thực tế theo Google (xem **AI Studio → Usage/Rate limits**). Nếu Google project được bật billing thì API có thể tính phí; app không bật billing, không dùng khóa mới khi chưa được người dùng nhập/chọn, lỗi quota tự fallback offline.
- **Cài đặt nhanh ngay trên game:** trong ⚙ có **ba lựa chọn rõ ràng**: **Offline**, **Online Gemini Flash 2.5**, **Online Gemini Flash-Lite 3.1**. Đổi lựa chọn không tự gửi request, chỉ nút ⟳ Dịch gửi khi đã có khóa. Khi project đang chọn đạt ngưỡng 5/15 lượt/phút, 20/500 lượt/ngày hoặc Google trả HTTP 429, app **chọn project/key tiếp theo** trong danh sách còn khả dụng; **lượt hiện tại fallback ML Kit**, lần bấm ⟳ Dịch tiếp theo mới gửi bằng key mới. Nếu hết tất cả project hoặc đã đạt trần an toàn 20 lượt **toàn phiên**, app tự chuyển hẳn về **Offline**. Bảng ⚙ ghi lại lý do/chuyển project ở dòng **Trạng thái**. Google áp dụng quota theo project, không thể tăng quota chỉ bằng hai key thuộc cùng một project; app không tự bật billing. Các lỗi mạng khác dùng ML Kit dự phòng trong lần quét hiện tại.
- **Bản 0.3.1 — sửa chọn Gemini:** khi chọn Online trong màn chính nhưng chưa nhập khóa, app mở trình chọn file `gemini-key` ngay. Nhập thành công sẽ tự giữ lựa chọn Online đã chủ động yêu cầu; **không gọi API đến khi bấm Dịch**. Hủy nhập vẫn Offline. Bảng ⚙ trên game có vùng cuộn giới hạn chiều cao, tránh cắt lựa chọn ở màn hình ngang. File `gemini-key` bị loại khỏi bản Git hiện hành và được ignore; **khóa đã từng commit vào GitHub công khai vẫn nằm trong lịch sử**, cần thu hồi/tạo khóa mới ngay (app không thể tự khôi phục an toàn các khóa đã lộ).
- **Bản 0.3.1 — chỉ còn dịch thủ công:** bỏ radio **“Phụ đề nổi — tự dịch liên tục”** khỏi màn hình chính theo yêu cầu. Mỗi lần bắt đầu phiên mới đều dùng **Đúng vị trí — bấm Dịch**; lựa chọn phụ đề lưu từ bản cũ bị đặt lại về thủ công. Các tùy chọn ML Kit Offline / Gemini Online trong app và ⚙ trên game vẫn hoạt động.
- **Bản 0.3.2 — APK cá nhân có sẵn `gemini-key`:** bản build tự đóng gói danh sách `project=key`, app tự nhập và mã hóa danh sách khi mở lần đầu. Cấu hình Gemini hiển thị từng project, số lượt/tokens app đã dùng và nút **Hiện/Ẩn key** (mặc định ẩn); có thể **Nạp lại từ APK** hoặc thay bằng file riêng. Chọn Online và bấm **⟳ Dịch** mới gửi chữ OCR; Offline vẫn mặc định. Sau khi chọn **Xóa tất cả key**, app không tự nạp lại ở lần mở tiếp theo, trừ khi bấm Nạp lại. **Lưu ý:** khóa trong APK có thể bị trích xuất; bản key cũ từng xuất hiện trong GitHub công khai nên nên thu hồi và thay bằng key mới nếu còn dùng được.
- **Bản 0.3.3 — review vòng đời key và cài đặt nhanh:** khi APK mới chứa danh sách `gemini-key` đã đổi, app tự cập nhật các project đã được nạp từ APK cũ, nhưng **không ghi đè** file/key người dùng tự nhập hoặc danh sách đã chủ động xóa. Nâng cấp từ v0.3.2 nhận diện được danh sách đóng gói cũ để chuyển tiếp mà không mất lựa chọn riêng. Mã hóa nhiều project tái sử dụng một lần đọc Android Keystore giúp giảm chờ khi khởi động. Khi đổi project từ màn chính, tên project trong bảng ⚙ trên game cập nhật ngay; Offline hiển thị đúng tên nguồn, danh sách project đánh dấu key đang chờ quota. Build ưu tiên **`key.txt` hiện hành trên GitHub** (hoặc `gemini-key` đặt cạnh script trên máy), không xóa hay sửa file nguồn; không giữ nhầm asset từ lần trước.
- **Bản 0.3.4 — giao diện Gemini gọn:** màn hình chính chỉ có **3 radio chế độ** (Gemini Flash 2.5, Gemini Flash-Lite 3.1, Offline) và danh sách **tên project + lượt app đã dùng/ngày**; bỏ hẳn khối cấu hình khóa, chọn model tầng hai, nhập/lộ/xóa key, nút nạp lại và liên kết AI Studio. Bảng ⚙ trong game xếp **Flash 2.5 → Flash-Lite 3.1 → Offline**; bỏ dòng trạng thái và bảng đọc toàn bộ bản dịch, thay bằng **danh sách project và lượt đã dùng**, cũng có thể chọn project ngay trên game. Nếu APK có key, lần mở app tự khôi phục cả danh sách từng bị xóa ở bản cũ và đồng bộ mỗi khi file đóng gói thay đổi; không sửa/xóa `key.txt` trên GitHub. Offline vẫn mặc định, chuyển Online không tự gọi API. Số lượt hiển thị do **ứng dụng này** ghi nhận, không phải quota tổng thực tế trên Google.
- **Bản 0.3.5 — danh sách project đúng mẫu:** thay radio chọn project bằng từng hàng chữ **`tên project     đã dùng/giới hạn lượt`**, không hiện thêm nút tròn hoặc khối cấu hình. Mỗi hàng có thể chạm để chọn project (hàng đang chọn đổi màu); cùng danh sách này xuất hiện trong màn hình chính và ⚙ trong game. Ba radio chế độ dịch vẫn giữ nguyên, Offline ở cuối. Các số liệu là thống kê nội bộ app của model Gemini đang chọn, theo ngày UTC.
- **Bản 0.3.6 — sửa Online và Android Studio Run:** mặc định chọn **Gemini Flash-Lite 3.1 Online** trên lần chạy đầu/nâng cấp; các lựa chọn về sau được nhớ. Có thể chọn Online kể cả khi key chưa nạp được; không còn tự bật lại radio Offline ngay khi chạm. Bấm **⟳ Dịch** mới gọi Gemini; thiếu key/quota thì fallback Offline. ▶ **Run**, Build trong Android Studio và `build-apk.cmd` đều được Gradle tự lấy key từ `gemini-key` trên máy, `key.txt` tại dự án hoặc GitHub, giữ bản đã tải khi mất kết nối. Khi đổi project/model lúc đang chờ Gemini, phản hồi cũ không còn ghi đè màn hình. **Không xóa/sửa `key.txt` trên GitHub.**
- **Mạng lúc khởi động:** bản 0.3.6 tải model ML Kit dự phòng qua Wi-Fi **hoặc** dữ liệu di động; Online mặc định không còn bị chặn chỉ vì máy đang dùng 4G/5G.
- Khi nâng cấp từ bản 0.2.0, ứng dụng đặt lại chế độ mặc định thành thủ công **một lần**; lựa chọn đổi sau đó vẫn được ghi nhớ.
- Lấy khung hình và xử lý ảnh ở luồng nền. **Dịch thủ công nhận OCR ở độ phân giải gốc** để đọc chữ game nhỏ chính xác hơn; chỉ phụ đề tự động giảm ảnh xuống 82% để tiết kiệm CPU/RAM.
- Có thanh chỉnh **Cỡ chữ dịch 70–110%** ở màn hình chính (mặc định **90%**, nhỏ hơn bản cũ 10%). Chỉnh lúc app đang chạy sẽ cập nhật cỡ chữ dịch đang hiển thị; cả hai chế độ dùng cùng thiết lập.
- **⚙ nằm phía trên nút Dịch**: mở cài đặt ngay trên game để điều chỉnh **độ trong suốt nền của cả ba nút ⚙/Dịch/Ẩn-Hiện (0–85%, mặc định 40%)**, **cỡ chữ dịch**, chế độ dịch và project Gemini. Bảng cuộn gọn không có phần trạng thái hay bản dịch đầy đủ. Bấm ⚙ lần nữa để thu gọn, hoặc bấm Dịch/Ẩn sẽ tự thu gọn. Lựa chọn được ghi nhớ khi mở app lần sau.
- **Giảm rác OCR trên hình nền game:** trước dịch, bỏ dòng không đủ chữ Anh, tín hiệu OCR yếu hoặc không có độ tin cậy cho câu dài; từ điển thuật ngữ đã biết vẫn được ưu tiên. Bản dịch dài bất thường so với nguồn bị bỏ qua để tránh che toàn màn hình bằng câu vô nghĩa. Đây là bộ lọc heuristic, không bảo đảm nhận đúng toàn bộ chữ trang trí; cần so sánh thực tế trên Samsung A04s.
- Với chế độ đúng vị trí, giữ các nhãn dịch trên cùng `TextView`, neo đúng tọa độ chữ gốc sau khi trừ độ lệch của cửa sổ overlay; cỡ chữ chỉnh theo chiều cao dòng OCR. **Khi bấm ⟳ Dịch, luôn ẩn toàn bộ lớp chữ Việt trước**, rút khung cũ khỏi hàng đợi rồi chờ khoảng 110 ms cho màn hình game cập nhật; khung hình có timestamp không mới hơn khung cũ sẽ bị bỏ và chờ thêm tối đa 3 lượt cách nhau 65 ms. **Tiếp tục giữ nhãn ẩn trong thời gian OCR**, chỉ hiện kết quả sau khi nhận dạng xong để tránh ló chữ cũ. Nếu trước đó đang ẩn, chỉ sau khi OCR tìm được nội dung mới mới tự đổi nút thành Ẩn; nếu OCR thất bại hoặc không có chữ mới thì vẫn ẩn. Khi xoay màn/đổi Surface, cơ chế thử lại cũng tránh bỏ lượt quét quá sớm. Với phụ đề nổi, không cần ẩn khung.
- Ở chế độ phụ đề nổi, quét khoảng 1,8 giây **sau khi OCR xong**; lưu cache tối đa 300 câu, tránh dịch trùng và giới hạn 4 lệnh dịch cùng lúc. **Khi một lệnh dịch xong, tự cấp lượt cho các đoạn còn lại**, kể cả chế độ thủ công (không phải bấm Dịch lại mới có thêm bản dịch). Lệnh dịch treo quá 16 giây được giải phóng slot, lỗi dịch tạm nghỉ 12 giây rồi thử lại **không cần OCR mới**. Mỗi đoạn lỗi được tự xử lý tối đa 2 lượt để tránh hao pin khi model không khả dụng; bấm ⟳ Dịch sẽ cho phép thử lại.
- Ưu tiên tối đa 12 **đoạn/nhãn** gần giữa/nửa dưới màn hình game; ở chế độ đúng vị trí, nhãn không di chuyển khỏi điểm neo; ưu tiên bố trí nhãn không đè lên nhau và không tràn sang cột văn bản kế bên. Nhãn không đủ chỗ có thể bị ẩn thay vì che mất nhãn khác. Khi xoay máy, nút nổi được cập nhật giới hạn màn hình mới ngay cả khi chưa bấm Dịch. Khi OCR liên tiếp báo lỗi, tự giảm tần suất quét để tránh hao pin.
- Có log lỗi OCR/dịch; khi gặp nhiều lỗi liên tiếp, trạng thái hiển thị trong thông báo và được ghi lại để xem trong màn hình chính khi mở lại app.
- Hiện thông báo dịch đang chạy, có nút **Dừng**; không thu thập hoặc tải ảnh màn hình lên server riêng.
- Nếu người dùng chạm **Làm mới** từ thông báo cũ sau khi đã dừng phiên, service mới mở sẽ tự dừng, không giữ một tiến trình nền không có quyền chụp.

## Quyền truy cập và giới hạn

- Cần quyền "Hiển thị trên ứng dụng khác" (SYSTEM_ALERT_WINDOW) và xác nhận chụp màn hình cho **mỗi phiên**.
- Android 8.0+ (minSdk 26), nên dùng Android 10+. Đã nhận phản hồi lỗi nhấp nháy từ Samsung A04s/Android 13; bản hai chế độ cần thử lại trên máy thật.
- Game dùng FLAG_SECURE hoặc chặn overlay có thể khiến OCR/overlay không hoạt động.
- Độ trễ phụ thuộc điện thoại, thường ít nhất một chu kỳ quét + OCR + dịch, không phải dịch tức thời từng khung hình.
- Bản này chỉ nhận chữ **tiếng Anh dạng Latin**; game có font cách điệu hoặc chữ rất nhỏ sẽ giảm chất lượng.
- Khi điện thoại xoay ngang/dọc, app cố gắng resize luồng chụp; cần kiểm tra trên thiết bị thật.
- ML Kit Translation English → Vietnamese dùng bản dịch trên máy, không gọi API dịch trả phí. Dịch cả đoạn giúp có thêm ngữ cảnh nhưng **không bảo đảm độ đúng của câu chuyện, tên riêng hoặc font cách điệu**; OCR sai vẫn dẫn tới dịch sai. Từ điển thuật ngữ chỉ áp dụng với mẫu câu đã nhận diện.
- **Gemini Online dùng API key do người dùng tự cấu hình:** ứng dụng không cung cấp khóa, không kích hoạt billing hoặc đăng ký dịch vụ trả phí. Tài khoản API của người dùng **có thể phát sinh phí nếu đã bật thanh toán**; hãy dùng dự án chưa liên kết billing nếu chỉ muốn thử hạn mức miễn phí và kiểm tra bảng sử dụng của Google AI Studio. Dữ liệu OCR tiếng Anh gửi tới Google khi bạn bấm Dịch; theo điều khoản gói miễn phí, nội dung có thể được dùng để cải thiện sản phẩm. Giới hạn 20 lần/phiên chỉ hạn chế lượt gọi, **không bảo đảm chi phí bằng 0 trên tài khoản đã bật billing**. Không nên phân phối APK có khóa cố định. Với bản sản xuất công khai, nên chuyển sang backend hoặc Firebase AI Logic + App Check.
- Ở chế độ đúng vị trí, lớp phủ chữ không nhận chạm và có độ mờ 0,75 để Android 12+ cho chạm xuyên. Cụm nút **⟳ Dịch** và **Ẩn / Hiện** là cửa sổ nhỏ nhận chạm riêng, còn phần chữ dịch không chặn thao tác game.
- Ở chế độ phụ đề nổi, phần khung nhận chạm để kéo, nhưng game bên ngoài khung vẫn tương tác được. **Chữ game nằm dưới khung sẽ bị che khỏi OCR**; hãy kéo khung sang vị trí ít chữ.
- Chế độ **phụ đề nổi không ẩn overlay trong chu kỳ OCR** nên không còn nhấp nháy do ẩn/hiện; nhưng vẫn có thể thấy nội dung phụ đề thay đổi khi dịch mới đến. Chế độ đúng vị trí vẫn có thể nháy một lần ngắn khi bấm làm mới.
- Trên Android 14+, app yêu cầu **chia sẻ toàn bộ màn hình mặc định** để tọa độ chữ dịch khớp màn hình game, thay vì chia sẻ riêng một ứng dụng. Một số hãng có thể tùy chỉnh hộp thoại cấp quyền.


**Lưu ý APK debug từ GitHub Actions:** bản build ở các lần chạy CI có thể dùng chữ ký debug khác nhau. Nếu cài đè bằng `adb install -r` báo `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, hãy build bằng `build-apk.cmd` trên **cùng máy đã ký APK cũ** để giữ chữ ký; không gỡ ứng dụng nếu bạn cần giữ dữ liệu. Khi cần phân phối cập nhật ổn định cho nhiều máy, phải dùng khóa ký phát hành cố định (chưa cấu hình ở bản thử nghiệm).

## Build ra APK trên Windows bằng một file `.cmd`

1. Cài Android Studio và Android SDK Platform 35 trong SDK Manager. Với Gradle 8.9, dùng **JDK 17–22** (khuyên JDK 17).
2. Nhấn đúp **`build-apk.cmd`** ngay trong thư mục này. Nếu Android SDK nằm ở ổ đĩa khác (ví dụ `F:\UDEMY\Flutter\Android\Sdk`), script sẽ hỏi **Android SDK Location**; dán đường dẫn hiển thị trong **Tools → SDK Manager**. Script ghi nhớ đường dẫn hợp lệ cho các lần build sau.
3. Script tìm một JDK tương thích **17–22** (thử `JAVA_HOME`, JDK của Android Studio rồi `PATH`), kiểm tra Android SDK Platform 35 và SDK Build-Tools; tự tải Gradle **8.9** chính thức nếu chưa có bản đã tải, kiểm SHA-256 và chạy Gradle build debug. Nếu bản tải Gradle lỗi SHA-256, script xóa đúng tệp ZIP cache lỗi để lần sau tải lại. Lần đầu cần Internet để tải Gradle và thư viện ML Kit.
   Để thay key đóng gói, đặt file UTF-8 tên **`gemini-key`** cạnh `build-apk.cmd` (mỗi dòng `project=key`). Gradle tự đọc lại file đó **mỗi lần build**, sau đó tới **`key.txt`** trong thư mục dự án, cuối cùng tải `key.txt` hiện hành từ GitHub nếu chưa có file tại máy. Nếu GitHub tạm không truy cập được, Gradle giữ danh sách asset từ bản trước (nếu có). Không sửa/xóa `key.txt` trên GitHub.
4. Khi build thành công, APK nằm tại **`dist/GameTranslateVI-debug.apk`**. Không dùng APK debug để phát hành lên Play Store.

Script không tự bỏ qua lỗi build và không in thông báo thành công nếu Gradle thất bại.

**Quy trình CI:** PR chỉ chạy bộ test logic JDK (không build APK). Sau khi qua đủ 3 vòng review code và merge vào `main`, GitHub Actions **build APK một lần** ở lượt push `main`, rồi xuất artifact `GameTranslateVI-debug-apk`.
CI ưu tiên `gemini-key` hoặc `key.txt` hiện hành trong repository; nếu không có mới dùng GitHub Actions secret `GAMETRANSLATE_GEMINI_KEYS_B64` (nội dung file mã hóa base64), cuối cùng là danh sách cũ trong lịch sử GitHub. APK phải chứa `assets/gemini-key` mới báo build thành công. Không xóa `key.txt` trên GitHub.

**Khắc phục lỗi `Chua co Android SDK Platform 35`:** Trong **SDK Manager → SDK Platforms**, mở **Android 15.0 (VanillaIceCream)** và chọn **Android SDK Platform 35** (không phải `35-ext14`/`35-ext15`), nhấn **Apply**. Nếu đã cài nhưng script vẫn báo thiếu, khi script hỏi hãy dán chính xác **Android SDK Location**, hoặc từ CMD chạy `build-apk.cmd "F:\UDEMY\Flutter\Android\Sdk"` (đổi đường dẫn cho đúng máy). Script chỉ chấp nhận SDK khi tìm thấy file `platforms\android-35\android.jar`.

## Build bằng Android Studio / Gradle (cách thay thế)

Mở thư mục `apps/game-translate-android` (chứa `settings.gradle`) bằng Android Studio có Android SDK 35, Java 17 và Gradle 8.9; để IDE đồng bộ Gradle (AGP 8.7.3). Chọn `Build > Build APK(s)` hoặc chạy:

Nút **▶ Run** trong Android Studio cũng tự đồng bộ danh sách key trước khi đóng gói/cài lên điện thoại. Không cần chạy `.cmd` trước.

```sh
gradle --no-daemon assembleDebug
```

APK debug sẽ ở `app/build/outputs/apk/debug/app-debug.apk` sau khi **build thành công**. GitHub Actions đã từng build thành công, nhưng bản mới và thao tác thực tế vẫn cần kiểm chứng trên thiết bị Samsung A04s.

## Cách dùng

1. Cài APK và mở **GameTranslate VI**.
2. Chọn **Cho phép hiển thị trên ứng dụng khác**, sau đó quay về app.
3. Chế độ mặc định là **Đúng vị trí**, làm mới bằng nút **⟳ Dịch**; không còn lựa chọn Phụ đề nổi tự động.
4. Bấm **Bắt đầu dịch** rồi cấp quyền **Chia sẻ toàn bộ màn hình** (Android 14+ được yêu cầu chế độ này theo API chính thức).
5. Chờ tải model dịch lần đầu (Wi-Fi hoặc 4G/5G), sau đó mở game và bấm **⟳ Dịch** trên màn hình khi cần làm mới.
6. Muốn dừng: ngay trên game mở **⚙ → ✕ Đóng hẳn**, hoặc kéo thanh thông báo chọn **Dừng dịch**, hoặc quay về app bấm **Dừng**.

### Cấu hình dịch Online (mặc định Gemini Flash-Lite 3.1)

1. Mở ứng dụng: danh sách **tên project — lượt app đã dùng trong ngày / giới hạn cục bộ** tự hiện từ `gemini-key` đóng gói (không lộ API key). Chạm tên project muốn dùng.
2. Từ **3 radio** trong màn chính, chọn **Online — Gemini Flash 2.5** hoặc **Online — Gemini Flash-Lite 3.1**; bấm **Bắt đầu dịch**, cấp quyền chụp màn hình, vào game và bấm **⟳ Dịch** khi cần. App không gửi request khi chỉ mở cài đặt hoặc đổi model/project.
3. Ngay trong game, bấm **⚙** để đổi model, chọn project hoặc chuyển **Offline** (ở cuối danh sách). Nếu muốn luôn dịch offline, chọn **ML Kit Offline** trong app. Số lượt sử dụng do app ghi nhận, không phản ánh các ứng dụng khác hay quota thực tế của Google. APK cá nhân chứa key có thể bị trích xuất, không chia sẻ file APK công khai.

## Thiết bị ưu tiên: Samsung Galaxy A04s (SM-A047)

- Galaxy A04s dùng Exynos 850 và màn hình HD+ 720 × 1600. Dự án đặt `minSdk 26`, không giới hạn ABI, nên có thể tạo APK debug để cài thử trên A04s đang chạy Android 12/13/14. **Chưa xác nhận chạy thực tế trên A04s**.
- Trên điện thoại: vào **Cài đặt → Ứng dụng → GameTranslate VI**, cấp quyền **Xuất hiện trên cùng** (hoặc mục **Truy cập đặc biệt → Xuất hiện trên cùng**). Khi bấm Bắt đầu, chọn chia sẻ **toàn màn hình** nếu điện thoại hỏi.
- Nếu hệ thống dừng app khi chuyển sang game, kiểm tra cài đặt Pin của GameTranslate VI và cho phép chạy nền. Việc này có thể tăng hao pin.
- Chu kỳ quét mặc định ~1,8 giây **cộng** thời gian OCR; dịch có thể hoàn thành sau đó. Với chip Exynos 850, cần đo độ giật game, RAM và nhiệt độ; có thể tăng `SCAN_INTERVAL_MS` hoặc giảm `OCR_SCALE` trong `GameTranslateService.java` để giảm tải (giảm scale quá thấp làm OCR chữ nhỏ kém chính xác).
- `.cmd` chạy trên **Windows có Android Studio/SDK**, không chạy trực tiếp trên A04s. Sau khi build, chuyển file `dist/GameTranslateVI-debug.apk` sang điện thoại rồi cài.

## Quyền riêng tư

Ảnh màn hình được xử lý trong bộ nhớ thiết bị để OCR. Ứng dụng không lưu ảnh và không có chức năng upload ảnh. Mô hình dịch do ML Kit tải từ dịch vụ Google lần đầu; xem điều khoản ML Kit khi phân phối sản phẩm.

## Lộ trình cần kiểm thử trước khi phát hành

Xem checklist chi tiết trong [TESTING.md](TESTING.md); kiểm thử trên máy thật vẫn cần xác nhận.

- Xác nhận cửa sổ overlay duy nhất không chặn thao tác chạm trên Android 12–16.
- Test quyền MediaProjection, chuyển app, xoay màn hình, kết thúc phiên, thu hồi quyền.
- Test font game, co giãn bounding box, định dạng màn hình 16:9/20:9, đặc biệt khi MediaProjection chia sẻ riêng ứng dụng.
- Đo CPU, RAM, pin, độ trễ OCR/translate; tùy chỉnh chu kỳ quét và giới hạn số dòng dịch.

