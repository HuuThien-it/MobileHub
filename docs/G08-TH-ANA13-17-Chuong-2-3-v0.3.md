# MOBILEHUB — BỔ SUNG CHƯƠNG 2 VÀ CHƯƠNG 3
Nguyễn Hữu Thiện – 4651050250 | Nhóm 08 – Đề tài 08 | 30/12/2026

Bản v0.3 chờ nghiệm thu nhóm. Phạm vi biên soạn: FR-05–FR-11, UC-04–UC-07. Baseline đối chiếu: main 7b4573b7da91e4783435e83dd303b2b1a40dc128. Các mục chung là khung tổng hợp từ SRS v1.1, không thay thế tài liệu Nhân hoặc Mlô. Giữ nguyên mã yêu cầu và đề mục chính của mẫu báo cáo; khi ghép vào báo cáo chung, giữ nguyên định dạng và đánh số hình/bảng của báo cáo đó.

# CHƯƠNG 2. PHÂN TÍCH YÊU CẦU PHẦN MỀM
## 2.1. Khảo sát và mô tả nghiệp vụ
Theo mô tả đề tài 08, MobileHub hỗ trợ cửa hàng điện thoại và phụ kiện tại một điểm bán. Đây là mô hình nghiệp vụ rút ra từ đề bài và yêu cầu nhóm, không phải kết quả phỏng vấn cửa hàng thực tế. Quản lý duy trì danh mục, nhập hàng và xem tồn; nhân viên xem hàng đang kinh doanh, lập giỏ, kiểm tra giá và xác nhận bán. Thanh toán được mô phỏng. Đơn hoàn tất ghi nhận thông tin tại thời điểm bán và làm giảm tồn; khi lỗi, không ghi nhận giao dịch thành công. Người mua là đối tượng ngoài hệ thống, không có tài khoản đăng nhập.

## 2.2. Xác định tác nhân
|Tác nhân|Mô tả|Vai trò|
|---|---|---|
|Quản lý cửa hàng (MANAGER)|Điều hành cửa hàng|Quản lý danh mục; xem tồn tất cả sản phẩm; nhập hàng; xem mọi đơn hoàn tất. Không bán hàng theo mã hiện tại.|
|Nhân viên bán hàng (STAFF)|Thực hiện nghiệp vụ bán|Xem hàng đang bán, xem tồn, quản lý giỏ và xác nhận bán; xem đơn của chính mình.|
Quyền được kiểm tra tại máy chủ; không coi khách hàng, cơ sở dữ liệu hoặc cơ chế thanh toán mô phỏng là tác nhân đăng nhập. DEC-02 cần nhóm ký duyệt cuối; mã hiện tại chỉ cho STAFF bán hàng.

<!--PAGE-->
## 2.3. Yêu cầu chức năng
|Mã yêu cầu|Tên yêu cầu|Mô tả|Tác nhân|Mức độ|
|---|---|---|---|---|
|FR-01|Đăng nhập, đăng xuất|Đăng nhập, đăng xuất; quản lý phiên.|QL, NV|Bắt buộc|
|FR-02|Phân quyền|Kiểm tra quyền ở máy chủ.|QL, NV|Bắt buộc|
|FR-03|Xem/tìm sản phẩm|Xem/tìm sản phẩm theo tên hoặc SKU; lọc theo quyền.|QL, NV|Bắt buộc|
|FR-04|Quản lý sản phẩm|Thêm, sửa, ngừng bán, kích hoạt lại; SKU không đổi.|QL|Bắt buộc|
|FR-05|Xem tồn kho|Hiển thị tồn thực, kể cả 0; phạm vi theo vai trò.|QL, NV|Bắt buộc|
|FR-06|Nhập hàng|Nhập hàng hợp lệ, tăng tồn và lưu phiếu; chống lặp.|QL|Bắt buộc|
|FR-07|Quản lý giỏ|Thêm, cập nhật, xóa dòng giỏ theo phiên; kiểm lượng.|NV|Bắt buộc|
|FR-08|Tính tiền|Tính thành tiền và tổng VND ở máy chủ, tạo báo giá.|NV|Bắt buộc|
|FR-09|Xác nhận bán|Xác nhận bán, kiểm báo giá/tồn, thanh toán mô phỏng.|NV|Bắt buộc|
|FR-10|Lưu đơn|Lưu đơn hoàn tất và thông tin tại thời điểm bán.|NV|Bắt buộc|
|FR-11|Cập nhật tồn|Giảm tồn đúng một lần khi đơn hoàn tất; rollback khi lỗi.|NV|Bắt buộc|
|FR-12|Tra cứu đơn|Tra cứu đơn hoàn tất theo phạm vi quyền.|QL, NV|Bắt buộc|
|EX-03|Cảnh báo tồn thấp|Cảnh báo sắp hết hàng (Thiện); chưa triển khai.|QL|Mở rộng|
|EX-04|Tìm theo hãng|Tìm theo hãng (Mlô); chưa triển khai.|QL, NV|Mở rộng|
QL = Quản lý; NV = Nhân viên. FR-01/02/12 tham chiếu Nhân; FR-03/04 tham chiếu Mlô. Hai mở rộng chỉ thực hiện sau khi nghiệm thu MVP, không tính là đã hoàn thành.

<!--PAGE-->
## 2.4. Yêu cầu phi chức năng
|Mã|Yêu cầu|
|---|---|
|NFR-01|Giao diện tiếng Việt, phản hồi lỗi/thành công rõ ràng.|
|NFR-02|Mật khẩu mã hóa; không đưa bí mật vào Git.|
|NFR-03|Chặn truy cập sai quyền ở máy chủ, kể cả truy cập trực tiếp.|
|NFR-04|Đơn và tồn nhất quán; kiểm soát ghi đồng thời, rollback.|
|NFR-05|Tách trách nhiệm mô-đun và MVC để dễ bảo trì.|
|NFR-06|Java 21, Spring Boot 3.5.6, Salespoint 10.1.0, Maven Wrapper 3.9.9; hướng dẫn chạy.|
|NFR-07|Có kiểm thử tự động và kiểm thử nghiệp vụ, kể cả tranh chấp tồn.|
Đây là yêu cầu, không phải khẳng định mọi NFR đã nghiệm thu. Chưa đo mục tiêu hiệu năng định lượng. Nhật ký QA trên laptop trước đó ghi MySQL 8.0.46; không suy ra MySQL 8.4 hoặc main hiện tại đã chạy đạt.
## 2.5. Quy tắc nghiệp vụ
|Mã|Nội dung (giữ nguyên mã SRS v1.1)|
|---|---|
|BR-01|Số lượng nguyên dương (giỏ, nhập hàng).|
|BR-02|Không bán sản phẩm ngừng kinh doanh.|
|BR-03|Kiểm lại giá và số lượng hợp lệ phía máy chủ.|
|BR-04|Tính tổng tiền từ các dòng ở máy chủ.|
|BR-05|Kiểm tồn ngay trước khi hoàn tất đơn.|
|BR-06|Thiếu tồn: từ chối bán, giữ giỏ để điều chỉnh.|
|BR-07|Chỉ đơn thành công giảm tồn đúng một lần.|
|BR-08|Bảo toàn thông tin định danh, tên, lượng, đơn giá lúc bán.|
|BR-09|Mọi thao tác và truy xuất đúng quyền ở máy chủ.|
|BR-10|OPEN → PAID → COMPLETED; lỗi rollback; hủy ngoài phạm vi.|

<!--PAGE-->
## 2.6. Mô hình Use Case
### 2.6.1. Use Case Diagram
Sử dụng UML-01 v0.2 của Mlô trong 01. Requirements Elicitation, được nhúng trong G08-SRS-MobileHub-IEEE830-v1.1.docx. Không tạo lại sơ đồ chung; khi ghép báo cáo, chèn nguyên hình đã được nhóm nghiệm thu.
### 2.6.2. Danh sách Use Case
|Mã Use Case|Tên Use Case|Tác nhân|Mô tả|Yêu cầu / phụ trách|
|---|---|---|---|---|
|UC-01|Đăng nhập/đăng xuất|QL, NV|Xác thực và kết thúc phiên.|FR-01/02 / Nhân|
|UC-02|Xem/tìm sản phẩm|QL, NV|Tìm hàng đúng phạm vi quyền.|FR-03 / Mlô|
|UC-03|Quản lý sản phẩm|QL|Duy trì danh mục.|FR-04 / Mlô|
|UC-04|Xem tồn kho|QL, NV|Xem số tồn thực.|FR-05 / Thiện|
|UC-05|Nhập hàng|QL|Tăng tồn và ghi phiếu.|FR-06 / Thiện|
|UC-06|Quản lý giỏ hàng và tính tiền|NV|Lập giỏ và tính tiền.|FR-07/08 / Thiện|
|UC-07|Xác nhận bán hàng|NV|Hoàn tất bán, lưu đơn, giảm tồn.|FR-09/10/11 / Thiện|
|UC-08|Tra cứu đơn hàng|QL, NV|Xem đơn theo quyền.|FR-12 / Nhân|
FR-02 áp dụng xuyên suốt UC-01–08.
### 2.6.3. Đặc tả Use Case
Bốn UC thuộc phần Thiện được đặc tả chi tiết ở các trang kế tiếp. UC-01/08 sử dụng tài liệu G08-REQ-NHAN v0.1; UC-02/03 sử dụng G08-REQ-MobileHub-FR03-FR04 v0.2. Khi ghép báo cáo cuối, Nhân và Mlô kiểm tra/đưa bản riêng đã nghiệm thu vào mục 2.6.3. Không tự xác nhận hoàn thành phần của hai thành viên.
<!--PAGE-->
### UC-04. Xem tồn kho
|Thuộc tính|Nội dung|
|---|---|
|Mã Use Case|UC-04 — FR-05|
|Tác nhân chính|Quản lý, Nhân viên|
|Mục tiêu|Xem tồn hiện tại đúng phạm vi quyền.|
|Tiền điều kiện|Đăng nhập, có vai trò hợp lệ.|
|Hậu điều kiện|Tồn được hiển thị, không thay đổi dữ liệu.|
|Sự kiện kích hoạt|Mở trang Tồn kho.|
|Luồng sự kiện chính|1. Người dùng mở trang. 2. Hệ thống xác định vai trò. 3. Chọn sản phẩm đúng phạm vi kinh doanh. 4. Đọc tồn thực, kể cả 0. 5. Hiển thị danh sách.|
|Luồng thay thế|3a. Quản lý xem cả sản phẩm ngừng bán; nhân viên chỉ xem sản phẩm đang bán. 4a. Không có sản phẩm: danh sách rỗng.|
|Luồng ngoại lệ|2a. Không có quyền: từ chối; chưa xác thực yêu cầu đăng nhập. 4b. Lỗi đọc dữ liệu: không báo thành công hoặc tạo tồn giả.|
|Quy tắc|BR-09; không thực hiện nhập hay trừ tồn trong UC này.|
|Đối chiếu|InventoryController, ProductService; TC-FR05-01; QA S01–S03 (baseline trước).|
<!--PAGE-->
### UC-05. Nhập hàng
|Thuộc tính|Nội dung|
|---|---|
|Mã Use Case|UC-05 — FR-06|
|Tác nhân chính|Quản lý|
|Mục tiêu|Tăng tồn và lưu phiếu nhập nhất quán.|
|Tiền điều kiện|Đã đăng nhập MANAGER; có mã sản phẩm; nhập mới yêu cầu sản phẩm đang bán.|
|Hậu điều kiện|Tồn tăng đúng lượng và một phiếu được lưu; lần gửi lặp hợp lệ không tăng thêm. Lỗi không đổi dữ liệu.|
|Sự kiện kích hoạt|Chọn sản phẩm, nhập lượng và xác nhận.|
|Luồng sự kiện chính|1. Chọn sản phẩm, nhập số lượng. 2. Hệ thống kiểm quyền, lượng 1–1.000.000 nguyên và UUID hợp lệ. 3. Khóa chung; tìm phiếu cũ theo người nhập/mã. 4. Với yêu cầu mới, kiểm sản phẩm đang bán và bản ghi tồn. 5. Ghi nhận tăng tồn và phiếu nhập (mã, sản phẩm, lượng, người nhập, thời điểm, tồn sau phiếu) nhất quán, kể cả có nhập/bán đồng thời. 6. Chỉ báo thành công khi cả hai được ghi nhận.|
|Luồng thay thế|3a. Mã cũ cùng người, sản phẩm và lượng: trả phiếu cũ và tồn ngay sau phiếu tại thời điểm ghi, không nhập lại, kể cả sản phẩm hiện ngừng bán. Nếu phiếu cũ thiếu kết quả lịch sử thì báo lỗi dữ liệu, không suy từ tồn hiện tại.|
|Luồng ngoại lệ|2a. Sai quyền/lượng/mã: từ chối. 3b. Mã cũ cùng người nhưng khác sản phẩm hoặc lượng: từ chối. 3c. Phiếu legacy thiếu tồn sau phiếu: cần đối soát, không suy từ tồn hiện tại. 4a. Mã mới cho hàng ngừng bán hoặc thiếu sản phẩm/bản ghi tồn: từ chối. 5a. Lỗi ghi xác định rollback: tồn và phiếu đều không đổi. Khi chưa rõ kết quả, chỉ xác minh lại cùng mã và nội dung.|
|Quy tắc|BR-01, BR-09; yêu cầu lặp không cộng tồn; tồn phải chính xác cả khi nhập/bán đồng thời.|
|Đối chiếu|InventoryService, StockReceipt, UML-06A; TC-FR06-01/02; QA S04–S09, S30.|
<!--PAGE-->
### UC-06. Quản lý giỏ hàng và tính tiền
|Thuộc tính|Nội dung|
|---|---|
|Mã Use Case|UC-06 — FR-07, FR-08|
|Tác nhân chính|Nhân viên|
|Mục tiêu|Lập giỏ và tạo báo giá VND chính xác.|
|Tiền điều kiện|Đã đăng nhập STAFF.|
|Hậu điều kiện|Giỏ phiên HTTP được cập nhật hợp lệ; báo giá từ máy chủ; không giữ chỗ hay giảm tồn.|
|Sự kiện kích hoạt|Thêm sản phẩm, sửa lượng, xóa dòng hoặc mở giỏ.|
|Luồng sự kiện chính|1. Chọn hàng đang bán và lượng. 2. Kiểm quyền, sản phẩm, số lượng và tồn; giới hạn 100 dòng khác nhau, 1–1.000.000 đơn vị mỗi SKU. 3. Gộp nếu đã có sản phẩm; hủy hiệu lực báo giá cũ khi giỏ đổi. Lặp 1–3 cho đến khi nhân viên hoàn tất điều chỉnh. 4. Khi mở giỏ, đọc tên, giá hiện hành từ máy chủ; tính từng thành tiền = lượng × giá và tổng VND chính xác. 5. Lưu báo giá bất biến và hiển thị. Với cùng người/phiên/giỏ/revision và snapshot không đổi, trả đúng báo giá cũ; chỉ cấp báo giá mới khi dữ liệu có ý nghĩa thay đổi.|
|Luồng thay thế|1a. Sửa lượng: kiểm như thêm; cập nhật dòng. 1b. Xóa dòng: bỏ dòng, hủy báo giá, không kiểm lượng nhập. 4a. Giỏ rỗng: không phát báo giá, không xác nhận bán.|
|Luồng ngoại lệ|2a. Sai lượng, vượt tồn, quá giới hạn, sản phẩm không hợp lệ: giữ giỏ cũ. 4b. Sản phẩm ngừng bán hoặc dữ liệu báo giá sai: báo lỗi, hủy báo giá cũ. Không đặt giữ tồn khi báo giá.|
|Quy tắc|BR-01–05, BR-09. Khi báo giá không đặt giữ tồn; kiểm lại tại UC-07.|
|Đối chiếu|CartService, Cart, SalesController; UML-04A phần 1; QA S10–S15, S32.|
<!--PAGE-->
### UC-07. Xác nhận bán hàng
|Thuộc tính|Nội dung|
|---|---|
|Mã Use Case|UC-07 — FR-09, FR-10, FR-11|
|Tác nhân chính|Nhân viên|
|Mục tiêu|Hoàn tất bán, lưu đơn và giảm tồn đúng một lần.|
|Tiền điều kiện|STAFF; yêu cầu mới có giỏ không rỗng, báo giá máy chủ, UUID hợp lệ. Gửi lại hợp lệ có thể không còn giỏ.|
|Hậu điều kiện|Đơn hoàn tất, mã yêu cầu được ghi nhận và tồn giảm đúng một lần, cùng thành công hoặc cùng không thay đổi. Chỉ xóa giỏ tương ứng sau thành công; lỗi giữ giỏ.|
|Sự kiện kích hoạt|Nhấn Xác nhận bán (thanh toán mô phỏng).|
|Luồng sự kiện chính|1. Gửi mã xác nhận và tùy chọn mô phỏng lỗi nếu có. 2. Kiểm quyền, mã hợp lệ; xác định yêu cầu theo người bán. 3. Nếu mới: kiểm báo giá phía máy chủ, actor/phiên/cartId/revision và mã báo giá chưa dùng; lặp kiểm từng dòng (trạng thái, SKU/tên/giá, lượng, tồn), kiểm tổng. 4. Kiểm tra thanh toán tiền mặt mô phỏng; nếu được chấp nhận, ghi nhận đơn và dữ liệu lúc bán. 5. Hoàn tất đơn, xuất kho duy nhất, ghi snapshot SKU/tên/giá/lượng/thành tiền và gắn mã yêu cầu/báo giá với đơn trong cùng giao dịch. 6. Sau commit, chỉ xóa giỏ của lần bán mới nếu đúng cartId/revision, trả đơn thành công.|
|Luồng thay thế|2a. Mã đã thành công: chỉ trả đơn cũ khi cùng người bán, cùng phiên, cùng mã báo giá, binding/nội dung tương thích, đơn COMPLETED đúng chủ và snapshot hợp lệ; không bán thêm hoặc xóa giỏ mới. 3a. Tên/giá thay đổi: yêu cầu mở giỏ xem báo giá mới và xác nhận lại; không tự bán.|
|Luồng ngoại lệ|2b. Sai quyền, UUID hoặc dữ liệu gửi lại mâu thuẫn: từ chối. 3b. Báo giá thiếu/sai, hàng ngừng bán, thiếu tồn, tổng sai hoặc dòng trùng: từ chối. 4a. Thanh toán mô phỏng thất bại: không ghi đơn thành công. 5a. Lỗi nghiệp vụ/giao dịch xác định rollback: giữ giỏ và không ghi đơn/tồn/mã. 5b. Chưa xác định kết quả commit: giữ nguyên lệnh pending, tra cứu kết quả đã commit; nếu chưa rõ, chỉ xác minh lại cùng mã và nội dung, không tự khẳng định rollback.|
|Quy tắc|BR-01–10. Không hủy, hoàn tiền, nhập số tiền khách đưa, chọn phương thức hoặc thanh toán thật trong phạm vi.|
|Đối chiếu|CheckoutService, PaymentSimulation, SalesController; UML-04A phần 2–3, UML-10; QA S16–S34, E01, R02–R03.|
<!--PAGE-->
# CHƯƠNG 3. PHÂN TÍCH HƯỚNG ĐỐI TƯỢNG
## 3.1. Xác định các lớp phân tích
|Lớp khái niệm|Vai trò, trách nhiệm|
|---|---|
|Sản phẩm|Định danh, tên, giá, trạng thái; miền danh mục của Mlô.|
|Tồn kho|Số lượng hiện tại của một sản phẩm; tăng khi nhập, giảm khi bán thành công.|
|Phiếu nhập|Lưu lượng, sản phẩm, người nhập, thời điểm, mã chống gửi lặp và tồn ngay sau phiếu; thiếu giá trị legacy thì cần đối soát.|
|Giỏ hàng / Dòng giỏ|Giữ sản phẩm, lượng tạm theo phiên; gộp/sửa/xóa; không đặt giữ tồn.|
|Báo giá / Dòng báo giá|Ảnh chụp SKU, tên, giá, lượng và tổng máy chủ tại thời điểm báo giá; gắn người, phiên và revision giỏ.|
|Đơn hàng / Dòng đơn|Lưu đơn, người bán, thời điểm, trạng thái và snapshot bất biến SKU, tên, đơn giá, lượng, thành tiền tại lúc bán.|
|Yêu cầu bán|Liên kết mã xác nhận, mã báo giá và binding người/phiên/giỏ với đơn đã hoàn tất; chống bán lặp.|
|Tài khoản|Tác nhân đã xác thực và quyền; miền tài khoản do Nhân phụ trách.|
Các khái niệm trên là trách nhiệm nghiệp vụ, không bắt buộc ánh xạ 1–1 thành lớp Java hoặc bảng. Quan hệ đối chiếu: sản phẩm 1–1 tồn; sản phẩm 1–0..* phiếu nhập; giỏ 1–0..* dòng giỏ; đơn 1–1..* dòng đơn khi hoàn tất; tài khoản 1–0..* đơn; dòng đơn gắn sản phẩm đã bán. Báo giá thuộc giỏ tại một thời điểm, không phải đơn đã lưu.
## 3.2. Analysis Class Diagram
Tham chiếu UML-03 v0.2 của Mlô trong 02. Analysis. Nhóm cần kiểm tra quan hệ và bội số nêu trên, nhất là giỏ/báo giá và mã gửi lặp, với bản chung; không sửa UML-03 trong phạm vi này. UML-08 (lớp thiết kế), StoreMutex/Controller/Repository và chi tiết API Salespoint thuộc thiết kế, không thay thế mô hình phân tích.
<!--LANDSCAPE-->
## 3.3. Sequence Diagram mức phân tích
### 3.3.1. Bán hàng (UC-06, UC-07)
UML-04A.1 — Phần 1: lặp thao tác giỏ, kiểm lượng và tồn khi cập nhật, tạo/tái sử dụng báo giá máy chủ, giỏ rỗng không có báo giá. Phân tích tập trung vào tác nhân, điều phối nghiệp vụ và đối tượng miền; không đưa API framework hoặc SQL vào biểu đồ.
[Nguồn UML-04A (PlantUML)](uml/G08-UML-04A_Ban_hang_muc_phan_tich_v0.3.puml) · [UMLet](uml/G08-UML-04A_Ban_hang_muc_phan_tich_v0.3.uxf)
<!--PAGE-->
### 3.3.1. Bán hàng (tiếp theo)
UML-04A.2 — Phần 2: xác nhận bán, phân nhánh mã cũ/mới, binding và quote chưa tiêu thụ, kiểm từng dòng. Khi hợp lệ, tiếp tục phần 3 trong cùng nghiệp vụ; không phải yêu cầu HTTP mới.
[Nguồn UML-04A (PlantUML)](uml/G08-UML-04A_Ban_hang_muc_phan_tich_v0.3.puml) · [UMLet](uml/G08-UML-04A_Ban_hang_muc_phan_tich_v0.3.uxf)
<!--PAGE-->
### 3.3.1. Bán hàng (ghi nhận giao dịch)
UML-04A.3 — Phần 3: thanh toán tiền mặt mô phỏng; hoàn tất đơn, xuất kho một lần, ghi snapshot và mã xác nhận trong cùng giao dịch. Giao diện chỉ dọn giỏ của lần bán mới sau commit; nếu kết quả ghi chưa rõ thì xác minh cùng mã.
[Nguồn UML-04A (PlantUML)](uml/G08-UML-04A_Ban_hang_muc_phan_tich_v0.3.puml) · [UMLet](uml/G08-UML-04A_Ban_hang_muc_phan_tich_v0.3.uxf)
<!--PAGE-->
### 3.3.2. Nhập hàng (UC-05)
UML-06A — Nhập hàng theo người nhập và mã; replay trả tồn sau phiếu cũ, legacy thiếu kết quả thì fail closed; kiểm hàng/tồn hiện tại chỉ cho mã mới. Phân biệt xác định lỗi với trạng thái chưa rõ kết quả.
[Nguồn UML-06A (PlantUML)](uml/G08-UML-06A_Nhap_hang_muc_phan_tich_v0.2.puml) · [UMLet](uml/G08-UML-06A_Nhap_hang_muc_phan_tich_v0.2.uxf)
<!--PORTRAIT-->
## 3.4. Phân tích trạng thái đối tượng
Đơn mới có các trạng thái OPEN, PAID, COMPLETED. Chỉ COMPLETED đã commit là đơn bán thành công trong phạm vi này. Thanh toán thất bại, thiếu tồn hoặc lỗi ghi không tạo trạng thái FAILED/CANCELED bền vững; giao dịch rollback. Sơ đồ UML-10 giữ nguyên ba trạng thái nghiệp vụ nhưng nêu rõ phạm vi commit, rollback và xác minh khi kết quả chưa rõ; báo giá và giỏ không phải trạng thái của đơn.
### Trạng thái đơn hàng — UML-10 v0.2
[Nguồn UML-10 (PlantUML)](uml/G08-UML-10_Trang_thai_don_hang_v0.2.puml) · [UMLet](uml/G08-UML-10_Trang_thai_don_hang_v0.2.uxf)
<!--PAGE-->
## Đối chiếu nghiệm thu và ghép báo cáo
|Hạng mục|Bằng chứng và tình trạng|
|---|---|
|ANA-13|UML-04A v0.3 có thanh toán mô phỏng rõ ràng.|
|ANA-14|UML-04A v0.3 và UC-07 có loop, guard rõ, báo giá lại, gửi lặp, ghi nhận đơn–xuất kho–mã cùng thành công. UML-06A v0.2 có nhánh mã xung đột, lượng hợp lệ, không mất lượt nhập.|
|ANA-15|Dùng UML-04A/06A cho §3.3; UML-04/06 có chi tiết triển khai thuộc thiết kế; các sơ đồ phân tích dùng hành động nghiệp vụ, không vẽ lock, transaction, API hay SQL. Giữ bản cũ trên Drive để truy vết, không dùng lẫn.|
|ANA-16|Bốn đặc tả UC-04–07 theo trường của mẫu §2.6.3.|
|ANA-17|Khung Chương 2–3 và phần cá nhân đã soạn; UML-01/03 và UC của hai bạn cần nghiệm thu/ghép nguyên bản; chưa phải báo cáo hoàn chỉnh của nhóm.|
|Phiếu đánh giá|A1.1, A1.2, A1.3, A1.7; hỗ trợ bảo vệ B1.2–B1.4. Không tự chấm điểm.|
Nguồn đối chiếu: Mô tả đồ án OOSD, Mẫu báo cáo, Phiếu đánh giá; SRS v1.1 của Mlô ngày 30/12/2026; đặc tả Nhân v0.1, Mlô v0.2; mã main 7b4573b (InventoryService, CartService, CheckoutService, PaymentSimulation, SalesController, FoundationSecurity, HistoryService). QA MySQL laptop 35 + 3 + 22 + 5 = 65 ca đạt theo log người dùng cung cấp, trên baseline 83856d3 và bản Final Polish; không phải kết quả chạy mới trên main. Cần kiểm thử lại sau khi tích hợp phần cả nhóm. Không xác nhận EX-03/04 đã hoàn thành.

Đối chiếu triển khai (không đưa vào biểu đồ phân tích): CartService.change kiểm lượng/tồn và giới hạn dòng; CartService.quote đọc giá/tên hiện hành, không giữ tồn. SalesController giữ Pending trước giao dịch, chỉ xóa giỏ của lần bán mới đúng cartId/revision khi xác định đã commit. CheckoutService dùng khóa ghi chung, mã theo người bán, PaymentSimulation.accept, OrderManagement.payOrder/completeOrder; InventoryService dùng cùng khóa, phiếu theo mã và so người/hàng/lượng. Cơ chế cụ thể thuộc UML mức thiết kế và chương 4.

**Checkpoint tài liệu bàn giao 02/01/2027:** các hình phần Thiện đối chiếu integration `978f8d7` đã merge #35–37 (runtime giống #36 `9e6c13d`), SP10.1.0 thực tế. Dùng các panel 04A.1–3 ở Chương 3; 04.1–3, 06.1–2, 08C/D/E ở Chương 4; UML-09, 10, 11 dùng phiên bản cùng checkpoint. UML-03 chung và lịch sử UML-07B/08B cần Mlô/Nhân xác nhận bổ sung theo contract F06. Mã file cũ được giữ để không hỏng liên kết. Không coi tài liệu là nghiệm thu UI/UX hoặc SP11.
