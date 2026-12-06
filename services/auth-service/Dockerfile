# =====================================================================
# Stage 1: Build
# Context: gốc repo (chứa parent pom.xml và libs/taskflow-common)
# =====================================================================
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /build

# --- Maven reactor metadata: parent lists every module, so copy every module POM.
#    Maven needs all of them to exist even when building only one service.
COPY pom.xml .
COPY services/taskflow-common/pom.xml ./services/taskflow-common/pom.xml
COPY services/auth-service/pom.xml ./services/auth-service/pom.xml
COPY services/organization-service/pom.xml ./services/organization-service/pom.xml
COPY services/project-service/pom.xml ./services/project-service/pom.xml
COPY services/task-service/pom.xml ./services/task-service/pom.xml
COPY services/api-gateway/pom.xml ./services/api-gateway/pom.xml
COPY services/collaboration-service/pom.xml ./services/collaboration-service/pom.xml
COPY services/notification-service/pom.xml ./services/notification-service/pom.xml
COPY services/support-service/pom.xml ./services/support-service/pom.xml

# --- Copy source code (taskflow-common + auth-service)
COPY services/taskflow-common/src ./services/taskflow-common/src
COPY services/auth-service/src ./services/auth-service/src

# --- Build the reactor, then repackage the service as an executable Boot JAR.
RUN mvn -pl services/auth-service -am -Dmaven.test.skip=true -Djava.version=21 install \
    && mvn -pl services/auth-service -Dmaven.test.skip=true -Djava.version=21 package spring-boot:repackage

# =====================================================================
# Stage 2: Runtime
# =====================================================================
FROM eclipse-temurin:21-jre

# Cài curl (gọn nhẹ, phổ biến) để healthcheck gọi /actuator/health
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Tạo user không phải root để chạy ứng dụng
# (không cố định UID/GID để tránh conflits với base image; USER spring dùng tên)
RUN groupadd -f spring 2>/dev/null || true \
    && useradd -g spring -m spring 2>/dev/null || true

WORKDIR /app

# Copy fat jar từ stage build (tên jar: <artifactId>-<version>.jar)
COPY --from=build \
    /build/services/auth-service/target/auth-service-1.0.0.jar \
    /app/app.jar

# Đảm bảo user spring sở hữu file jar
RUN chown spring:spring /app/app.jar

USER spring

EXPOSE 8080

# Healthcheck gọi /actuator/health.
# Lưu ý: auth-service cần thêm spring-boot-starter-actuator vào pom.xml
#       để endpoint này hoạt động tại runtime.
HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
