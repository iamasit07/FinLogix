# ==============================================================================
# Stage 1: Multi-Module Maven Build & Package (JDK 17)
# ==============================================================================
FROM maven:3.9.9-eclipse-temurin-17-alpine AS builder

ARG SERVICE_MODULE=auth-policy-service

WORKDIR /build

# Copy root and module POMs first so Maven dependency resolution is cached
COPY backend/pom.xml ./backend/pom.xml
COPY backend/common/pom.xml ./backend/common/pom.xml
COPY backend/auth-policy-service/pom.xml ./backend/auth-policy-service/pom.xml
COPY backend/inventory-service/pom.xml ./backend/inventory-service/pom.xml
COPY backend/procurement-service/pom.xml ./backend/procurement-service/pom.xml
COPY backend/sales-service/pom.xml ./backend/sales-service/pom.xml
COPY backend/governance-service/pom.xml ./backend/governance-service/pom.xml
COPY backend/analytics-service/pom.xml ./backend/analytics-service/pom.xml

RUN mvn -f backend/pom.xml -pl ${SERVICE_MODULE} -am \
    package -Dmaven.test.skip=true -Dspring-boot.repackage.skip=true -B

# Copy shared module, target service source, and PostgreSQL bootstrap schema
COPY backend/common/src ./backend/common/src
COPY backend/${SERVICE_MODULE}/src ./backend/${SERVICE_MODULE}/src
COPY backend/sql/setup.sql ./backend/sql/setup.sql

RUN mvn -f backend/pom.xml -pl ${SERVICE_MODULE} -am clean package -DskipTests -B && \
    find "backend/${SERVICE_MODULE}/target" -maxdepth 1 -name "*.jar" \
      ! -name "original-*.jar" \
      ! -name "*-sources.jar" \
      ! -name "*-javadoc.jar" \
      -exec cp {} /build/app.jar \;

# ==============================================================================
# Stage 2: Minimal Runtime Image (JRE 17)
# ==============================================================================
FROM eclipse-temurin:17-jre-alpine

ARG SERVICE_PORT=8021

# Run as a non-root user for container security
RUN addgroup -S finlogix && adduser -S finlogix -G finlogix

WORKDIR /app

# Copy Spring Boot executable JAR and canonical PostgreSQL DDL
COPY --from=builder /build/app.jar /app/app.jar
COPY --from=builder /build/backend/sql/setup.sql /app/sql/setup.sql

RUN chown -R finlogix:finlogix /app
USER finlogix

ENV FINLOGIX_DB_URL="jdbc:postgresql://host.docker.internal:5432/finlogix_db" \
    FINLOGIX_DB_USER="finlogix" \
    FINLOGIX_DB_PASSWORD="" \
    FINLOGIX_JWT_SECRET="VictorySportsEmporiumFinLogixJwtSecretKey2026!" \
    FINLOGIX_INTERNAL_SERVICE_KEY="finlogix-internal-dev-key-2026" \
    FINLOGIX_AUTH_SERVICE_URL="http://auth-policy-service:8021" \
    FINLOGIX_INVENTORY_SERVICE_URL="http://inventory-service:8022" \
    FINLOGIX_PROCUREMENT_SERVICE_URL="http://procurement-service:8023" \
    FINLOGIX_SALES_SERVICE_URL="http://sales-service:8024" \
    FINLOGIX_GOVERNANCE_SERVICE_URL="http://governance-service:8025"

EXPOSE ${SERVICE_PORT}

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
