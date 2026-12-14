CREATE TABLE community_articles (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    category VARCHAR(32) NOT NULL,
    publication_date DATE NOT NULL,
    summary VARCHAR(500) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    image_url MEDIUMTEXT NULL,
    image_layout VARCHAR(8) NULL,
    image_position VARCHAR(64) NULL,
    author VARCHAR(120) NOT NULL,
    image_caption VARCHAR(250) NULL,
    hidden BOOLEAN NOT NULL DEFAULT FALSE,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    revision BIGINT NOT NULL DEFAULT 0,
    created_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_community_article_creator FOREIGN KEY (created_by) REFERENCES users(id),
    INDEX ix_community_articles_publication (deleted, hidden, publication_date)
);

INSERT INTO community_articles (id,title,category,publication_date,summary,content,author) VALUES
('1','Lịch bảo trì thang máy tòa A & B định kỳ tháng 12','Bảo trì','2026-12-10',
 'Kiểm tra kỹ thuật và bảo dưỡng hệ thống cáp tải từ 08:30 đến 11:30.',
 'Ban Quản Lý trân trọng thông báo lịch bảo trì thang máy định kỳ tại tòa A và tòa B vào sáng ngày 10/12/2026 (08:30 - 11:30). Trong thời gian này mỗi tòa sẽ tạm ngưng 1 thang để kỹ thuật viên kiểm tra an toàn.','Ban quản lý BlueMoon'),
('2','Ngày hội Kết nối Cư dân BlueMoon & Chợ phiên cuối tuần','Sự kiện','2026-12-14',
 'Gian hàng ẩm thực, trò chơi thiếu nhi và giao lưu văn nghệ tại sảnh trung tâm.',
 'Kính mời Quý cư dân cùng gia đình tham gia Ngày hội Kết nối Cư dân BlueMoon tổ chức tại khuôn viên sảnh trung tâm từ 16:00 - 20:30 ngày 14/12/2026.','Ban quản lý BlueMoon'),
('3','Thông báo thu phí quản lý & dịch vụ chung cư tháng 12/2026','Thông báo','2026-12-15',
 'Quý cư dân vui lòng kiểm tra hóa đơn và thanh toán qua mã QR trước hạn.',
 'Hóa đơn phí quản lý và dịch vụ tháng 12/2026 đã được phát hành. Quý cư dân có thể xem chi tiết tại mục Hóa đơn của tôi và quét mã QR để thanh toán nhanh chóng.','Ban quản lý BlueMoon');
