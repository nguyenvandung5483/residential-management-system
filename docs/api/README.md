# Tài liệu API

Đã triển khai: [Phase 1 — nền tảng](./phase-1.md), [Phase 2 — xác thực](./phase-2.md), [Phase 4 — hồ sơ và đổi mật khẩu](./phase-4.md), [Phase 5 — quản lý tài khoản](./phase-5.md).

[Phase 6 — căn hộ](./phase-6.md): danh sách/chi tiết, thêm/sửa, trạng thái và người chịu phí.

[Phase 7 — hộ gia đình và cư dân](./phase-7.md): danh sách/chi tiết hộ, tạo hộ kèm người đại diện trong transaction, đổi đại diện, cư dân và nối căn hộ.

Đặt đặc tả endpoint theo module tại đây khi triển khai. Quy ước ban đầu nằm trong [mục API của hướng dẫn dự án](../../BlueMoon_Huong_dan_du_an.md#7-quy-ước-api-và-dữ-liệu).

Mỗi đặc tả ghi:

- Method, URL, vai trò được phép và điều kiện phiên/CSRF.
- Query/path/body, trường bắt buộc và kiểu dữ liệu.
- Response thành công, phân trang, mã lỗi và ví dụ.
- Quy tắc transaction, chống lặp hoặc dữ liệu bản chụp nếu có.

ID và số thập phân được truyền bằng chuỗi JSON. Tài liệu API phải phản ánh endpoint đã triển khai, phân biệt rõ phần đang đề xuất.
