# Quy ước chung – TaskFlow Microservices

Tài liệu này chốt các quy ước kỹ thuật áp dụng cho **tất cả các service** trong dự án TaskFlow,
theo mục 7.5 của tài liệu phân tích thiết kế.

---

## 1. Cấu trúc thư mục dự án (Mục 7.5)

```text
taskflow/
├── frontend/
├── infrastructure/
│   ├── docker-compose.yml
│   ├── gateway/
│   ├── rabbitmq/
│   ├── redis/
│   └── minio/
├── services/
│   ├── auth-service/
│   ├── organization-service/
│   ├── project-service/
│   ├── task-service/
│   ├── collaboration-service/
│   └── notification-service/
├── docs/
│   ├── requirements/
│   ├── architecture/
│   ├── database/
│   └── api/
├── scripts/
│   └── init-databases.sh
├── pom.xml                 # Parent POM (Maven multi-module)
└── README.md
```

Mỗi service là một Maven module độc lập:

```text
services/<service-name>/
├── pom.xml
├── src/main/java/com/taskflow/<service>/
│   ├── config/
│   ├── controller/
│   ├── service/
│   ├── repository/
│   ├── entity/
│   ├── dto/
│   ├── mapper/
│   ├── security/
│   └── exception/
├── src/main/resources/
│   ├── application.properties
│   └── db/migration/         # Flyway migration scripts
├── src/test/java/
└── Dockerfile
```

---

## 2. Database per Service

Mỗi service sở hữu một database MySQL riêng, không được JOIN trực tiếp giữa các database
của các service khác. Khi cần dữ liệu từ service khác, sử dụng API hoặc event (RabbitMQ).

| Service | Database | MySQL User |
|---------|----------|------------|
| auth-service | auth_db | auth_user |
| organization-service | organization_db | organization_user |
| project-service | project_db | proj_user |
| task-service | task_db | task_user |
| collaboration-service | collaboration_db | collab_user |
| notification-service | notification_db | notif_user |

Script khởi tạo: `scripts/init-databases.sql` (chạy qua Docker entrypoint)  
hoặc `scripts/init-databases.sh` (chạy thủ thuật).

---

## 3. ID dạng UUID

Tất cả primary key của mọi bảng trong mọi service phải dùng **UUID**.

Ví dụ entity Java:

```java
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    // ...
}
```

Flyway migration (V1__initial_schema.sql):

```sql
CREATE TABLE users (
    id BINARY(16) NOT NULL PRIMARY KEY,
    ...
);
```

> Lưu ý: MySQL 8.0 có kiểu `UUID` (từ 8.0), nhưng để tương thích và dễ index, khuyến nghị dùng `BINARY(16)` với `UUID_TO_BIN()` / `BIN_TO_UUID()`.

---

## 4. Format response lỗi thống nhất

Tất cả API trả về lỗi phải tuân thủ format sau:

```json
{
  "timestamp": "2026-11-14T10:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Chi tiết lỗi dễ hiểu",
  "path": "/api/v1/users",
  "requestId": "550e8400-e29b-41d4-a716-446655440000"
}
```

### Mã trạng thái HTTP quy định

| Mã | Ý nghĩa | Trường hợp sử dụng |
|----|---------|-------------------|
| 400 | Bad Request | Dữ liệu đầu vào không hợp lệ (validation lỗi) |
| 401 | Unauthorized | Chưa xác thực / token thiếu hoặc hết hạn |
| 403 | Forbidden | Đã xác thực nhưng không có quyền truy cập |
| 404 | Not Found | Tài nguyên không tồn tại |
| 409 | Conflict | Xung đột dữ liệu (ví dụ: email đã tồn tại) |
| 422 | Unprocessable Entity | Dữ liệu cú pháp đúng nhưng không thể xử lý (business rule) |

Lớp chung xử lý lỗi (ví dụ):

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorResponse> handleValidation(ValidationException ex) {
        return build(ErrorCode.BAD_REQUEST, ex.getMessage(), 400);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleForbidden(AccessDeniedException ex) {
        return build(ErrorCode.FORBIDDEN, ex.getMessage(), 403);
    }

    // ... similar for 401, 404, 409, 422
}
```

---

## 5. Flyway cho mọi migration

Tất cả thay đổi cơ sở dữ liệu phải được quản lý qua **Flyway**.

### Cấu hình (`application.properties`)

```properties
spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration
spring.flyway.baseline-on-migrate=true
spring.flyway.baseline-version=0
spring.flyway.table=flyway_schema_history
```

### Quy ước đặt tên migration

```
V{version}__{description}.sql
```

Ví dụ:
- `V1__initial_schema.sql`
- `V2__add_users_table.sql`
- `V3__create_index_on_email.sql`

### Ví dụ migration file (`V1__initial_schema.sql`)

```sql
CREATE TABLE users (
    id BINARY(16) NOT NULL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

---

## 6. .env vào .gitignore

File `.env` (chứa mật khẩu, secret, cấu hình nhạy cảm) **phải** được đưa vào `.gitignore`.
Chỉ được commit file mẫu `.env.example`.

`.gitignore` đã được cập nhật:

```gitignore
# Environment files
.env
.env.*
!.env.example
```

---

## 7. Nguyên tắc thêm

1. **Không JOIN trực tiếp giữa các database** của các service khác.
2. **Mỗi service chỉ được truy cập database của mình** thông qua user MySQL riêng.
3. **API First**: Định nghĩa contract API trước khi triển khai.
4. **Security First**: JWT authentication + RBAC authorization.
5. **Không sửa trực tiếp dữ liệu production**: Dùng Flyway migration.