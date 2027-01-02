# EX-04 — Tìm kiếm và lọc sản phẩm theo hãng (Kyly)

Phạm vi mở rộng của phân hệ Danh mục sản phẩm (`catalog`), tách biệt với `EX-03`. Giữ nguyên Salespoint `10.1.0`, không thay đổi schema cơ sở dữ liệu, không ảnh hưởng các chức năng bắt buộc `FR-01–12` đã nghiệm thu.

## Đặc tả

- **Tác nhân:** Quản lý (`MANAGER`) và Nhân viên (`STAFF`), tuân thủ nghiêm ngặt phạm vi quyền `BR-09` (`STAFF` chỉ thấy sản phẩm `active = true` và chỉ nhận gợi ý hãng từ các sản phẩm đang kinh doanh).
- **Lọc theo hãng (`brand`):**
  - Cho phép nhập trực tiếp hoặc chọn từ danh sách gợi ý `<datalist>` các hãng hiện có tại `GET /products`.
  - So khớp không phân biệt chữ hoa/thường (`Locale.ROOT`) và tự động loại bỏ khoảng trắng thừa hai đầu (`trim`).
  - Kết hợp đồng thời (`AND`) với từ khóa tìm kiếm theo mã SKU / tên sản phẩm (`q`) và bộ lọc trạng thái (`status = ALL | ACTIVE | INACTIVE`).
- **Giữ trạng thái lọc & xóa lọc:**
  - Sau khi gửi biểu mẫu lọc, các giá trị `q`, `brand`, `status` được giữ nguyên trên giao diện.
  - Liên kết `Xóa lọc` (`/products`) đặt lại đồng thời cả từ khóa `q`, hãng `brand` và trạng thái `status`.
  - Khi không có sản phẩm khớp điều kiện lọc hoặc hãng không tồn tại, trang trả HTTP `200` và hiển thị thông báo rỗng `"Không tìm thấy sản phẩm."`.

## Thiết kế / truy vết

- `ProductService`: bổ sung nạp chồng `search(keyword, brand, includeInactive, statusFilter)` (giữ nguyên các chữ ký `search` cũ cho các module khác) và `availableBrands(includeInactive)` trích xuất danh sách hãng duy nhất theo quyền. Toàn bộ ràng buộc `FR-03/04` (SKU bất biến, tách `active` khỏi cập nhật thông tin, `Row.stock` kiểu `Long` phân biệt tồn `0` với `Thiếu mục tồn kho`, khóa ghi `StoreLock`) được giữ nguyên.
- `ProductController`: nhận thêm tham số truy vấn `brand` tại `GET /products`, chuẩn hóa khoảng trắng và truyền `brand`, `brands` xuống `Model`.
- `products.html`: bổ sung ô lọc hãng (`name="brand"`, `list="catalog-brand-options"`) ngay trên thanh công cụ tìm kiếm theo phong cách Champagne Luxury, đáp ứng responsive trên desktop, tablet (`<= 1100px`) và điện thoại hẹp (`<= 480px`).

## Kiểm thử tự động

Được kiểm chứng trong `ProductCatalogValidationTest#ex04BrandFilterCaseInsensitiveCombinedWithKeywordStatusAndStaffRole`:
- Lọc hãng không phân biệt hoa/thường và khoảng trắng thừa (`apple`, `APPLE`, `  Samsung `).
- Kết hợp đồng thời (`AND`) giữa `brand` + `q` (tên/SKU) + `status` (`ACTIVE` / `INACTIVE`).
- Bảo mật phân quyền `STAFF`: lọc theo hãng không lộ sản phẩm ngừng bán và không lộ tên hãng chỉ có sản phẩm ngừng bán.
- Hãng không tồn tại trả về danh sách rỗng an toàn (`HTTP 200`, không phát sinh lỗi `500`).

Chạy kiểm chứng bằng `./mvnw -B clean verify` trên nền Salespoint `10.1.0` (`SP11` runtime: `NOT RUN`).
