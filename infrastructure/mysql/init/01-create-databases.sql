-- TaskFlow Database Initialization
-- Creates 6 databases and dedicated MySQL users per service (Database per Service principle)
-- This file is automatically executed by MySQL Docker on first startup.

-- 1. Create databases
CREATE DATABASE IF NOT EXISTS auth_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS organization_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS project_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS task_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS collaboration_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS support_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- 2. Create dedicated MySQL user for each service
-- Auth Service -> auth_db
CREATE USER IF NOT EXISTS 'auth_user'@'%' IDENTIFIED BY 'auth_pass_2026';
GRANT ALL PRIVILEGES ON auth_db.* TO 'auth_user'@'%';

-- Organization Service -> organization_db
CREATE USER IF NOT EXISTS 'organization_user'@'%' IDENTIFIED BY 'org_pass_2026';
GRANT ALL PRIVILEGES ON organization_db.* TO 'organization_user'@'%';

-- Project Service -> project_db
CREATE USER IF NOT EXISTS 'proj_user'@'%' IDENTIFIED BY 'proj_pass_2026';
GRANT ALL PRIVILEGES ON project_db.* TO 'proj_user'@'%';

-- Task Service -> task_db
CREATE USER IF NOT EXISTS 'task_user'@'%' IDENTIFIED BY 'task_pass_2026';
GRANT ALL PRIVILEGES ON task_db.* TO 'task_user'@'%';

-- Collaboration Service -> collaboration_db
CREATE USER IF NOT EXISTS 'collab_user'@'%' IDENTIFIED BY 'collab_pass_2026';
GRANT ALL PRIVILEGES ON collaboration_db.* TO 'collab_user'@'%';

-- Notification Service -> notification_db
CREATE USER IF NOT EXISTS 'notif_user'@'%' IDENTIFIED BY 'notif_pass_2026';
GRANT ALL PRIVILEGES ON notification_db.* TO 'notif_user'@'%';

-- Support Service -> support_db
CREATE USER IF NOT EXISTS 'support_user'@'%' IDENTIFIED BY 'support_pass_2026';
GRANT ALL PRIVILEGES ON support_db.* TO 'support_user'@'%';

-- 3. Apply privileges
FLUSH PRIVILEGES;
