# TaskFlow – Nền tảng Quản lý Dự án

## Mô tả Dự án

TaskFlow là một nền tảng quản lý dự án SaaS đa sở nhân (multi-tenant), cho phép nhiều tổ chức quản lý dự án, công việc, hợp tác nhóm và thông báo trên một nền tảng dùng chung.

## Kiến trúc

TaskFlow sử dụng kiến trúc microservices. Mỗi dịch vụ backend là một ứng dụng độc lập với trách nhiệm tập trung. API Gateway cung cấp điểm vào cho frontend và định tuyến các yêu cầu đến các dịch vụ phù hợp.

## Khởi động và dừng dự án trên Windows

### Yêu cầu

- Docker Desktop đang chạy.
- Node.js và npm đã cài đặt.
- Có file `.env` ở thư mục gốc. Nếu chưa có, sao chép `.env.example` thành `.env` và điền các giá trị cần thiết.

### Khởi động

Mở PowerShell tại thư mục gốc của repository và khởi động backend:

```powershell
docker compose --env-file .env -p taskflow -f docker-compose.yml -f infrastructure/docker-compose.dev.yml up -d
```

Sau đó mở terminal khác để chạy frontend:

```powershell
cd frontend
npm run dev
```

Mở địa chỉ Vite hiển thị trong terminal (thường là `http://localhost:5173`).

### Dừng dự án

- Dừng frontend bằng `Ctrl+C` trong terminal đang chạy `npm run dev`.
- Tại thư mục gốc, dừng backend và gỡ các container của dự án:

```powershell
docker compose --env-file .env -p taskflow -f docker-compose.yml -f infrastructure/docker-compose.dev.yml down
```

Lệnh trên giữ lại volume MySQL và dữ liệu. Không thêm `-v` nếu bạn muốn giữ dữ liệu database. Khi cần chạy lại, thực hiện lại các lệnh trong mục **Khởi động**.

## Công nghệ Sử dụng

- **Backend:** Java 25 (LTS), Spring Boot 3.5, Maven
- **Frontend:** React, TypeScript, Tailwind CSS
- **Cơ sở dữ liệu:** MySQL
- **Message broker:** RabbitMQ
- **Cache:** Redis
- **Hộp chứa hóa (Containerization):** Docker

## Các Dịch vụ Vi mô (Microservices)

- **API Gateway:** Nhận yêu cầu từ frontend và định tuyến đến các dịch vụ backend.
- **Auth Service:** Xử lý xác thực, đăng nhập, đăng ký, JWT và quản lý tài khoản.
- **Organization Service:** Quản lý tổ chức và thành viên của tổ chức.
- **Project Service:** Quản lý dự án.
- **Task Service:** Quản lý công việc, trạng thái và phân công.
- **Collaboration Service:** Quản lý bình luận và hoạt động cộng tác.
- **Notification Service:** Quản lý thông báo.

## Cấu trúc Dự án

```text
taskflow/
├── backend/
│   ├── api-gateway/
│   │   ├── pom.xml
│   │   └── src/
│   │       └── main/
│   │           └── java/com/taskflow/gateway/
│   ├── auth-service/
│   │   ├── pom.xml
│   │   └── src/
│   │       └── main/
│   │           └── java/com/taskflow/auth/
│   ├── organization-service/
│   │   ├── pom.xml
│   │   └── src/
│   │       └── main/
│   │           └── java/com/taskflow/organization/
│   ├── project-service/
│   │   ├── pom.xml
│   │   └── src/
│   │       └── main/
│   │           └── java/com/taskflow/project/
│   ├── task-service/
│   │   ├── pom.xml
│   │   └── src/
│   │       └── main/
│   │           └── java/com/taskflow/task/
│   ├── collaboration-service/
│   │   ├── pom.xml
│   │   └── src/
│   │       └── main/
│   │           └── java/com/taskflow/collaboration/
│   └── notification-service/
│       ├── pom.xml
│       └── src/
│           └── main/
│               └── java/com/taskflow/notification/
├── frontend/
│   ├── package.json
│   ├── tsconfig.json
│   ├── tailwind.config.js
│   ├── postcss.config.js
│   ├── src/
│   │   ├── components/
│   │   ├── pages/
│   │   ├── services/
│   │   ├── hooks/
│   │   ├── utils/
│   │   ├── assets/
│   │   └── App.tsx
│   └── public/
│       └── index.html
├── infrastructure/
│   ├── docker/
│   │   ├── Dockerfile.api-gateway
│   │   ├── Dockerfile.auth-service
│   │   ├── Dockerfile.organization-service
│   │   ├── Dockerfile.project-service
│   │   ├── Dockerfile.task-service
│   │   ├── Dockerfile.collaboration-service
│   │   ├── Dockerfile.notification-service
│   │   └── docker-compose.yml
│   ├── mysql/
│   │   ├── init/
│   │   │   └── 01-init.sql
│   │   └── my.cnf
│   ├── redis/
│   │   └── redis.conf
│   └── rabbitmq/
│       ├── enabled_plugins
│       └── rabbitmq.conf
├── docs/
│   ├── requirements/
│   ├── diagrams/
│   ├── database/
│   └── api/
├── scripts/
│   ├── setup.sh
│   ├── deploy.sh
│   ├── backup.sh
│   └── migrate.sh
├── .gitignore
├── docker-compose.yml
├── .env.example
└── README.md
```

### Giải thích từng thư mục

- **backend/:** Chứa mã nguồn của tất cả các dịch vụ vi mô backend (microservices), mỗi service là một ứng dụng Spring Boot độc lập.
  - **api-gateway/:** Điểm vào duy nhất cho tất cả yêu cầu từ frontend, định tuyến và cân bằng tải đến các dịch vụ backend phù hợp.
  - **auth-service/:** Quản lý xác thực (authentication), đăng nhập, đăng ký, mã thông báo JWT và quản lý tài khoản người dùng.
  - **organization-service/:** Quản lý tổ chức (organization) và thành viên thuộc tổ chức.
  - **project-service/:** Quản lý dự án (CRUD dự án, metadata, thành viên dự án).
  - **task-service/:** Quản lý công việc (task), trạng thái công việc và phân công task cho thành viên.
  - **collaboration-service/:** Quản lý bình luận, bình luận lồng nhau và hoạt động cộng tác thời gian thực.
  - **notification-service/:** Quản lý gửi và lưu trữ thông báo (email, in-app, push notification).
- **frontend/:** Chứa mã nguồn giao diện người dùng (UI) được xây dựng bằng React, TypeScript và Tailwind CSS.
- **infrastructure/:** Chứa cấu hình triển khai và môi trường chạy hệ thống.
  - **docker/:** File Dockerfile cho từng service, docker-compose.yml để orchestration các container.
  - **mysql/:** Cấu hình cơ sở dữ liệu MySQL (init scripts, my.cnf).
  - **redis/:** Cấu hình cache Redis (redis.conf).
  - **rabbitmq/:** Cấu hình message broker RabbitMQ (exchange, queue, kết nối).
- **docs/:** Tài liệu kỹ thuật và thiết kế hệ thống.
  - **requirements/:** Yêu cầu nghiệp vụ và đặc tả chức năng.
  - **diagrams/:** Sơ đồ kiến trúc, sơ đồ luồng, ERD…
  - **database/:** Thiết kế cơ sở dữ liệu, bản vẽ ERD, migration scripts.
  - **api/:** Tài liệu API (OpenAPI/Swagger, Postman collection…).
- **scripts/:** Các script hỗ trợ triển khai, khởi tạo, backup, di chuyển dữ liệu…
- **.gitignore:** Danh sách file/thư mục không được theo dõi bởi Git.
- **docker-compose.yml:** File orchestration chính để chạy toàn bộ hệ thống với Docker.
- **.env.example:** Mẫu file biến môi trường để cấu hình hệ thống.
- **README.md:** Tài liệu hướng dẫn sử dụng và giới thiệu dự án (file này).
