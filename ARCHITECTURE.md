# TASKFLOW – SYSTEM ARCHITECTURE

**Document:** System Architecture  
**Project:** TaskFlow – Project Management Platform  
**Architecture Style:** Microservices Architecture  
**Version:** 1.0  
**Status:** Initial Architecture Design

---

# 1. Project Overview

## 1.1. Introduction

TaskFlow is a SaaS-based Project Management Platform designed to help organizations manage projects, tasks, team members, collaboration activities, and notifications.

The platform allows multiple organizations to use the same system while maintaining strict data isolation between organizations.

TaskFlow follows a Microservices Architecture, where the system is divided into independent services. Each service owns its business logic and data.

## 1.2. Main Objectives

- Provide project and task management capabilities.
- Support multiple organizations on a shared platform.
- Manage users, organizations, projects, and memberships.
- Support task assignment, status tracking, and Kanban workflows.
- Enable collaboration through comments and activity tracking.
- Provide real-time or asynchronous notifications.
- Ensure security, scalability, maintainability, and service independence.

## 1.3. Target Users

| Role | Description |
|---|---|
| SYSTEM_ADMIN | Manages the overall platform. |
| ORGANIZATION_OWNER | Manages an organization and its members. |
| PROJECT_MANAGER | Creates and manages projects and project tasks. |
| MEMBER | Participates in projects and performs assigned tasks. |

A user may belong to multiple organizations and may have different roles in each organization.

---

# 2. Architecture Overview

## 2.1. Architectural Style

TaskFlow uses Microservices Architecture.

The system is divided into independent services based on business capabilities.

Each Microservice:

- Has its own business responsibilities.
- Owns its own database.
- Exposes APIs for other services or clients.
- Can be developed and tested independently.
- Can be deployed independently.
- Communicates with other services through well-defined interfaces.

The system must not depend on direct database access between Microservices.

## 2.2. High-Level Architecture

The overall architecture follows this structure:

```text
                         CLIENT LAYER
                              |
                              |
                    +-------------------+
                    |     FRONTEND      |
                    | React + TypeScript|
                    +-------------------+
                              |
                              | HTTP / HTTPS
                              |
                    +-------------------+
                    |    API GATEWAY    |
                    | Spring Cloud      |
                    | Gateway            |
                    +-------------------+
                              |
             +----------------+----------------+
             |                |                |
             v                v                v
       +-----------+    +-------------+   +-------------+
       |   AUTH    |    | ORGANIZATION|   |   PROJECT   |
       |  SERVICE  |    |   SERVICE   |   |   SERVICE   |
       +-----------+    +-------------+   +-------------+
             |                |                |
             v                v                v
         auth_db       organization_db     project_db


             +----------------+----------------+
             |                |                |
             v                v                v
       +-----------+    +-------------+   +-------------+
       |   TASK    |    |COLLABORATION|   |NOTIFICATION |
       |  SERVICE  |    |   SERVICE   |   |   SERVICE   |
       +-----------+    +-------------+   +-------------+
             |                |                |
             v                v                v
          task_db       collaboration_db  notification_db


                 ASYNCHRONOUS COMMUNICATION
                              |
                              v
                       +-------------+
                       |  RABBITMQ   |
                       +-------------+

                 SHARED INFRASTRUCTURE
                              |
               +--------------+--------------+
               |              |              |
               v              v              v
            MySQL           Redis          Docker
```

**Important:** The diagram represents logical responsibilities, not a requirement that all services must call each other directly. Communication must follow the defined API contracts and event contracts.

## 2.3. Main Architectural Components

| Component | Responsibility |
|---|---|
| Frontend | User interface and interaction. |
| API Gateway | Single entry point for client requests. |
| Microservices | Implement independent business capabilities. |
| MySQL | Persistent storage for individual services. |
| RabbitMQ | Asynchronous messaging between services. |
| Redis | Caching and other temporary data when needed. |
| Docker | Containerization and deployment. |

---

# 3. Microservices Design

TaskFlow initially consists of seven backend components.

## 3.1. API Gateway

**Service name:** `api-gateway`

**Technology:** Spring Cloud Gateway

### Responsibilities

- Receive requests from the frontend.
- Route requests to the appropriate Microservice.
- Apply common request filters.
- Handle CORS configuration.
- Apply rate limiting when required.
- Forward authentication information.
- Provide a unified entry point to the backend.

### Example Routes

| Path | Destination |
|---|---|
| `/api/v1/auth/**` | Auth Service |
| `/api/v1/organizations/**` | Organization Service |
| `/api/v1/projects/**` | Project Service |
| `/api/v1/tasks/**` | Task Service |
| `/api/v1/collaboration/**` | Collaboration Service |
| `/api/v1/notifications/**` | Notification Service |

### Important Rules

- The Gateway does not contain core business logic.
- The Gateway must not directly access service databases.
- Each service must independently validate authorization for its protected business resources.
- Authentication and authorization must not rely exclusively on the Gateway.

---

## 3.2. Auth Service

**Service name:** `auth-service`

**Database:** `auth_db`

**Technology:** Spring Boot, Spring Security, Spring Data JPA, MySQL.

### Responsibilities

- User registration.
- User login.
- Password hashing and verification.
- JWT generation and validation.
- Refresh token management.
- User account management.
- Account status management.
- Authentication-related operations.

### Main Entities

| Entity | Description |
|---|---|
| User | Stores user account information. |
| RefreshToken | Stores refresh token information or its secure representation. |

### Important Rules

- Passwords must be hashed using a secure password hashing algorithm.
- Passwords must never be stored in plain text.
- JWT signing secrets or private keys must be stored securely.
- Access tokens should have a limited lifetime.
- Refresh tokens must support revocation.
- Auth Service owns user authentication data.

Auth Service is responsible for identifying users. Organization-specific roles and memberships are managed by Organization Service.

---

## 3.3. Organization Service

**Service name:** `organization-service`

**Database:** `organization_db`

### Responsibilities

- Create and update organizations.
- Manage organization information.
- Invite members.
- Add or remove members.
- Manage organization memberships.
- Assign organization-level roles.
- Manage organization membership status.

### Main Entities

| Entity | Description |
|---|---|
| Organization | Stores organization information. |
| OrganizationMember | Represents the relationship between users and organizations. |
| Invitation | Stores organization invitations. |

### Important Rules

- One user can belong to multiple organizations.
- One organization can have multiple members.
- A user may have different roles in different organizations.
- Organization membership and role assignments are owned by Organization Service.
- User identity is referenced by `userId` from Auth Service.

Example:

```text
User A
  |
  +---- Organization A
  |       Role: OWNER
  |
  +---- Organization B
          Role: MEMBER
```

Organization Service must not directly query the Auth Service database.

---

## 3.4. Project Service

**Service name:** `project-service`

**Database:** `project_db`

### Responsibilities

- Create projects.
- Update project information.
- Delete or archive projects.
- Retrieve project details.
- Manage project settings.
- Manage project-level configuration.
- Track project ownership and organization association.

### Main Entities

| Entity | Description |
|---|---|
| Project | Stores project information. |
| ProjectMember | Represents project membership when project-level membership is enabled. |

### Important Rules

- Every project belongs to an organization.
- A project must have a valid organization reference.
- Project Service owns project data.
- Organization membership must be verified before users access organization projects.
- Project-level permissions must be enforced where applicable.

The `organizationId` and `userId` fields are references to identities owned by other services, not cross-database foreign keys.

---

## 3.5. Task Service

**Service name:** `task-service`

**Database:** `task_db`

### Responsibilities

- Create tasks.
- Update task information.
- Delete tasks.
- Assign tasks to members.
- Change task status.
- Set task priority.
- Set due dates.
- Manage task descriptions.
- Track task progress.
- Support Kanban workflow.

### Main Entities

| Entity | Description |
|---|---|
| Task | Stores task information. |
| TaskStatus | Represents available task statuses or workflow configuration. |
| TaskAssignee | Represents task assignment when multiple assignees are supported. |

### Suggested Task Attributes

```text
Task
- id
- projectId
- title
- description
- status
- priority
- createdBy
- dueDate
- createdAt
- updatedAt
```

### Important Rules

- Every task belongs to a project.
- Task Service owns task data.
- `projectId` references a project owned by Project Service.
- User identifiers are references to users owned by Auth Service.
- Task assignment must verify that the assignee is allowed to participate in the relevant project.
- Task status transitions must follow the project's configured workflow.

---

## 3.6. Collaboration Service

**Service name:** `collaboration-service`

**Database:** `collaboration_db`

### Responsibilities

- Manage task comments.
- Manage discussion activities.
- Store project activity history.
- Track user actions.
- Provide collaboration-related information.

### Main Entities

| Entity | Description |
|---|---|
| Comment | Stores comments associated with tasks or projects. |
| Activity | Stores activity history. |

### Important Rules

- Collaboration Service owns comments and activity records.
- Comments reference `taskId`, `projectId`, and `userId`.
- It must verify that users have permission to access the referenced resource.
- It must not directly access Task Service or Project Service databases.

---

## 3.7. Notification Service

**Service name:** `notification-service`

**Database:** `notification_db`

### Responsibilities

- Receive notification events.
- Create notifications.
- Store notification history.
- Retrieve user notifications.
- Mark notifications as read.
- Support notification preferences in a later phase.
- Deliver notifications through supported channels.

### Main Entities

| Entity | Description |
|---|---|
| Notification | Stores notification information. |
| NotificationPreference | Stores notification preferences when implemented. |

### Examples of Notifications

- A user is assigned to a task.
- A task status changes.
- A new comment is added.
- A user is invited to an organization.
- A project is created.

Notification Service primarily consumes events from RabbitMQ instead of requiring other services to call it synchronously for every notification.

---

# 4. Database Architecture

## 4.1. Database per Service

TaskFlow follows the Database per Service pattern.

Each Microservice owns its own database.

| Service | Database |
|---|---|
| Auth Service | `auth_db` |
| Organization Service | `organization_db` |
| Project Service | `project_db` |
| Task Service | `task_db` |
| Collaboration Service | `collaboration_db` |
| Notification Service | `notification_db` |

API Gateway does not require a business database in the initial architecture.

## 4.2. Data Ownership

Each service is the only service allowed to directly read and write its own database.

Example:

```text
Auth Service
    |
    +---- auth_db

Organization Service
    |
    +---- organization_db

Project Service
    |
    +---- project_db

Task Service
    |
    +---- task_db
```

Other services must retrieve information through APIs or asynchronous events.

## 4.3. Cross-Service Relationships

Microservices must not create database foreign keys referencing tables in other services.

For example:

```text
Task Service:
    taskId
    projectId
    assignedUserId

Project Service:
    projectId
    organizationId
```

`projectId` and `assignedUserId` are logical references.

When necessary, a service can validate these references by calling the service that owns the corresponding data or by using locally maintained information received through events.

## 4.4. Database Migration

Use Flyway for database schema versioning.

Each service must manage its own migration scripts.

Example:

```text
auth-service/
    src/
        main/
            resources/
                db/
                    migration/
                        V1__create_users_table.sql
                        V2__create_refresh_tokens_table.sql
```

Other services follow the same approach with their own migration directories.

---

# 5. Communication Architecture

TaskFlow uses two main communication mechanisms.

## 5.1. Synchronous Communication

**Protocol:** HTTP/HTTPS  
**Style:** REST API

Used when a service needs an immediate response.

Examples:

- Frontend requests project details.
- Task Service validates project information through Project Service.
- Project Service verifies organization membership through Organization Service.
- Frontend retrieves notifications.

Possible technologies:

- Spring Web.
- Spring Cloud Gateway.
- OpenFeign or WebClient.

### Example

```text
Frontend
    |
    v
API Gateway
    |
    v
Task Service
    |
    | HTTP Request
    v
Project Service
    |
    v
Response
    |
    v
Task Service
```

## 5.2. Asynchronous Communication

**Message Broker:** RabbitMQ

Used when a service needs to publish an event without waiting for every consumer to finish processing it.

Examples:

- A task is created.
- A user is assigned to a task.
- A comment is added.
- An organization invitation is created.

### Example Event Flow

```text
Task Service
    |
    | Publish: TaskAssigned
    v
RabbitMQ
    |
    v
Notification Service
    |
    v
Create Notification
    |
    v
notification_db
```

### Initial Event List

| Event | Producer | Consumer |
|---|---|---|
| UserRegistered | Auth Service | Notification Service (if required) |
| OrganizationCreated | Organization Service | Notification Service (if required) |
| MemberInvited | Organization Service | Notification Service |
| ProjectCreated | Project Service | Notification Service (if required) |
| TaskCreated | Task Service | Notification Service (if required) |
| TaskAssigned | Task Service | Notification Service |
| TaskStatusChanged | Task Service | Notification Service, Collaboration Service (if required) |
| CommentCreated | Collaboration Service | Notification Service (if required) |

Event names and payload schemas must be documented and versioned.

### Messaging Rules

- Consumers must be idempotent.
- Messages must have unique event identifiers.
- Failed messages must be handled appropriately.
- Configure retry and Dead Letter Queue (DLQ) where needed.
- Avoid publishing events before the corresponding database transaction is committed.
- Consider the Transactional Outbox pattern when reliable event publishing is required.

---

# 6. Authentication and Authorization

## 6.1. Authentication

TaskFlow uses JWT-based authentication.

Basic authentication flow:

```text
1. User submits login credentials.
2. Frontend sends credentials to API Gateway.
3. API Gateway routes the request to Auth Service.
4. Auth Service validates credentials.
5. Auth Service generates an access token and refresh token.
6. Frontend receives the authentication response.
7. Frontend sends the access token with subsequent requests.
8. Protected services validate the token.
```

Example request header:

```http
Authorization: Bearer <access_token>
```

## 6.2. Authorization

TaskFlow uses Role-Based Access Control (RBAC), combined with resource-level authorization.

Initial roles:

| Role | Scope |
|---|---|
| SYSTEM_ADMIN | Platform-wide administration. |
| ORGANIZATION_OWNER | Organization administration. |
| PROJECT_MANAGER | Project management. |
| MEMBER | Project participation and assigned work. |

Roles must be evaluated within the appropriate organization or project context.

A role in one organization must not automatically grant permissions in another organization.

## 6.3. Security Rules

- Use Spring Security for protected endpoints.
- Validate JWT signatures, expiration, and required claims.
- Verify organization membership before accessing organization resources.
- Verify project access before accessing project resources.
- Prevent IDOR (Insecure Direct Object Reference).
- Do not trust identifiers supplied by the frontend without authorization checks.
- Never expose passwords, token secrets, or sensitive internal information.
- Use HTTPS in production.

**Important:** API Gateway provides centralized routing and may perform preliminary token validation, but each service must enforce authorization for its own business resources.

---

# 7. Multi-Tenancy Architecture

## 7.1. Multi-Tenancy Model

TaskFlow uses a shared application and shared infrastructure model with logical data isolation between organizations.

The initial implementation uses a shared database instance with separate databases per Microservice.

Within each service database, organization-related business records must carry the appropriate organization context.

## 7.2. Tenant Identification

The organization context is determined from the authenticated user's authorized organization membership.

Example:

```text
Authenticated User
        |
        v
Select Organization
        |
        v
Validate Membership
        |
        v
Establish Organization Context
        |
        v
Access Organization Resources
```

The backend must not blindly trust `organizationId` supplied by the client.

## 7.3. Data Isolation Rules

- Every organization-owned resource must be associated with an organization.
- Queries must enforce organization-level boundaries.
- Users must not access another organization's resources without authorization.
- Resource identifiers must be validated together with the user's access permissions.
- Cross-organization access must be denied by default.

---

# 8. API Design Principles

TaskFlow exposes RESTful APIs.

## 8.1. API Versioning

All public API routes initially use:

```text
/api/v1/
```

## 8.2. Resource Naming

Use plural nouns for resource collections.

Examples:

```http
GET    /api/v1/projects
POST   /api/v1/projects
GET    /api/v1/projects/{projectId}
PUT    /api/v1/projects/{projectId}
DELETE /api/v1/projects/{projectId}

GET    /api/v1/tasks
POST   /api/v1/tasks
GET    /api/v1/tasks/{taskId}
PATCH  /api/v1/tasks/{taskId}
```

## 8.3. HTTP Status Codes

| Status Code | Meaning |
|---|---|
| 200 OK | Request completed successfully. |
| 201 Created | Resource created successfully. |
| 204 No Content | Request succeeded without response content. |
| 400 Bad Request | Invalid request. |
| 401 Unauthorized | Authentication is required or invalid. |
| 403 Forbidden | User does not have permission. |
| 404 Not Found | Resource does not exist or is not accessible. |
| 409 Conflict | Resource state conflict. |
| 422 Unprocessable Content | Request content cannot be processed. |
| 500 Internal Server Error | Unexpected server error. |

## 8.4. API Documentation

Use OpenAPI/Swagger for documenting service APIs.

Each Microservice should maintain its own API specification.

---

# 9. Frontend Architecture

**Technology:** React + TypeScript + Tailwind CSS.

## 9.1. Responsibilities

- Render user interfaces.
- Manage user interactions.
- Communicate with backend APIs.
- Manage authentication state.
- Display projects and tasks.
- Display Kanban boards.
- Display comments and notifications.
- Handle loading, validation, and error states.

## 9.2. Suggested Frontend Structure

```text
frontend/
    src/
        assets/
        components/
        layouts/
        pages/
        features/
            auth/
            organizations/
            projects/
            tasks/
            collaboration/
            notifications/
        services/
        hooks/
        contexts/
        types/
        utils/
        routes/
```

The frontend communicates with backend services through API Gateway instead of calling internal Microservice URLs directly.

---

# 10. Infrastructure and Deployment

## 10.1. Containerization

TaskFlow uses Docker to package backend services and supporting infrastructure.

Each Microservice should have its own Dockerfile when containerization is introduced.

Docker Compose can be used to run the local development environment.

## 10.2. Infrastructure Components

| Component | Purpose |
|---|---|
| Docker | Container runtime and packaging. |
| Docker Compose | Local multi-container environment. |
| MySQL | Persistent relational storage. |
| RabbitMQ | Asynchronous messaging. |
| Redis | Caching and temporary data. |

## 10.3. Deployment Structure

Initial deployment can use a single machine running Docker Compose.

```text
                 Docker Host
                     |
          +----------+----------+
          |                     |
          v                     v
      Frontend              API Gateway
                                |
          +---------------------+--------------------+
          |          |          |         |           |
          v          v          v         v           v
         Auth    Organization Project   Task   Collaboration
                                                     |
                                                     v
                                               Notification

          +---------------------+--------------------+
                                |
                    +-----------+-----------+
                    |           |           |
                    v           v           v
                  MySQL      RabbitMQ      Redis
```

The deployment model can evolve as the project grows.

---

# 11. Observability and Error Handling

## 11.1. Logging

Each service must maintain structured application logs.

Logs should include useful context such as:

- Timestamp.
- Service name.
- Log level.
- Request or correlation ID.
- Error details.

Never log passwords, access tokens, refresh tokens, or sensitive user data.

## 11.2. Distributed Tracing

Distributed tracing can be introduced using OpenTelemetry.

It helps track a request across multiple services.

## 11.3. Error Handling

- Use a consistent API error response format.
- Handle validation errors explicitly.
- Handle service communication failures.
- Configure connection and response timeouts.
- Use retry only for appropriate operations.
- Use circuit breakers where needed.
- Avoid unlimited retries and retry storms.

---

# 12. Reliability and Data Consistency

Microservices do not share a single ACID transaction across their independent databases.

TaskFlow therefore uses eventual consistency for workflows involving multiple services.

## 12.1. Reliability Principles

- Each service owns its own transactions.
- Use asynchronous events for independent follow-up operations.
- Use idempotent event consumers.
- Use the Transactional Outbox pattern when necessary.
- Use Saga for business workflows that require coordinated actions across multiple services.

## 12.2. Example

When a task is assigned:

```text
1. Task Service validates the assignment.
2. Task Service saves the task assignment.
3. Task Service publishes TaskAssigned.
4. RabbitMQ delivers the event.
5. Notification Service consumes the event.
6. Notification Service stores a notification.
```

If Notification Service is temporarily unavailable, the task assignment should remain successful, while notification delivery is retried according to the messaging policy.

---

# 13. Technology Stack

| Layer | Technology |
|---|---|
| Programming Language | Java 25 (LTS) |
| Backend Framework | Spring Boot 3.x |
| API Gateway | Spring Cloud Gateway |
| Security | Spring Security |
| Authentication | JWT |
| ORM | Spring Data JPA / Hibernate |
| Database | MySQL 8 |
| Database Migration | Flyway |
| Synchronous Communication | REST / HTTP |
| Service Communication | OpenFeign or WebClient |
| Asynchronous Messaging | RabbitMQ |
| Cache | Redis |
| Frontend | React |
| Frontend Language | TypeScript |
| UI Styling | Tailwind CSS |
| Containerization | Docker |
| Local Orchestration | Docker Compose |
| Unit Testing | JUnit 5 / Mockito |
| Integration Testing | Testcontainers |
| API Documentation | OpenAPI / Swagger |
| Observability | OpenTelemetry (planned) |
| Version Control | Git / GitHub |

Technology versions and compatibility must be verified when each component is implemented.

---

# 14. Project Directory Structure

The initial repository structure:

```text
taskflow/
│
├── backend/
│   ├── api-gateway/
│   ├── auth-service/
│   ├── organization-service/
│   ├── project-service/
│   ├── task-service/
│   ├── collaboration-service/
│   └── notification-service/
│
├── frontend/
│
├── infrastructure/
│   ├── docker/
│   ├── mysql/
│   ├── redis/
│   └── rabbitmq/
│
├── docs/
│   ├── requirements/
│   ├── diagrams/
│   ├── database/
│   └── api/
│
├── scripts/
│
├── .gitignore
├── README.md
└── ARCHITECTURE.md
```

Each backend service is an independent Spring Boot Maven project.

Each service should have its own:

- `pom.xml`
- `src/main/java`
- `src/main/resources`
- `src/test/java`
- `Dockerfile` (when containerization is implemented)

---

# 15. Development Principles

All development must follow these principles:

1. **Service Independence:** Each Microservice owns its business logic and data.
2. **Database per Service:** No direct cross-service database access.
3. **API First:** Define API contracts before implementing service integrations.
4. **Security First:** Authentication and authorization must be enforced at the appropriate service boundaries.
5. **Separation of Concerns:** Controllers, services, repositories, entities, and DTOs must have clear responsibilities.
6. **Code Maintainability:** Use clear naming conventions and consistent coding practices.
7. **Testability:** Business logic and service integrations must be testable.
8. **Documentation:** Keep API contracts, architecture decisions, and database designs documented.
9. **Incremental Development:** Build and verify services step by step.
10. **No Premature Complexity:** Introduce additional infrastructure only when the project requires it.

---

# 16. Implementation Roadmap

The project should be implemented incrementally.

| Phase | Main Activities |
|---|---|
| Phase 1 | Project setup and architecture foundation. |
| Phase 2 | Auth Service and API Gateway. |
| Phase 3 | Organization Service and multi-tenancy. |
| Phase 4 | Project Service. |
| Phase 5 | Task Service and Kanban workflow. |
| Phase 6 | RabbitMQ and asynchronous communication. |
| Phase 7 | Collaboration Service. |
| Phase 8 | Notification Service. |
| Phase 9 | Frontend integration. |
| Phase 10 | Testing, Docker deployment, and optimization. |

The implementation order may be adjusted when technical dependencies require it.

---

# 17. Architecture Constraints and Future Improvements

The following capabilities are not mandatory in the initial implementation and should be introduced when needed:

- Service Discovery with Eureka or Consul.
- Centralized configuration management.
- Distributed tracing and centralized log aggregation.
- Advanced rate limiting.
- WebSocket-based real-time notifications.
- Object storage with MinIO.
- Advanced caching strategies.
- Saga orchestration.
- Kubernetes deployment.
- CI/CD automation.

Do not introduce these components simply to increase the number of technologies used.

Each addition must have a clear technical purpose.

---

# 18. Architecture Decision Summary

| Decision | Selected Approach |
|---|---|
| Architecture | Microservices |
| Application Model | SaaS |
| Tenant Isolation | Shared platform with logical isolation |
| Backend Language | Java 25 (LTS) |
| Backend Framework | Spring Boot 3.x |
| API Design | RESTful API |
| Entry Point | Spring Cloud Gateway |
| Authentication | JWT |
| Authorization | RBAC + resource-level checks |
| Database Strategy | Database per Service |
| Database Technology | MySQL |
| Synchronous Communication | REST / HTTP |
| Asynchronous Communication | RabbitMQ |
| Cache | Redis |
| Frontend | React + TypeScript |
| Deployment | Docker / Docker Compose |

---

**End of Document**

**TaskFlow – System Architecture v1.0** 