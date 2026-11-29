# MangaHub — Frontend (Next.js)

Giao diện người dùng của MangaHub. Hướng dẫn chạy toàn bộ hệ thống (backend Docker + frontend) nằm ở [README gốc](../README.md).

**Công nghệ:** Next.js 16 (App Router, Turbopack), React 19, TypeScript, Tailwind CSS 4, Zustand (lưu phiên đăng nhập), Axios, lucide-react.

## Chạy

Cần backend đang chạy (API Gateway ở `http://localhost:8080`) và Node.js 20.9 trở lên.

```powershell
npm.cmd ci          # cài thư viện theo package-lock.json
npm.cmd run dev     # http://localhost:3000
```

| Lệnh | Mục đích |
| --- | --- |
| `npm.cmd run dev` | Chạy môi trường phát triển |
| `npm.cmd run lint` | Kiểm tra ESLint |
| `npm.cmd run build` | Build production (kiểm tra luôn TypeScript) |
| `npm.cmd run start` | Chạy bản đã build |

### Biến môi trường (`.env.local`, tùy chọn)

| Biến | Mặc định | Ý nghĩa |
| --- | --- | --- |
| `NEXT_PUBLIC_API_URL` | `http://localhost:8080/api/v1` | Địa chỉ API Gateway |
| `NEXT_PUBLIC_GOOGLE_CLIENT_ID` | — | Client ID cho nút đăng nhập Google |

## Cấu trúc thư mục

| Thư mục | Nội dung |
| --- | --- |
| `app/` | Các trang theo App Router (xem bảng bên dưới) |
| `components/common/` | Navbar, Footer, thanh tìm kiếm, đổi giao diện sáng/tối |
| `components/home/` | Trang chủ: Hero, Truyện mới cập nhật, Top Trending, khám phá thể loại |
| `components/manga/` | Trang chi tiết truyện: Hero, nút Đọc tiếp, danh sách chương, đánh giá |
| `components/reader/` | Trình đọc: khung trang ảnh, thanh công cụ, hộp cài đặt, lưu tiến độ |
| `components/comments/`, `library/`, `notifications/` | Bình luận, theo dõi truyện / tủ sách, chuông thông báo |
| `components/uploader/` | Form truyện, upload chương, nhập từ MangaDex |
| `lib/` | Gọi API (`api.ts`, `axiosClient.ts`, `adminApi.ts`, `uploaderApi.ts`), cài đặt đọc (`readerSettings.ts`), nhãn hiển thị |
| `store/` | `authStore.ts` — người dùng và JWT, lưu trong `localStorage` |
| `types/` | Kiểu dữ liệu TypeScript dùng chung |

Các request cần đăng nhập tự gắn header `Authorization: Bearer <JWT>` từ `authStore`. Khi backend trả `401` (token hết hạn), phiên đăng nhập bị xóa.

## Các trang

| Đường dẫn | Trang | Quyền |
| --- | --- | --- |
| `/` | Trang chủ | Mọi người |
| `/login`, `/register` | Đăng nhập (kèm Google OAuth2, quên mật khẩu OTP), đăng ký | Khách |
| `/manga/[id]` | Chi tiết truyện, đánh giá, theo dõi, danh sách chương, bình luận | Mọi người |
| `/chapter/[chapterId]` | Trình đọc chương | Mọi người (lưu tiến độ cần đăng nhập) |
| `/history`, `/library`, `/notifications` | Lịch sử đọc, tủ sách, hộp thông báo | Đã đăng nhập |
| `/payment`, `/payment/result` | Ví Xu, nạp qua VNPay, kết quả giao dịch | Đã đăng nhập |
| `/uploader/**` | Uploader Studio — chỉ quản lý truyện của chính tài khoản | Đã đăng nhập |
| `/admin/**` | Trang quản trị | Moderator, Admin |
| `/crawler` | Công cụ cào MangaDex | Admin |

## Trình đọc truyện

- **Chế độ đọc:** cuộn dọc hoặc từng trang (bấm nửa trái / phải ảnh để lật); độ rộng Vừa / Rộng / Toàn màn hình; bật tắt khoảng cách trang. Cài đặt lưu trong `localStorage` (khóa `reader-settings`).
- **Điều hướng:** nút chương trước / sau, ô chọn chương, khung *Hết chương* ở cuối chương.
- **Phím tắt:** `←` `→` chuyển chương (cuộn dọc) hoặc lật trang (từng trang); `Home` / `End` về trang đầu / cuối; `Esc` đóng hộp cài đặt. Phím tắt không hoạt động khi đang gõ trong ô nhập liệu.
- **Tiến độ:** tự lưu vị trí sau khi dừng cuộn khoảng 0,8 giây và lưu lần cuối khi rời trang; mở lại chương sẽ cuộn tới đúng trang. Trang chi tiết truyện hiện nút *Đọc tiếp* và đánh dấu chương đã đọc.
- **Tải trước:** khi đọc được khoảng 70% chương, tải sẵn các trang đầu của chương kế tiếp.
- **Chương demo:** `/chapter/33333333-3333-4333-8333-333333333333` dùng tiến độ theo phiên trình duyệt (không cần đăng nhập) và có nút *Tự động cuộn* để kiểm thử. Ở chương thường, thêm `?debug` vào URL để hiện nút này.

## Lưu ý

- Thư mục này dùng Next.js 16 — một số API khác các phiên bản trước (ví dụ `params` của trang động là `Promise`). Tài liệu đúng phiên bản nằm trong `node_modules/next/dist/docs/`.
- `next dev` tự ghi thêm một đoạn hướng dẫn vào `AGENTS.md`; đây là hành vi mặc định của Next.js.
