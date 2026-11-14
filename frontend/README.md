# Frontend BlueMoon

React + Vite + TypeScript đã khởi tạo. `/` giữ trang kiểm tra Phase 1; `/login` đăng nhập thật và `/dashboard` là trang tổng quan tạm có nút đăng xuất. `AuthProvider` tại `features/auth/hooks/` kiểm tra phiên khi tải trang, nối CSRF/login/logout và xử lý phiên không hợp lệ. React Router 7.18.5 dùng BrowserRouter, Routes/Outlet, Link/NavLink và ProtectedRoute theo vai trò; AppLayout chứa sidebar/header cho trang nội bộ. Xem [kết quả Phase 3](../docs/testing/phase-3.md).

`/profile` xem/sửa hồ sơ và đổi mật khẩu (Phase 4). `/users` dành cho ADMIN để tìm/lọc/phân trang, cấp tài khoản, sửa liên hệ, đổi vai trò và khóa/mở bằng hộp xác nhận (Phase 5). STAFF không thấy menu tài khoản; backend cũng kiểm tra quyền. Xem [kiểm thử Phase 5](../docs/testing/phase-5.md).

## Cách đặt mã nguồn

| Thư mục | Nội dung |
| --- | --- |
| `public/` | Tài nguyên cần truy cập trực tiếp |
| `src/app/` | Router, route bảo vệ và cấu hình ứng dụng |
| `src/app/providers/` | Provider phiên đăng nhập và trạng thái dùng chung |
| `src/layouts/` | AppLayout, Sidebar, Header |
| `src/components/ui/` | Component UI thực sự dùng nhiều feature |
| `src/features/` | Mã nguồn riêng của từng chức năng |
| `src/lib/` | API client và định dạng tiền/ngày/diện tích |
| `src/assets/` | Hình ảnh và icon được import |
| `src/styles/` | CSS và biến giao diện dùng chung |

Các feature đã có chỗ đặt: `auth`, `profile`, `users`, `apartments`, `households`, `residents`, `residence`, `fees`, `invoices`, `payments`, `receipts`, `contributions`, `reports`, `dashboard`.

Khi triển khai một feature, tạo dần `pages/`, `components/`, `api/`, `hooks/`, `types/` theo nhu cầu. Khung `auth/` và `apartments/` đã có các thư mục mẫu để bắt đầu.

API của feature gọi qua `src/lib/api.ts`, đã hỗ trợ cookie, lỗi HTTP/mạng, hủy request và response không có body. Lỗi `UNAUTHENTICATED` thông báo cho AuthProvider xóa trạng thái phiên. Không lưu mật khẩu hoặc cookie phiên trong localStorage.

Bộ UI dùng chung tại `src/components/ui/`: Button, Input, Badge, Table, Pagination, Modal/ConfirmDialog và PageState. Tiền/ngày/diện tích dùng `src/lib/format.ts`; test bằng `scripts/frontend.ps1 -Task test:format` từ gốc repo. Trang mẫu `/dev/ui` chỉ có khi chạy Vite dev, yêu cầu ADMIN và không thay đổi dữ liệu thật; không đưa vào menu nghiệp vụ hoặc production build.

## Cấu hình môi trường

Sao chép `.env.example` thành `.env.local` hoặc chạy setup local ở README gốc. Frontend gọi `/api`; `vite.config.ts` proxy tới `API_PROXY_TARGET`, mặc định `http://127.0.0.1:8080`. Server local chạy ở `127.0.0.1:5173`, không tự chuyển port khi cổng bận.

Chỉ đưa dữ liệu được phép công khai vào biến `VITE_*`. Không đặt mật khẩu database hoặc thông tin bí mật tại frontend.

Tại gốc repo, dùng `scripts/frontend.ps1 -Task install|dev|typecheck|build|preview` theo [README gốc](../README.md). Script ưu tiên Node portable của dự án. Nếu Node hệ thống đáp ứng `engines` trong package.json, cũng có thể chạy các npm script trực tiếp từ thư mục này.

`preview` không có dev proxy API. Trang Phase 1 gọi endpoint chỉ có ở profile backend `dev`, không phải giao diện production hoặc dashboard nghiệp vụ.

Tham chiếu: [hướng dẫn dự án](../BlueMoon_Huong_dan_du_an.md).
