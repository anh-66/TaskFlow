# API Gateway — Route Table

Tài liệu mô hình bảng route của **API Gateway** (Spring Cloud Gateway, WebFlux) trong hệ thống TaskFlow.

## Nguyên tắc

- URL đích đọc từ biến môi trường, mặc định `localhost` (dev) hoặc tên service Docker Compose.
- Routes **cụ thể được đặt TRƯỚC** routes chung để khớp ưu tiên cao hơn (Spring Cloud Gateway xử lý theo thứ tự định nghĩa).
- `/internal/**` **KHÔNG có route**; request từ ngoài vào `/internal/**` bị chặn bởi `InternalRouteRejectionFilter` trả **403 FORBIDDEN**.
- Cổng các service: auth=8081, organization=8082, project=8083, task=8084.

## Bảng route

| # | Route ID | Path predicate | Method | URI đích (env var / default) | Mục đích |
|---|----------|----------------|--------|------------------------------|----------|
| 1 | `auth-service` | `/api/v1/auth/**, /api/v1/users/**` | All | `AUTH_SERVICE_URL` / `http://localhost:8081` | Auth, JWT, user management |
| 2 | `organization-projects` | `/api/v1/organizations/*/projects/**` | GET, POST | `PROJECT_SERVICE_URL` / `http://localhost:8083` | Projects của một organization (nested) |
| 3 | `organization-service` | `/api/v1/organizations/**, /api/v1/invitations/**` | All | `ORGANIZATION_SERVICE_URL` / `http://localhost:8082` | Organization & member management |
| 4 | `project-tasks-board` | `/api/v1/projects/*/tasks/**, /api/v1/projects/*/board` | All | `TASK_SERVICE_URL` / `http://localhost:8084` | Tasks & board của một project (nested) |
| 5 | `project-service` | `/api/v1/projects/**` | All | `PROJECT_SERVICE_URL` / `http://localhost:8083` | Project management |
| 6 | `task-service` | `/api/v1/tasks/**` | All | `TASK_SERVICE_URL` / `http://localhost:8084` | Task management |

## Lưu ý về thứ tự route

Route `#2` (`organization-projects`) phải đứng **trước** route `#3` (`organization-service`) để path `/api/v1/organizations/{id}/projects` khớp đúng destination `project-service` thay vì rơi vào `organization-service`.

Tương tự, route `#4` (`project-tasks-board`) phải đứng **trước** route `#5` (`project-service`) để path `/api/v1/projects/{id}/tasks` khớp đúng `task-service`.

## Biến môi trường

| Biến env | Mặc định (dev) | Mặc định (Docker Compose) | Dùng cho route |
|----------|---------------|--------------------------|----------------|
| `AUTH_SERVICE_URL` | `http://localhost:8081` | `http://auth-service:8081` | auth-service |
| `ORGANIZATION_SERVICE_URL` | `http://localhost:8082` | `http://organization-service:8082` | organization-service |
| `PROJECT_SERVICE_URL` | `http://localhost:8083` | `http://project-service:8083` | organization-projects, project-service |
| `TASK_SERVICE_URL` | `http://localhost:8084` | `http://task-service:8084` | project-tasks-board, task-service |

## Chặn /internal/**

Mọi request từ bên ngoài Gateway vào path bắt đầu bằng `/internal/` sẽ bị `InternalRouteRejectionFilter` chặn và trả **403 FORBIDDEN** ngay tại Gateway, không được forward đến bất kỳ service backend nào.