<div align="center">

# MobileHub

**Mobile Retail Management System**

*Quản lý tinh gọn. Vận hành hiệu quả.*

Java 21 · Spring Boot 3.5.6 · Salespoint 10.1.0 · Thymeleaf · MySQL 8 / H2

**OOSD · Quy Nhon University · Group 08**

</div>

## Application design

Champagne Luxury: sidebar, login 3D, catalog, inventory, cart and order history.

[Design system](docs/design-system/README.md) · [Architecture](docs/architecture/README.md) · [Contribution guide](CONTRIBUTING.md)

## Integration checkpoint — 02/01/2027

Integration `1fb2a3d1ea452a8f641bb1d7aef67673a193e933` contains PRs #23, #25, #31, #33, #34 and #35. F06 writer/reader use one canonical snapshot. [Integration CI](https://github.com/HuuThien-it/MobileHub/actions/runs/53238679007): 56/56 PASS (H2/SP10.1). [Isolated MySQL QA](https://github.com/HuuThien-it/MobileHub/actions/runs/53233774880) verified 58/58 tests and both migration paths on pre-#35 baseline `ad39e7e`, not final integration. The UI handoff follow-up fixes stable quote identity and immutable receipt result presentation; verify the exact candidate before handoff. UI acceptance, joint MySQL verification and SP11 remain separate gates. Older QA counts, SRS and migration evidence below are historical.

## Source layout

```text
src/main/java/       Java feature modules
src/main/resources/  Thymeleaf, CSS, configuration
src/test/            Automated tests
docs/uml/            UML source diagrams
pom.xml              Maven dependencies
```

## Original project scope and operating guide


MobileHub is a mobile phone and accessories store management system for the Object-Oriented Software Development (OOSD) course at Quy Nhon University.

- Group: 08
- Topic: 08

## Team

| Member | Student ID | Role |
| --- | --- | --- |
| Nguyễn Hữu Thiện | 4651050250 | Team Leader |
| Y Kyly Mlô | 4651050161 | Team Member |
| Nguyễn Thanh Nhân | 4651050182 | Team Member |

## Objectives

- Build an integrated system for managing products, stock, sales and orders in a mobile phone and accessories store.
- Apply object-oriented requirements analysis, design, implementation and testing through the OOSD course.
- Maintain traceable requirements, team contributions and review evidence.

## Mandatory scope

- FR-01–02: Login/logout and server-side authorization.
- FR-03–04: Product browsing/search and product management.
- FR-05–06: Inventory view and replenishment.
- FR-07–09: Cart management, total calculation, checkout and simulated payment.
- FR-10–11: Order persistence, historical price snapshots, inventory updates and overselling prevention.
- FR-12: Order history.

EX-03 (low stock alert): manager-only inventory alerts and filters, threshold 5; see [EX-03 specification and tests](docs/G08-TH-EX03-Low-Stock.md). EX-04 (brand search) is implemented; see [EX-04 specification and tests](docs/G08-KY-EX04-Brand-Filter.md).

## Technology stack

- Java and Maven
- Spring Boot and Salespoint
- Git and GitHub for version control and collaboration

Implemented versions are listed above; course approval remains a separate requirement.

## Current status

Historical initiation milestones: project scope agreed, Google Drive workspace established and Project Charter v0.1 drafted. Current integration status is documented above.

- [Official Google Drive](https://drive.google.com/drive/folders/1XaQK8ugiXgafsq4dPlmVNF9XfvP-VYL9)
- [Project Charter v0.1](https://docs.google.com/document/d/1m7VN0cJZrckr11jXRnyij9fRdGMtz5iRow4KvNxMh_o/edit)

## Branching strategy

- `main` — default branch for integrated and verified deliverables.
- `develop` — integration branch.
- Reserved feature branches: `feature/thien/sales-inventory`, `feature/kyly/product-catalog`, and `feature/nhan/account-order-history`.

Workflow: feature branch → Pull Request → develop → integration QA → main.

## Installation

Xem hướng dẫn tiếng Việt bên dưới (bản tích hợp đề xuất).

## Bản tích hợp đề xuất — 28/12/2026

Đây là bản ứng dụng để nhóm review và tích hợp, không thay cho đóng góp cá nhân của từng thành viên. Giữ phạm vi FR-01–12 theo đúng mô tả đề án. EX-03 và EX-04 đã tích hợp; quản lý tài khoản nhân viên đã tích hợp qua PR #43.

### Môi trường
- Java **JDK 21**, Maven Wrapper 3.9.9, Spring Boot 3.5.6, Salespoint 10.1.0 (đã kiểm thử, **chưa chốt phiên bản giảng viên**).
- H2 lưu file `data/mobilehub.mv.db`. Test dùng H2 bộ nhớ riêng.
- MySQL có profile tra cứu cấu hình, chưa nghiệm thu trên MySQL.

### Khởi chạy demo trên Windows PowerShell

Mở thư mục chứa `pom.xml` trong IntelliJ IDEA hoặc terminal. Đặt hai mật khẩu demo cục bộ (tự đặt, ít nhất 8 ký tự, không commit):

```powershell
java -version
.\mvnw.cmd clean verify
$env:MOBILEHUB_MANAGER_PASSWORD = Read-Host "Mật khẩu demo quản lý (tối thiểu 8 ký tự)"
$env:MOBILEHUB_STAFF_PASSWORD = Read-Host "Mật khẩu demo nhân viên (tối thiểu 8 ký tự)"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

Linux/macOS: `export MOBILEHUB_MANAGER_PASSWORD=...`, `export MOBILEHUB_STAFF_PASSWORD=...`, `./mvnw clean verify`, `./mvnw spring-boot:run -Dspring-boot.run.profiles=demo`.

Truy cập http://localhost:8080. Tài khoản `quanly` và `nhanvien`; mật khẩu là giá trị tự đặt khi **khởi tạo lần đầu**. Khởi động lại không tự đổi mật khẩu. Để chạy demo mới trên một thư mục dữ liệu riêng, có thể dùng tham số datasource URL riêng hoặc sao lưu dữ liệu rồi chọn thư mục khác. Không xóa dữ liệu nhóm.

### Dữ liệu và kịch bản demo
1. Đăng nhập quản lý, vào Sản phẩm. Tạo SKU MH-A, tên Cáp sạc A, thương hiệu MobileHub, giá 100000, bảo hành 12 tháng. Tạo MH-B, tên Ốp lưng B, giá 50000, bảo hành 6 tháng.
2. Vào Tồn kho, nhập 5 A và 4 B. Kiểm tra lịch sử nhập.
3. Đăng xuất, đăng nhập nhân viên; tìm theo SKU, thêm A 1 lần hai lượt, thêm B 1. Mở giỏ: tổng 250.000đ.
4. Xác nhận thanh toán thành công. Xem mã đơn và lịch sử; tồn A=3, B=3.
5. Thử thêm 4 A, bị từ chối. Thử thanh toán thất bại bằng lựa chọn mô phỏng: không giảm tồn, không thêm đơn hoàn tất.
6. Đăng nhập quản lý, đổi giá A thành 120.000 và xem lại đơn cũ (100.000/chiếc). Khởi động lại ứng dụng H2 file, kiểm tra đơn cũ còn tồn tại.

### Phân quyền đề xuất
- Manager: thêm/sửa/ngừng bán, nhập kho, xem toàn bộ đơn hoàn tất, tra sản phẩm và tồn.
- Staff: tìm sản phẩm đang kinh doanh, xem tồn sản phẩm đang bán, lập giỏ và bán, chỉ xem đơn mình thực hiện.
- HTTP role kiểm tại server, thao tác ghi/lịch sử nhạy cảm có kiểm bổ sung trong service. Chờ nhóm duyệt.

### Quyết định thiết kế
- Product được mở rộng thành MobileProduct (SKU, hãng, bảo hành, trạng thái). Không xóa lịch sử.
- Catalog, UniqueInventory, Orders, User Accounts do Salespoint quản lý. Dữ liệu bổ sung: StockReceipt, SaleRequest, StoreMutex. Không có bảng tồn hoặc đơn song song.
- CheckoutService dùng transaction và khóa DB bi quan StoreMutex, READ_COMMITTED, trước khi kiểm tra sản phẩm/tồn. Một điểm bán nên khóa ghi chung chấp nhận được; cần tái thiết kế nếu tải cao/nhiều chi nhánh.
- OrderManagement.completeOrder phát OrderCompleted; listener Salespoint giảm tồn đúng một lần. Không tự decreaseQuantity khi bán.
- VND: thêm ChargeLine 0 VND vì SalePoint 10.1.0 trả ZERO_EURO cho tổng phụ phí rỗng; không tính thêm phí thật. Cần kiểm lại nếu đổi phiên bản.
- MVC: Controller → Service → Salespoint, Thymeleaf trình bày. Giỏ riêng theo HTTP session, báo giá server, kiểm lại khi bán. Mã yêu cầu đã commit trả đơn cũ; không tạo đơn trùng.

### Kiểm thử đã thực hiện
`mvn clean verify`: 13 tests, 0 lỗi, 0 thất bại. 8 test nghiệp vụ mới, 5 test nền tảng (1 test tái hiện lỗi Order gốc khi dùng VND). Luồng JAR thật qua HTTP và khởi động lại H2 xác minh dữ liệu lưu lâu dài. Xem KIEM-TRA.md. Chưa kiểm chứng MySQL, giao diện trực quan trên trình duyệt và phiên bản Classroom.

### Làm tiếp theo nhóm
- Thiện review inventory/sales, Mlô review catalog và UML phân tích, Nhân review account/history/UI; từng người sửa trên nhánh riêng và kiểm thử. Không dùng bản đề xuất làm minh chứng giả cho phần đóng góp cá nhân.
- Không merge trước khi xác nhận PM-07 và review nhóm.
- UML tiếng Việt trong `docs/uml` (.puml là chuẩn nộp bài và .uxf để chỉnh sửa). Bản PDF kết xuất tương ứng nằm ở Drive nhóm.
