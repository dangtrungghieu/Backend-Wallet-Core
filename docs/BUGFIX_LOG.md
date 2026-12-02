# Nhật ký khắc phục lỗi kỹ thuật — Wallet Core

Tài liệu tổng hợp các lỗi và điểm yếu kỹ thuật được phát hiện trong quá trình phát triển, kiểm thử và chạy Docker. Nội dung được đối chiếu với lịch sử commit và source hiện tại.

## 1. Tiền tệ & Rich Domain

### 1.1. Rủi ro sai số khi xử lý tiền
1. **Hiện tượng / Lỗi gặp phải:** Các kiểu số thực nhị phân như `double`/`float` không biểu diễn chính xác mọi giá trị tiền thập phân.
2. **Nguyên nhân gốc rễ:** Kiểu dấu phẩy động dùng biểu diễn nhị phân gần đúng, không phù hợp cho phép tính và lưu trữ tiền.
3. **Cách khắc phục & Bài học:** `Money`, `Wallet`, `Transaction`, service và DTO dùng `BigDecimal`; `Money` chỉ nhận `BigDecimal`, chuẩn hóa hai chữ số thập phân và kiểm tra currency.

### 1.2. Dữ liệu khôi phục từ persistence có thể tạo Domain sai trạng thái
1. **Hiện tượng / Lỗi gặp phải:** Dữ liệu thiếu hoặc không hợp lệ khi hydrate có nguy cơ tạo Wallet/Transaction không nhất quán với luật nghiệp vụ.
2. **Nguyên nhân gốc rễ:** Factory `restore(...)` là đường vào riêng từ persistence; chỉ dựa vào validation của request không bảo vệ được dữ liệu đọc từ database.
3. **Cách khắc phục & Bài học:** `Wallet.restore(...)` và `Transaction.restore(...)` kiểm tra trường bắt buộc, số dư âm, amount và quan hệ giữa loại giao dịch với wallet ID; unit test domain xác nhận dữ liệu sai bị từ chối.

## 2. Transaction & Concurrency

### 2.1. Audit `FAILED` bị mất khi nghiệp vụ rollback
1. **Hiện tượng / Lỗi gặp phải:** Giao dịch thất bại ném `RuntimeException`, nhưng bản ghi `FAILED` cũng bị rollback cùng thao tác chính.
2. **Nguyên nhân gốc rễ:** Ghi audit và cập nhật số dư cùng tham gia một transaction; rollback không phân biệt dữ liệu nghiệp vụ với dữ liệu kiểm toán.
3. **Cách khắc phục & Bài học:** `TransactionAuditService.recordFailedTransaction(...)` dùng `@Transactional(propagation = Propagation.REQUIRES_NEW)` và được gọi qua bean riêng sau khi `WalletOperationService` rollback; transaction audit cần ranh giới độc lập rõ ràng.

### 2.2. Nạp/rút đồng thời gây Lost Update
1. **Hiện tượng / Lỗi gặp phải:** Các request cùng đọc một số dư cũ rồi ghi đè kết quả của nhau, làm sai số dư cuối.
2. **Nguyên nhân gốc rễ:** `synchronized` chỉ điều phối thread trong một JVM và không khóa dữ liệu giữa các transaction/process; cập nhật deposit trước đây không dùng khóa database.
3. **Cách khắc phục & Bài học:** Deposit, withdraw và transfer đi qua `WalletOperationService` với `@Transactional`, tải ví bằng `findByIdForUpdate(...)` có `@Lock(LockModeType.PESSIMISTIC_WRITE)`; khóa phải được đặt ở database để đồng bộ nhiều request.

### 2.3. Chuyển tiền chéo có nguy cơ deadlock
1. **Hiện tượng / Lỗi gặp phải:** Hai transfer đồng thời theo hai chiều có thể chờ khóa của nhau.
2. **Nguyên nhân gốc rễ:** Mỗi transaction khóa ví nguồn trước; thứ tự khóa ngược nhau tạo vòng chờ.
3. **Cách khắc phục & Bài học:** `WalletOperationService.transfer(...)` khóa hai ví theo thứ tự tăng dần `walletId`; dùng thứ tự khóa toàn cục để giảm deadlock.

### 2.4. Cập nhật số dư thành công nhưng lưu transaction thất bại
1. **Hiện tượng / Lỗi gặp phải:** Nếu lỗi xảy ra khi ghi transaction, số dư có thể đã đổi nhưng lịch sử giao dịch không có bản ghi tương ứng.
2. **Nguyên nhân gốc rễ:** Cập nhật ví và lưu transaction không cùng transaction database.
3. **Cách khắc phục & Bài học:** Mỗi thao tác deposit/withdraw/transfer cập nhật ví và ghi transaction `SUCCESS` trong cùng method `@Transactional`; lỗi persistence làm rollback cả hai phần.

## 3. Database & Kiểm thử (Integration/Concurrency Test)

### 3.1. Schema SQL và mapping JPA không đồng bộ
1. **Hiện tượng / Lỗi gặp phải:** Khi khởi động, Hibernate validate báo sai kiểu cột `status`: database có `VARCHAR`, Hibernate mong đợi MySQL `ENUM`.
2. **Nguyên nhân gốc rễ:** Schema SQL khai báo enum dạng chuỗi nhưng mapping Hibernate 6 suy ra kiểu MySQL enum khi kiểm tra schema.
3. **Cách khắc phục & Bài học:** `schema.sql` là nguồn chuẩn, chạy `CREATE TABLE IF NOT EXISTS` trước `spring.jpa.hibernate.ddl-auto=validate`; các enum JPA dùng `@Enumerated(EnumType.STRING)` và `@JdbcTypeCode(SqlTypes.VARCHAR)` để khớp kiểu cột.

### 3.2. Thiếu bảng/cột trên database mới hoặc thiếu constraint
1. **Hiện tượng / Lỗi gặp phải:** Database trống có thể chưa có đủ bảng/cột, hoặc schema thực tế thiếu `failure_reason`, foreign key và check constraint.
2. **Nguyên nhân gốc rễ:** DDL trong SQL và schema Hibernate không có một nguồn quản lý thống nhất.
3. **Cách khắc phục & Bài học:** `src/main/resources/db/schema.sql` khai báo hai bảng, `failure_reason`, khóa ngoại và check constraint; cấu hình `spring.sql.init.mode=always` cùng `ddl-auto=validate` để vừa khởi tạo idempotent vừa phát hiện mapping lệch.

### 3.3. Integration test tạo dữ liệu rác hoặc không thể rollback audit
1. **Hiện tượng / Lỗi gặp phải:** Bản ghi test, đặc biệt audit `FAILED`, còn lại trong MySQL sau khi test kết thúc.
2. **Nguyên nhân gốc rễ:** `REQUIRES_NEW` cố ý commit độc lập nên không bị rollback theo transaction của test.
3. **Cách khắc phục & Bài học:** `WalletControllerIntegrationTest` và `WalletConcurrencyIntegrationTest` dùng customer prefix riêng và dọn transaction trước wallet bằng `JdbcTemplate` trong `@AfterEach`; không dựa vào `@Transactional` của test để xóa dữ liệu đã commit riêng.

### 3.4. Customer ID test vượt độ dài cột
1. **Hiện tượng / Lỗi gặp phải:** Insert fixture thất bại do `customer_id` dài hơn giới hạn database.
2. **Nguyên nhân gốc rễ:** Prefix UUID và hậu tố test cộng lại vượt `VARCHAR(50)` của `wallets.customer_id`.
3. **Cách khắc phục & Bài học:** Test dùng prefix UUID rút gọn (`CI-` và 8 ký tự UUID); dữ liệu fixture cần tuân theo giới hạn schema thực tế.

### 3.5. Lịch sử giao dịch tải không giới hạn
1. **Hiện tượng / Lỗi gặp phải:** API lịch sử trả toàn bộ giao dịch của ví vào bộ nhớ, làm chi phí truy vấn và response tăng theo dữ liệu.
2. **Nguyên nhân gốc rễ:** Repository, service và controller trước đây dùng `List` thay vì truy vấn phân trang.
3. **Cách khắc phục & Bài học:** `Pageable`/`Page` được truyền xuyên suốt Spring Data repository, adapter, service và controller; API mặc định `size=20`, sắp xếp `createdAt` giảm dần, có test xác nhận metadata trang.

## 4. Docker & Triển khai

### 4.1. Maven không phân giải được Spring Boot Maven Plugin
1. **Hiện tượng / Lỗi gặp phải:** Maven báo `Cannot resolve plugin org.apache.maven.plugins:spring-boot-maven-plugin:RELEASE`.
2. **Nguyên nhân gốc rễ:** Plugin được khai báo với tọa độ hoặc version không phù hợp, khiến Maven phân giải `RELEASE` thay vì plugin Spring Boot được quản lý theo parent.
3. **Cách khắc phục & Bài học:** `pom.xml` dùng `org.springframework.boot:spring-boot-maven-plugin` dưới `spring-boot-starter-parent` 3.2.5 và không ghim version động; tránh version `RELEASE` vì không tái lập build.

### 4.2. Ứng dụng khởi động trước khi MySQL sẵn sàng
1. **Hiện tượng / Lỗi gặp phải:** App không kết nối được database nếu MySQL đang khởi tạo khi app bắt đầu.
2. **Nguyên nhân gốc rễ:** `depends_on` thông thường chỉ đảm bảo thứ tự start container, không đảm bảo MySQL đã sẵn sàng nhận kết nối.
3. **Cách khắc phục & Bài học:** `docker-compose.yml` có healthcheck cho `wallet-mysql`, `depends_on` chờ `service_healthy`, và `wallet-app` đặt `restart: on-failure`; healthcheck readiness tốt hơn chỉ dựa vào thời điểm tạo container.

### 4.3. Docker app không khởi động do kiểu enum schema không khớp
1. **Hiện tượng / Lỗi gặp phải:** Container MySQL healthy nhưng `wallet-app` restart liên tục và log báo `Schema-validation: wrong column type ... status`.
2. **Nguyên nhân gốc rễ:** Hibernate mong đợi MySQL `ENUM`, trong khi `schema.sql` tạo cột enum dưới dạng `VARCHAR`.
3. **Cách khắc phục & Bài học:** Entity enum được ánh xạ rõ sang JDBC `VARCHAR` bằng `@JdbcTypeCode(SqlTypes.VARCHAR)`; sau đó rebuild image, xác nhận app `Up`, schema được validate và REST endpoint phản hồi.
