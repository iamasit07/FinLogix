# ==============================================================================
# Stage 1: Build & Package with Maven + JDK 17
# ==============================================================================
FROM maven:3.9.9-eclipse-temurin-17-alpine AS builder

WORKDIR /build

# Cache Maven dependencies first so Java-only edits rebuild quickly
COPY backend/pom.xml ./backend/pom.xml
RUN mvn -f backend/pom.xml dependency:go-offline -B

# Copy source and package the backend JAR (tests run in Jenkins CI)
COPY backend/src ./backend/src
RUN mvn -f backend/pom.xml clean package -DskipTests -B && \
    find backend/target -maxdepth 1 -name "*.jar" \
      ! -name "original-*.jar" \
      ! -name "*-sources.jar" \
      ! -name "*-javadoc.jar" \
      -exec cp {} /build/finlogix-backend.jar \;

# ==============================================================================
# Stage 2: Minimal Runtime Image (JRE 17)
# ==============================================================================
FROM eclipse-temurin:17-jre-alpine

# Run as a non-root user for container security
RUN addgroup -S finlogix && adduser -S finlogix -G finlogix

WORKDIR /app

# Copy packaged JAR and database bootstrap script
COPY --from=builder /build/finlogix-backend.jar /app/finlogix-backend.jar
COPY --from=builder /build/backend/src/main/resources/sql/setup.sql /app/sql/setup.sql

RUN chown -R finlogix:finlogix /app
USER finlogix

# Matches DatabaseConfig.java environment variable overrides
ENV FINLOGIX_DB_URL="jdbc:postgresql://host.docker.internal:5432/finlogix_db" \
    FINLOGIX_DB_USER="finlogix" \
    FINLOGIX_DB_PASSWORD=""

# Current library/JDBC build verification command (exits cleanly without a Main-Class)
CMD ["sh", "-c", "echo 'FinLogix backend image ready (Java 17).' && ls -lh /app/finlogix-backend.jar /app/sql/setup.sql && java -version"]

# ------------------------------------------------------------------------------
# Future Spring Boot Migration: replace the CMD above with the two lines below
# ------------------------------------------------------------------------------
# EXPOSE 8080
# ENTRYPOINT ["java", "-jar", "/app/finlogix-backend.jar"]