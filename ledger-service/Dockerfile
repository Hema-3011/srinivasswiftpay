# Multi-stage build for Ledger Service
FROM maven:3.9.5-eclipse-temurin-21 AS build

WORKDIR /app

# Copy parent pom and build common module first
COPY pom.xml .
COPY swiftpay-common/pom.xml swiftpay-common/
COPY swiftpay-common/src swiftpay-common/src

# Copy ledger-service module
COPY ledger-service/pom.xml ledger-service/
COPY ledger-service/src ledger-service/src

# Build the application
RUN mvn clean package -DskipTests -pl ledger-service -am -B

# Runtime stage
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Copy the built jar from the build stage
COPY --from=build /app/ledger-service/target/*.jar app.jar

# Create a non-root user
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Expose port
EXPOSE 8082

# Health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:8082/api/actuator/health || exit 1

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
