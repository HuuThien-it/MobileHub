# PHẦN THIỆN – Kiểm tra và đồng bộ FR-05 đến FR-11

Ngày 29/12/2026. Base: integration/review-2026-12-28, f985a0ed6cdb22ca99cd40afbb47d3a122889b30.
Salespoint 10.1.0, Spring Boot 3.5.6, Java 21; H2.
Phạm vi: UC-04, UC-05, UC-06, UC-07. Không đổi FR-01–04, FR-12, EX-04.

| FR | Kiểm tra và thay đổi | Bằng chứng |
| --- | --- | --- |
| FR-05 | Tra cứu tồn theo phân quyền; không sửa chức năng tra cứu danh mục | HTTP: quản lý/nhân viên, số tồn sau bán/nhập |
| FR-06 | Nhập số nguyên, mã phiếu UUID chuẩn, cùng mã cùng nội dung chỉ nhập một lần, rollback cả phiếu và tồn | Service regression và HTTP; SalesInventoryRegressionTest |
| FR-07, FR-08 | Giới hạn cộng dồn từng sản phẩm 1.000.000; giữ giỏ khi nhập sai; tổng VND từ giá phía máy chủ | Service regression, HTTP và JUnit bổ sung |
| FR-09 | Chỉ nhân viên xác nhận; mã UUID chuẩn; báo giá có dấu vân tay; cùng mã khác nội dung bị từ chối; gửi lại mã cũ không xóa giỏ mới | Service regression, HTTP; SalesInventoryRegressionTest |
| FR-10 | Tên và giá giao dịch lưu theo đơn; thay đổi giá/tên sản phẩm không sửa đơn cũ | Kiểm thử hồi quy trực tiếp và HTTP |
| FR-11 | Tồn giảm đúng một lần qua OrderCompleted; không bán âm; hoàn tác khi lỗi; hai người bán hàng cuối chỉ một người thành công | Service regression, HTTP; kiểm thử cơ sở có sẵn |

## Kiểm thử sau Formal Pre-merge Review

- BUG-TH-01: mẫu kiểm tra cũ `[a-f0-9-]{36}` chấp nhận chuỗi 36 dấu gạch ngang. InventoryService và CheckoutService chỉ chấp nhận UUID dạng chuẩn chữ thường 8-4-4-4-12, phù hợp mã do UUID.randomUUID().toString() tạo. Không thay đổi quy tắc replay, quyền truy cập hoặc transaction.
- JUnit: **21/21 PASS**, failures/errors/skipped = 0. Trong đó SalesInventoryRegressionTest 8/8 (bổ sung hai test kiểm tra UUID ở service + MockMvc, giữ nguyên giỏ/đơn/tồn khi mã sai và xác minh replay hợp lệ); MobileHubScenarioTest 8/8; FoundationTest 3/3; SalespointInventoryFlowTest 2/2.
- Maven `clean verify`: BUILD SUCCESS (JAR mới). Môi trường Java 21 kiểm thử thiếu ct.sym; dùng tùy chọn CLI `-Dmaven.compiler.release= -Dmaven.compiler.source=21 -Dmaven.compiler.target=21` thay vì --release; không sửa pom.xml.
- Kiểm thử nghiệp vụ service độc lập trên H2: 30/30 PASS (29 kịch bản chính và E01 UUID). Bao gồm 10 lần cạnh tranh bán sản phẩm cuối, rollback sau flush, replay, snapshot giá và nhập/bán đồng thời.
- HTTP thực tế trên JAR mới: 6/6 nhóm smoke chính + 7/7 nhóm bổ sung PASS; H2 file giữ dữ liệu sau khởi động lại. Trường hợp 36 dấu gạch ngang bị từ chối, tồn kho không đổi.
- MySQL chưa kiểm chứng. Workflow hiện tại chỉ chạy với PR develop/main hoặc push develop; chưa có kết quả CI cho PR #23. Không sửa dependency hoặc workflow.

## Đồng bộ UML

- UML-04: làm rõ giới hạn 1.000.000 mỗi SKU và 100 dòng, thêm cập nhật/xóa giỏ và các nhánh đầu vào sai, kiểm tra UUID trước khi tra mã xác nhận.
- UML-06: tách nhánh số lượng không nguyên ngay tại controller, kiểm tra UUID và số lượng tại service trước thao tác ghi.
- UML-11: thuộc tính price của OrderLine là thành tiền dòng tại lúc bán; đơn giá được tính từ price/quantity, không phải trường lưu thêm.
- Kiểm tra syntax và render đủ 16 PlantUML của bản tích hợp (bao gồm 8 sơ đồ thuộc phần Thiện); 16 tệp UXF parse XML hợp lệ. Chưa kiểm tra trực quan bằng UMLet. Tên tệp Git giữ ổn định để không phá liên kết. Không sửa sơ đồ của Nhân/Mlô.

## Lưu ý khi tích hợp

- Cột SaleRequest.quoteFingerprint cho phép null để mở được dữ liệu cũ. Với đơn cũ chưa có fingerprint, gửi lại đúng mã/người bán mà không có báo giá vẫn trả kết quả cũ; nếu kèm báo giá không thể xác minh thì từ chối.
- Không tự trừ tồn: InventoryOrderEventListener xử lý OrderCompleted; transaction bao gồm cả đơn, tồn và SaleRequest.
- PHẢI review và chạy CI trước khi merge; không tự duyệt yêu cầu / đóng issue.
