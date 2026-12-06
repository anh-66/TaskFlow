# Quản trị người dùng nền tảng

`platform_role` được lưu trong `auth_db.users` và không được đưa vào JWT; mọi API
`/api/v1/admin/**` kiểm tra lại vai trò và trạng thái ACTIVE trong database.
Admin chỉ xem metadata tài khoản, không có API đọc nội dung tổ chức, project,
task hoặc bình luận.

Auth Service đã có migration V2 và V3, do đó thay đổi quản trị được thêm ở
`V4__admin.sql` thay vì ghi đè hay tái sử dụng V2.

## Khởi tạo admin đầu tiên

Auth Service chỉ tạo tài khoản quản trị đầu tiên khi chưa có user nào mang
`platform_role=SYSTEM_ADMIN` và cả ba biến môi trường sau đều được cấu hình:

- `ADMIN_EMAIL`
- `ADMIN_PASSWORD`
- `ADMIN_DISPLAY_NAME`

Các giá trị trong `.env.example` là ví dụ giả, không dùng trong môi trường thật.
Nếu thiếu biến, service chỉ cảnh báo; nếu email đã thuộc tài khoản thường, service
không tự nâng quyền. Mật khẩu được lưu dưới dạng BCrypt và không được ghi log.

**Đổi mật khẩu ngay sau lần đăng nhập đầu tiên.**

## Khóa tài khoản

Khóa tài khoản sẽ chặn đăng nhập (403) và thu hồi mọi refresh token còn hiệu lực
(refresh trả 401). Access token đã được phát vẫn có thể sử dụng đến khi hết hạn,
tối đa 15 phút; API admin vẫn kiểm tra trạng thái/role hiện tại trong DB.

Thống kê dùng `ADMIN_STATS_TIME_ZONE` để xác định ngày lịch; mặc định là
`Asia/Ho_Chi_Minh`.
