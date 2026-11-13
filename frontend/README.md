# Frontend BlueMoon

Khung cho React + Vite + TypeScript. Chưa khởi tạo Vite, dependency, router hoặc component ứng dụng.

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

API của feature gọi qua `src/lib/api.ts` khi file này được triển khai. `AuthProvider` giữ một phiên dùng chung; các trang không tạo trạng thái đăng nhập độc lập.

## Cấu hình môi trường

Sao chép `.env.example` thành `.env.local` tại đây khi cấu hình ứng dụng. Đường dẫn API dự kiến là `/api`; Vite cần được cấu hình proxy tới backend ở Phase 1. Việc có biến môi trường chưa tự tạo proxy.

Chỉ đưa dữ liệu được phép công khai vào biến `VITE_*`. Không đặt mật khẩu database hoặc thông tin bí mật tại frontend.

Các lệnh chạy/build/test sẽ được ghi trong README gốc sau khi có `package.json` và đã chạy thử.

Tham chiếu: [hướng dẫn dự án](../BlueMoon_Huong_dan_du_an.md).
