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
- Đăng nhập bằng Google: cần cấu hình `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` và `TASKFLOW_FRONTEND_URL` trong `.env`, và đăng ký redirect URI `http://localhost:8080/login/oauth2/code/google` trên Google Cloud Console cho môi trường phát triển.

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

### Tạo quản trị viên nền tảng đầu tiên

Quản trị viên đầu tiên được tạo tự động khi Auth Service khởi động lần đầu nếu cơ sở dữ liệu chưa có `SYSTEM_ADMIN`. Trước khi khởi động, thay các giá trị giả trong `.env` bằng `ADMIN_EMAIL`, `ADMIN_PASSWORD` mạnh và `ADMIN_DISPLAY_NAME` của bạn. Không dùng tài khoản/mật khẩu mẫu hoặc chia sẻ các giá trị này. Sau khi đăng nhập lần đầu, hãy đổi mật khẩu ngay trong hồ sơ tài khoản.

Nếu email cấu hình đã tồn tại dưới dạng tài khoản thường, hệ thống sẽ không tự nâng quyền; hãy dùng một email chưa đăng ký. Chi tiết về bootstrap và vận hành xem [hướng dẫn quản trị](docs/architecture/admin.md).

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

## Các chức năng

### 1. Tổng quan hệ thống

TaskFlow là nền tảng quản lý dự án giúp các tổ chức quản lý dự án, công việc (task), thành viên, bình luận, hoạt động cộng tác và thông báo trên một nền tảng dùng chung. Hệ thống đảm bảo phân tách dữ liệu nghiêm ngặt giữa các tổ chức.

#### Kiến trúc
- **Backend:** Microservices với Java 25 (LTS), Spring Boot 3.5, Spring Cloud Gateway, Spring Security, JWT
- **Frontend:** React, TypeScript, Tailwind CSS
- **Cơ sở dữ liệu:** MySQL (Database per Service)
- **Message broker:** RabbitMQ
- **Cache:** Redis
- **Containerization:** Docker, Docker Compose

#### Các dịch vụ vi mô
| Dịch vụ | Mô tả |
|---------|-------|
| API Gateway | Điểm vào duy nhất, định tuyến yêu cầu đến các dịch vụ backend |
| Auth Service | Xác thực, đăng nhập, đăng ký, JWT, quản lý tài khoản |
| Organization Service | Quản lý tổ chức và thành viên tổ chức |
| Project Service | Quản lý dự án (CRUD, thành viên dự án) |
| Task Service | Quản lý công việc, trạng thái, phân công, Kanban |
| Collaboration Service | Bình luận, tệp đính kèm, tin nhắn trực tiếp, hoạt động |
| Notification Service | Thông báo trong ứng dụng, đánh dấu đã đọc |

#### Vai trò người dùng (RBAC)
| Vai trò | Phạm vi |
|---------|---------|
| SYSTEM_ADMIN | Quản trị toàn hệ thống |
| ORGANIZATION_OWNER | Quản trị tổ chức |
| PROJECT_MANAGER | Quản lý dự án |
| MEMBER | Tham gia dự án, thực hiện công việc được phân công |
| VIEWER | Xem dự án (chỉ đọc) |


### 2. Xác thực và quản lý tài khoản (Auth Service)

#### 2.1 Đăng ký và đăng nhập
- **Gửi mã OTP đăng ký** (`POST /api/v1/auth/register/otp`) – gửi mã 6 chữ số về email (hiệu lực 5 phút, chờ 60 giây giữa các lần gửi lại)
- **Đăng ký tài khoản mới** (`POST /api/v1/auth/register`) – yêu cầu mã `otp` đã gửi về email
- **Gửi mã OTP quên mật khẩu** (`POST /api/v1/auth/forgot-password/otp`) – gửi mã 6 chữ số về email tài khoản
- **Đặt lại mật khẩu bằng OTP** (`POST /api/v1/auth/forgot-password/reset`) – xác thực OTP, cập nhật mật khẩu mới và thu hồi các refresh token đang hiệu lực
- **Đăng nhập** (`POST /api/v1/auth/login`) – nhận access token và refresh token
- **Làm mới access token** (`POST /api/v1/auth/refresh`)
- **Đăng xuất** (`POST /api/v1/auth/logout`)

#### 2.2 Hồ sơ người dùng
- **Xem hồ sơ cá nhân** (`GET /api/v1/users/me`)
- **Cập nhật tên hiển thị** (`PUT /api/v1/users/me`)
- **Gửi mã OTP đổi mật khẩu** (`POST /api/v1/users/me/password/otp`) – gửi mã 6 chữ số về email của tài khoản đang đăng nhập
- **Đổi mật khẩu** (`PUT /api/v1/users/me/password`) – yêu cầu mật khẩu hiện tại, mật khẩu mới và mã `otp`
- **Tải lên ảnh đại diện** (`POST /api/v1/users/me/avatar`, multipart)
- **Xóa ảnh đại diện** (`DELETE /api/v1/users/me/avatar`)
- **Tra cứu thông tin người dùng theo ID** (`POST /api/v1/users/lookup`) – chỉ trả về id và displayName


#### 2.3 Đăng nhập/đăng ký bằng Google

TaskFlow hỗ trợ xác thực qua Google OAuth 2.0 (mã ủy quyền). Người dùng có thể nhấn nút **"Tiếp tục với Google"** trên trang Đăng nhập hoặc Đăng ký để bắt đầu luồng đăng nhập.

- **Bắt đầu đăng nhập Google** (`GET /api/v1/auth/google`) – chuyển hướng trình duyệt đến trang cấp quyền của Google.
- **Tra đổi mã xác thực** (`POST /api/v1/auth/google/exchange`) – gửi mã tạm thời nhận được từ Google để đổi lấy access token và refresh token của TaskFlow.

Quy tắc xử lý tài khoản:
- Nếu email từ Google (đã xác thực) chưa tồn tại trong TaskFlow, hệ thống sẽ **tự động tạo tài khoản mới** và liên kết với Google.
- Nếu email đã tồn tại, hệ thống sẽ **liên kết đăng nhập Google** với tài khoản đó.
- Nếu email đã được liên kết với một tài khoản Google khác, đăng nhập sẽ bị từ chối.
- Tài khoản bị khóa hoặc không hoạt động không thể đăng nhập bằng Google.

Để sử dụng tính năng này, cần cấu hình các biến môi trường `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` và `TASKFLOW_FRONTEND_URL` trong file `.env` (xem mục cấu hình bên dưới), và đăng ký redirect URI `http://localhost:8080/login/oauth2/code/google` trên Google Cloud Console cho môi trường phát triển.

### 3. Quản lý tổ chức (Organization Service)

#### 3.1 Tổ chức
- **Tạo tổ chức mới** – người tạo tự động trở thành chủ sở hữu (OWNER) (`POST /api/v1/organizations`)
- **Xem danh sách tổ chức** của người dùng hiện tại (`GET /api/v1/organizations`)
- **Xem chi tiết tổ chức** (`GET /api/v1/organizations/{id}`)
- **Cập nhật thông tin tổ chức** – yêu cầu vai trò OWNER (`PATCH /api/v1/organizations/{id}`)

#### 3.2 Thành viên tổ chức
- **Xem danh sách thành viên** tổ chức (`GET /api/v1/organizations/{id}/members`)
- **Thay đổi vai trò thành viên** – yêu cầu OWNER, không thể giảm cấp OWNER cuối cùng (`PATCH /api/v1/organizations/{id}/members/{userId}`)
- **Loại thành viên khỏi tổ chức** (xóa mềm) – yêu cầu OWNER (`DELETE /api/v1/organizations/{id}/members/{userId}`)

#### 3.3 Lời mời tham gia tổ chức
- **Gửi lời mời** thành viên mới – chỉ OWNER có thể gửi (`POST /api/v1/organizations/{id}/invitations`)
- **Chấp nhận lời mời** (`POST /api/v1/invitations/{token}/accept`)
- **Từ chối lời mời** (`POST /api/v1/invitations/{token}/reject`)
- **Xem danh sách lời mời** – chỉ OWNER (`GET /api/v1/organizations/{id}/invitations`)
- **Thu hồi lời mời** – chỉ OWNER, chỉ thu hồi lời mời đang chờ (`DELETE /api/v1/organizations/{id}/invitations/{invitationId}`)


### 4. Quản lý dự án (Project Service)

#### 4.1 Dự án
- **Tạo dự án mới** trong tổ chức – yêu cầu OWNER của tổ chức (`POST /api/v1/organizations/{orgId}/projects`)
- **Xem danh sách dự án** của tổ chức với phân trang và lọc trạng thái (`GET /api/v1/organizations/{orgId}/projects`)
- **Xem chi tiết dự án** kèm vai trò của người dùng hiện tại (`GET /api/v1/projects/{id}`)
- **Cập nhật thông tin dự án** – yêu cầu PROJECT_MANAGER hoặc OWNER tổ chức (`PATCH /api/v1/projects/{id}`)
- **Lưu trữ dự án** (archive) – idempotent (`POST /api/v1/projects/{id}/archive`)
- **Xóa vĩnh viễn dự án** – chỉ OWNER tổ chức (`DELETE /api/v1/projects/{id}`)

#### 4.2 Thành viên dự án
- **Xem danh sách thành viên** dự án (`GET /api/v1/projects/{id}/members`)
- **Thêm thành viên** vào dự án – yêu cầu PROJECT_MANAGER hoặc OWNER (`POST /api/v1/projects/{id}/members`)
- **Thay đổi vai trò** thành viên dự án (`PATCH /api/v1/projects/{id}/members/{userId}`)
- **Loại thành viên** khỏi dự án (xóa mềm) (`DELETE /api/v1/projects/{id}/members/{userId}`)

#### 4.3 Thuộc tính dự án
- Tên dự án, mô tả, độ ưu nhập (Thấp, Trung bình, Cao, Khẩn cấp)
- Trạng thái (Đang hoạt động, Lưu trữ, Đã hủy)
- Ngày bắt đầu, ngày kết thúc
- Vai trò của người dùng trong dự án


### 5. Quản lý công việc (Task Service)

#### 5.1 Công việc (Task)
- **Tạo công việc mới** trong dự án (`POST /api/v1/tasks`)
- **Xem danh sách công việc** của dự án với phân trang, lọc theo trạng thái và người phụ trách (`GET /api/v1/projects/{projectId}/tasks`)
- **Xem chi tiết công việc** (`GET /api/v1/tasks/{id}`)
- **Cập nhật trạng thái công việc** (ví dụ: To Do → In Progress → Done) (`PATCH /api/v1/tasks/{id}/status`)
- **Di chuyển công việc** (Kanban drag and drop) (`PATCH /api/v1/tasks/{id}/move`)
- **Thay thế người phụ trách** công việc (MVP: tối đa 1 người) (`PUT /api/v1/tasks/{id}/assignees`)
- **Xóa công việc** (`DELETE /api/v1/tasks/{id}`)

#### 5.2 Kanban Board
- **Xem bảng Kanban** của dự án (`GET /api/v1/projects/{projectId}/board`)
- Hiển thị công việc theo cột trạng thái
- Hỗ trợ kéo thả công việc giữa các cột

#### 5.3 Lịch sử thay đổi trạng thái
- **Xem lịch sử thay đổi trạng thái** của công việc trong dự án (`GET /api/v1/projects/{projectId}/history`)


### 6. Cộng tác và tương tác (Collaboration Service)

#### 6.1 Bình luận công việc
- **Xem danh sách bình luận** của công việc (`GET /api/v1/tasks/{taskId}/comments`)
- **Tạo bình luận** mới (`POST /api/v1/tasks/{taskId}/comments`)
- **Cập nhật bình luận** (`PUT /api/v1/comments/{commentId}`)
- **Xóa bình luận** (`DELETE /api/v1/comments/{commentId}`)

#### 6.2 Tệp đính kèm
- **Xem danh sách tệp đính kèm** của công việc (`GET /api/v1/tasks/{taskId}/attachments`)
- **Tải lên tệp đính kèm** (multipart/form-data) (`POST /api/v1/tasks/{taskId}/attachments`)
- **Tải xuống tệp đính kèm** (`GET /api/v1/attachments/{attachmentId}/download`)
- **Xóa tệp đính kèm** (`DELETE /api/v1/attachments/{attachmentId}`)

#### 6.3 Hoạt động (Activity)
- **Xem lịch sử hoạt động** của công việc (`GET /api/v1/tasks/{taskId}/activities`)

#### 6.4 Tin nhắn trực tiếp (Direct Message)
- **Tạo hoặc lấy cuộc trò chuyện trực tiếp** với người dùng khác (`POST /api/v1/conversations/direct/{otherUserId}`)
- **Xem danh sách tin nhắn** trong cuộc trò chuyện (`GET /api/v1/conversations/{conversationId}/messages`)
- **Gửi tin nhắn** (`POST /api/v1/conversations/{conversationId}/messages`)


### 7. Thông báo (Notification Service)

#### 7.1 Quản lý thông báo
- **Xem danh sách thông báo** của người dùng (`GET /api/v1/notifications`)
- **Đánh dấu thông báo là đã đọc** (`PATCH /api/v1/notifications/{id}/read`)

#### 7.2 Loại thông báo
- Được phân công vào một công việc
- Trạng thái công việc thay đổi
- Có bình luận mới trên công việc
- Được mời tham gia tổ chức
- Dự án mới được tạo

### 8. Giao diện người dùng (Frontend)

#### 8.1 Trang xác thực
- **Trang đăng nhập** – nhập email và mật khẩu; hỗ trợ nút **"Tiếp tục với Google"** để đăng nhập/đăng ký qua Google OAuth 2.0
- **Trang đăng ký** – tạo tài khoản mới; hỗ trợ nút **"Tiếp tục với Google"**
- **Trang xử lý callback OAuth** (`/oauth/callback`) – nhận mã xác thực từ Google, trao đổi lấy token và khôi phục phiên làm việc

#### 8.2 Quản lý tổ chức
- **Trang danh sách tổ chức** – xem các tổ chức đã tham gia, tạo tổ chức mới
- **Trang chi tiết tổ chức** – xem thông tin tổ chức và danh sách dự án; xóa tổ chức (chỉ Chủ tổ chức, yêu cầu xác nhận bằng mật khẩu tài khoản)
  - > **Lưu ý:** Trong trang chi tiết tổ chức, danh sách dự án **chỉ hiển thị đúng các dự án thuộc tổ chức mà người dùng hiện tại tham gia** (không hiển thị toàn bộ dự án của tổ chức). Nhấn vào tên dự án để chuyển thẳng vào dự án đó.
- **Trang thành viên tổ chức** – quản lý thành viên, vai trò, lời mời
- **Trang xử lý lời mời** – chấp nhận hoặc từ chối lời mời tham gia tổ chức

#### 8.3 Quản lý dự án
- **Trang danh sách dự án** – tạo, chỉnh sửa, lưu trữ, xóa dự án; lọc theo trạng thái; phân trang
- **Trang chi tiết dự án** với các tab:
  - **Board** – bảng Kanban quản lý công việc
  - **Thành viên** – quản lý thành viên dự án
  - **Thông tin** – chi tiết dự án (tên, mô tả, trạng thái, ưu tiên, ngày tháng, người tạo)
  - **Lịch sử** – lịch sử thay đổi trạng thái công việc

#### 8.4 Hồ sơ cá nhân
- **Trang hồ sơ** – xem và cập nhật tên hiển thị, email (chỉ đọc)
- **Quản lý ảnh đại diện** – tải lên, xem trước, xóa ảnh (hỗ trợ JPEG, PNG, GIF, WebP, tối đa 2 MB)
- **Đặt lại mật khẩu** – nhập mật khẩu hiện tại và mật khẩu mới

#### 8.5 Tin nhắn trực tiếp
- Mở cửa sổ chat trực tiếp với thành viên khác trong cùng tổ chức
- Gửi và nhận tin nhắn thời gian thực

#### 8.6 Trang chủ và thống kê
- **Trang chủ** – hiển thị tổng quan các thông số quan trọng khi người dùng đăng nhập vào hệ thống
- **Thống kê công việc** – tổng số công việc, công việc theo trạng thái (To Do, In Progress, Done…), công việc quá hạn, công việc sắp đến hạn
- **Thống kê dự án** – tổng số dự án, dự án đang hoạt động, dự án đã lưu trữ, dự án đã hủy
- **Thống kê thành viên** – số lượng thành viên trong tổ chức/dự án, phân bổ công việc theo người phụ trách
- **Biểu đồ và danh sách gần đây** – các công việc đã tạo gần đây, hoạt động cộng tác mới nhất


### 9. Tính năng bảo mật và phân quyền

- **Xác thực JWT** – tất cả API yêu cầu Bearer token
- **Phân quyền theo vai trò (RBAC)** – SYSTEM_ADMIN, ORGANIZATION_OWNER, PROJECT_MANAGER, MEMBER, VIEWER
- **Kiểm soát truy cập tài nguyên (IDOR protection)** – xác thực quyền truy cập dự án, tổ chức, công việc trước khi thao tác
- **Phân tách dữ liệu tổ chức** – người dùng không thể truy cập tài nguyên của tổ chức khác nếu không phải thành viên
- **Mã hóa mật khẩu** – không lưu mật khẩu dạng plain text
- **Refresh token** – hỗ trợ làm mới phiên đăng nhập và thu hồi token

### 10. Quản trị hệ thống (Admin / SYSTEM_ADMIN)

Vai trò **SYSTEM_ADMIN** có quyền quản trị toàn nền tảng thông qua các API `/api/v1/admin/**`. Chức năng quản trị chỉ xem metadata tài khoản, không đọc nội dung tổ chức, dự án, công việc hoặc bình luận. Chỉ tài khoản SYSTEM_ADMIN có trạng thái `ACTIVE` mới được truy cập các API quản trị.

#### 10.1 Quản lý người dùng
- **Xem danh sách người dùng** với lọc và phân trang (`GET /api/v1/admin/users`) – lọc theo từ khóa, trạng thái, vai trò, khoảng thời gian tạo, sắp xếp
- **Xem chi tiết người dùng** (`GET /api/v1/admin/users/{id}`) – trạng thái, ngày khóa, lý do khóa, số lượng refresh token đang hiệu lực
- **Khóa tài khoản** (`POST /api/v1/admin/users/{id}/lock`) – chặn đăng nhập, thu hồi tất cả refresh token, cần lý do khóa
- **Mở khóa tài khoản** (`POST /api/v1/admin/users/{id}/unlock`)
- **Thống kê người dùng** (`GET /api/v1/admin/stats/users`) – tổng số, hoạt động, bị khóa, admin, người mới theo ngày/tuần/tháng

#### 10.2 Nhật ký hoạt động quản trị
- **Xem nhật ký hành động admin** (`GET /api/v1/admin/audit-logs`) – lọc theo admin thực hiện, hành động, loại đối tượng, khoảng thời gian, phân trang

#### 10.3 Quản lý báo cáo sự cố / phản hồi
- **Xem thống kê báo cáo** (`GET /api/v1/admin/stats/reports`) – tổng số, theo trạng thái, theo loại, thời gian giải quyết trung bình
- **Xem danh sách báo cáo** (`GET /api/v1/admin/reports`) – lọc theo trạng thái, loại, từ khóa, admin phụ trách, phân trang
- **Xem chi tiết báo cáo** (`GET /api/v1/admin/reports/{id}`) – mô tả, URL trang, tổ chức, dự án, ghi chú giải quyết, bình luận, sự kiện
- **Cập nhật báo cáo** (`PATCH /api/v1/admin/reports/{id}`) – thay đổi trạng thái, gán admin xử lý, ghi chú giải quyết
- **Thêm bình luận vào báo cáo** (`POST /api/v1/admin/reports/{id}/comments`) – bình luận nội bộ (chỉ admin thấy) hoặc công khai

#### 10.4 Giao diện quản trị (Frontend)
- **Trang tổng quan** (`/admin`) – thống kê người dùng và báo cáo
- **Trang quản lý người dùng** (`/admin/users`) – danh sách, khóa/mở khóa, xem chi tiết
- **Trang báo cáo sự cố** (`/admin/reports`) – danh sách, chi tiết, cập nhật trạng thái, thêm bình luận
- **Trang nhật ký hoạt động** (`/admin/audit-logs`) – xem lịch sử các hành động quản trị

Khởi tạo admin đầu tiên: xem mục **Tạo quản trị viên nền tảng đầu tiên** ở trên.

### 11. Cơ sở hạ tầng và triển khai

- **Docker Compose** – khởi chạy toàn bộ hệ thống (backend, frontend, MySQL, RabbitMQ, Redis)
- **Flyway** – quản lý phiên bản cơ sở dữ liệu (migration)
- **OpenAPI/Swagger** – tài liệu API cho từng dịch vụ
- **API Gateway** – định tuyến `/api/v1/auth/**`, `/api/v1/organizations/**`, `/api/v1/projects/**`, `/api/v1/tasks/**`, `/api/v1/collaboration/**`, `/api/v1/notifications/**`

### 12. Các tính năng có kế hoạch phát triển (triển khai sau)

Theo ARCHITECTURE.md, các tính năng sau chưa được triển khai trong giai đoạn đầu và có thể bổ sung sau:
- Service Discovery (Eureka/Consul)
- Quản lý cấu hình tập trung
- Distributed tracing và centralized logging
- WebSocket-based real-time notifications
- Object storage (MinIO) cho tệp đính kèm lớn
- Saga orchestration cho các workflow phức tạp
- Triển khai trên Kubernetes
- CI/CD automation

---

**Tác giả:** NguyenHoangAnh
**Phiên bản:** 1.0  
**Ngày cập nhật:** 22/12/2026
