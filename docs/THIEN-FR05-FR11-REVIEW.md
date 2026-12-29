# PHẦN THIỆN – Kiểm tra và đồng bộ FR-05 đến FR-11

Ngày 29/12/2026. Base: integration/review-2026-12-28, f985a0ed6cdb22ca99cd40afbb47d3a122889b30.
Salespoint 10.1.0, Spring Boot 3.5.6, Java 21; H2.
Phạm vi: UC-04, UC-05, UC-06, UC-07. Không đổi FR-01–04, FR-12, EX-04.

| FR | Kiểm tra và thay đổi | Bằng chứng |
| --- | --- | --- |
| FR-05 | Tra cứu tồn theo phân quyền; không sửa chức năng tra cứu danh mục | HTTP: quản lý/nhân viên, số tồn sau bán/nhập |
| FR-06 | Nhập số nguyên, mã phiếu, cùng mã cùng nội dung chỉ nhập một lần, rollback cả phiếu và tồn | Service regression và HTTP; SalesInventoryRegressionTest |
| FR-07, FR-08 | Giới hạn cộng dồn từng sản phẩm 1.000.000; giữ giỏ khi nhập sai; tổng VND từ giá phía máy chủ | Service regression, HTTP và JUnit bổ sung |
| FR-09 | Chỉ nhân viên xác nhận; báo giá có dấu vân tay; cùng mã khác nội dung bị từ chối; gửi lại mã cũ không xóa giỏ mới | Service regression, HTTP; SalesInventoryRegressionTest |
| FR-10 | Tên và giá giao dịch lưu theo đơn; thay đổi giá/tên sản phẩm không sửa đơn cũ | Kiểm thử hồi quy trực tiếp và HTTP |
| FR-11 | Tồn giảm đúng một lần qua OrderCompleted; không bán âm; hoàn tác khi lỗi; hai người bán hàng cuối chỉ một người thành công | Service regression, HTTP; kiểm thử cơ sở có sẵn |

## Kiểm thử

- Biên dịch mã Java bằng JDK 21 với bộ thư viện từ JAR tích hợp: PASS.
- Chạy Spring Boot + H2 trực tiếp: 6 nhóm kiểm thử dịch vụ PASS (giới hạn giỏ; replay; rollback nhập; rollback bán; bán đồng thời; snapshot).
- Kiểm thử HTTP thực tế trên H2: đăng nhập hai vai trò, nhập/bán, kho, chống nhập sai, replay giữ giỏ mới, mã phiếu, giá cũ. Khởi động lại ứng dụng: dữ liệu H2 file (đơn, tên/giá cũ, tồn) vẫn được lưu. Tổng 6 nhóm HTTP PASS.
- Thêm 6 test JUnit/MockMvc trong SalesInventoryRegressionTest.java. Maven không tải được dependency trong môi trường thực hiện; chưa chạy được 13 test có sẵn + 6 test mới trong phiên này. Workflow hiện tại chỉ chạy khi PR nhắm develop/main hoặc push develop, không tự chạy cho PR nhắm nhánh tích hợp.
- MySQL chưa kiểm chứng. Không đổi phiên bản dependency hoặc cấu hình CI.

## Đồng bộ UML

UML-04, UML-06, UML-08C/D/E, UML-09, UML-10 và UML-11 được cập nhật .puml và .uxf. PlantUML kiểm tra cú pháp và render đủ 8 hình. UXF kiểm tra cấu trúc XML; cần mở UMLet kiểm tra thêm trước khi dùng làm hình nộp. Tên tệp Git giữ ổn định để không phá liên kết tài liệu hiện có.

## Lưu ý khi tích hợp

- Cột SaleRequest.quoteFingerprint cho phép null để mở được dữ liệu cũ. Với đơn cũ chưa có fingerprint, gửi lại đúng mã/người bán mà không có báo giá vẫn trả kết quả cũ; nếu kèm báo giá không thể xác minh thì từ chối.
- Không tự trừ tồn: InventoryOrderEventListener xử lý OrderCompleted; transaction bao gồm cả đơn, tồn và SaleRequest.
- PHẢI review và chạy CI trước khi merge; không tự duyệt yêu cầu / đóng issue.
