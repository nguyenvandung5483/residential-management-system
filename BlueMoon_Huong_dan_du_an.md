# BlueMoon — Hướng dẫn triển khai và theo dõi dự án

> Ngày lập: 14/11/2026. Phạm vi: v1.0.
> Công nghệ: React + Vite + TypeScript, Java Spring Boot, MySQL.
> Đây là tài liệu tham chiếu về phạm vi, nghiệp vụ và tổ chức mã nguồn. Theo yêu cầu người dùng, các phase và checklist tiến độ được theo dõi tại [Các phase lập trình theo từng trang](./BlueMoon_Phase_lap_trinh_theo_tung_trang.md). Các quyết định bên dưới là quy ước triển khai; bảng tiến độ trong file này là bản tóm tắt.

## Mục lục

1. [Cách sử dụng tài liệu](#1-cách-sử-dụng-tài-liệu)
2. [Phạm vi và phân quyền](#2-phạm-vi-và-phân-quyền)
3. [Quy tắc nghiệp vụ](#3-quy-tắc-nghiệp-vụ)
4. [Mô hình dữ liệu lõi](#4-mô-hình-dữ-liệu-lõi)
5. [Kiến trúc và quyết định kỹ thuật](#5-kiến-trúc-và-quyết-định-kỹ-thuật)
6. [Cấu trúc thư mục](#6-cấu-trúc-thư-mục)
7. [Quy ước API và dữ liệu](#7-quy-ước-api-và-dữ-liệu)
8. [Kế hoạch thực hiện theo phase](#8-kế-hoạch-thực-hiện-theo-phase)
9. [Kiểm thử và điều kiện hoàn thành](#9-kiểm-thử-và-điều-kiện-hoàn-thành)
10. [Mốc demo và triển khai](#10-mốc-demo-và-triển-khai)
11. [Theo dõi tiến độ và thay đổi](#11-theo-dõi-tiến-độ-và-thay-đổi)

## 1. Cách sử dụng tài liệu

- Theo các phase và cập nhật checklist trong `BlueMoon_Phase_lap_trinh_theo_tung_trang.md` theo yêu cầu người dùng. File này giữ quy tắc nghiệp vụ/kiến trúc và bản tóm tắt tiến độ; tài liệu thư mục ban đầu giữ để tham khảo lịch sử.
- Trước khi làm một chức năng, đọc quy tắc nghiệp vụ, module phụ trách, API và checklist của phase tương ứng.
- Mỗi phase thực hiện theo vòng: chốt dữ liệu và API → dựng giao diện → làm backend → kết nối MySQL → kiểm thử → cập nhật tiến độ.
- Có thể dựng giao diện bằng dữ liệu mẫu. Chỉ hoàn thành phase khi thao tác chính chạy qua API thật và dữ liệu tồn tại đúng sau khi tải lại trang.
- Chỉ tạo thư mục, bảng và lớp khi cần dùng. Phase 0 chốt mô hình lõi; migration được bổ sung dần theo chức năng.
- Khi thay đổi một quyết định, sửa mục quy định tương ứng và ghi lý do ở mục 11. Không để một quy tắc có hai phiên bản trái nhau trong cùng tài liệu.
- `README.md` sau này hướng dẫn cài đặt và chạy; file này hướng dẫn xây dựng dự án. Đường dẫn tới các thư mục chưa tạo bên dưới là cấu trúc mục tiêu.

## 2. Phạm vi và phân quyền

### 2.1. Phạm vi v1.0

- Đăng nhập, đăng xuất, hồ sơ, đổi mật khẩu và quản lý tài khoản nội bộ.
- Quản lý căn hộ, hộ gia đình, người đại diện và cư dân.
- Ghi nhận tạm trú, tạm vắng, chuyển đến/chuyển đi và lịch sử biến động.
- Quản lý phí dịch vụ và phí quản lý tính theo diện tích căn hộ.
- Cấu hình kỳ thu theo tháng và đơn giá riêng của kỳ.
- Xem trước, phát hành và tra cứu hóa đơn.
- Xác nhận nhận đủ tiền hóa đơn trong một lần; tạo và tra cứu phiếu thu.
- Quản lý đợt đóng góp tự nguyện và tiền đã nhận.
- Dashboard và thống kê tiền thực thu, số căn hộ/hộ/cư dân, số hóa đơn đã/chưa thanh toán.

### 2.2. Chưa triển khai trong v1.0

- Thanh toán một phần, trả góp, số dư thanh toán hoặc module công nợ.
- Cổng cư dân, tự đăng ký tài khoản, thanh toán online, kết nối ngân hàng.
- Phí gửi xe, quản lý phương tiện, điện/nước/internet và chỉ số công tơ.
- Sửa, hủy, hoàn tiền hoặc thay thế chứng từ đã phát hành. Nếu bổ sung phải đặc tả thành nghiệp vụ riêng, có lịch sử và quy tắc báo cáo tương ứng.
- Email tự động, nhập/xuất Excel, xuất PDF và sơ đồ căn hộ; chỉ bổ sung sau nghiệp vụ chính nếu còn thời gian.

### 2.3. Ma trận quyền

| Chức năng | ADMIN | STAFF |
| --- | --- | --- |
| Xem và sửa hồ sơ cá nhân; đổi mật khẩu của mình | Có | Có |
| Xem/cấp tài khoản, đổi quyền, khóa/mở tài khoản | Có | Không |
| Xem căn hộ, hộ và cư dân | Có | Có |
| Thêm/sửa căn hộ, hộ và cư dân; đổi người đại diện | Có | Không |
| Xem đăng ký và lịch sử cư trú | Có | Có |
| Ghi nhận/kết thúc đăng ký; chuyển đến/chuyển đi | Có | Không |
| Xem danh mục phí, kỳ thu, hóa đơn và đóng góp | Có | Có |
| Sửa danh mục/đơn giá; mở/đóng kỳ; phát hành hóa đơn | Có | Không |
| Tạo/sửa/đóng đợt đóng góp | Có | Không |
| Xác nhận thu đủ hóa đơn; ghi nhận đóng góp | Có | Có |
| Xem phiếu thu, dashboard và thống kê | Có | Có |

Backend kiểm tra quyền ở từng API. Giao diện ẩn nút hoặc bảo vệ route chỉ hỗ trợ trải nghiệm. Tài khoản phần mềm không đồng nghĩa với hồ sơ cư dân. Theo yêu cầu bổ sung Phase 6, ADMIN cấp tài khoản OWNER trước; tại căn hộ chỉ tìm và chọn tài khoản OWNER đang hoạt động. OWNER xem hồ sơ cá nhân và các căn hộ được gắn với mình.

## 3. Quy tắc nghiệp vụ

### 3.1. Căn hộ, hộ gia đình và cư dân

1. Mỗi căn hộ có mã duy nhất, tầng, diện tích dương và trạng thái hoạt động `ACTIVE`/`INACTIVE`. Tình trạng có người ở/trống suy ra từ liên kết hộ hiện tại, không cho nhập độc lập rồi mâu thuẫn với dữ liệu hộ. Căn `INACTIVE` không nhận hộ hoặc hóa đơn mới; chứng từ cũ vẫn tra cứu/thu được.
2. Một căn hộ có tối đa một hộ hiện tại; một hộ có tối đa một căn hộ hiện tại. Hộ đã chuyển đi không tiếp tục chiếm liên kết hiện tại của căn hộ.
3. Một cư dân có tối đa một hộ hiện tại. Hộ đang hoạt động có đúng một người đại diện thuộc danh sách thành viên hiện tại.
4. Tạo hộ và người đại diện là một transaction. Có thể tạo hộ trước, tạo cư dân rồi gán người đại diện trong transaction đó; API không được để lại hộ hoạt động thiếu người đại diện.
5. Chuyển thành viên đang là người đại diện ra khỏi hộ phải đồng thời chọn người đại diện thay thế, hoặc kết thúc hộ nếu không còn thành viên.
6. Giữ hồ sơ của người/hộ đã chuyển đi. Khi chuyển hộ hoặc đổi căn hộ, cập nhật liên kết hiện tại và ghi sự kiện chứa thông tin trước/sau trong cùng transaction.
7. Không xóa dữ liệu đã được hóa đơn, phiếu thu hoặc lịch sử tham chiếu. Dùng trạng thái phù hợp và giữ khóa ngoại.

### 3.2. Tạm trú, tạm vắng và số cư dân

- Tạm trú/tạm vắng là đăng ký gắn với hồ sơ cư dân và hộ/căn hộ liên quan. Người mới phải có hồ sơ và liên kết cư trú phù hợp trước khi ghi nhận; có thể tạo cùng một nghiệp vụ.
- Ngày kết thúc nếu có phải không trước ngày bắt đầu. Không để hai đăng ký cùng loại của một cư dân chồng khoảng thời gian.
- Tạm vắng không đồng nghĩa chuyển đi: cư dân vẫn là thành viên của hộ. Kết thúc tạm trú cũng không tự động chuyển hộ hoặc xóa hồ sơ; thao tác chuyển đi được ghi riêng.
- “Số cư dân hiện tại” là số hồ sơ còn liên kết với hộ hiện tại đang hoạt động, bao gồm người tạm vắng. Nếu cần số người tạm vắng thì thống kê riêng và ghi nhãn rõ.
- Số liệu hiện tại được tính từ liên kết đang có; lịch sử ghi ngày hiệu lực và thời điểm nhập. V1.0 chưa hỗ trợ lập lịch tự chuyển trạng thái trong tương lai hoặc tính lại toàn bộ trạng thái quá khứ.

### 3.3. Người chịu trách nhiệm thanh toán

- Người đại diện hộ, người đang cư trú và người chịu phí có thể là những người khác nhau.
- V1.0 lưu thông tin người chịu phí hiện tại tại căn hộ: họ tên, số liên hệ và địa chỉ liên hệ nếu có. Không bắt buộc người này là cư dân hoặc có tài khoản phần mềm.
- Khi có hộ đang ở, ADMIN có thể sao chép thông tin người đại diện làm người chịu phí. Đây là thao tác chủ động, không tự đồng bộ khi đổi người đại diện.
- Căn hộ trống vẫn có thể phát sinh phí. Trước khi phát hành hóa đơn phải có người chịu phí và thông tin liên hệ hợp lệ; không tự miễn phí vì căn hộ trống.
- Hóa đơn lưu bản chụp thông tin người chịu phí tại thời điểm phát hành. Chuyển hộ hoặc đổi người chịu phí không thay đổi hóa đơn cũ.
- Phiếu thu lưu người thực tế nộp tiền; người này có thể khác người chịu phí trên hóa đơn.

### 3.4. Kỳ thu và đơn giá

1. Mỗi tháng/năm có tối đa một kỳ thu trong toàn tòa nhà ở v1.0.
2. Một kỳ có nhiều khoản phí; mỗi loại phí xuất hiện tối đa một lần trong kỳ. Hai khoản mặc định là phí dịch vụ và phí quản lý.
3. Diện tích tính bằng m²; đơn giá tính bằng đồng/m²/tháng. V1.0 tính trọn tháng, chưa chia tiền theo ngày chuyển đến/chuyển đi.
4. Kỳ có trạng thái `OPEN` hoặc `CLOSED`. Khi chưa có hóa đơn, ADMIN được sửa cấu hình của kỳ `OPEN`.
5. Lần phát hành đầu tiên chốt toàn bộ danh mục và đơn giá của kỳ bằng dấu mốc `pricing_locked_at`. Từ đó không sửa cấu hình kỳ, kể cả khi kỳ còn `OPEN`.
6. Kỳ `OPEN` đã chốt giá vẫn được phát hành bổ sung cho căn hộ chưa có hóa đơn bằng cùng bộ giá. Diện tích và người chịu phí được chụp tại lần phát hành của căn hộ đó.
7. Kỳ `CLOSED` không cho sửa cấu hình, xem trước/phát hành mới hoặc mở lại trong v1.0. Hóa đơn `UNPAID` đã phát hành vẫn được thu đủ tiền sau khi đóng kỳ.
8. Đóng kỳ không thay đổi trạng thái thanh toán của bất kỳ hóa đơn nào.

Sửa cấu hình, đóng kỳ và phát hành phải cùng khóa bản ghi kỳ trong transaction trước khi kiểm tra trạng thái. Nhờ đó không có thao tác sửa giá/đóng kỳ chen vào giữa bước kiểm tra và phát hành.

### 3.5. Tính tiền và hóa đơn

```text
Tiền một dòng = làm tròn HALF_UP(diện tích × đơn giá, 0 chữ số thập phân)
Tổng hóa đơn = tổng tiền các dòng đã làm tròn
```

- Dùng `BigDecimal` ở Java. Đề xuất lưu diện tích bằng `DECIMAL(10,2)`, đơn giá bằng `DECIMAL(15,2)`, thành tiền và tổng tiền bằng `DECIMAL(18,0)` trong MySQL.
- Diện tích và đơn giá phải dương, tối đa hai chữ số thập phân; backend từ chối đầu vào vượt độ chính xác thay vì âm thầm cắt số. Kiểm tra giới hạn lưu trữ và tổng tiền; hóa đơn phải có ít nhất một dòng và tổng tiền lớn hơn 0. Tiền đóng góp là số nguyên đồng lớn hơn 0.
- Không dùng `float`/`double` để quyết định tiền phải thu. Frontend không quyết định kết quả tính tiền.
- Mỗi căn hộ có tối đa một hóa đơn trong một kỳ: ràng buộc duy nhất `(apartment_id, fee_period_id)`.
- Hóa đơn lưu bản chụp mã căn hộ, diện tích, tên khoản, đơn vị tính, đơn giá, thành tiền và người chịu phí. Lưu cả hộ tại thời điểm phát hành nếu có; khóa ngoại vẫn được giữ để tra cứu.
- Chỉ có `UNPAID` và `PAID`. Hóa đơn mới là `UNPAID`; chỉ nghiệp vụ nhận đủ tiền thành công mới chuyển sang `PAID`.
- Không sửa trực tiếp số tiền hoặc xóa hóa đơn đã phát hành. ADMIN phải xem trước và xác nhận phạm vi trước khi phát hành.
- Backend tính lại dữ liệu khi phát hành. Nếu dữ liệu tính tiền/người chịu phí thay đổi so với bản xem trước, trả lỗi xung đột để tải lại và xác nhận.

### 3.6. Thu đủ hóa đơn và phiếu thu

1. ADMIN/STAFF xác nhận đã nhận đủ tiền mặt hoặc đã đối chiếu chuyển khoản. Hệ thống không tự xác nhận chuyển khoản với ngân hàng.
2. Request thu hóa đơn chứa phương thức, người thực tế nộp tiền và ghi chú; không nhận số tiền tùy ý từ client.
3. Backend lấy tổng tiền đã lưu của hóa đơn, kiểm tra `UNPAID`, tạo một phiếu thu và đổi sang `PAID` trong cùng transaction.
4. Kiểm soát đồng thời bằng khóa bản ghi hóa đơn trong transaction và ràng buộc duy nhất `receipts.invoice_id`. Kiểm tra trạng thái đơn thuần trước khi lưu là chưa đủ.
5. Khi lỗi, rollback cả phiếu thu lẫn cập nhật hóa đơn. Hai nhân viên thu cùng một hóa đơn chỉ có một giao dịch thành công.
6. Nếu request gửi lại sau khi hóa đơn đã `PAID`, không tạo thêm phiếu thu; trả `409 INVOICE_ALREADY_PAID` kèm mã phiếu hiện có để tra cứu.
7. Phiếu thu có mã duy nhất, loại giao dịch, số tiền, phương thức, người nộp, người thu, thời điểm và liên kết nguồn. Với thu hóa đơn, thông tin căn/hộ và người chịu phí lấy từ chứng từ đã chốt; không gán sang hộ mới đang ở tại ngày thu. Giữ thông tin người thực tế nộp/thu tại lúc thu để hồ sơ hiện tại thay đổi không làm sai chứng từ.
8. Không có API sửa/xóa phiếu thu trong v1.0. Lịch sử phiếu thu và báo cáo phải đọc cùng nguồn dữ liệu.

### 3.7. Đóng góp tự nguyện

- Mỗi đợt có tên, mục đích, ngày bắt đầu/kết thúc nếu có và trạng thái `OPEN`/`CLOSED`.
- Chỉ nhận tiền khi đợt `OPEN` và ngày hiện tại tại Việt Nam nằm trong khoảng nhận tiền. Không cho ghi nhận lùi ngày thu trong v1.0.
- Hộ tham gia được chọn từ hộ hiện tại hợp lệ. Không bắt buộc mọi hộ tham gia hoặc đóng cùng một số tiền.
- Một hộ có thể đóng nhiều lần độc lập cho cùng đợt. Đây là nhiều lần đóng góp tự nguyện, không phải trả góp hóa đơn.
- Mỗi xác nhận nhận tiền là một lần tạo phiếu thu. Dùng `requestId` duy nhất để phân biệt thao tác mới với việc gửi lại thao tác cũ.
- Cùng `requestId` và cùng nội dung: trả phiếu đã tạo. Cùng `requestId` nhưng khác nội dung: trả `409 IDEMPOTENCY_CONFLICT`.
- Backend kiểm tra quyền trước, sau đó tra yêu cầu đã xử lý; request đã thành công vẫn được tra lại sau khi đợt đóng. Giao dịch mới phải kiểm tra lại trạng thái đợt trong transaction.
- Đóng đợt và nhận đóng góp phải khóa cùng bản ghi đợt để tránh một khoản thu mới lọt qua sau khi đã đóng.
- Phiếu thu đóng góp liên kết đợt và hộ; không tạo hóa đơn hoặc khoản phải trả cho hộ không tham gia.

### 3.8. Thống kê

- Tiền thực thu lấy từ phiếu thu, không lấy tổng các hóa đơn đã phát hành.
- Tách tiền phí bắt buộc và tiền đóng góp; chỉ cộng khi thẻ tổng ghi rõ bao gồm cả hai.
- Lọc ngày thu áp dụng theo thời điểm trên phiếu thu. Lọc kỳ thu áp dụng theo kỳ của hóa đơn. Khoản đóng góp không có kỳ hóa đơn nên không bị gán kỳ tùy ý.
- Thống kê theo loại phí cộng các dòng của hóa đơn đã được thu. Tránh nhân tổng hóa đơn khi join với nhiều dòng phí.
- Tổng và biểu đồ phải dùng toàn bộ dữ liệu thỏa bộ lọc tại backend, không cộng riêng các dòng của trang đang hiển thị.
- Hóa đơn `UNPAID` được đếm để theo dõi trạng thái; không triển khai báo cáo số dư nợ hoặc thanh toán một phần.

## 4. Mô hình dữ liệu lõi

### 4.1. Các bảng và ràng buộc chính

Đây là mô hình định hướng để dựng ERD tại Phase 0, chưa phải migration hoàn chỉnh. Ngoài các trường dưới đây, bổ sung khóa chính và các mốc tạo/cập nhật cần thiết.

| Bảng | Dữ liệu chính | Ràng buộc cần giữ |
| --- | --- | --- |
| `users` | Tên đăng nhập, mật khẩu băm, hồ sơ, vai trò, trạng thái, `auth_version` | Tên đăng nhập duy nhất; vai trò `ADMIN`/`STAFF`/`OWNER` |
| `apartments` | Mã căn, tầng, diện tích, trạng thái hoạt động, thông tin người chịu phí | Mã duy nhất; diện tích dương; tình trạng ở/trống suy ra từ hộ hiện tại |
| `households` | Mã hộ, `apartment_id` hiện tại, người đại diện, trạng thái | Mã hộ duy nhất; `apartment_id` hiện tại duy nhất và được để trống khi chuyển đi |
| `residents` | Hồ sơ cá nhân, `household_id` hiện tại, quan hệ với người đại diện | Không ép trẻ nhỏ có điện thoại; người đã chuyển đi có thể không có hộ hiện tại |
| `temporary_registrations` | Cư dân, hộ/căn liên quan, loại, ngày bắt đầu/kết thúc, trạng thái | Khoảng ngày hợp lệ; kiểm tra trùng khoảng theo cư dân/loại |
| `residence_events` | Đối tượng, loại biến động, liên kết và bản chụp trước/sau, ngày hiệu lực, người ghi | Chỉ thêm lịch sử; không ghi đè sự kiện cũ |
| `fee_types` | Mã, tên, mô tả, cách tính, trạng thái | Mã duy nhất; v1.0 tính theo diện tích |
| `fee_periods` | Tháng/năm, tên kỳ, trạng thái, `pricing_locked_at` | Duy nhất tháng/năm |
| `period_fee_items` | Kỳ, loại phí, đơn giá | Duy nhất `(fee_period_id, fee_type_id)`; đơn giá dương |
| `invoices` | Mã, căn hộ, hộ tại lúc phát hành nếu có, kỳ, tổng tiền, trạng thái, bản chụp người chịu phí | Mã duy nhất; duy nhất căn hộ–kỳ; chỉ `UNPAID`/`PAID` |
| `invoice_items` | Hóa đơn, loại phí, tên/đơn vị/diện tích/đơn giá/thành tiền đã chốt | Duy nhất loại phí trong hóa đơn; không đọc giá hiện tại để thay thế bản chụp |
| `contribution_campaigns` | Tên đợt, mục đích, khoảng nhận tiền, trạng thái | Khoảng ngày hợp lệ |
| `receipts` | Mã, loại, nguồn, hộ nếu có, số tiền, người nộp/thu, phương thức, thời điểm, `request_id` | Mã duy nhất; `invoice_id` duy nhất nếu có; `request_id` duy nhất nếu có |

Quy tắc bổ sung:

- Phiếu `INVOICE`: bắt buộc `invoice_id`, không có `campaign_id`; `household_id` có thể trống với căn hộ không có hộ đang ở.
- Phiếu `DONATION`: bắt buộc `campaign_id`, `household_id`, `request_id`; không có `invoice_id`.
- Không dùng một cột `source_id` chung mà bỏ các khóa ngoại tới hóa đơn/đợt. Dùng trường nguồn riêng và ràng buộc đúng loại phiếu.
- Quan hệ người đại diện của hộ phải trỏ tới cư dân thuộc chính hộ đó; kiểm tra trong service và transaction.
- Khi một hộ chuyển đi, giải phóng `apartment_id` hiện tại; sự kiện lưu căn hộ/hộ trước và sau cùng bản chụp mã/tên. Chuyển cả hộ phải xử lý liên kết thành viên cùng transaction.
- Thêm index theo truy vấn thực tế: kỳ/trạng thái hóa đơn, thời điểm thu, đợt đóng góp, hộ của cư dân. Không tạo index đại trà khi chưa có truy vấn cần dùng.

### 4.2. Quan hệ chính

```mermaid
erDiagram
    APARTMENTS o|--o| HOUSEHOLDS : current_occupancy
    HOUSEHOLDS o|--o{ RESIDENTS : current_members
    RESIDENTS ||--o{ TEMPORARY_REGISTRATIONS : registers
    APARTMENTS ||--o{ INVOICES : billed
    FEE_PERIODS ||--o{ PERIOD_FEE_ITEMS : configures
    FEE_TYPES ||--o{ PERIOD_FEE_ITEMS : priced
    FEE_PERIODS ||--o{ INVOICES : groups
    INVOICES ||--|{ INVOICE_ITEMS : contains
    FEE_TYPES ||--o{ INVOICE_ITEMS : identifies
    INVOICES o|--o| RECEIPTS : invoice_payment
    CONTRIBUTION_CAMPAIGNS o|--o{ RECEIPTS : donation_source
    HOUSEHOLDS o|--o{ RECEIPTS : associated_household
    USERS ||--o{ RECEIPTS : collected_by
```

Sơ đồ chỉ thể hiện quan hệ lõi. Phiếu thu bắt buộc thuộc một trong hai nguồn theo mục 4.1. ERD chi tiết phải thể hiện thêm lịch sử, người đại diện và ràng buộc; không suy ra toàn bộ DDL chỉ từ sơ đồ rút gọn này.

## 5. Kiến trúc và quyết định kỹ thuật

### 5.1. Các lựa chọn dùng cho v1.0

| Hạng mục | Quyết định |
| --- | --- |
| Repository | Một Git repository chứa frontend, backend, database và tài liệu |
| Frontend | React + Vite + TypeScript; tổ chức theo chức năng |
| Backend | Spring Boot + Maven; Spring Web, Security, Validation, Data JPA |
| Database | MySQL; migration bằng Flyway |
| Xác thực | Session phía server và cookie phiên `HttpOnly`; không dùng JWT trong v1.0 |
| Giao tiếp | REST JSON; frontend gọi đường dẫn tương đối `/api` |
| Môi trường phát triển | Vite proxy `/api` tới backend; hai ứng dụng chạy riêng |
| Môi trường demo | Cùng origin; reverse proxy chuyển `/api` tới backend và phục vụ SPA |
| Quản lý phiên frontend | `AuthProvider` dùng chung; kiểm tra phiên bằng `/api/auth/me` |
| Dữ liệu tài chính | Backend tính/chốt; transaction, khóa dữ liệu và ràng buộc database bảo vệ |
| Kiểm thử | Kiểm thử nghiệp vụ ở backend; kiểm thử tích hợp chạy MySQL riêng cho test |

Phiên bản Java, Node.js, Spring Boot, MySQL và các dependency được chọn thành một bộ tương thích khi khởi tạo ở Phase 1 và ghi chính xác vào README. Không dùng chữ “latest” thay cho phiên bản; commit lockfile frontend và Maven Wrapper.

### 5.2. Vòng đời xác thực

- Mật khẩu được băm qua `PasswordEncoder` của Spring Security, dùng BCrypt; không lưu hoặc trả mật khẩu thô.
- Đăng nhập thành công đổi mã phiên để tránh giữ lại mã phiên trước đăng nhập. Cookie có `HttpOnly`, `SameSite=Lax`, `Secure` ở môi trường HTTPS; phiên hết hạn sau 30 phút không hoạt động.
- `POST /api/auth/logout` hủy phiên phía server và cookie tương ứng. Khởi động lại backend có thể khiến người dùng cần đăng nhập lại; v1.0 chưa dùng kho session phân tán.
- Bật CSRF cho request thay đổi dữ liệu. Frontend lấy token qua `GET /api/auth/csrf`, gửi theo header mà API trả về và lấy lại token sau đăng nhập/đăng xuất.
- `src/lib/api.ts` gửi cookie cùng request. Không lưu mật khẩu hoặc bản sao cookie phiên trong localStorage.
- Mỗi request được bảo vệ phải kiểm tra tài khoản hiện tại còn hoạt động và đối chiếu `auth_version` của phiên với database; dùng quyền hiện tại để phân quyền.
- Đổi mật khẩu, đổi vai trò hoặc khóa tài khoản tăng `auth_version`, khiến phiên cũ bị từ chối từ request tiếp theo. Sau đổi mật khẩu, hủy phiên hiện tại và yêu cầu đăng nhập lại.
- Backend không cho thao tác khóa/hạ quyền làm mất ADMIN hoạt động cuối cùng, kể cả khi đối tượng là ADMIN khác. Kiểm tra này nằm trong transaction có kiểm soát đồng thời.
- Thông báo đăng nhập sai không phân biệt tài khoản không tồn tại với sai mật khẩu. Tài khoản mới mặc định là STAFF; ADMIN phải chủ động chọn nếu cấp quyền cao hơn.

### 5.3. Ranh giới module và transaction

```text
Frontend page → API client → Controller → Service → Repository → MySQL
```

- Controller nhận DTO, kiểm tra đầu vào/quyền phù hợp và gọi service; không đặt nghiệp vụ tính tiền trong controller.
- Service kiểm tra nghiệp vụ và điều phối transaction. Repository chỉ phụ trách đọc/ghi dữ liệu.
- Không trả trực tiếp entity JPA ra frontend. Response dùng DTO để kiểm soát dữ liệu và quan hệ được lộ ra.
- Gọi giữa module qua service hoặc thành phần truy vấn phù hợp; cho phép service điều phối dùng repository liên quan khi cần transaction chung, nhưng phải giữ một nơi chịu trách nhiệm cho mỗi nghiệp vụ ghi.
- Không gọi controller từ service, không gọi API HTTP của chính backend và không tạo vòng gọi service.

| Nghiệp vụ | Nơi điều phối |
| --- | --- |
| Đăng nhập và phiên | `auth`, sử dụng dữ liệu tài khoản từ `user` |
| Hồ sơ, mật khẩu, tài khoản và quyền | `user` |
| Tạo hộ cùng người đại diện | `household`, ghi hộ và cư dân trong một transaction |
| Chuyển hộ/chuyển đến/chuyển đi | `residence`, cập nhật căn hộ/hộ/cư dân và ghi lịch sử |
| Phát hành hóa đơn | `invoice`, đọc căn hộ và khóa kỳ khi chốt giá/phát hành |
| Thu hóa đơn | `payment`, khóa hóa đơn, tạo phiếu và đổi trạng thái |
| Nhận đóng góp | `contribution`, khóa đợt, kiểm tra yêu cầu và dùng `ReceiptService` để ghi phiếu |
| Truy vấn phiếu thu | `payment`; `ReceiptService` không gọi ngược nghiệp vụ đóng góp/hóa đơn |
| Dashboard và báo cáo | `report`, chỉ truy vấn/tổng hợp, không cập nhật chứng từ |

`InvoiceService` không gọi ngược `PaymentService`. `ReceiptService` không gọi `ContributionService`. Logic tính phí không chuyển vào `common/` chỉ vì có nhiều nơi cần xem kết quả.

### 5.4. Migration và dữ liệu mẫu

- Cấu trúc bảng chính thức chỉ nằm ở `backend/src/main/resources/db/migration/`, theo Flyway, ví dụ `V1__create_users.sql`.
- Migration đã được chia sẻ/chạy ở môi trường chung không sửa nội dung; tạo migration mới để thay đổi.
- JPA dùng chế độ kiểm tra schema (`ddl-auto=validate`); không dùng `update`, `create` hoặc `create-drop` để thay migration trong môi trường chạy dự án.
- `database/create_database.sql` chỉ tạo database/tài khoản kết nối nếu cần, không chứa một bản schema cạnh tranh với migration.
- Seed phát triển/demo tách khỏi dữ liệu thật, chạy sau migration phù hợp và có hướng dẫn chạy lại không nhân đôi dữ liệu.
- ADMIN và STAFF demo được khởi tạo trong profile phát triển bằng initializer nhận thông tin từ biến môi trường, băm mật khẩu qua `PasswordEncoder`. Không bật initializer demo ở môi trường khác.
- Không đặt tài khoản/mật khẩu thật vào migration, file seed hoặc Git. README hướng dẫn tạo ADMIN cho từng môi trường; không cung cấp API tạo ADMIN công khai.
- Test database dùng cấu hình riêng; kiểm thử rollback/đồng thời và migration không chạy trên database đang demo hoặc chứa dữ liệu thật.

## 6. Cấu trúc thư mục

### 6.1. Ngoài cùng

```text
BlueMoon/
├── frontend/
├── backend/
├── database/
│   ├── create_database.sql
│   ├── seeds/                         # Dữ liệu demo theo module
│   └── README.md
├── docs/
│   ├── api/
│   ├── database/
│   ├── ui/
│   ├── testing/
│   └── report/
├── BlueMoon_Huong_dan_du_an.md         # Tài liệu đang đọc
├── README.md
└── .gitignore
```

Tên thư mục gốc trên máy có thể khác; đường dẫn trong tài liệu luôn tính từ gốc repo. Hai file Markdown cũ có thể tiếp tục nằm tại gốc trong thời gian chuyển tài liệu, nhưng không dùng làm checklist đang hoạt động.

### 6.2. Frontend

```text
frontend/
├── public/
├── src/
│   ├── app/
│   │   ├── router.tsx
│   │   ├── ProtectedRoute.tsx
│   │   └── providers/
│   │       └── AuthProvider.tsx
│   ├── layouts/
│   │   ├── AppLayout.tsx
│   │   ├── Sidebar.tsx
│   │   └── Header.tsx
│   ├── components/
│   │   └── ui/                       # Button, Input, Table, Modal...
│   ├── features/
│   │   ├── auth/
│   │   ├── profile/
│   │   ├── users/
│   │   ├── apartments/
│   │   ├── households/
│   │   ├── residents/
│   │   ├── residence/
│   │   ├── fees/
│   │   ├── invoices/
│   │   ├── payments/
│   │   ├── receipts/
│   │   ├── contributions/
│   │   ├── reports/
│   │   └── dashboard/
│   ├── lib/
│   │   ├── api.ts
│   │   └── format.ts
│   ├── assets/
│   ├── styles/
│   └── main.tsx
├── .env.example
├── index.html
├── package.json
├── package-lock.json                  # Nếu chọn npm
├── vite.config.ts
└── tsconfig.json
```

Giữ các file cấu hình thực tế do Vite tạo. Nếu chọn package manager khác thì dùng lockfile tương ứng, không trộn nhiều lockfile.

Một feature có thể gồm:

```text
features/apartments/
├── pages/
│   ├── ApartmentsPage.tsx
│   └── ApartmentDetailPage.tsx
├── components/
│   └── ApartmentForm.tsx
├── api/
│   └── apartments.api.ts
├── hooks/                            # Chỉ tạo khi có logic cần tách
└── types/
    └── apartment.types.ts
```

- `pages/`: component có route. `components/`: form/bảng/hộp thoại riêng của feature.
- `api/`: hàm gọi backend, dùng `src/lib/api.ts`. `types/`: kiểu request/response và dữ liệu giao diện.
- `hooks/`: logic React dùng lại khi có nhu cầu; không tách hook chỉ để bọc một dòng code.
- `AuthProvider` giữ một trạng thái phiên chung; `features/auth/hooks/useAuth.ts` đọc trạng thái đó, không tạo phiên riêng cho từng trang.
- Chỉ đưa thành phần thực sự dùng nhiều nơi vào `components/ui/`. Component tổng hợp dữ liệu nhiều feature thuộc page/layout điều phối.
- `payments/` chứa trang xác nhận thu; `receipts/` chứa tra cứu chứng từ. Cả hai gọi backend module `payment`.

### 6.3. Backend

```text
backend/
├── src/
│   ├── main/
│   │   ├── java/com/bluemoon/
│   │   │   ├── BlueMoonApplication.java
│   │   │   ├── config/
│   │   │   ├── security/
│   │   │   ├── common/
│   │   │   │   ├── exception/
│   │   │   │   └── dto/
│   │   │   └── modules/
│   │   │       ├── auth/
│   │   │       ├── user/
│   │   │       ├── apartment/
│   │   │       ├── household/
│   │   │       ├── resident/
│   │   │       ├── residence/
│   │   │       ├── fee/
│   │   │       ├── invoice/
│   │   │       ├── payment/
│   │   │       ├── contribution/
│   │   │       └── report/
│   │   └── resources/
│   │       ├── application.yml
│   │       └── db/migration/
│   └── test/
│       ├── java/com/bluemoon/
│       └── resources/
├── .env.example
├── .mvn/
├── mvnw
├── mvnw.cmd
└── pom.xml
```

Một module backend:

```text
modules/invoice/
├── controller/
│   └── InvoiceController.java
├── service/
│   └── InvoiceService.java
├── repository/
│   ├── InvoiceRepository.java
│   └── InvoiceItemRepository.java
├── entity/
│   ├── Invoice.java
│   └── InvoiceItem.java
└── dto/
    ├── IssueInvoicesRequest.java
    └── InvoiceResponse.java
```

- Giữ `BlueMoonApplication.java` ở package gốc `com.bluemoon` để quét các package con.
- `payment/` sở hữu `Receipt`, `ReceiptRepository`, `ReceiptService`, `PaymentService`, `PaymentController` và `ReceiptController`.
- `user/` quản lý cả hồ sơ và đổi mật khẩu; `auth/` quản lý phiên. Không tạo hai entity tài khoản cho hai module.
- Chỉ thêm mapper hoặc interface service khi có lý do cụ thể. Không bắt buộc mỗi service phải có một cặp interface/implementation.
- `common/` chỉ chứa lỗi, DTO phân trang và tiện ích chung; không chứa entity hoặc quy tắc thu tiền riêng của module.

### 6.4. Tài liệu và cấu hình

| Đường dẫn | Nội dung |
| --- | --- |
| `README.md` | Phiên bản môi trường, thiết lập biến, tạo DB/ADMIN, lệnh chạy/build/test, demo |
| `docs/database/` | ERD chi tiết, mô tả bảng, khóa/ràng buộc, quy tắc lịch sử |
| `docs/api/` | Endpoint, DTO, quyền, ví dụ thành công/lỗi và transaction quan trọng |
| `docs/ui/` | Wireframe, quy tắc giao diện và ảnh màn hình thực tế |
| `docs/testing/` | Ca kiểm thử, bằng chứng, kết quả và lỗi còn mở |
| `docs/report/` | Báo cáo môn học và kịch bản trình diễn |
| `database/README.md` | Chạy migration/seed, phân biệt dữ liệu demo và dữ liệu thật |

- Backend đọc cấu hình qua biến môi trường như `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. `.env.example` là mẫu; Spring Boot không tự nạp file `.env` nếu chưa cấu hình cơ chế nạp.
- Frontend chỉ dùng biến công khai, ví dụ `VITE_API_BASE_URL=/api`; Vite proxy được cấu hình riêng để trỏ đúng backend đang chạy.
- Không commit mật khẩu thật, cấu hình máy cá nhân, `node_modules/`, `dist/`, `target/`, log hoặc bản sao DB chứa dữ liệu riêng.
- `.gitignore` phải cho phép commit `.env.example`, lockfile và Maven Wrapper cần thiết.

## 7. Quy ước API và dữ liệu

### 7.1. Quy ước chung

- Prefix `/api`; URL dùng danh từ số nhiều và kebab-case, ví dụ `/api/fee-periods`.
- JSON dùng camelCase; bảng/cột database dùng snake_case; enum dùng chữ hoa như `UNPAID`.
- ID trả dạng chuỗi trong JSON và TypeScript để không phụ thuộc giới hạn số nguyên JavaScript.
- Tiền, đơn giá và diện tích trả dạng chuỗi thập phân, ví dụ `"840000"`, `"5000.00"`, `"70.25"`. Backend parse và validate; frontend không tính tiền giao dịch từ các chuỗi này.
- Ngày nghiệp vụ dùng `YYYY-MM-DD`. Thời điểm tạo/thu dùng ISO 8601 UTC, ví dụ `2026-11-14T03:30:00Z`; giao diện hiển thị theo `Asia/Ho_Chi_Minh`.
- Bộ lọc ngày dùng ngày Việt Nam; backend chuyển thành khoảng thời điểm từ đầu ngày bắt đầu đến trước đầu ngày sau ngày kết thúc.
- Danh sách dùng `page` bắt đầu từ 0, `size` mặc định 20/tối đa 100, `sort=createdAt,desc`; backend chỉ chấp nhận trường sort đã cho phép.
- Bộ lọc văn bản dùng `q`; bộ lọc còn lại đặt tên rõ như `status`, `feePeriodId`, `fromDate`, `toDate`. Đổi bộ lọc phải đưa giao diện về trang đầu.
- Một đối tượng thành công trả trực tiếp DTO. Danh sách trả một DTO phân trang thống nhất; không trộn nhiều lớp `data`/`result` khác nhau theo module.
- Dùng `GET` để đọc, `POST` để tạo/hành động, `PUT` để cập nhật toàn bộ trường cho phép, `PATCH` cho thay đổi hẹp. Không thay đổi dữ liệu bằng `GET`.

Ví dụ danh sách:

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

Ví dụ lỗi:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Dữ liệu chưa hợp lệ",
  "fieldErrors": {
    "area": "Diện tích phải lớn hơn 0"
  },
  "details": {},
  "timestamp": "2026-11-14T03:30:00Z"
}
```

| HTTP status | Trường hợp |
| --- | --- |
| `200` | Đọc/cập nhật/hành động thành công hoặc trả kết quả yêu cầu đã xử lý |
| `201` | Tạo mới thành công |
| `204` | Thành công không có body, ví dụ đăng xuất |
| `400` | JSON/tham số sai kiểu hoặc thiếu trường bắt buộc |
| `401` | Chưa đăng nhập, phiên hết hạn hoặc bị vô hiệu hóa |
| `403` | Thiếu quyền hoặc CSRF không hợp lệ; phân biệt bằng `code` |
| `404` | Không tìm thấy đối tượng |
| `409` | Trùng dữ liệu, đã thu, dữ liệu xem trước thay đổi hoặc xung đột đồng thời |
| `422` | Request đúng cấu trúc nhưng chưa đủ điều kiện nghiệp vụ |
| `500` | Lỗi ngoài dự kiến; không trả stack trace, SQL hoặc thông tin bí mật |

### 7.2. Danh sách endpoint chính

Đây là hợp đồng khởi đầu. DTO cụ thể được hoàn thiện trước khi nối giao diện của từng phase và ghi vào `docs/api/`.

| Nhóm | Endpoint | Quyền |
| --- | --- | --- |
| Kiểm tra hoạt động | `GET /api/health` | Công khai; không lộ cấu hình |
| Phiên | `GET /api/auth/csrf`, `POST /api/auth/login` | Công khai; login cần CSRF hợp lệ |
| Phiên | `GET /api/auth/me`, `POST /api/auth/logout` | Đã đăng nhập |
| Hồ sơ | `PUT /api/users/me`, `POST /api/auth/change-password` | Tài khoản của mình |
| Tài khoản | `GET/POST /api/users`, `PUT /api/users/{id}` | ADMIN |
| Tài khoản | `PATCH /api/users/{id}/status`, `PATCH /api/users/{id}/role` | ADMIN |
| Căn hộ | `GET /api/apartments`, `GET /api/apartments/{id}` | ADMIN/STAFF |
| Căn hộ | `POST /api/apartments`, `PUT /api/apartments/{id}` | ADMIN |
| Hộ | `GET /api/households`, `GET /api/households/{id}` | ADMIN/STAFF |
| Hộ | `POST /api/households`, `PUT /api/households/{id}` | ADMIN |
| Đại diện hộ | `PUT /api/households/{id}/representative` | ADMIN |
| Cư dân | `GET /api/residents`, `GET /api/residents/{id}` | ADMIN/STAFF |
| Cư dân | `POST /api/residents`, `PUT /api/residents/{id}` | ADMIN |
| Đăng ký cư trú | `GET /api/temporary-registrations` | ADMIN/STAFF |
| Đăng ký cư trú | `POST /api/temporary-registrations`, `PUT /api/temporary-registrations/{id}`, `POST /api/temporary-registrations/{id}/end` | ADMIN |
| Biến động | `GET /api/residence-events` | ADMIN/STAFF |
| Biến động | `POST /api/residence-events` | ADMIN |
| Loại phí | `GET /api/fee-types` | ADMIN/STAFF |
| Loại phí | `POST /api/fee-types`, `PUT /api/fee-types/{id}` | ADMIN |
| Kỳ thu | `GET /api/fee-periods`, `GET /api/fee-periods/{id}` | ADMIN/STAFF |
| Kỳ thu | `POST /api/fee-periods`, `PUT /api/fee-periods/{id}/items`, `POST /api/fee-periods/{id}/close` | ADMIN |
| Phát hành | `POST /api/fee-periods/{id}/preview-invoices`, `POST /api/fee-periods/{id}/issue-invoices` | ADMIN |
| Hóa đơn | `GET /api/invoices`, `GET /api/invoices/{id}` | ADMIN/STAFF |
| Thu hóa đơn | `POST /api/invoices/{id}/pay` | ADMIN/STAFF |
| Phiếu thu | `GET /api/receipts`, `GET /api/receipts/{id}` | ADMIN/STAFF |
| Đợt đóng góp | `GET /api/contribution-campaigns`, `GET /api/contribution-campaigns/{id}` | ADMIN/STAFF |
| Đợt đóng góp | `POST /api/contribution-campaigns`, `PUT /api/contribution-campaigns/{id}`, `POST /api/contribution-campaigns/{id}/close` | ADMIN |
| Nhận đóng góp | `POST /api/contribution-campaigns/{id}/donations` | ADMIN/STAFF |
| Báo cáo | `GET /api/reports/collections`, `GET /api/reports/contributions`, `GET /api/reports/invoice-status` | ADMIN/STAFF |
| Tổng quan | `GET /api/dashboard` | ADMIN/STAFF |

API cập nhật hồ sơ/tài khoản không nhận mật khẩu băm hoặc cho phép gán tự do mọi trường entity. Thay đổi thành viên/căn hộ hiện tại phải qua nghiệp vụ cư trú; không sửa khóa ngoại hiện tại bằng form chỉnh hồ sơ thông thường.

### 7.3. Hợp đồng các thao tác quan trọng

**Phát hành hóa đơn:**

- Request xem trước gửi kỳ từ URL và danh sách `apartmentIds`. Backend trả các dòng tính tiền, đối tượng thiếu dữ liệu và `previewFingerprint` đại diện cho dữ liệu vừa xem.
- Request phát hành gửi lại phạm vi đã xem và `previewFingerprint`. Backend tính lại từ nguồn thật, so sánh và chỉ phát hành khi dữ liệu chưa thay đổi; fingerprint không thay thế kiểm tra quyền hoặc dữ liệu.
- Một request phát hành là một transaction cho các hóa đơn mới của phạm vi đó; hóa đơn đã tồn tại được bỏ qua và liệt kê riêng.
- Nếu một căn chưa có hóa đơn thiếu dữ liệu, trả `422` cùng danh sách cần bổ sung và không tạo hóa đơn mới nào trong request đó.
- Khóa kỳ trong lúc kiểm tra/chốt giá/phát hành; kiểm soát thay đổi dữ liệu căn hộ trong transaction. Ràng buộc căn hộ–kỳ vẫn là lớp bảo vệ cuối cùng.
- Kết quả thành công có số hóa đơn tạo mới, số đã tồn tại và ID tương ứng. Gửi lại request không sinh hóa đơn trùng.

**Thu hóa đơn:**

```json
{
  "method": "CASH",
  "payerName": "Nguyễn Văn An",
  "note": "Đã nhận đủ tiền"
}
```

`method` là `CASH` hoặc `BANK_TRANSFER`. API lấy hóa đơn từ URL, lấy người thu từ phiên và thời điểm từ server; trả `ReceiptResponse` sau khi transaction thành công.

**Nhận đóng góp:**

```json
{
  "householdId": "12",
  "amount": "100000",
  "method": "CASH",
  "payerName": "Nguyễn Văn An",
  "note": "Đóng góp tự nguyện",
  "requestId": "8e374d95-590a-4a20-8c9c-cb91e8697e43"
}
```

Frontend tạo UUID cho một lần xác nhận, giữ nguyên UUID khi gửi lại sau lỗi mạng. Chỉ tạo UUID mới cho một thao tác đóng góp mới; không tạo lại mỗi lần retry. Backend lưu yêu cầu chuẩn hóa hoặc dấu vết đủ để đối chiếu nội dung cùng phiếu thu.

## 8. Kế hoạch thực hiện theo phase

### 8.1. Tổng quan

Đánh số mới thống nhất: thêm Phase 0; Phase 13 là phiếu thu, Phase 14 là đóng góp. Các phase còn lại giữ thứ tự nghiệp vụ của kế hoạch gốc.

| Phase | Kết quả | Route chính | Trạng thái |
| --- | --- | --- | --- |
| 0 | Chốt phạm vi, dữ liệu và hợp đồng lõi | Chưa có giao diện | TODO |
| 1 | Chạy frontend/backend/MySQL và migration | Nền tảng | DONE |
| 2 | Đăng nhập, phiên và đăng xuất | `/login` | DONE |
| 3 | Layout, menu và bảo vệ route | `/dashboard` tạm | DONE |
| 4 | Hồ sơ và đổi mật khẩu | `/profile` | DONE |
| 5 | Cấp/quản lý tài khoản | `/users` | DONE |
| 6 | Căn hộ và người chịu phí | `/apartments`, `/apartments/:id` | DONE |
| 7 | Hộ, người đại diện và cư dân | `/households`, `/households/:id`, `/residents` | DONE |
| 8 | Cư trú và lịch sử biến động | `/temporary-registrations`, `/residence-events` | TODO |
| 9 | Danh mục phí | `/fee-types` | TODO |
| 10 | Kỳ thu và bộ đơn giá | `/fee-periods`, `/fee-periods/:id` | TODO |
| 11 | Xem trước/phát hành/tra hóa đơn | `/invoices`, `/invoices/preview`, `/invoices/:id` | TODO |
| 12 | Nhận đủ tiền hóa đơn | `/invoices/:id/pay` | TODO |
| 13 | Lịch sử và chi tiết phiếu thu | `/receipts`, `/receipts/:id` | TODO |
| 14 | Đợt đóng góp và nhận tiền tự nguyện | `/contribution-campaigns`, `/contribution-campaigns/:id` | TODO |
| 15 | Báo cáo và dashboard thật | `/reports`, `/dashboard` | TODO |
| 16 | Kiểm thử toàn hệ thống và demo | Toàn website | TODO |

Route xem trước có thể nhận kỳ bằng query `feePeriodId`; khai báo rõ với router để không bị hiểu `preview` là ID hóa đơn. Trang chi tiết cư dân riêng chỉ tạo khi cần; v1.0 có thể xem/sửa bằng form trong danh sách hoặc chi tiết hộ.

### Phase 0 — Chốt phạm vi và thiết kế lõi

**Mục tiêu:** có cơ sở thống nhất trước khi tạo bảng và viết form.

- [ ] Đọc và thống nhất phạm vi, ma trận quyền, quy tắc tại mục 2–3.
- [ ] Vẽ ERD chi tiết dựa trên mục 4; xác định khóa ngoại, ràng buộc duy nhất và liên kết hiện tại/lịch sử.
- [ ] Chốt cách lưu người chịu phí cho căn hộ đang ở và căn hộ trống.
- [ ] Chốt DTO và mã lỗi cho đăng nhập, phân trang, phát hành, thu hóa đơn, nhận đóng góp.
- [ ] Phác thảo login, layout, danh sách căn hộ, chi tiết hộ, xem trước hóa đơn và màn thu.
- [ ] Ghi rõ giới hạn đầu vào, quy tắc làm tròn, thời gian, đóng kỳ và giữ chứng từ.
- [ ] Lập dữ liệu demo: căn hộ 70 m², một hộ ba thành viên, hai loại phí và tài khoản hai vai trò.

**Hoàn thành khi:** mô tả được luồng căn hộ → hộ/cư dân → hóa đơn → thu đủ → phiếu thu và xác định mỗi dữ liệu được lưu ở đâu.

### Phase 1 — Khởi tạo dự án, database và API

**Module:** hạ tầng chung, `user`. **Kết quả:** trình duyệt đọc được dữ liệu từ MySQL qua backend.

- [x] Tạo khung `frontend/`, `backend/`, `database/`, `docs/`, README, `.gitignore`, `.editorconfig` và cấu hình môi trường mẫu.
- [x] Repository Git đã có tại thư mục gốc.
- [x] Khởi tạo Vite React TypeScript; chọn npm và tạo `package-lock.json` để quản lý trong Git.
- [x] Khởi tạo Spring Boot cùng Web, Security, Validation, JPA, Flyway và MySQL driver; giữ Maven Wrapper.
- [x] Ghi phiên bản thực tế, cấu hình mẫu và lệnh chạy vào README.
- [x] Tạo database; cấu hình bằng biến môi trường và kết nối JPA ở chế độ validate.
- [x] Tạo migration `users`; thêm initializer dev cho cả ADMIN và STAFF để Phase 2 có thể thử hai vai trò.
- [x] Tạo `/api/health`; API đọc dữ liệu mẫu tạm thời chỉ hoạt động ở profile dev và phải gỡ sau khi có API thật.
- [x] Tạo `src/lib/api.ts`, định dạng lỗi chung và Vite proxy `/api`.
- [x] Từ frontend đọc dữ liệu mẫu an toàn, không trả mật khẩu băm hoặc thông tin kết nối.
- [x] Thử migrate một database trống và chạy lại không nhân đôi dữ liệu mẫu.

**Hoàn thành khi:** máy khác làm theo README khởi động được ba thành phần và frontend hiển thị dữ liệu lấy từ MySQL.

### Phase 2 — Đăng nhập và quản lý phiên

**Route:** `/login`, `/dashboard` tạm. **Component:** `LoginPage`, `LoginForm`, `AuthProvider`.

- [x] Dựng form tên đăng nhập/mật khẩu, hiện/ẩn mật khẩu, gửi bằng Enter và lỗi tại form.
- [x] Thêm trạng thái đang gửi, khóa nút và kiểm tra màn hình nhỏ.
- [x] Làm CSRF, login, me và logout theo session cookie tại mục 5.2.
- [x] Sau đăng nhập, nạp hồ sơ/quyền và chuyển đến dashboard tạm.
- [x] Khi tải lại ứng dụng, kiểm tra phiên trước khi quyết định chuyển route; không nháy trang login khi phiên còn hợp lệ.
- [x] Đã đăng nhập mở login thì chuyển về nội bộ; phiên hết hạn thì xóa trạng thái phiên phía frontend.
- [x] Thử ADMIN/STAFF, mật khẩu sai, tài khoản khóa, request thiếu CSRF, reload và logout.
- [x] Viết kiểm thử tích hợp login/me/logout và API bị từ chối khi chưa có phiên hợp lệ.

**Hoàn thành khi:** đăng nhập bằng dữ liệu thật, tải lại vẫn nhận đúng phiên và sau đăng xuất không gọi được API bảo vệ.

Chia nhỏ Phase 2 để kiểm tra từng phần (dừng sau mỗi phần chờ người dùng kiểm tra):

1. Form `/login`: hoàn thành và đã được người dùng cho tiếp tục.
2. Backend CSRF, login và kiểm tra phiên: hoàn thành; kiểm thử trên MySQL thật.
3. Nối frontend, khôi phục phiên khi reload và dashboard tạm: hoàn thành; người dùng đã thử đăng nhập trên web và cho tiếp tục.
4. Logout và kiểm thử toàn luồng: hoàn thành; Maven verify PASS 14 test, frontend build PASS, HTTP và Chrome PASS. Dừng chờ người dùng kiểm tra phần cuối trước Phase 3.

Chi tiết kiểm tra từng phần: [Phase 2](./docs/testing/phase-2.md).

### Phase 3 — Layout và điều hướng

**Component:** `AppLayout`, `Sidebar`, `Header`, `ProtectedRoute`.

- [x] Dựng sidebar, header, vùng nội dung, tên người dùng/vai trò và đăng xuất.
- [x] Khai báo route và phân quyền theo mục 2.3; có trang không tìm thấy/không có quyền.
- [x] Thêm menu cho chức năng đã triển khai. Chức năng chưa làm chưa tạo link thao tác như thể đã sử dụng được.
- [x] Hiển thị menu đang chọn, thu gọn sidebar và hỗ trợ màn hình nhỏ.
- [x] Tạo UI dùng chung tối thiểu: Button, Input, Table, Modal/Confirm, badge và Pagination.
- [x] Tạo trạng thái loading, empty, error và cách hiển thị ngày/tiền/diện tích.
- [x] Kiểm tra mở trực tiếp route nội bộ, reload, thiếu phiên và sai vai trò.

**Hoàn thành khi:** login → dashboard tạm → điều hướng các trang đã có → logout chạy đúng; chưa yêu cầu trang hồ sơ hoàn thiện trước Phase 4.

Chia nhỏ Phase 3, dừng sau mỗi phần để người dùng kiểm tra:

1. AppLayout, Sidebar, Header và dashboard tạm: đã triển khai, frontend build và Chrome PASS; người dùng đã kiểm tra và cho tiếp tục.
2. Router, ProtectedRoute, phân quyền và trang không tìm thấy/không có quyền: người dùng đã kiểm tra và cho tiếp tục sau khi sửa 403 không tự chuyển login. Route /users dành cho ADMIN được giữ cho Phase 5: ADMIN hiện thấy 404 vì trang chưa triển khai, STAFF bị chặn bằng 403. Chưa có link menu cho chức năng này.
3. UI dùng chung, trạng thái trang, định dạng dữ liệu và kiểm thử toàn Phase 3: hoàn thành triển khai; frontend/backend build PASS, 6 test định dạng và 14 test tích hợp PASS, Chrome kiểm tra toàn luồng PASS. Trang mẫu /dev/ui chỉ có ở Vite dev và yêu cầu ADMIN; chờ người dùng kiểm tra phần cuối trước Phase 4.

Bằng chứng và hướng dẫn kiểm tra: [Phase 3](./docs/testing/phase-3.md).

### Phase 4 — Hồ sơ và đổi mật khẩu

**Route:** `/profile`. **Module:** frontend `profile`, backend `user`/`auth`.

- [x] Hiển thị tên đăng nhập, họ tên, liên hệ và vai trò; khóa chỉnh sửa tên đăng nhập/vai trò.
- [x] Làm form sửa hồ sơ với lưu/hủy; cập nhật tên ở header sau khi lưu.
- [x] Làm form mật khẩu hiện tại, mật khẩu mới và xác nhận; backend kiểm tra mật khẩu hiện tại.
- [x] Không cho request hồ sơ tự đổi role, active hoặc passwordHash.
- [x] Đổi mật khẩu thành công tăng `auth_version`, hủy phiên hiện tại và yêu cầu đăng nhập lại.
- [x] Kiểm tra phiên cũ ở trình duyệt khác bị từ chối; không chỉ chuyển trang ở frontend.
- [x] Thử mật khẩu hiện tại sai, xác nhận không khớp và cập nhật hồ sơ hợp lệ.

**Hoàn thành khi:** sửa được thông tin cho phép, đổi mật khẩu thật và mọi phiên cũ mất hiệu lực đúng quy tắc.

Chia nhỏ Phase 4, dừng sau mỗi phần để người dùng kiểm tra:

1. Xem hồ sơ thật tại /profile: người dùng đã kiểm tra và cho tiếp tục.
2. Sửa họ tên/liên hệ, lưu/hủy, validation và cập nhật tên header: đã triển khai PUT /api/users/me; frontend/backend build PASS, 24 test MySQL và Chrome ADMIN/STAFF PASS; chờ người dùng kiểm tra. Username/vai trò vẫn chỉ đọc; JSON có trường ngoài phạm vi bị từ chối.
3. Đổi mật khẩu, hủy mọi phiên cũ và kiểm thử toàn Phase 4: hoàn thành ngày 14/11/2026 theo yêu cầu hoàn thiện phần còn lại. POST /api/auth/change-password kiểm tra mật khẩu hiện tại, cập nhật BCrypt hash và tăng auth_version nguyên tử; hủy phiên hiện tại, phiên khác bị backend từ chối ở request tiếp theo. Maven verify PASS 33 test (9 test mật khẩu mới), frontend build và 6 test định dạng PASS; Chrome ADMIN/STAFF PASS trên database test riêng, gồm gửi lặp, lỗi mạng, đăng nhập lại và mobile. Chưa commit/push.

Chi tiết: [kiểm thử Phase 4](./docs/testing/phase-4.md), [API Phase 4](./docs/api/phase-4.md).

### Phase 5 — Cấp và quản lý tài khoản

**Route:** `/users`. **Module:** `users`/`user`. **Quyền:** ADMIN.

- [x] Làm danh sách có tìm tên/tên đăng nhập, lọc vai trò/trạng thái và phân trang.
- [x] Làm form cấp tài khoản; vai trò mặc định STAFF, mật khẩu khởi tạo được băm ở backend.
- [x] Chặn trùng tên đăng nhập bằng kiểm tra và ràng buộc database.
- [x] Làm sửa hồ sơ tài khoản, đổi vai trò, khóa/mở; xác nhận thao tác quan trọng.
- [x] Tăng `auth_version` khi đổi quyền/khóa; kiểm tra tác dụng với phiên đã đăng nhập.
- [x] Bảo vệ ADMIN hoạt động cuối cùng trong transaction, bao gồm trường hợp thao tác đồng thời.
- [x] Viết kiểm thử STAFF bị từ chối API, trùng tên đăng nhập và bảo vệ ADMIN cuối cùng.

**Hoàn thành khi:** ADMIN cấp STAFF đăng nhập được; STAFF không quản lý tài khoản; quyền/trạng thái mới được backend áp dụng.

Kết quả ngày 14/11/2026: hoàn thành trên nhánh feat/phase5-user-management. Maven verify/JAR PASS 49 test (16 test quản lý tài khoản mới), frontend build và Chrome PASS. Migration V3 tạo bản ghi khóa cố định để tuần tự hóa thao tác quản lý, kiểm tra lại người thực hiện và bảo vệ ADMIN cuối cùng ngay cả khi thao tác đồng thời. Chưa commit/push; chờ người dùng kiểm tra giao diện. Chi tiết: [API Phase 5](./docs/api/phase-5.md), [kiểm thử Phase 5](./docs/testing/phase-5.md).

### Phase 6 — Căn hộ và người chịu phí

**Route:** `/apartments`, `/apartments/:id`. **Module:** `apartments`/`apartment`.

- [x] Migration bảng căn hộ gồm thông tin người chịu phí tại mục 3.3.
- [x] Danh sách mã căn, tầng, diện tích, tình trạng; tìm/lọc/phân trang tại backend.
- [x] Form thêm/sửa; kiểm tra mã duy nhất, diện tích dương, tầng và giới hạn đầu vào hợp lệ.
- [x] Trang chi tiết hiển thị căn hộ/người chịu phí; khu vực hộ và cư dân nối ở Phase 7.
- [x] ADMIN thêm/sửa; STAFF xem/tra cứu. Ngừng sử dụng thay cho xóa dữ liệu đã tham chiếu.
- [x] Cho lưu căn hộ thiếu người chịu phí trong lúc nhập dữ liệu, nhưng ghi rõ chưa đủ điều kiện phát hành hóa đơn.
- [x] Thử căn 70 m², diện tích thập phân, mã trùng, diện tích âm và quyền STAFF.

**Hoàn thành khi:** thêm/sửa/tra cứu thật; lưu được thông tin người chịu phí độc lập với hồ sơ cư dân.

Kết quả 14/11/2026: hoàn thành; 64 test backend, frontend build và Chrome PASS. Chi tiết: [kiểm thử Phase 6](./docs/testing/phase-6.md), [API Phase 6](./docs/api/phase-6.md). Tầng hiện hỗ trợ 1–100; diện tích 0,01–100.000 m², tối đa 2 số thập phân; mã căn 1–32 ký tự. Tình trạng có người ở nối theo hộ ở Phase 7. Chưa commit/push.

### Phase 7 — Hộ gia đình và cư dân

**Route:** `/households`, `/households/:id`, `/residents`. **Module:** `households`, `residents`.

- [x] Migration hộ/cư dân/quan hệ; bảo vệ căn hộ hiện tại khỏi bị gán hai hộ.
- [x] Danh sách hộ có mã, căn hộ, người đại diện, liên hệ và số thành viên hiện tại.
- [x] Form tạo hộ cùng người đại diện trong một transaction; lỗi thì rollback toàn bộ.
- [x] Chi tiết hộ có danh sách thành viên, thêm/sửa hồ sơ và đổi người đại diện.
- [x] Kiểm tra người đại diện thuộc hộ; không bắt buộc trẻ nhỏ có điện thoại riêng.
- [x] Danh sách cư dân có tìm tên, lọc căn/hộ/trạng thái và phân trang.
- [x] Nối dữ liệu hộ/cư dân sang chi tiết căn hộ và thao tác sao chép người đại diện thành người chịu phí.
- [x] Không cho sửa liên kết cư trú trực tiếp trong form hồ sơ; bổ sung nghiệp vụ chuyển ở Phase 8.
- [x] Thử tạo hộ ba người, tạo hộ trùng căn, đổi đại diện và lỗi giữa chừng khi tạo hộ.

**Hoàn thành khi:** danh sách hộ, chi tiết căn và cư dân khớp nhau; không tạo dữ liệu dở dang hoặc hộ có đại diện không hợp lệ.

Kết quả 30/11/2026: hoàn thành; 72 test backend (`mvn verify`) và frontend (`typecheck`, `vite build`, 6 `test:format`) PASS. Chi tiết: [API Phase 7](./docs/api/phase-7.md), [kiểm thử Phase 7](./docs/testing/phase-7.md). Chưa chạy kiểm thử trình duyệt tự động; chưa commit/push.

### Phase 8 — Tạm trú/tạm vắng và biến động

**Route:** `/temporary-registrations`, `/residence-events`. **Module:** `residence`.

- [ ] Migration đăng ký và sự kiện; xác định các loại chuyển đến/chuyển đi/chuyển hộ/chuyển căn cần dùng.
- [ ] Danh sách và form đăng ký có người, loại, ngày, địa chỉ, lý do; lọc theo thời gian/căn hộ.
- [ ] Kiểm tra khoảng ngày và chồng khoảng; khi có thể ghi đồng thời phải kiểm soát theo cư dân.
- [ ] Làm kết thúc đăng ký, giữ lịch sử và hiển thị trạng thái theo ngày Việt Nam.
- [ ] Làm chuyển một người/chuyển cả hộ; cập nhật liên kết hiện tại và lịch sử trong một transaction.
- [ ] Xử lý người đại diện khi chuyển đi, giải phóng căn hộ cũ và chặn căn hộ đích đã có hộ.
- [ ] Giữ thông tin người chịu phí độc lập; yêu cầu ADMIN kiểm tra/cập nhật khi đổi người ở.
- [ ] Hiển thị lịch sử trước/sau, ngày hiệu lực, ngày nhập và người thực hiện; không sửa/xóa sự kiện cũ.
- [ ] Thử tạm vắng vẫn được tính là thành viên, chuyển đi giảm số hiện tại và vẫn tra được lịch sử.

**Hoàn thành khi:** cư trú hiện tại và lịch sử thống nhất; không mất hồ sơ hoặc sinh hai hộ hiện tại cho cùng căn.

### Phase 9 — Danh mục khoản thu

**Route:** `/fee-types`. **Module:** `fees`/`fee`.

- [ ] Migration và seed hai loại phí: dịch vụ, quản lý; mã duy nhất.
- [ ] Danh sách/form tên, mã, mô tả, cách tính và trạng thái.
- [ ] V1.0 dùng cách tính theo diện tích; đơn giá thuộc kỳ thu, không đặt một giá toàn cục lên loại phí.
- [ ] Loại đã tham chiếu chỉ được ngừng dùng cho kỳ mới, không xóa lịch sử hoặc làm mất khoản đã chốt trong kỳ.
- [ ] ADMIN sửa, STAFF xem; thử trùng mã, tên trống và ngừng dùng một khoản.

**Hoàn thành khi:** có danh mục chọn được cho kỳ và dữ liệu cũ không phụ thuộc tên/trạng thái hiện tại của danh mục.

### Phase 10 — Kỳ thu và cấu hình đơn giá

**Route:** `/fee-periods`, `/fee-periods/:id`. **Module:** `fees`/`fee`.

- [ ] Migration kỳ và dòng đơn giá; unique tháng/năm, unique loại phí trong kỳ.
- [ ] Danh sách lọc năm/trạng thái, tạo kỳ và xem chi tiết.
- [ ] Chọn khoản áp dụng, nhập đơn giá, ghi rõ đơn vị đồng/m²/tháng.
- [ ] Chặn đơn giá không dương và các sửa đổi khi kỳ đã chốt giá/đóng.
- [ ] Nút đóng kỳ có xác nhận; không đổi trạng thái hóa đơn và không có thao tác mở lại.
- [ ] Nút xem trước chỉ hoạt động khi phần Phase 11 đã nối; không đánh dấu Phase 10 phụ thuộc vào giao diện chưa có.
- [ ] Tạo kỳ demo có giá 5.000 và 7.000; kỳ khác có bộ giá độc lập.
- [ ] Thử kỳ trùng, khoản trùng, giá sai, kỳ đóng; kiểm thử khóa giá bổ sung khi nối Phase 11.

**Hoàn thành khi:** tạo/lưu bộ giá riêng theo kỳ và bảo vệ được điều kiện sửa cấu hình.

### Phase 11 — Xem trước và phát hành hóa đơn

**Route:** `/invoices`, `/invoices/preview`, `/invoices/:id`. **Module:** `invoices`/`invoice`.

- [ ] Migration hóa đơn/dòng phí; unique căn hộ–kỳ và mã hóa đơn.
- [ ] ADMIN chọn kỳ/phạm vi, backend đọc dữ liệu và tính theo mục 3.5.
- [ ] Hiển thị căn hộ, người chịu phí, diện tích, từng dòng, tổng và đối tượng thiếu dữ liệu.
- [ ] Trả fingerprint xem trước; khi phát hành kiểm tra lại và yêu cầu xem lại nếu dữ liệu đổi.
- [ ] Phát hành theo hợp đồng mục 7.3; chốt giá kỳ, lưu bản chụp và `UNPAID` cùng transaction.
- [ ] Không tạo chứng từ ở bước xem trước; không tin tiền từ client; không sửa số tiền sau phát hành.
- [ ] Làm danh sách tìm/lọc kỳ/trạng thái, phân trang và chi tiết từng dòng phí.
- [ ] Nối nút thu sau Phase 12; không để đường dẫn đến trang chưa có làm hỏng demo phase này.
- [ ] Viết kiểm thử: 70 m² × (5.000 + 7.000) = 840.000 đồng; diện tích thập phân và làm tròn HALF_UP.
- [ ] Viết kiểm thử phát hành trùng/đồng thời, thiếu dữ liệu rollback lô, thay đổi sau preview và khóa cấu hình kỳ.
- [ ] Sửa diện tích/người chịu phí hiện tại và kiểm tra hóa đơn cũ giữ nguyên.

**Hoàn thành khi:** phát hành đúng tiền, đúng phạm vi, không trùng và không bị thay đổi bởi dữ liệu hiện tại.

### Phase 12 — Xác nhận thu đủ hóa đơn

**Route:** `/invoices/:id/pay`. **Module:** `payments`/`payment`.

- [ ] Migration phiếu thu cho cả nguồn hóa đơn/đóng góp, mã duy nhất và unique `invoice_id`.
- [ ] Nếu bảng đợt đóng góp chưa có, bổ sung khóa ngoại/điều kiện nguồn đóng góp tại Phase 14; không để quan hệ chưa được bảo vệ khi bắt đầu nhận đóng góp.
- [ ] Hiển thị hóa đơn và tổng chỉ đọc; thêm phương thức, người thực tế nộp, ghi chú và xác nhận đã nhận đủ.
- [ ] Khóa nút khi gửi nhưng vẫn bảo vệ bằng transaction/khóa bản ghi/unique ở backend.
- [ ] Làm pay API lấy tiền từ hóa đơn, tạo phiếu và chuyển `PAID` nguyên tử.
- [ ] Trả phiếu thu vừa tạo để hiển thị ngay; chưa phụ thuộc trang lịch sử ở Phase 13.
- [ ] Xử lý API báo đã thanh toán bằng tải lại hóa đơn và cung cấp phiếu hiện có; không tự gửi lại như giao dịch mới.
- [ ] Viết kiểm thử thu 840.000, client cố gửi tiền khác, hai người thu cùng hóa đơn, mất response rồi gửi lại và lỗi ghi phiếu phải rollback.
- [ ] Kiểm thử hóa đơn của kỳ `CLOSED` vẫn thu được nếu còn `UNPAID`.

**Hoàn thành khi:** một hóa đơn được thu đủ đúng một lần; phiếu và trạng thái luôn khớp nhau, kể cả lỗi/đồng thời.

### Phase 13 — Lịch sử và chi tiết phiếu thu

**Route:** `/receipts`, `/receipts/:id`. **Module:** `receipts`/`payment`.

- [ ] Làm danh sách tìm mã phiếu/hộ/căn, lọc thời gian/loại/phương thức/người thu và phân trang.
- [ ] Chi tiết có mã, người nộp/thu, căn hộ/hộ, số tiền, thời điểm, phương thức và ghi chú.
- [ ] Phiếu phí liên kết hóa đơn; phần phiếu đóng góp nối khi Phase 14 hoàn thành.
- [ ] Nối nút xem phiếu trên hóa đơn `PAID` và màn thu thành công.
- [ ] Hiển thị bản chụp thông tin chứng từ; không có API/nút sửa hoặc xóa.
- [ ] Thử bộ lọc kết hợp, nhiều trang, STAFF tra cứu và đổi hồ sơ hiện tại không làm sai chứng từ.

**Hoàn thành khi:** demo trọn luồng phát hành → thu đủ → tra lại phiếu từ danh sách và hóa đơn.

### Phase 14 — Đóng góp tự nguyện

**Route:** `/contribution-campaigns`, `/contribution-campaigns/:id`. **Module:** `contributions`/`contribution`.

- [ ] Migration đợt đóng góp; hoàn thiện FK/ràng buộc nguồn và `request_id` của phiếu thu.
- [ ] ADMIN tạo/sửa đợt chưa đóng, đóng đợt; STAFF xem. Đợt đóng không mở lại trong v1.0.
- [ ] Danh sách/chi tiết có thời gian, trạng thái, tổng thực nhận và danh sách phiếu.
- [ ] Form nhận tiền chọn hộ, số nguyên đồng dương, phương thức, người nộp, ghi chú và xác nhận.
- [ ] Giữ `requestId` khi retry; backend kiểm tra lặp, điều kiện nhận và dùng nghiệp vụ phiếu thu chung.
- [ ] Đóng đợt/nhận tiền khóa cùng bản ghi; không nhận giao dịch mới sau khi đóng.
- [ ] Nối phiếu đóng góp vào trang lịch sử/chi tiết và liên kết ngược về đợt.
- [ ] Viết kiểm thử 100.000 đồng, tiền âm/0/lẻ đồng, ngoài thời gian nhận, đợt đóng và nhận đồng thời với đóng đợt.
- [ ] Viết kiểm thử gửi lặp không tạo thêm phiếu, đổi nội dung cùng requestId bị từ chối, thao tác mới cùng hộ tạo được phiếu riêng.
- [ ] Kiểm tra hộ không tham gia không phát sinh hóa đơn/nghĩa vụ thanh toán.

**Hoàn thành khi:** đợt và tiền tự nguyện được quản lý độc lập; gửi lại không nhân đôi phiếu và số liệu đợt khớp phiếu.

### Phase 15 — Báo cáo và dashboard

**Route:** `/reports`, `/dashboard`. **Module:** `reports`, `dashboard`/`report`.

- [ ] Báo cáo phí thực thu theo thời gian/kỳ/loại; báo cáo đóng góp theo đợt/thời gian.
- [ ] Thống kê hóa đơn `UNPAID`/`PAID` theo kỳ; tách rõ ngày thu và kỳ hóa đơn.
- [ ] Tổng hợp toàn bộ dữ liệu thỏa bộ lọc ở backend; bảng đối chiếu và tổng dùng cùng điều kiện.
- [ ] Dashboard có căn hộ/hộ/cư dân hiện tại, tiền đã thu, số hóa đơn và phiếu gần nhất.
- [ ] Nút nhanh phù hợp quyền; biểu đồ chỉ thêm khi giúp đọc số liệu.
- [ ] Viết kiểm thử phiếu phí 840.000 + phiếu đóng góp 100.000 → tổng 940.000; thêm hóa đơn `UNPAID` không tăng tiền thực thu.
- [ ] Viết kiểm thử join nhiều dòng phí không cộng lặp, nhiều trang vẫn tổng đủ và lọc ngày đúng múi giờ.

**Hoàn thành khi:** dashboard/báo cáo dùng dữ liệu thật và đối chiếu được về phiếu thu.

### Phase 16 — Hoàn thiện, kiểm thử và triển khai demo

**Phạm vi:** toàn website; không để các nghiệp vụ mới dồn vào phase này.

- [ ] Rà menu, loading/empty/error, form, confirm, responsive và thông báo lỗi thống nhất.
- [ ] Chạy toàn bộ kiểm thử tự động đã viết; kiểm tra database test độc lập với demo.
- [ ] Chạy luồng ADMIN tạo STAFF → căn/hộ/cư dân → kỳ/giá → phát hành → STAFF thu → phiếu → báo cáo.
- [ ] Chạy luồng tạm vắng/chuyển đi, đổi người ở, đóng góp và chứng từ cũ giữ nguyên.
- [ ] Kiểm tra trái quyền, phiên cũ sau khóa/đổi mật khẩu, thiếu CSRF, phát hành trùng và thu trùng.
- [ ] Build frontend/backend, migrate database trống và nạp dữ liệu demo theo hướng dẫn.
- [ ] Cấu hình cùng origin, HTTPS, cookie phiên và SPA fallback cho môi trường demo.
- [ ] Thử mở trực tiếp/reload `/invoices/1`, `/receipts/1`; URL `/api` không bị trả nhầm HTML của SPA.
- [ ] Thử sao lưu/khôi phục database mẫu; gỡ API thử nghiệm và tắt seed dev ở môi trường không dùng demo seed.
- [ ] Hoàn thiện README, tài liệu API/ERD, kết quả kiểm thử, ảnh giao diện và kịch bản báo cáo.

**Hoàn thành khi:** người khác chạy được bằng README và thực hiện trọn luồng nghiệp vụ; không còn lỗi chặn chức năng chính.

## 9. Kiểm thử và điều kiện hoàn thành

### 9.1. Checklist cho mỗi trang/chức năng

- [ ] Có route và quyền phù hợp; mở trực tiếp hoặc tải lại vẫn hoạt động.
- [ ] Có trạng thái đang tải/không dữ liệu/lỗi; tránh gửi lặp từ UI.
- [ ] Form kiểm tra đầu vào ở frontend và backend; lỗi trường được hiển thị rõ.
- [ ] Nút chính nối API thật; dữ liệu đúng sau khi tải lại trình duyệt.
- [ ] Backend kiểm tra quyền; DTO không lộ mật khẩu hoặc cho gán trường ngoài phạm vi.
- [ ] Danh sách tìm/lọc/phân trang ở backend và không giữ số trang không hợp lệ sau đổi bộ lọc.
- [ ] Thay đổi có transaction khi tác động nhiều bản ghi; rollback không để dữ liệu dở dang.
- [ ] Chức năng tiền có quy tắc làm tròn, lưu bản chụp và chống lặp theo nguồn.
- [ ] Ca thành công, sai quyền và lỗi nghiệp vụ quan trọng đã chạy; có bằng chứng tại mục 11 hoặc `docs/testing/`.
- [ ] Hợp đồng API, migration và tài liệu đã cập nhật theo kết quả thực tế.

### 9.2. Các ca bắt buộc bảo vệ bằng kiểm thử tự động

| Nhóm | Ca cần bảo vệ | Phase bắt đầu |
| --- | --- | --- |
| Phiên | Login/logout, phiên không hợp lệ không truy cập API | 2 |
| Tài khoản | STAFF trái quyền, khóa/đổi mật khẩu vô hiệu phiên, ADMIN cuối cùng | 4–5 |
| Hộ/cư dân | Tạo hộ rollback; không gán trùng căn; người đại diện hợp lệ | 7–8 |
| Tiền | Công thức, diện tích thập phân, HALF_UP từng dòng, tổng dòng | 11 |
| Phát hành | Unique căn–kỳ, lô lỗi rollback, preview thay đổi, giá kỳ đã chốt | 11 |
| Thu hóa đơn | Hai request đồng thời, retry, rollback, tiền backend quyết định | 12 |
| Đóng góp | Idempotency, requestId khác nội dung, đóng đợt đồng thời nhận | 14 |
| Thống kê | Không đếm lặp, không tính UNPAID vào thực thu, tổng đủ qua phân trang | 15 |

Kiểm thử đơn vị phù hợp với công thức/quy tắc thuần. Kiểm thử transaction, unique, khóa và đồng thời phải chạy qua service/API thật với MySQL dành riêng cho test; không chứng minh các tính chất này chỉ bằng mock hoặc thay database khác. Nếu dùng transaction trong test, dữ liệu chuẩn bị cho hai request đồng thời phải được commit để cả hai cùng nhìn thấy.

## 10. Mốc demo và triển khai

### 10.1. Mốc demo

| Mốc | Sau phase | Luồng cần trình diễn |
| --- | --- | --- |
| Demo 1 | 3 | ADMIN/STAFF đăng nhập, reload phiên, layout và logout |
| Demo 2 | 7 | Cấp STAFF, tạo căn hộ có người chịu phí, tạo hộ và ba thành viên |
| Demo 3 | 11 | Tạo kỳ/giá, xem trước, phát hành 840.000 đồng và chặn trùng |
| Demo 4 | 13 | Thu đủ, chống hai người thu trùng, tra lại phiếu |
| Demo 5 | 15 | Đóng góp 100.000 đồng, tổng thực thu 940.000 đồng, lịch sử cư trú |
| Demo cuối | 16 | Chạy lại từ README, database trống, build và môi trường demo |

### 10.2. README cần trả lời được

1. Cần cài phiên bản Java, Node.js và MySQL nào?
2. Điền biến môi trường ở đâu, công cụ nào thực sự nạp các biến đó?
3. Tạo database, chạy migration và tạo ADMIN/STAFF demo bằng cách nào?
4. Chạy frontend/backend bằng lệnh nào trên Windows; port và proxy đang dùng là gì?
5. Chạy kiểm thử bằng database test nào và cách tránh ảnh hưởng dữ liệu demo?
6. Build và chạy môi trường demo ra sao; xử lý HTTPS/session cookie và route SPA thế nào?
7. Nạp lại dữ liệu demo, sao lưu/khôi phục và đối chiếu số tiền mẫu bằng cách nào?

Lệnh trong README phải được chạy thử trên dự án thực tế, không ghi lệnh cho công cụ chưa được cài hoặc script chưa tồn tại.

## 11. Theo dõi tiến độ và thay đổi

Quy ước Git theo yêu cầu người dùng: sau mỗi phần chức năng hoàn chỉnh và đã kiểm thử, nhắc người dùng đây là thời điểm phù hợp để commit/push, kèm phạm vi thay đổi và tên commit gợi ý. Những lần sau người dùng tự đẩy; chỉ thực hiện commit/push khi có yêu cầu rõ ràng. Làm trên branch riêng và đưa vào main qua PR sau khi kiểm tra; không tự merge.

### 11.1. Cách cập nhật trạng thái

- `TODO`: chưa bắt đầu. `DOING`: đang làm. `BLOCKED`: thiếu điều kiện cụ thể. `DONE`: đạt checklist và điều kiện hoàn thành.
- Cập nhật checklist trong `BlueMoon_Phase_lap_trinh_theo_tung_trang.md`; đồng bộ bản tóm tắt tại mục 8.1 theo kết quả thực tế. Giữ nguyên số phase đã thống nhất.
- Chỉ đánh dấu checkbox khi đã thực hiện. Không đánh dấu toàn bộ phase chỉ vì giao diện đã dựng xong.
- Khi xong phase, ghi ngày, người thực hiện, bằng chứng và giới hạn còn lại theo mẫu dưới đây.

```markdown
### Kết quả Phase <số> — <tên>

- Ngày hoàn thành:
- Người thực hiện:
- Commit hoặc PR, nếu có:
- Luồng đã chạy:
- Kiểm thử và kết quả:
- Migration/API đã thêm:
- Bằng chứng: đường dẫn tương đối tới docs/testing/ hoặc ảnh demo.
- Lỗi/giới hạn còn lại:
```

### 11.2. Nhật ký lỗi

Kết quả Phase 1 ngày 14/11/2026: đã chạy React → Vite proxy → Spring Boot → MySQL portable; migration V1 và seed ADMIN/STAFF hoạt động, chạy lại không trùng. Sáu kiểm thử tích hợp qua trên MySQL `bluemoon_test`; frontend build và backend đóng gói thành công. Chrome kiểm chứng trang có dữ liệu và trạng thái lỗi khi backend dừng. Xem [báo cáo kiểm thử](./docs/testing/phase-1.md), [hướng dẫn chạy](./README.md) và [ảnh giao diện](./docs/ui/phase-1-desktop.png). Chức năng đăng nhập sẽ triển khai ở Phase 2; không đánh dấu các phase khác hoàn thành.

| ID | Phase | Cách tái hiện | Kết quả mong đợi/thực tế | Mức ảnh hưởng | Trạng thái | Bằng chứng sửa |
| --- | --- | --- | --- | --- | --- | --- |
| PH1-001 | 1 | Chạy JVM với bộ nhớ tự động trên máy thiếu commit/pagefile | JVM không khởi động được | Chặn build/test | Đã sửa bằng cấu hình local gọn hơn | docs/testing/phase-1.md |

### 11.3. Nhật ký quyết định

| Ngày | Quyết định | Lý do và phạm vi ảnh hưởng |
| --- | --- | --- |
| 14/11/2026 | Dùng tài liệu này làm hướng dẫn chính | Hợp nhất kế hoạch phase và cấu trúc thư mục; giữ hai file gốc làm lịch sử |
| 14/11/2026 | Thêm Phase 0; làm phiếu thu ngay sau thu hóa đơn | Chốt dữ liệu trước khi code và hoàn thành sớm luồng thu phí |
| 14/11/2026 | Session cookie + CSRF; Flyway quản lý schema | Có một cơ chế phiên và một nơi quản lý cấu trúc bảng |
| 14/11/2026 | Lưu người chịu phí độc lập tại căn hộ; chụp vào hóa đơn | Hỗ trợ căn hộ trống và người chịu phí không phải cư dân |
| 14/11/2026 | HALF_UP từng dòng; giá kỳ khóa sau lần phát hành đầu; kỳ đóng vẫn thu hóa đơn cũ | Thống nhất tiền và vòng đời kỳ thu |
| 14/11/2026 | Tính trọn tháng; chưa có nghiệp vụ điều chỉnh chứng từ | Giữ phạm vi v1.0 rõ và không phát sinh trạng thái thanh toán ngoài hai trạng thái đã chọn |
| 14/11/2026 | Dựng khung thư mục và cấu hình mẫu | Bắt đầu Phase 1 ở phần tổ chức thư mục; Vite/Spring Boot, dependency và migration nghiệp vụ chưa khởi tạo |
| 14/11/2026 | Hoàn thành nền tảng Phase 1; dùng Node/MySQL portable trong repo local | Không đổi công cụ hệ thống; mật khẩu và data bị Git bỏ qua; database dev/test tách riêng, kết quả nằm trong docs/testing/phase-1.md |
| 14/11/2026 | Theo các phase và cập nhật checklist trong BlueMoon_Phase_lap_trinh_theo_tung_trang.md theo yêu cầu người dùng | Thay thế quy ước trước đó coi file phase là tài liệu lịch sử; hướng dẫn này tiếp tục chứa quy tắc nghiệp vụ/kiến trúc, docs/testing giữ bằng chứng kiểm thử |

### 11.4. Tài liệu gốc

- [Kế hoạch phase và checklist đang sử dụng](./BlueMoon_Phase_lap_trinh_theo_tung_trang.md).
- [Cấu trúc thư mục ban đầu](./BlueMoon_Cau_truc_thu_muc_du_an.md).

File phase được dùng làm checklist theo yêu cầu người dùng; chỉ đánh dấu khi đã đối chiếu mã nguồn và bằng chứng kiểm thử. File cấu trúc thư mục giữ để tham khảo lịch sử. Nếu cần thay đổi phạm vi so với đề gốc hoặc yêu cầu môn học, ghi quyết định mới tại đây trước khi mở rộng triển khai.
