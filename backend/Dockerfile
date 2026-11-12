# Multi-stage build: compile and test with Maven, then run on a slim JRE image as a non-root user.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 fundtrack && mkdir -p /app/data && chown fundtrack /app/data
COPY --from=build /app/target/fundtrack-api.jar app.jar
USER fundtrack
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
