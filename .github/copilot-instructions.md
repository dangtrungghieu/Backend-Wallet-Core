# WALLET-CORE PROJECT GUIDES
- Tech Stack: Java 17, Spring Boot 3.2.x, Spring Data JPA, MySQL 8 (XAMPP), JUnit 5.
- Architecture: Layered Architecture (Controller -> Service -> Repository -> Domain).
- Coding Rules:
    1. Tiền tệ bắt buộc dùng `BigDecimal`, cấm dùng `double`/`float`.
    2. Giữ nguyên tính đóng gói (Encapsulation): cấm tạo setter cho `balance` trong `Wallet` hoặc bất kỳ setter nào trong `Transaction`.
    3. Dùng Constructor Injection, cấm dùng `@Autowired` trên field.
    4. Không tự ý thêm thư viện ngoài (như Lombok, MapStruct) khi chưa được yêu cầu.
    5. Không tự ý mở rộng phạm vi (không thêm Kafka, Redis, Security, Microservices).
- Response Style: Giải thích ngắn gọn lý do kỹ thuật, code sạch chuẩn Junior Backend, luôn kèm cách kiểm tra (test/verify).
- Context Anchor: Luôn đọc file `PROGRESS.md` ở thư mục gốc trước khi thực hiện tác vụ mới để nắm trạng thái hiện tại của dự án.