# Tích hợp token đăng nhập — 19/10/2026

Bookmark, ReadingProgress, Comment, Rating và Notification đều gọi chung `ReadingProgressService.currentUser`. Service chỉ chấp nhận principal `User` do `JwtAuthenticationFilter` tạo sau khi kiểm tra chữ ký/hạn token và tải người dùng từ database. UUID lấy từ `User.id`; JWT hiện dùng username làm subject, không nên parse subject thành UUID. Đã bỏ fallback nhận chuỗi UUID từ tên principal. Người dùng bị ban hoặc không còn trong database không được thao tác.

Frontend hiện đã gửi Bearer token từ authStore cho API cá nhân, danh sách bình luận và rating. Không gửi userId trong payload. Đã thêm PATCH vào CORS để sửa bookmark/bình luận và đánh dấu thông báo. Tắt Reader demo mặc định trong application.properties; các endpoint demo chỉ tồn tại khi chủ động bật cấu hình demo, không phải nơi kiểm thử lịch sử tài khoản.

## Migration Supabase

Đã thử chạy ba file theo thứ tự bằng JDBC với datasource hiện tại. Kết nối thất bại với SQLState 08001, nguyên nhân SocketTimeoutException; chưa có migration nào được chạy trong lần thử này. Cần kiểm tra kết nối/pooler, host/port hoặc trạng thái project. Không có thay đổi thông tin đăng nhập.

Có thể chạy trực tiếp trong Supabase Dashboard → project nhóm → SQL Editor, theo thứ tự:

1. `Database/migrations/001_bookmark_notifications.sql`
2. `Database/migrations/002_comments_soft_delete_and_mute.sql`
3. `Database/migrations/003_chapter_notifications.sql`

Các file dùng IF NOT EXISTS cho cột/bảng/index. Migration 003 đánh dấu chương cũ đã published để tránh gửi thông báo lịch sử. Sau khi chạy, xác nhận cột mới có mặt và khởi động lại backend.

## Kiểm thử tài khoản thật

Backend chưa chạy ở localhost:8080 lúc kiểm tra. Chưa kiểm thử đăng nhập hoặc lưu lịch sử trên Supabase thật vì kết nối database timeout. Không coi unit test là bằng chứng kiểm thử database thật.

Khi backend/database hoạt động và có UUID truyện/chương thật đang công khai, chạy từ thư mục gốc:

```powershell
.\scripts\test-reading-history.ps1 -MangaId '<UUID truyện thật>' -ChapterId '<UUID chương thật>'
```

Script tạo một tài khoản kiểm thử riêng qua API đăng ký, đăng nhập để nhận JWT, kiểm tra `/api/auth/me`, lưu/cập nhật tiến độ, đăng nhập lại rồi kiểm tra tiến độ và lịch sử. Không in mật khẩu/token. Script giữ tài khoản và lịch sử kiểm thử trong database để kiểm tra; tên tài khoản có tiền tố `history_test_`. Không ghi đè lịch sử của tài khoản khác. Mỗi lần chạy tạo tài khoản mới, chỉ chạy khi có dữ liệu chương hợp lệ.

Kiểm tra giao diện bổ sung: đăng nhập trên frontend → mở chương thật → cuộn sang trang khác → chờ debounce → mở `/history` → tải lại để xác nhận vị trí. Đăng xuất hoặc dùng token sai phải bị từ chối ở các API cá nhân; tài khoản khác không thấy lịch sử của tài khoản kiểm thử.

## Kiểm tra tự động đã chạy

39 test backend thành công, gồm kiểm tra principal User thật, ban, từ chối principal chuỗi UUID và User chưa có ID. Đây là test dùng mock, không kết nối Supabase.
