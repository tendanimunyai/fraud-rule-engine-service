# syntax=docker/dockerfile:1

# Build inside Docker so developers do not need a local JDK or Gradle installation.
FROM gradle:8.12.1-jdk21-alpine AS builder
WORKDIR /workspace

COPY gradlew build.gradle settings.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew

COPY src ./src
RUN ./gradlew --no-daemon bootJar

# Keep the runtime image small and free of build tooling.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S spring && adduser -S -G spring spring
COPY --from=builder /workspace/build/libs/*.jar app.jar

USER spring
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
