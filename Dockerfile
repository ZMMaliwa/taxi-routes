# ---- build: compile, run the tests, package the jar ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package

# ---- run: a small JRE image with just the jar (no third-party runtime libraries) ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/taxi-routes.jar app.jar
RUN addgroup -S app && adduser -S app -G app
USER app
ENV PORT=8080
EXPOSE 8080
# Small heap: fits Render's free 512 MB instance comfortably.
CMD ["java", "-Xmx256m", "-jar", "app.jar"]
