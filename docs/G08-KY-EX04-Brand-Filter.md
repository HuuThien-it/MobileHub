# EX-04 — Tìm kiếm và lọc sản phẩm theo hãng (Kyly)

Phạm vi mở rộng của phân hệ Danh mục sản phẩm (`catalog`), tách biệt với `EX-03`. Giữ nguyên Salespoint `10.1.0`, không thay đổi schema cơ sở dữ liệu, không ảnh hưởng các chức năng bắt buộc `FR-01–12` đã nghiệm thu.

## Đặc tả

- **Tác nhân:** Quản lý (`MANAGER`) và Nhân viên (`STAFF`), tuân thủ nghiêm ngặt phạm vi quyền `BR-09` (`STAFF` chỉ thấy sản phẩm `active = true` và chỉ nhận gợi ý hãng từ các sản phẩm đang kinh doanh; kể cả khi `STAFF` truyền `status=INACTIVE` trên URL, hệ thống vẫn không trả về sản phẩm ngừng bán).
- **Quy tắc so khớp hãng (`brand`) — thống nhất dùng `contains`:**
  - Cho phép nhập trực tiếp hoặc chọn từ danh sách gợi ý `<datalist>` các hãng hiện có tại `GET /products`.
  - Chuẩn hóa đầu vào bằng `strip().trim()` và chuyển chữ thường theo `Locale.ROOT` (đồng nhất với quy tắc tìm kiếm `q` theo SKU/tên).
  - Nếu sau chuẩn hóa chuỗi `brand` rỗng (`null`, `""`, hoặc toàn khoảng trắng `"   "`), hệ thống coi như **không áp điều kiện lọc hãng** (giữ nguyên toàn bộ kết quả khớp các bộ lọc còn lại).
  - Nếu chuỗi `brand` khác rỗng, hệ thống so khớp **chuỗi con không phân biệt chữ hoa/thường (`contains`)** trên tên hãng sản phẩm đã chuẩn hóa khoảng trắng (`p.getBrand().strip().trim().toLowerCase(Locale.ROOT).contains(brandQuery)`).
  - Kết hợp đồng thời (`AND`) với từ khóa tìm kiếm theo mã SKU / tên sản phẩm (`q`) và bộ lọc trạng thái (`status = ALL | ACTIVE | INACTIVE`).
- **Danh sách gợi ý hãng (`availableBrands`):**
  - Trích xuất các tên hãng không rỗng đã `strip().trim()`, khử trùng lặp không phân biệt hoa/thường và sắp xếp theo thứ tự bảng chữ cái.
  - Với `STAFF` (`includeInactive = false`), chỉ trích xuất từ các sản phẩm `active = true` (tuyệt đối không lộ tên hãng chỉ có sản phẩm ngừng bán).
- **Giữ trạng thái lọc & xóa lọc:**
  - Sau khi gửi biểu mẫu lọc, các giá trị `q`, `brand` (đã `trim`), `status` được giữ nguyên trên giao diện.
  - Liên kết `Xóa lọc` (`/products`) đặt lại đồng thời cả từ khóa `q`, hãng `brand` và trạng thái `status`.
  - Khi không có sản phẩm khớp điều kiện lọc hoặc hãng không tồn tại, trang trả HTTP `200` và hiển thị thông báo rỗng `"Không tìm thấy sản phẩm."`.

## Thiết kế / truy vết

- `ProductService`: nạp chồng `search(keyword, brand, includeInactive, statusFilter)` (giữ nguyên các chữ ký `search` cũ cho các module khác) và `availableBrands(includeInactive)`. Toàn bộ ràng buộc `FR-03/04` (SKU bất biến, tách `active` khỏi cập nhật thông tin, `Row.stock` kiểu `Long` phân biệt tồn `0` với `Thiếu mục tồn kho`, khóa ghi `StoreLock`) được giữ nguyên.
- `ProductController`: nhận tham số truy vấn `brand` tại `GET /products`, chuẩn hóa khoảng trắng và truyền `brand`, `brands` xuống `Model`.
- `products.html`: ô lọc hãng (`name="brand"`, `list="catalog-brand-options"`) đặt trên thanh công cụ tìm kiếm theo phong cách Champagne Luxury, đáp ứng responsive trên desktop, tablet (`<= 1100px`) và điện thoại hẹp (`<= 480px`).

## Kiểm thử tự động

Được kiểm chứng trong `ProductCatalogValidationTest`:
- `ex04BrandFilterCaseInsensitiveCombinedWithKeywordStatusAndStaffRole`: lọc hãng hoa/thường, kết hợp `AND` (`brand` + `q` + `status`), `STAFF` không thấy sản phẩm ngừng bán và hãng không tồn tại trả rỗng `HTTP 200`.
- `ex04BrandFilterEdgeCasesSubstringBlankStaffSuggestionsAndInactiveGuard`: kiểm thử biên khoảng trắng đầu/cuối (`"  Apple  "`), chữ hoa/thường hỗn hợp (`"aPpLe"`), chuỗi rỗng `""` / toàn khoảng trắng `"   "`, so khớp chuỗi con (`contains`), kiểm chứng gợi ý `availableBrands` / `<datalist>` của `STAFF` không lộ hãng chỉ có sản phẩm ngừng bán, và chặn `STAFF` gửi `status=INACTIVE` kèm/không kèm `brand`.

Chạy kiểm chứng bằng `./mvnw -B clean verify` trên nền Salespoint `10.1.0` (`SP11` runtime: `NOT RUN`).
