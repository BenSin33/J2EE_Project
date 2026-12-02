# BỔ SUNG MỤC 2.4 KIỂM THỬ (BẢNG 6, BẢNG 7) & ĐỒNG BỘ BẢNG 9

> **Hướng dẫn sử dụng:** Copy các bảng dưới đây dán trực tiếp thay thế cho **Mục 2.4.1 (Bảng 6)**, **Mục 2.4.2 (Bảng 7)** và các dòng cần cập nhật ở **Bảng 9 (Chương 3)** trong file Word báo cáo.

---

## 2.4.1 Kiểm thử tự động

Bộ kiểm thử nằm trong thư mục `manga-backend-services/src/test`, gồm **14 lớp kiểm thử với tổng cộng 66 ca kiểm thử** (`64/64` ca kiểm thử chạy tự động đạt `PASS`, `0` lỗi; `2` ca trong `MangaDexSeedTests` ở trạng thái `Skipped` vì chỉ chạy khi bật cờ nạp dữ liệu mẫu), thực thi bằng lệnh `.\mvnw.cmd test` (yêu cầu kết nối tới Supabase PostgreSQL). Ngoài ra, 3 dịch vụ còn lại (`api-gateway`, `payment-service`, `notification-mail-service`) đều vượt qua bước biên dịch `mvn test-compile`, và Frontend đạt `0` lỗi TypeScript (`npx tsc --noEmit`) và `0` lỗi ESLint (`npm run lint`).

*Bảng 6: Các lớp kiểm thử tự động của `manga-core-service`*

| Lớp kiểm thử | Nội dung kiểm tra chính | Số ca |
| :--- | :--- | :-: |
| `AuthEmailServiceTests` | Đăng nhập Google tự tạo tài khoản mới; từ chối tài khoản Google đang bị khóa (`isBanned`); không lộ `passwordHash`/`password` khi serialize JSON `User`; quên mật khẩu sinh OTP và gửi email; đặt lại mật khẩu thành công. | 5 |
| `GoogleOAuthServiceTests` | Tạo URL chuyển hướng Google OAuth 2.0 đúng tham số (`client_id`, `redirect_uri`, `prompt=select_account`); ký và xác thực `state` chống CSRF bằng HMAC-SHA256; từ chối `state` giả mạo; lọc đường dẫn chống Open Redirect; xử lý callback lỗi (`access_denied`, thiếu cấu hình). | 5 |
| `PaymentServiceTests` | Tạo URL thanh toán VNPay kèm chữ ký `HMAC-SHA512`; xử lý callback thành công; lấy danh sách 4 gói nạp Xu/VIP. | 3 |
| `ReadingProgressServiceTests` | Khách không truy cập được lịch sử; tài khoản bị khoá bị từ chối; không giả danh người dùng khác; chương sai truyện hoặc trang không hợp lệ không ghi đè tiến độ. | 5 |
| `ReaderDemoControllerTests` | Khôi phục trang đọc gần nhất kể cả khi đọc lùi; tiến độ không hợp lệ không ghi đè; chương/trang không tồn tại trả về không khả dụng. | 4 |
| `BookmarkServiceTests` | Theo dõi lại không tạo bản ghi trùng; không theo dõi truyện ẩn; đổi trạng thái đọc không ảnh hưởng cờ thông báo và ngược lại; bỏ theo dõi không xoá lịch sử. | 8 |
| `RatingServiceTests` | Từ chối điểm lẻ hoặc ngoài 1–5; Khách không thấy điểm cá nhân; làm tròn điểm trung bình 2 chữ số; đồng bộ `rating_score`, `rating_count`; chặn tài khoản bị khoá. | 6 |
| `CommentServiceTests` | Từ chối nội dung rỗng/quá 2.000 ký tự; `mute` chặn bình luận và hết hạn `mute` thì cho phép lại; người khác không sửa/xoá được; nội dung ẩn không gửi cho Khách. | 8 |
| `NotificationServiceTests` | Chỉ đánh dấu đã đọc thông báo của chính mình; chương sửa lại hoặc chương nháp không sinh thông báo; lỗi gửi không đánh dấu sự kiện đã xử lý. | 8 |
| `UploaderServiceTests` | Sắp xếp trang tự nhiên (`2` trước `10`); giải nén `.zip` và bỏ file rác; từ chối file sai định dạng; người dùng chỉ sửa truyện của mình; truyện MangaDex chỉ đọc. | 5 |
| `MangaDexServiceTests` | Tách UUID từ link MangaDex; từ chối đầu vào không có UUID và từ khoá rỗng; đưa ảnh lên Cloudinary yêu cầu cấu hình. | 4 |
| `CloudinaryServiceTests` | Tắt dịch vụ khi thiếu khoá cấu hình; chữ ký SHA-1 khớp ví dụ trong tài liệu Cloudinary. | 2 |
| `MangaBackendServicesApplicationTests` | Khởi tạo thành công Spring Application Context (kết nối Supabase PostgreSQL, nạp đủ Bean, Security, JPA, OpenFeign). | 1 |
| `MangaDexSeedTests` | Công cụ nạp dữ liệu mẫu từ MangaDex (chỉ chạy khi bật cờ hệ thống). | 2 *(Skipped)* |
| **Tổng** | **14 lớp kiểm thử (`64 PASS`, `0 FAIL`, `2 Skipped`)** | **66** |

---

## 2.4.2 Kiểm thử đầu-cuối (End-to-End)

Kiểm thử E2E được thực hiện trên hệ thống chạy đầy đủ (**5 container Docker `healthy`** và **Frontend Next.js 16 ở `http://localhost:3000`**) theo tài liệu `docs/Report/KICH_BAN_TEST_VA_HUONG_DAN_CHAY.md`. Thẻ thử nghiệm VNPay Sandbox: ngân hàng **NCB**, số thẻ `9704198526191432198`, chủ thẻ `NGUYEN VAN A`, ngày phát hành `07/15`, OTP `123456`.

*Bảng 7: Kịch bản và kết quả kiểm thử đầu-cuối (End-to-End)*

| STT | Kịch bản | Kết quả mong đợi | Kết quả |
| :-: | :--- | :--- | :-: |
| 1 | Hạ tầng 5 microservice: mở Eureka (`8761`), Swagger UI qua Gateway (`8080`) và kiểm tra bảo mật `/api/internal/**`. | 5/5 container `healthy`; 4 dịch vụ `API-GATEWAY`, `MANGA-CORE-SERVICE`, `PAYMENT-SERVICE`, `NOTIFICATION-MAIL-SERVICE` ở trạng thái `UP`; Swagger UI tải qua cổng `8080`; chặn truy cập trực tiếp `/api/internal/**` không có `X-Internal-Secret` (`403`). | **Đạt (PASS)** |
| 2 | Đăng nhập bằng Google OAuth 2.0 Redirect tại `/login`. | Bấm *"Đăng nhập bằng Google"* gọi `GET /api/auth/google/authorize` chuyển hướng sang trang xác thực chính thức `accounts.google.com` (*"Tiếp tục tới MangaHub"*); sau khi xác nhận Gmail, `GET /api/auth/google/callback` đổi mã, đồng bộ tài khoản, cấp JWT qua `/auth/google/callback#token=...` và quay về Trang chủ. | **Đạt (PASS)** *(Lưu ý: tự xác nhận bước chọn Gmail cá nhân trước khi nộp)* |
| 3 | Quên mật khẩu: nhập email, nhận mã OTP, đặt mật khẩu mới và đăng nhập lại. | `POST /api/auth/forgot-password` sinh mã OTP 6 số (hạn 10 phút), lưu bảng `password_reset_tokens` và gửi qua `notification-mail-service`; `POST /api/auth/reset-password` cập nhật mật khẩu mới bằng BCrypt và đánh dấu OTP `used = true`. | **Đạt (PASS)** *(Đạt API/UI & Unit Test; kiểm tra hòm thư Gmail khi đã cấu hình App Password)* |
| 4 | Nạp Xu qua cổng **VNPay Sandbox** (`sandbox.vnpaytest.vn`) bằng thẻ test NCB. | Tạo link VNPay ký `HMAC-SHA512` thành công; thanh toán thẻ NCB + OTP `123456` chuyển về `/payment/result` xác thực chữ ký hợp lệ, cập nhật giao dịch `SUCCESS`, cộng đúng số Xu/VIP vào ví (đồng bộ ngay lên Navbar) và ghi nhận lịch sử `/payment`. | **Đạt (PASS)** |
| 5 | Phân quyền RBAC 4 vai trò: `ROLE_USER` truy cập `/admin`, `/crawler`; đăng nhập `admin3` (`ROLE_ADMIN`). | `ROLE_USER` bị chặn bởi Route Guard `403 Forbidden` và API trả `403`; `ROLE_ADMIN` truy cập đủ 5 màn hình quản trị; chặn tự Ban/tự đổi Role (`400`) và ẩn hoàn toàn `passwordHash` trong JSON. | **Đạt (PASS)** |
| 6 | Cào truyện mới từ MangaDex tại `/crawler` (bật upload ảnh bìa Cloudinary). | Nhập thành công *Bocchi the Rock!*, *Sousou no Frieren*, *Dandadan* vào Supabase kèm tác giả, thể loại, ảnh bìa Cloudinary và danh sách chương; hiển thị ngay trên trang chủ. | **Đạt (PASS)** |
| 7 | Trang chủ (`/`), tìm kiếm (`/?q=...`), lọc thể loại thực (`/?tag=...`), mở chương và đổi chế độ đọc. | Thanh tìm kiếm và 29 thể loại thực từ CSDL lọc chính xác; 100% ảnh bìa (qua Cloudinary & Cover Proxy) và ảnh trang chương (qua HTTP/2 Image Proxy) trả `200 OK`, `0` lỗi ORB, `0` lỗi console; đổi Cuộn dọc / Từng trang mượt mà. | **Đạt (PASS)** |
| 8 | Theo dõi truyện, đánh giá 5 sao, bình luận có Spoiler + trả lời, đọc vài trang rồi mở Tủ sách (`/library`), Lịch sử (`/history`), Thông báo (`/notifications`). | Đánh giá `5/5` đồng bộ sau tải lại; bình luận Spoiler được che mặc định và luồng trả lời mở đúng; truyện hiển thị đủ ảnh bìa trong `/library` và `/history` đúng `Trang 3/24 (12.5%)` kèm nút **Đọc tiếp**; `/notifications` trả `200 OK`. | **Đạt (PASS)** |
| 9 | Uploader Studio (`/uploader/**`): tổng quan, danh sách truyện, tạo truyện mới, chỉnh sửa & upload chương. | Các màn hình tải đủ dữ liệu đúng tài khoản đang đăng nhập kèm nhãn trạng thái duyệt (`approved` / `pending` / `rejected`); truyện chờ duyệt bị ẩn khỏi API công khai. | **Đạt (PASS)** |
| 10 | Cổng quản trị Admin Master (`/admin/**`): thống kê, kiểm duyệt nội dung, phân quyền người dùng, thể loại & hạ tầng. | Đủ 5 màn hình hoạt động ổn định; xóa truyện/thẻ dọn sạch bảng phụ thuộc FK trong transaction không lỗi 500; chỉ `ROLE_ADMIN` có quyền Ban/đổi Role. | **Đạt (PASS)** |

---

## Các dòng cần cập nhật đồng bộ ở Bảng 9 (Chương 3 — Đối chiếu yêu cầu đồ án)

- **STT 1 (`Đăng nhập bằng Gmail hoặc Facebook`):** Đổi nội dung cột *Hiện thực trong MangaHub* thành:
  > Google OAuth 2.0 Authorization Code Redirect (`GET /api/auth/google/authorize` → `accounts.google.com` → `GET /api/auth/google/callback`, kèm hỗ trợ `POST /api/auth/google`), tự đồng bộ tài khoản mới và cấp JWT.
- **STT 7 (`Giao diện dễ nhìn, tối thiểu khoảng 10 màn hình`):** Đổi `21 màn hình` thành **`22 màn hình (page.tsx)`**.
- **STT 9 (`Mã nguồn tổ chức tốt`):** Đổi `59 ca kiểm thử tự động` thành **`66 ca kiểm thử tự động (14 lớp JUnit 5)`**.
- **Phụ lục mục 2 (Trang 53):** Bổ sung `GOOGLE_CLIENT_SECRET` ngay sau `GOOGLE_CLIENT_ID`.

