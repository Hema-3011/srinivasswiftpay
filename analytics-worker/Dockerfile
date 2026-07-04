# Multi-stage build for Analytics Worker
FROM maven:3.9.5-eclipse-temurin-21 AS build

WORKDIR /app

# Copy parent pom and build common module first
COPY pom.xml .
COPY swiftpay-common/pom.xml swiftpay-common/
COPY swiftpay-common/src swiftpay-common/src

# Copy analytics-worker module
COPY analytics-worker/pom.xml analytics-worker/
COPY analytics-worker/src analytics-worker/src

# Build the application
RUN mvn clean package -DskipTests -pl analytics-worker -am -B

# Runtime stage
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Copy the built jar from the build stage
COPY --from=build /app/analytics-worker/target/*.jar app.jar

# Create a non-root user
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD java -jar app.jar --actuator.health.enabled=true || exit 1

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
