# Multi-stage build for Transaction Gateway
FROM maven:3.9.5-eclipse-temurin-21 AS build

WORKDIR /app

# Copy parent pom and build common module first
COPY pom.xml .
COPY swiftpay-common/pom.xml swiftpay-common/
COPY swiftpay-common/src swiftpay-common/src

# Copy transaction-gateway module
COPY transaction-gateway/pom.xml transaction-gateway/
COPY transaction-gateway/src transaction-gateway/src

# Build the application
RUN mvn clean package -DskipTests -pl transaction-gateway -am -B

# Runtime stage
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Copy the built jar from the build stage
COPY --from=build /app/transaction-gateway/target/*.jar app.jar

# Create a non-root user
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Expose port
EXPOSE 8081

# Health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:8081/api/actuator/health || exit 1

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
