# Stage 1: Build stage
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

# Copy gradle wrapper and build files first to leverage Docker layer caching
COPY gradlew .
COPY gradle gradle
COPY build.gradle settings.gradle ./

# Download dependencies / warm gradle cache
RUN ./gradlew dependencies --no-daemon || true

# Copy source files and compile the bootJar
COPY src src
RUN ./gradlew bootJar -x test --no-daemon && \
    cp $(ls build/libs/*.jar | grep -v 'plain' | head -n 1) app.jar

# Stage 2: Runtime stage
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Create non-root user and group
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Copy jar from builder stage and assign ownership to appuser
COPY --from=builder --chown=appuser:appgroup /app/app.jar app.jar

USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
