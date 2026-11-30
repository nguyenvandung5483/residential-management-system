# Kiểm thử và bằng chứng

[Phase 6 — căn hộ](./phase-6.md): 64 test backend và Chrome ADMIN/STAFF; bao gồm mã trùng đồng thời, diện tích thập phân, bộ lọc/phân trang và responsive.

[Phase 7 — hộ gia đình và cư dân](./phase-7.md): 72 test backend (`mvn verify`) và frontend `typecheck`/`build`/`test:format` trên `bluemoon_test`.

Lưu ca kiểm thử, kết quả thực tế và bằng chứng theo phase/module. Đã có [Phase 1](./phase-1.md), [Phase 2](./phase-2.md), [Phase 3](./phase-3.md), [Phase 4](./phase-4.md) và [Phase 5](./phase-5.md); lệnh chạy kiểm thử nằm trong [README gốc](../../README.md).

Mẫu ghi nhận:

| Ca | Điều kiện/dữ liệu | Thao tác | Kết quả mong đợi | Kết quả thực tế | Bằng chứng |
| --- | --- | --- | --- | --- | --- |
| — | — | — | — | Chưa chạy | — |

Kiểm thử tự động đặt trong mã nguồn tương ứng. Kiểm thử transaction/unique/đồng thời phải chạy với MySQL dành riêng cho test, không dùng database demo hoặc dữ liệu thật.

Các ca bắt buộc: [mục kiểm thử trong hướng dẫn](../../BlueMoon_Huong_dan_du_an.md#9-kiểm-thử-và-điều-kiện-hoàn-thành).
