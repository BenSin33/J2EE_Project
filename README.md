# MangaHub — Hệ thống đọc truyện tranh trực tuyến đa nguồn

Đồ án cuối kỳ môn J2EE. MangaHub cho phép đọc truyện từ hai nguồn — truyện do nhóm dịch tự đăng (lưu ảnh trên Cloudinary) và truyện nhập từ MangaDex — kèm theo dõi tiến độ đọc, tủ sách, đánh giá, bình luận, thông báo chương mới, nạp Xu qua VNPay và trang quản trị.

- **Backend:** 5 microservice Spring Boot 4.1.1 + Spring Cloud 2025.1.2 (Eureka, API Gateway, OpenFeign), Java 21, đóng gói bằng Docker Compose.
- **Frontend:** Next.js 16 (App Router), React 19, TypeScript, Tailwind CSS 4, Zustand.
- **Database:** PostgreSQL trên Supabase (dùng chung cho cả nhóm).

## 1. Kiến trúc

```text
Trình duyệt ──► Next.js :3000 ──► API Gateway :8080 ──┬─► manga-core-service :8081 ──► Supabase PostgreSQL
                                        │              ├─► payment-service :8082   (VNPay Sandbox)
                                        │              └─► notification-mail-service :8083 (Gmail SMTP)
                                        └── Eureka discovery-server :8761 (các service tự đăng ký)
```

| Service | Thư mục | Cổng | Vai trò |
| --- | --- | --- | --- |
| Discovery Server | `discovery-server/` | 8761 | Eureka — đăng ký và tìm kiếm service |
| API Gateway | `api-gateway/` | 8080 | Cổng vào duy nhất của frontend, định tuyến theo đường dẫn |
| Manga Core | `manga-backend-services/` | 8081 | Xác thực JWT / Google OAuth2, truyện, chương, Reader, tiến độ đọc, bookmark, bình luận, đánh giá, Uploader, Crawler MangaDex, quản trị |
| Payment | `payment-service/` | 8082 | Nạp Xu / VIP qua VNPay Sandbox (HMAC-SHA512) |
| Notification & Mail | `notification-mail-service/` | 8083 | Hộp thông báo chương mới, email OTP / chào mừng / biên lai |

Gateway định tuyến: `/api/payment/**`, `/api/v1/payment/**` → Payment; `/api/v1/me/notifications/**` → Notification; còn lại (`/api/auth/**`, `/api/v1/**`, Swagger) → Core.

Chi tiết: [docs/KIEN_TRUC_MICROSERVICE_5_SERVICES.md](docs/KIEN_TRUC_MICROSERVICE_5_SERVICES.md).

### Cấu trúc thư mục

| Thư mục | Nội dung |
| --- | --- |
| `discovery-server/`, `api-gateway/`, `manga-backend-services/`, `payment-service/`, `notification-mail-service/` | Mã nguồn 5 microservice (mỗi service có Dockerfile và Maven Wrapper) |
| `manga-frontend-services/` | Ứng dụng Next.js — xem [README frontend](manga-frontend-services/README.md) |
| `Database/` | `project_database_v2.sql` (schema tham chiếu) và `migrations/` |
| `docs/` | Đặc tả, báo cáo, kịch bản kiểm thử và tài liệu từng chức năng |
| `docker-compose.yml` | Khởi chạy toàn bộ backend |

## 2. Yêu cầu môi trường

| Công cụ | Phiên bản |
| --- | --- |
| Docker Desktop | Có Docker Compose v2; dành khoảng 2 GB RAM cho 5 container |
| Node.js | 20.9 trở lên (npm đi kèm) |
| JDK | 21 — chỉ cần khi chạy test hoặc build backend ngoài Docker |
| Mạng | Kết nối được Supabase, MangaDex, Cloudinary, VNPay Sandbox |

> ⚠️ **Tắt VPN** (ví dụ Proton VPN) khi chạy. Supabase thường cắt kết nối PostgreSQL đến từ IP VPN, khiến core service khởi động lại liên tục với lỗi `PSQLException: The connection attempt failed`.

## 3. Chạy nhanh

**Bước 1 — Backend** (PowerShell tại thư mục gốc, cần Docker Desktop đang chạy):

```powershell
docker compose up --build -d     # lần đầu build mất vài phút
docker compose ps                # chờ 5 container chuyển sang (healthy)
```

**Bước 2 — Frontend** (cửa sổ PowerShell thứ hai):

```powershell
cd manga-frontend-services
npm.cmd ci                       # lần đầu, hoặc khi package-lock.json thay đổi
npm.cmd run dev
```

Mở **http://localhost:3000** và đăng nhập tài khoản quản trị demo **`admin3` / `123456`** (backend tự tạo khi khởi động), hoặc đăng ký tài khoản mới.

> Lần đầu chạy `npm run dev`, Next.js có thể dừng lại để in cảnh báo bảo mật về phiên bản Next.js đang dùng. Chạy lại lệnh là tiếp tục bình thường.

**Dừng hệ thống:** `Ctrl + C` ở cửa sổ Next.js, sau đó `docker compose down`.

### Địa chỉ hữu ích

| Địa chỉ | Nội dung |
| --- | --- |
| http://localhost:3000 | Giao diện người dùng |
| http://localhost:8761 | Eureka Dashboard (4 service phải ở trạng thái `UP`) |
| http://localhost:8080/swagger-ui/index.html | Tài liệu API (OpenAPI) qua Gateway |
| http://localhost:8081/actuator/health | Health check core service (tương tự cho 8082, 8083) |

### Biến môi trường (tùy chọn)

Mặc định hệ thống chạy được ngay. Muốn gửi email thật, đăng nhập Google hoặc đổi cấu hình VNPay:

- **Backend:** sao chép `.env.docker.example` thành `.env` ở thư mục gốc và điền `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` (App Password Gmail), `GOOGLE_CLIENT_ID`, `VNPAY_*`. Bật `NOTIFICATIONS_WORKER_ENABLED=true` để gửi thông báo chương mới.
- **Frontend:** tạo `manga-frontend-services/.env.local` nếu cần — `NEXT_PUBLIC_API_URL` (mặc định `http://localhost:8080/api/v1`) và `NEXT_PUBLIC_GOOGLE_CLIENT_ID`.

Không commit file `.env` / `.env.local`, và không đặt mật khẩu hay secret vào biến `NEXT_PUBLIC_*` vì chúng bị đưa vào mã chạy trên trình duyệt.

## 4. Chức năng theo vai trò

| Vai trò | Chức năng chính | Trang |
| --- | --- | --- |
| **Khách** | Trang chủ (Hero, Truyện mới cập nhật, Top Trending), tìm kiếm / lọc thể loại, xem chi tiết truyện, đọc chương, xem bình luận và điểm đánh giá | `/`, `/manga/[id]`, `/chapter/[chapterId]` |
| **Độc giả** (`ROLE_USER`) | Đăng ký / đăng nhập / Google OAuth2 / quên mật khẩu bằng OTP; tự lưu và khôi phục tiến độ đọc, nút *Đọc tiếp*; lịch sử đọc; tủ sách theo dõi; đánh giá 1–5 sao; bình luận, trả lời, gắn nhãn spoiler; thông báo chương mới; nạp Xu / VIP qua VNPay | `/history`, `/library`, `/notifications`, `/payment` |
| **Nhóm dịch / Uploader** (mọi tài khoản đã đăng nhập) | Quản lý truyện của mình, tải ảnh bìa, đăng chương (ảnh lẻ hoặc `.zip`, tự chuyển WebP khi lưu lên Cloudinary), nhập truyện và đồng bộ chương từ MangaDex; truyện mới chờ Moderator duyệt | `/uploader/**` |
| **Kiểm duyệt viên** (`ROLE_MODERATOR`) | Thống kê tổng quan, duyệt truyện, xử lý báo cáo chương lỗi, khóa / tắt tiếng người dùng, quản lý thể loại | `/admin/**` |
| **Quản trị viên** (`ROLE_ADMIN`) | Toàn quyền của Moderator + phân quyền người dùng, xóa truyện, cấu hình giao diện, giám sát hạ tầng, Crawler MangaDex | `/admin/**`, `/crawler` |

**Trình đọc truyện:** chế độ cuộn dọc hoặc từng trang, chỉnh độ rộng trang, chuyển chương bằng nút / ô chọn / phím `←` `→`, thanh tiến độ, tải trước chương kế tiếp. Cài đặt đọc lưu trên trình duyệt; tiến độ đọc lưu theo tài khoản.

## 5. Kiểm thử và build

Backend (từng service có Maven Wrapper riêng; ví dụ với core service):

```powershell
cd manga-backend-services
.\mvnw.cmd test               # cần kết nối được Supabase
.\mvnw.cmd clean package
```

Frontend:

```powershell
cd manga-frontend-services
npm.cmd run lint
npm.cmd run build
```

Kịch bản kiểm thử end-to-end theo từng luồng: [docs/KICH_BAN_TEST_VA_HUONG_DAN_CHAY.md](docs/KICH_BAN_TEST_VA_HUONG_DAN_CHAY.md).

## 6. Database

Hệ thống dùng database Supabase chung của nhóm, đã có sẵn schema và dữ liệu. Thông tin kết nối khai báo trong `application.properties` của từng service.

Khi dựng database mới: `Database/project_database_v2.sql` chỉ là **schema tham chiếu** (không chạy toàn bộ được vì thứ tự constraint); chạy các file trong `Database/migrations/` theo thứ tự số. Backend đặt `spring.jpa.hibernate.ddl-auto=none` nên không tự tạo bảng.

## 7. Lỗi thường gặp

| Hiện tượng | Cách xử lý |
| --- | --- |
| `docker compose` báo `cannot find ... dockerDesktopLinuxEngine` | Docker Desktop chưa chạy — mở Docker Desktop rồi chạy lại |
| Core service `unhealthy` / khởi động lại liên tục, log có `PSQLException` hoặc `Read timed out` | Tắt VPN, kiểm tra mạng tới Supabase, rồi `docker compose restart manga-core-service payment-service notification-mail-service` |
| Gateway trả `503` | Service đích chưa đăng ký với Eureka — chờ thêm hoặc xem http://localhost:8761 |
| Xem log một service | `docker compose logs --tail=80 manga-core-service` |
| PowerShell chặn `npm.ps1` | Dùng `npm.cmd` như trong tài liệu |
| `npm run dev` dừng với cảnh báo bảo mật Next.js | Chạy lại lệnh |
| Ảnh chương MangaDex không hiển thị | Ảnh đi qua proxy của backend; dùng nút *Thử lại ảnh* hoặc kiểm tra kết nối tới MangaDex |
| Lỗi CORS trên trình duyệt | Frontend phải chạy đúng `http://localhost:3000` |

## 8. Tài liệu

| Tài liệu | Nội dung |
| --- | --- |
| [Dac_ta_chuc_nang_Manga_v1_2.docx](docs/Dac_ta_chuc_nang_Manga_v1_2.docx) | Đặc tả chức năng |
| [BAO_CAO_TONG_HOP_DO_AN_CUOI_KY.md](docs/BAO_CAO_TONG_HOP_DO_AN_CUOI_KY.md) | Báo cáo tổng hợp đồ án |
| [KIEN_TRUC_MICROSERVICE_5_SERVICES.md](docs/KIEN_TRUC_MICROSERVICE_5_SERVICES.md) | Kiến trúc microservice và Docker |
| [KICH_BAN_TEST_VA_HUONG_DAN_CHAY.md](docs/KICH_BAN_TEST_VA_HUONG_DAN_CHAY.md) | Hướng dẫn chạy và kịch bản kiểm thử |
| [BAO_CAO_TINH_NANG_1_3_5_OAUTH_VNPAY_EMAIL.md](docs/BAO_CAO_TINH_NANG_1_3_5_OAUTH_VNPAY_EMAIL.md) | Google OAuth2, VNPay, Spring Email |
| [ENTITY_DTO_EXPLANATION.md](docs/ENTITY_DTO_EXPLANATION.md) | Giải thích entity và DTO |
| [uc09-account-integration.md](docs/uc09-account-integration.md), [reader-api-sample.md](docs/reader-api-sample.md) | Reader và tiến độ đọc |
| [bookmark-library.md](docs/bookmark-library.md), [comments.md](docs/comments.md), [rating.md](docs/rating.md), [notifications.md](docs/notifications.md) | Tủ sách, bình luận, đánh giá, thông báo |
