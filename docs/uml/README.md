# UML tích hợp — checkpoint nộp báo cáo G08 (02/01/2027)

## Mốc đối chiếu

- Mã nguồn chính thức: main `5f92188b1333986b92e245d0bb0c4268745af41d`, đã merge #22 (gồm #38, #39 EX-03, #40 EX-04, #41 FR-07, #42 F06 UML) và #43.
- Quản lý tài khoản nhân viên: PR [#43](https://github.com/HuuThien-it/MobileHub/pull/43), head `889a0eb6088c1c0d0e8624637bdcb20bfb1fc82c`, đã merge vào main tại `5f92188`. Đối chiếu Git: src, pom.xml và database của head #43 không khác main sau merge.
- Java 21, Spring Boot 3.5.6, Salespoint 10.1.0; SP11 runtime NOT RUN. Không đổi code, dependency hoặc schema trong checkpoint UML này.
- Mỗi sơ đồ gồm cặp PlantUML (.puml) và UMLet (.uxf). Giữ tên nguồn cũ để không đứt liên kết báo cáo; khi nộp sử dụng ảnh xuất từ cùng một commit, không trộn phiên bản. Tên use case UC-09 là **đề xuất số thứ tự tiếp nối** UC-01–08 cho bổ sung quản lý tài khoản; không tự đặt thêm FR ngoài đặc tả đã duyệt.

## Danh mục sơ đồ cho báo cáo

| Mã | Nội dung | Đối chiếu |
|---|---|---|
| UML-01 | Use case toàn hệ thống | UC-01–08; UC-09 quản lý tài khoản chỉ MANAGER; EX-03 mở rộng UC-04, EX-04 mở rộng UC-02 (#43 đã merge) |
| UML-03 | Lớp phân tích | Tài khoản, sản phẩm, tồn, phiếu nhập, giỏ, báo giá, yêu cầu bán, đơn, SKU và giá lịch sử |
| UML-04A.1–3 | Phân tích bán hàng | UC-06/07; FR-07 dọn hàng ngừng bán, DR05/F06 và phục hồi |
| UML-04.1–3 | Thiết kế bán hàng | CartService, CheckoutService, binding, snapshot và replay |
| UML-05 | Thiết kế quản lý sản phẩm | UC-03; tạo/sửa sản phẩm và tạo tồn |
| UML-06A | Phân tích nhập hàng | UC-05 |
| UML-06.1–2 | Thiết kế tồn kho và nhập hàng | UC-04/05; EX-03 cho MANAGER |
| UML-07A | Đăng nhập | UC-01; trạng thái tài khoản và phiên (#43 đã merge) |
| UML-07B | Tra cứu lịch sử đơn | UC-08; F06/DR05 |
| UML-07C.1–2 | Quản lý tài khoản | UC-09 đề xuất; danh sách, tìm kiếm, tạo/sửa/đặt lại mật khẩu/khóa/mở khóa (#43 đã merge) |
| UML-08A | Thiết kế tài khoản | Salespoint UserAccountManagement, controller/service, phân quyền, StoreLock, SessionRegistry (#43 đã merge) |
| UML-08B | Thiết kế lịch sử | Reader snapshot theo line_id, không fallback catalog |
| UML-08C | Thiết kế tồn kho | Phiếu nhập và StockAlerts (EX-03) |
| UML-08D | Thiết kế giỏ hàng | CartService pruneInactive, checkActive, remove, revision, pendingCheckout |
| UML-08E.1–2 | Thiết kế xác nhận bán | DR05/F06 |
| UML-08F | Thiết kế danh mục | EX-04: lọc hãng AND từ khóa/trạng thái, giới hạn STAFF |
| UML-09 | Kiến trúc thành phần | Spring MVC, mô-đun nghiệp vụ, Salespoint, JPA, H2/MySQL |
| UML-10 | Trạng thái đơn hàng | Salespoint; giao dịch bán |
| UML-11 | Mô hình dữ liệu logic | Không phải DDL/ERD vật lý; không thêm bảng tài khoản mới |

## Hợp đồng nghiệp vụ phải giữ khi ghép báo cáo

- FR-07: kiểm STAFF trước khóa giỏ; dọn toàn bộ dòng ngừng bán trước parse/sửa/xóa/quote hoặc hiển thị quote cache. Nếu đã dọn, báo lỗi và không tự áp dụng thao tác mới; bỏ báo giá lệch revision, giữ pendingCheckout đúng nội dung phục hồi.
- F06: danh sách chỉ đọc đơn COMPLETED; chi tiết kiểm MANAGER hoặc STAFF đúng ownership rồi mới gọi OrderLineSnapshotReader. Reader đối chiếu line_id; SKU, tên, giá, lượng, thành tiền từ snapshot. Thiếu/trùng/dư/sai snapshot: BusinessException, không fallback catalog.
- UML-01: EX-03 «extend» UC-04 khi MANAGER xem/lọc cảnh báo; EX-04 «extend» UC-02 khi QL/NV chọn lọc hãng. Giữ nguyên mã EX-03/04, không đổi thành FR bắt buộc.
- EX-03: chỉ MANAGER; active, có tồn và không âm; 0 hết hàng, 1–5 sắp hết. Không lọc lịch sử phiếu hoặc lựa chọn nhập. EX-04: MANAGER/STAFF, contains hãng không phân biệt hoa/thường, kết hợp q/status; STAFF chỉ thấy sản phẩm và gợi ý hãng đang bán.
- PR #43: MANAGER xem danh sách, chỉ tạo/tác động tài khoản STAFF không có role MANAGER; không xóa vật lý và không đổi ownership đơn cũ. Khóa/đặt lại mật khẩu đánh dấu phiên hết hạn sau commit; request kế tiếp chuyển /login?expired, phạm vi single-instance. Sơ đồ không mô tả chức năng xóa tài khoản hoặc cấp MANAGER vì code không hỗ trợ.

## Nghiệm thu và xuất hình

- Checkpoint cũ: UMLet 15.1 xuất PNG 18/18 tại [run 53244405460](https://github.com/HuuThien-it/MobileHub/actions/runs/53244405460), head `8f4790533b36449e0353df8feaad59501c371a06`. Kết quả đó không tự động áp dụng cho nguồn mới.
- Checkpoint này: 19/19 cặp nguồn hợp lệ; PlantUML 1.2025.4 kiểm cú pháp thành công, xuất 26 PNG và 26 SVG; UMLet 15.1 xuất 19/19 PNG. Đã rà ảnh tổng quan và chỉnh các đường nối/bố cục được phát hiện; nhóm cần mở ảnh kích thước đầy đủ khi ghép PDF. Không coi đây là nghiệm thu code PR #43 hoặc xác nhận của giảng viên.
- Đã xác nhận main chứa đúng mã nguồn PR #43. Nhóm chốt số UC-09 và ảnh đưa vào PDF trước khi merge tài liệu.
