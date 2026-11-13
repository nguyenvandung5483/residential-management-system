# BlueMoon — Cấu trúc thư mục dự án

> Công nghệ: React + Vite + TypeScript, Java Spring Boot, MySQL.
> Ngày tạo: 14/11/2026.
> Mục tiêu: tổ chức mã nguồn theo chức năng để triển khai lần lượt các trang trong kế hoạch BlueMoon.

## 1. Nguyên tắc tổ chức

- Dùng một Git repository tên `bluemoon`, chứa cả frontend, backend và tài liệu.
- Tách frontend và backend thành hai ứng dụng có cấu hình, dependency và cách chạy riêng.
- Chia code trong mỗi ứng dụng theo chức năng: đăng nhập, căn hộ, cư dân, hóa đơn, thu tiền...
- Chỉ tạo thư mục khi bắt đầu dùng đến; không cần tạo trước toàn bộ file của tất cả module.
- Frontend xử lý giao diện và gọi API. Backend kiểm tra quyền, xử lý nghiệp vụ và truy cập MySQL.
- Mỗi hóa đơn chỉ thanh toán đủ 100% trong một lần. Hệ thống chỉ có trạng thái hóa đơn `UNPAID` và `PAID`; không có module công nợ hoặc trả góp.

## 2. Cấu trúc ngoài cùng

Các đường dẫn dưới đây được tính từ thư mục dự án `bluemoon/`.

| Đường dẫn | Nội dung |
| --- | --- |
| `frontend/` | Ứng dụng React và cấu hình frontend |
| `backend/` | Ứng dụng Java Spring Boot và cấu hình backend |
| `database/` | Script tạo database, dữ liệu mẫu và hướng dẫn sử dụng |
| `docs/` | ERD, tài liệu API, giao diện mẫu, kiểm thử và báo cáo |
| `README.md` | Tổng quan, yêu cầu môi trường, hướng dẫn chạy toàn bộ dự án |
| `.gitignore` | Các file sinh tự động và cấu hình riêng không đưa vào Git |

## 3. Cấu trúc frontend

### 3.1. Các thư mục và file chính

| Đường dẫn trong `frontend/` | Nội dung |
| --- | --- |
| `public/` | Tài nguyên tĩnh cần truy cập trực tiếp |
| `src/app/router.tsx` | Khai báo đường dẫn và trang tương ứng |
| `src/app/providers/` | Cung cấp trạng thái đăng nhập và dữ liệu dùng chung cho ứng dụng |
| `src/layouts/` | Khung trang quản trị, sidebar và header |
| `src/components/ui/` | Component giao diện dùng chung: Button, Input, Table, Modal, Pagination |
| `src/features/` | Code riêng của từng chức năng |
| `src/lib/api.ts` | Cấu hình địa chỉ backend, gọi API và xử lý lỗi chung |
| `src/lib/format.ts` | Định dạng tiền Việt Nam, ngày tháng và diện tích |
| `src/assets/` | Logo, hình ảnh và icon được import vào code |
| `src/styles/` | CSS dùng chung và biến giao diện |
| `src/main.tsx` | Điểm khởi động React |
| `index.html` | Trang HTML gốc của ứng dụng Vite |
| `package.json` | Dependency và lệnh chạy/build frontend |
| `vite.config.ts` | Cấu hình Vite |
| `tsconfig.json` | Cấu hình TypeScript |
| `.env.example` | Mẫu biến môi trường frontend, ví dụ địa chỉ API |

Giữ các file cấu hình do công cụ khởi tạo dự án tạo ra; tên hoặc số lượng file TypeScript có thể khác theo cấu hình đã chọn.

### 3.2. Các module trong `src/features/`

| Module | Trang/chức năng chính |
| --- | --- |
| `auth/` | Đăng nhập, đăng xuất và kiểm tra phiên |
| `profile/` | Hồ sơ cá nhân và đổi mật khẩu |
| `users/` | Danh sách, cấp tài khoản, đổi quyền và khóa/mở tài khoản |
| `apartments/` | Danh sách, form thêm/sửa và chi tiết căn hộ |
| `households/` | Hộ gia đình, người đại diện và danh sách thành viên của hộ |
| `residents/` | Danh sách, form và thông tin cư dân |
| `residence/` | Tạm trú, tạm vắng và lịch sử biến động |
| `fees/` | Danh mục phí, kỳ thu và cấu hình đơn giá |
| `invoices/` | Xem trước, phát hành, danh sách và chi tiết hóa đơn |
| `payments/` | Màn hình xác nhận thu đủ tiền hóa đơn |
| `contributions/` | Đợt vận động và ghi nhận đóng góp tự nguyện |
| `receipts/` | Danh sách, bộ lọc và chi tiết phiếu thu |
| `reports/` | Thống kê và báo cáo |
| `dashboard/` | Trang tổng quan, thẻ số liệu và hoạt động gần đây |

### 3.3. Cấu trúc bên trong một module

| Thư mục trong `features/<module>/` | Dùng để đặt |
| --- | --- |
| `pages/` | Component đại diện cho một trang có route |
| `components/` | Form, hộp thoại, bảng hoặc thành phần chỉ phục vụ module đó |
| `api/` | Hàm gọi API của module, sử dụng lớp gọi API chung |
| `hooks/` | Logic React có thể tái sử dụng trong module |
| `types/` | Kiểu dữ liệu request, response và dữ liệu giao diện |

Không bắt buộc mọi module đều có đủ năm thư mục ngay từ đầu.

### 3.4. Ví dụ module đăng nhập

| Đường dẫn | Vai trò |
| --- | --- |
| `src/features/auth/pages/LoginPage.tsx` | Bố cục trang đăng nhập |
| `src/features/auth/components/LoginForm.tsx` | Ô tên đăng nhập, mật khẩu, nút gửi và thông báo lỗi |
| `src/features/auth/api/auth.api.ts` | Gọi API đăng nhập, đăng xuất và lấy hồ sơ phiên hiện tại |
| `src/features/auth/hooks/useAuth.ts` | Đọc trạng thái đăng nhập và thao tác với phiên dùng chung |
| `src/features/auth/types/auth.types.ts` | Kiểu thông tin người dùng và kết quả đăng nhập |
| `src/app/providers/AuthProvider.tsx` | Giữ trạng thái phiên đăng nhập dùng chung trong ứng dụng |
| `src/app/ProtectedRoute.tsx` | Kiểm tra phiên/quyền khi mở route nội bộ |

`useAuth` sử dụng trạng thái từ provider dùng chung; không tạo một phiên riêng cho từng trang gọi hook.

### 3.5. Ví dụ module căn hộ

| Đường dẫn | Vai trò |
| --- | --- |
| `src/features/apartments/pages/ApartmentsPage.tsx` | Danh sách, tìm kiếm và bộ lọc căn hộ |
| `src/features/apartments/pages/ApartmentDetailPage.tsx` | Thông tin chi tiết căn hộ |
| `src/features/apartments/components/ApartmentForm.tsx` | Form thêm/sửa căn hộ |
| `src/features/apartments/api/apartments.api.ts` | Gọi API danh sách, chi tiết, thêm và cập nhật |
| `src/features/apartments/types/apartment.types.ts` | Kiểu dữ liệu căn hộ |

## 4. Cấu trúc backend

### 4.1. Các thư mục và file chính

| Đường dẫn trong `backend/` | Nội dung |
| --- | --- |
| `src/main/java/com/bluemoon/BlueMoonApplication.java` | Lớp khởi động Spring Boot |
| `src/main/java/com/bluemoon/config/` | Cấu hình ứng dụng dùng chung |
| `src/main/java/com/bluemoon/security/` | Thành phần xác thực và kiểm tra quyền dùng chung |
| `src/main/java/com/bluemoon/common/` | Xử lý lỗi, phân trang và tiện ích dùng chung |
| `src/main/java/com/bluemoon/modules/` | Các module nghiệp vụ |
| `src/main/resources/application.yml` | Cấu hình Spring Boot và tham chiếu cấu hình môi trường |
| `src/main/resources/db/migration/` | Migration thay đổi cấu trúc database nếu dùng công cụ migration |
| `src/test/java/com/bluemoon/` | Kiểm thử backend, tổ chức tương ứng với package nghiệp vụ |
| `pom.xml` | Dependency và cấu hình Maven |
| `mvnw`, `mvnw.cmd`, `.mvn/` | Maven Wrapper nếu được tạo cùng dự án |

Giữ `BlueMoonApplication.java` tại package gốc `com.bluemoon`; các package cấu hình và nghiệp vụ đặt bên dưới package đó.

### 4.2. Các module trong `com/bluemoon/modules/`

| Module | Trách nhiệm |
| --- | --- |
| `auth/` | API đăng nhập, đăng xuất và thông tin phiên |
| `user/` | Tài khoản, vai trò, hồ sơ cá nhân và thay đổi thông tin tài khoản |
| `apartment/` | Căn hộ và diện tích |
| `household/` | Hộ gia đình, người đại diện và liên kết căn hộ |
| `resident/` | Cư dân và thành viên hộ |
| `residence/` | Tạm trú, tạm vắng và biến động cư trú |
| `fee/` | Danh mục phí, kỳ thu và đơn giá áp dụng |
| `invoice/` | Xem trước, tính tiền, phát hành và tra cứu hóa đơn |
| `payment/` | Ghi nhận thu đủ tiền, tạo/tra cứu phiếu thu và chặn thu trùng |
| `contribution/` | Đợt vận động và nghiệp vụ đóng góp tự nguyện |
| `report/` | Truy vấn thống kê, dashboard và báo cáo |

Frontend có thể tách `payments/` và `receipts/` thành hai nhóm màn hình; backend gom nghiệp vụ phiếu thu vào `payment/`. Giữ một nơi chịu trách nhiệm ghi phiếu thu để áp dụng chung quy tắc và kiểm tra giao dịch lặp.

### 4.3. Cấu trúc bên trong một module

| Thư mục trong `modules/<module>/` | Vai trò |
| --- | --- |
| `controller/` | Nhận request, chuyển cho service và trả response |
| `service/` | Quy tắc nghiệp vụ, kiểm tra điều kiện và điều phối transaction |
| `repository/` | Truy vấn, đọc và ghi dữ liệu |
| `entity/` | Ánh xạ bảng database |
| `dto/` | Dữ liệu đầu vào/đầu ra API; không trả trực tiếp toàn bộ entity ra frontend |

Tạo thêm mapper hoặc thành phần hỗ trợ khi thực sự cần; không bắt buộc tách thêm nhiều tầng cho một chức năng đơn giản.

### 4.4. Ví dụ module hóa đơn

| Đường dẫn dưới `src/main/java/com/bluemoon/` | Vai trò |
| --- | --- |
| `modules/invoice/controller/InvoiceController.java` | API xem trước, phát hành, danh sách và chi tiết |
| `modules/invoice/service/InvoiceService.java` | Tính phí, phát hành và xử lý nghiệp vụ hóa đơn |
| `modules/invoice/repository/InvoiceRepository.java` | Truy vấn bảng hóa đơn |
| `modules/invoice/repository/InvoiceItemRepository.java` | Truy vấn dòng phí khi cần |
| `modules/invoice/entity/Invoice.java` | Hóa đơn, tổng tiền và trạng thái thanh toán |
| `modules/invoice/entity/InvoiceItem.java` | Tên khoản, diện tích, đơn giá và thành tiền đã chốt |
| `modules/invoice/dto/IssueInvoicesRequest.java` | Dữ liệu yêu cầu phát hành hóa đơn |
| `modules/invoice/dto/InvoiceResponse.java` | Thông tin hóa đơn trả frontend |

### 4.5. Ví dụ module thu tiền và phiếu thu

| Đường dẫn dưới `src/main/java/com/bluemoon/` | Vai trò |
| --- | --- |
| `modules/payment/controller/PaymentController.java` | Nhận yêu cầu xác nhận thu đủ hóa đơn |
| `modules/payment/controller/ReceiptController.java` | API danh sách và chi tiết phiếu thu |
| `modules/payment/service/PaymentService.java` | Kiểm tra chưa thanh toán, lấy đủ tổng tiền, chặn thu trùng và cập nhật trạng thái |
| `modules/payment/service/ReceiptService.java` | Nghiệp vụ dùng chung khi tạo và xem phiếu thu phí/đóng góp |
| `modules/payment/repository/ReceiptRepository.java` | Truy vấn và lưu phiếu thu |
| `modules/payment/entity/Receipt.java` | Chứng từ ghi nhận khoản tiền thực nhận |
| `modules/payment/dto/PayInvoiceRequest.java` | Phương thức và ghi chú; không cho client tự quyết định số tiền của hóa đơn |
| `modules/payment/dto/ReceiptResponse.java` | Thông tin phiếu thu trả frontend |

`PaymentService` điều phối việc tạo phiếu thu và chuyển hóa đơn sang `PAID` trong cùng transaction. Module đóng góp sử dụng nghiệp vụ phiếu thu chung sau khi kiểm tra đợt và số tiền tự nguyện.

## 5. Tổ chức database và tài liệu

### 5.1. Thư mục `database/`

| Đường dẫn | Nội dung |
| --- | --- |
| `database/create_database.sql` | Tạo database ban đầu nếu môi trường cần chạy thủ công |
| `database/seeds/dev_seed.sql` | Dữ liệu mẫu cho môi trường phát triển/demo, chạy sau khi có cấu trúc bảng |
| `database/README.md` | Hướng dẫn khởi tạo, nạp mẫu và vị trí migration chính thức |

**Chỉ duy trì cấu trúc bảng tại một nơi.** Nếu dùng migration, đặt các thay đổi cấu trúc ở `backend/src/main/resources/db/migration/`; không giữ thêm một bản cấu trúc độc lập phải sửa tay trong `database/`.

### 5.2. Thư mục `docs/`

| Đường dẫn | Nội dung |
| --- | --- |
| `docs/api/` | Danh sách endpoint, request/response và quyền truy cập |
| `docs/database/` | ERD, mô tả bảng, khóa và quan hệ |
| `docs/ui/` | Wireframe, đặc tả màn hình và ảnh giao diện |
| `docs/testing/` | Ca kiểm thử, kết quả thực tế và lỗi đã xử lý |
| `docs/report/` | Tài liệu báo cáo môn học và kịch bản demo |

## 6. Quy tắc đặt code và làm việc

1. Component chỉ phục vụ một chức năng đặt trong `features/<module>/components/`; component dùng nhiều nơi đặt trong `components/ui/`.
2. API frontend của chức năng nào đặt trong `features/<module>/api/`, sử dụng lớp gọi API chung ở `src/lib/api.ts`.
3. Backend nhận request ở controller, xử lý nghiệp vụ ở service và truy cập dữ liệu qua repository.
4. Tiền phí bắt buộc được backend tính và chốt khi phát hành hóa đơn; frontend hiển thị và gửi yêu cầu thao tác.
5. Khi thu hóa đơn, backend lấy tổng tiền đã lưu, ghi đúng một phiếu thu và cập nhật trạng thái trong cùng transaction.
6. Tách tiền đóng góp tự nguyện khỏi nghĩa vụ thanh toán bắt buộc; hộ không tham gia không phát sinh khoản phải trả.
7. Giữ tên module, entity, API và kiểu dữ liệu thống nhất giữa các thành viên. Frontend có thể dùng tên số nhiều như `apartments`, backend dùng package số ít như `apartment` theo bảng trên.
8. Không đưa dependency đã cài, bản build, mật khẩu thật hoặc cấu hình riêng vào Git. Ví dụ các thư mục sinh tự động thường gặp: `frontend/node_modules/`, `frontend/dist/`, `backend/target/`.
9. Dùng cấu hình mẫu để hướng dẫn thiết lập môi trường. Biến frontend chỉ chứa thông tin được phép xuất hiện ở trình duyệt, chẳng hạn địa chỉ API; thông tin kết nối database nằm ở backend.
10. Kiểm thử backend đặt dưới `src/test/java/` và theo module cần kiểm tra, đặc biệt các nghiệp vụ tính tiền, thu đủ và chặn ghi nhận trùng.

## 7. Thứ tự tạo thư mục khi bắt đầu

- [ ] Tạo khung ngoài: `frontend/`, `backend/`, `database/`, `docs/`, `README.md`, `.gitignore`.
- [ ] Khởi tạo React và Spring Boot bằng công cụ phù hợp; giữ các file cấu hình được tạo.
- [ ] Tạo phần dùng chung tối thiểu: router, lớp gọi API, cấu hình backend và xử lý lỗi.
- [ ] Tạo module đăng nhập, kết nối API và kiểm tra phiên.
- [ ] Tạo layout quản trị, sidebar, header và route bảo vệ.
- [ ] Tạo module căn hộ và kiểm tra một luồng thêm/xem dữ liệu thật.
- [ ] Bổ sung các module khác khi đến phase tương ứng trong kế hoạch.

Tham chiếu triển khai: [Các phase lập trình BlueMoon theo từng trang](https://chatgpt.com/library?file_id=libfile_959b76baacb881919762dd28f1d19e1f&account_id=personal).
