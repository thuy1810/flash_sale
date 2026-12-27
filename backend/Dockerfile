# Stage 1: Build with Maven & Java 21 LTS
FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Lightweight JRE 21 Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S efss && adduser -S efss -G efss
COPY --from=builder /app/target/*.jar app.jar
USER efss
EXPOSE 3001
HEALTHCHECK --interval=10s --timeout=3s --start-period=25s --retries=3 \
  CMD wget -qO- http://localhost:3001/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:+UseZGC", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
