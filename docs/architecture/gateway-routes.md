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
| 1 | `support-service` | `/api/v1/reports/**, /api/v1/admin/reports/**, /api/v1/admin/stats/reports/**` | All | `SUPPORT_SERVICE_URL` / `http://localhost:8085` | Người dùng gửi và admin xử lý báo cáo |
| 2 | `auth-admin` | `/api/v1/admin/users/**, /api/v1/admin/audit-logs/**, /api/v1/admin/stats/users, /api/v1/admin/ping` | All | `AUTH_SERVICE_URL` / `http://localhost:8081` | Quản trị người dùng nền tảng |
| 3 | `auth-service` | `/api/v1/auth/**, /api/v1/users/**` | All | `AUTH_SERVICE_URL` / `http://localhost:8081` | Auth, JWT, user management |
| 4 | `organization-projects` | `/api/v1/organizations/*/projects/**` | GET, POST | `PROJECT_SERVICE_URL` / `http://localhost:8083` | Projects của một organization (nested) |
| 5 | `organization-dashboard` | `/api/v1/organizations/*/dashboard` | All | `TASK_SERVICE_URL` / `http://localhost:8084` | Dashboard organization |
| 6 | `organization-service` | `/api/v1/organizations/**, /api/v1/invitations/**` | All | `ORGANIZATION_SERVICE_URL` / `http://localhost:8082` | Organization & member management |
| 7 | `notification-service` | `/api/v1/notifications/**` | All | `NOTIFICATION_SERVICE_URL` / `http://localhost:8086` | Notifications |
| 8 | `collaboration-service` | `/api/v1/conversations/**, /api/v1/tasks/*/comments/**, /api/v1/tasks/*/attachments/**, /api/v1/tasks/*/activities/**, /api/v1/comments/**, /api/v1/attachments/**` | All | `COLLABORATION_SERVICE_URL` / `http://localhost:8085` | Collaboration resources |
| 9 | `project-tasks-board` | `/api/v1/projects/*/tasks/**, /api/v1/projects/*/board, /api/v1/projects/*/history` | All | `TASK_SERVICE_URL` / `http://localhost:8084` | Tasks & board của một project |
| 10 | `project-dashboard` | `/api/v1/projects/*/dashboard` | All | `TASK_SERVICE_URL` / `http://localhost:8084` | Dashboard project |
| 11 | `project-service` | `/api/v1/projects/**` | All | `PROJECT_SERVICE_URL` / `http://localhost:8083` | Project management |
| 12 | `task-service` | `/api/v1/tasks/**, /api/v1/me/dashboard` | All | `TASK_SERVICE_URL` / `http://localhost:8084` | Task management |

## Lưu ý về thứ tự route

Route `#4` (`organization-projects`) phải đứng **trước** route `#6` (`organization-service`) để path `/api/v1/organizations/{id}/projects` khớp đúng destination `project-service` thay vì rơi vào `organization-service`.
Route `#1` `support-service` được đặt đầu tiên để đưa report API đến Support Service; các admin endpoint kiểm tra quyền tại chính service này.
Route `#2` `auth-admin` được đặt trước route auth tổng quát và chỉ forward các API `/api/v1/admin/**` của Auth Service.

Tương tự, route `#9` (`project-tasks-board`) phải đứng **trước** route `#11` (`project-service`) để path `/api/v1/projects/{id}/tasks` khớp đúng `task-service`.

## Biến môi trường

| Biến env | Mặc định (dev) | Mặc định (Docker Compose) | Dùng cho route |
|----------|---------------|--------------------------|----------------|
| `AUTH_SERVICE_URL` | `http://localhost:8081` | `http://auth-service:8081` | auth-service |
| `SUPPORT_SERVICE_URL` | `http://localhost:8085` | `http://support-service:8085` | reports, admin reports, report stats |
| `ORGANIZATION_SERVICE_URL` | `http://localhost:8082` | `http://organization-service:8082` | organization-service |
| `PROJECT_SERVICE_URL` | `http://localhost:8083` | `http://project-service:8083` | organization-projects, project-service |
| `TASK_SERVICE_URL` | `http://localhost:8084` | `http://task-service:8084` | project-tasks-board, task-service |
| `NOTIFICATION_SERVICE_URL` | `http://localhost:8086` | `http://notification-service:8086` | notification-service |
| `COLLABORATION_SERVICE_URL` | `http://localhost:8085` | `http://collaboration-service:8085` | collaboration-service |

## Chặn /internal/**

Mọi request từ bên ngoài Gateway vào path bắt đầu bằng `/internal/` sẽ bị `InternalRouteRejectionFilter` chặn và trả **403 FORBIDDEN** ngay tại Gateway, không được forward đến bất kỳ service backend nào.