# UML tích hợp — checkpoint 02/01/2027
- Nguồn chỉnh sửa: cặp PlantUML (.puml) và UMLet (.uxf). Giữ tên file/phiên bản đường dẫn cũ để báo cáo không mất liên kết; sử dụng **cùng một checkpoint Git**, không trộn ảnh cũ. Các sơ đồ nhiều phần có nhiều khung riêng trong .uxf và nhiều trang trong .puml.
- Phạm vi Thiện: FR-05–FR-11/UC-04–07; đối chiếu runtime Salespoint **10.1.0**, Spring Boot 3.5.6, integration `978f8d7` đã merge PR #35 F06, #36 và #37 (runtime giống #36 `9e6c13d`). PR tài liệu tiếp theo chỉ hoàn thiện UML; không thay runtime, DB hoặc CI dự án.
- Chương 3: UML-04A.1–3 (giỏ, kiểm xác nhận, ghi nhận mới); UML-06A nhập hàng; UML-10 trạng thái. UC-04 xem tồn có đặc tả, use case chung và UML-06.1 mức thiết kế.
- Chương 4: UML-04.1–3; UML-06.1–2; UML-08C, UML-08D, UML-08E.1–2; UML-09 thành phần; UML-11 dữ liệu logic (không phải sơ đồ DDL vật lý). F06 dùng snapshot bất biến, không fallback catalog; legacy thiếu binding/snapshot/tồn sau phiếu cần đối soát.
- UML-01/03, 05, 07A/B, 08A/B/F thuộc phần chung hoặc thành viên khác. Rà hiển thị toàn bộ, không thay nghiệp vụ Nhân/Mlô. UML-08F chỉ sửa ký hiệu kế thừa để UMLet hiển thị đúng. Các điểm cần chủ sở hữu rà: UML-01 ghi rõ tính tiền UC-06; UML-03 bổ sung khái niệm báo giá/yêu cầu bán, lịch sử phiếu và SKU lúc bán; UML-07B/08B bổ sung HistoryService -> OrderLineSnapshotReader sau kiểm quyền, và nhánh lỗi legacy, không đọc catalog. Nhóm duyệt bản chung trước ghép hình.
- EX-03 mở rộng chưa triển khai; SP11 chưa test. Các nguồn không khẳng định nghiệm thu UI/UX hay migration trên DB thật của nhóm.
- QA trực quan: UMLet 15.1 chính thức xuất PNG 18/18; PlantUML 1.2025.4 kiểm cú pháp 9 nguồn thay đổi; [run 53244405460](https://github.com/HuuThien-it/MobileHub/actions/runs/53244405460), QA head `8f4790533b36449e0353df8feaad59501c371a06` chứa cùng 18 nguồn .uxf/.puml; không đưa workflow QA riêng vào integration.

## Nhân — UML-07B/08B v0.3 (02/01/2027)

- Baseline: integration `5d29697` (đã merge PR #38). Nguồn v0.3 thay v0.2: UML-07B lịch sử và UML-08B lớp lịch sử, đồng bộ PlantUML/UMLet. Phạm vi FR-12, DEC-02, F06/DR05.
- Danh sách chỉ đọc đơn COMPLETED; không đọc snapshot. Chi tiết kiểm tra MANAGER hoặc STAFF đúng ownership trước khi gọi `OrderLineSnapshotReader.readCompleted(order)`. Repository tra theo orderId, reader khớp `line_id` với từng dòng đã lưu; trả SKU, tên, đơn giá, số lượng, thành tiền lịch sử. Thiếu/trùng/dư/sai snapshot: BusinessException, redirect /orders; sai quyền: 403. Không fallback catalog.
- Snapshot bất biến, mỗi dòng COMPLETED hợp lệ có đúng một snapshot; legacy thiếu phải đối soát. Salespoint 10.1.0; SP11 runtime NOT RUN. PR chỉ cập nhật tài liệu, không đổi code, dependency hoặc database; nghiệm thu UI/UX và kiểm thử tích hợp là checkpoint riêng.
