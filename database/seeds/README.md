# Dữ liệu phát triển và demo

Thêm seed theo module khi migration tương ứng đã có. Mỗi script cần ghi rõ điều kiện chạy, thứ tự và cách chạy lại không tạo dữ liệu trùng.

Dữ liệu mục tiêu: căn hộ 70 m², một hộ ba thành viên, phí dịch vụ 5.000 và phí quản lý 7.000 đồng/m²/tháng. Sau khi phát hành/thu, hóa đơn mẫu là 840.000 đồng; đóng góp mẫu là 100.000 đồng.

ADMIN/STAFF được tạo bởi initializer dev của backend từ biến môi trường và băm mật khẩu bằng `PasswordEncoder`; không đặt mật khẩu thô vào script SQL. Hiện chưa có initializer hoặc seed nghiệp vụ.

Không nạp seed demo vào database chứa dữ liệu thật.
