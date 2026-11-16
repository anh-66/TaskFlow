# TaskFlow – Project Management Platform

## Project Description

TaskFlow is a multi-tenant SaaS project management platform that enables multiple organizations to manage projects, tasks, team collaboration, and notifications on a shared platform.

## Architecture

TaskFlow uses a microservices architecture. Each backend service is an independent application with a focused responsibility. The API Gateway provides the frontend's entry point and routes requests to the appropriate services.

## Technology Stack

- **Backend:** Java 25 (LTS), Spring Boot 3.5, Maven
- **Frontend:** React, TypeScript, Tailwind CSS
- **Database:** MySQL
- **Message broker:** RabbitMQ
- **Cache:** Redis
- **Containerization:** Docker

## Microservices

- **API Gateway:** Receives frontend requests and routes them to backend services.
- **Auth Service:** Handles authentication, sign-in, registration, JWT, and account management.
- **Organization Service:** Manages organizations and their members.
- **Project Service:** Manages projects.
- **Task Service:** Manages tasks, statuses, and assignments.
- **Collaboration Service:** Manages comments and collaborative activity.
- **Notification Service:** Manages notifications.

## Project Structure

```text
taskflow/
├── backend/
│   ├── api-gateway/
│   ├── auth-service/
│   ├── organization-service/
│   ├── project-service/
│   ├── task-service/
│   ├── collaboration-service/
│   └── notification-service/
├── frontend/
├── infrastructure/
│   ├── docker/
│   ├── mysql/
│   ├── redis/
│   └── rabbitmq/
├── docs/
│   ├── requirements/
│   ├── diagrams/
│   ├── database/
│   └── api/
├── scripts/
├── .gitignore
└── README.md
```
