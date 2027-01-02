# EX-03 — Cảnh báo tồn kho thấp (Thiện)

Phạm vi mở rộng, tách khỏi FR-05/06/10/11 và EX-04. Không thay đổi schema,
hợp đồng F06, giỏ, checkout hoặc quy trình giảm tồn của Salespoint.

## Đặc tả

- Actor: Quản lý (MANAGER). Nhân viên vẫn xem tồn kho như trước, không có bộ lọc/cảnh báo quản lý.
- Nguồn: số lượng hiện tại từ `ProductService.Row` (cùng bộ dữ liệu đã được tải cho trang tồn kho).
- Sản phẩm đang kinh doanh: 0 = hết hàng; 1–5 (bao gồm 5) = sắp hết; từ 6 trở lên = không cảnh báo.
- Ngừng bán, thiếu bản ghi tồn, tồn âm: không tính vào danh sách cần nhập; vẫn hiển thị
  tình trạng dữ liệu trong danh sách tồn kho đầy đủ để đối soát.
- Tại `GET /inventory`, quản lý có bộ lọc Tất cả / Cần nhập / Sắp hết / Hết hàng;
  tham số `alert=all|attention|low|out`, giá trị ngoài danh sách trở về Tất cả.
- Số đếm cảnh báo tổng thể không đổi khi lọc; bộ chọn nhập hàng, số đếm tồn kho
  gốc và lịch sử phiếu nhập không bị lọc.
- Render lại theo tồn kho hiện tại khi mở/tải lại trang hoặc sau thao tác nhập/bán.
  Không có scheduler, email, ghi dữ liệu cảnh báo, cấu hình ngưỡng theo từng SKU
  hoặc thông báo realtime cho tab đã mở.

## Thiết kế / truy vết

`InventoryController` xác định quyền từ tài khoản máy chủ, đọc danh sách sản phẩm một lần
và gọi `StockAlerts.evaluate` chỉ đối với quản lý. Lớp projection không có phụ thuộc
persistence, phân loại bằng ngưỡng 5 và trả về danh sách đã lọc cùng tập id sản phẩm theo loại cảnh báo.
Template `inventory.html` giữ nguyên bảng nhập và lịch sử; badge văn bản không phụ thuộc
màu sắc, bộ lọc GET có trạng thái aria-current và bố cục responsive.

## Test (chi tiết trong mã kiểm thử)

| Mã | Ca kiểm thử | Mong đợi |
|---|---|---|
| EX03-T01 | 0/1/5/6, tồn rất lớn, thiếu/âm, ngừng bán | Phân loại đúng, không tính dữ liệu lỗi và ngừng bán |
| EX03-T02 | Lọc all/attention/low/out, tham số rác, danh sách rỗng | Đúng tập dòng, giữ số đếm, fallback an toàn |
| EX03-T03 | Quản lý mở trang đã lọc; kích hoạt lại sản phẩm | Hiển thị cảnh báo, không mất lựa chọn nhập hàng |
| EX03-T04 | Nhân viên sửa URL lọc; khách chưa đăng nhập | Không có dữ liệu cảnh báo quản lý; khách chuyển login |
| EX03-T05 | Nhập 0→5→6, phát lại mã phiếu | Cảnh báo thay đổi, không nhập lặp |
| EX03-T06 | Thanh toán lỗi, bán 6→5→0, phát lại mã bán | Không đổi tồn khi lỗi, cảnh báo theo tồn đã commit |

Chạy `./mvnw -B clean verify`. Kết quả thực tế và link CI sẽ được ghi trong PR;
chỉ nghiệm thu UI/UX sau kiểm tra trình duyệt của nhóm.
