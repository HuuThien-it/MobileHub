# Kết quả kiểm thử bản tích hợp – 28/12/2026

- Java 21, Maven 3.9.9, Spring Boot 3.5.6, Salespoint 10.1.0, H2.
- Maven clean verify: BUILD SUCCESS, 13 tests, failures 0, errors 0, skipped 0.
- FoundationTest: 3.
- SalespointInventoryFlowTest: 2 (EUR framework flow và tái hiện lỗi Order gốc VND).
- MobileHubScenarioTest: 8 (bán 250.000 VND, giá lịch sử, nhập lặp, số lượng không hợp lệ, thanh toán lỗi, stale stock/giá, rollback, tranh tồn, RBAC và MVC).
- JAR thật: quản lý tạo hai SKU, nhập A=5/B=4; staff bán 2A+1B; tiền 250.000 VND; tồn A=B=3; từ chối staff nhập kho và bán vượt tồn; giữ giá cũ sau chỉnh sản phẩm; stop/start H2 file và đọc lại đơn/tồn.
- PlantUML: 16 nguồn checkonly và render thành công. UMLet XML hợp lệ về cấu trúc; chưa chạy môi trường UMLet trực tiếp.
- Chưa kiểm thử MySQL, chưa kiểm tra trực quan giao diện qua Chromium vì môi trường không có binary chạy được. HTTP HTML thực tế đã được đọc và test.
- EX-03/04 chưa làm; PM-07 chưa chốt, cần nhóm xác nhận chính sách vai trò và phiên bản framework.
