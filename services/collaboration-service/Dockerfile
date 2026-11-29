FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /build

COPY pom.xml .
COPY services/taskflow-common/pom.xml ./services/taskflow-common/pom.xml
COPY services/auth-service/pom.xml ./services/auth-service/pom.xml
COPY services/organization-service/pom.xml ./services/organization-service/pom.xml
COPY services/project-service/pom.xml ./services/project-service/pom.xml
COPY services/task-service/pom.xml ./services/task-service/pom.xml
COPY services/api-gateway/pom.xml ./services/api-gateway/pom.xml
COPY services/collaboration-service/pom.xml ./services/collaboration-service/pom.xml
COPY services/notification-service/pom.xml ./services/notification-service/pom.xml

COPY services/taskflow-common/src ./services/taskflow-common/src
COPY services/collaboration-service/src ./services/collaboration-service/src

RUN mvn -pl services/collaboration-service -am -Dmaven.test.skip=true -Djava.version=21 install \
    && mvn -pl services/collaboration-service -Dmaven.test.skip=true -Djava.version=21 package spring-boot:repackage

FROM eclipse-temurin:21-jre

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

RUN groupadd -f spring 2>/dev/null || true \
    && useradd -g spring -m spring 2>/dev/null || true

WORKDIR /app
COPY --from=build /build/services/collaboration-service/target/collaboration-service-1.0.0.jar /app/app.jar
RUN chown spring:spring /app/app.jar

USER spring
EXPOSE 8085

HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
    CMD curl -fsS http://localhost:8085/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
