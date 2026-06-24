# Universal container image — lets you deploy to any container host (Render, Railway,
# Fly.io, Cloud Run, ...) straight from the GitHub repo, no local CLI needed.
# Not required for Replit, but a clean fallback if Replit ever misbehaves.

# ---- build stage ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
# Pre-fetch dependencies for faster, cache-friendly rebuilds (best-effort).
RUN mvn -q -B dependency:go-offline || true
COPY src ./src
RUN mvn -q -B -Dmaven.test.skip=true clean package

# ---- run stage ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/royale-snake.jar app.jar
# Hosts inject $PORT; our server reads it (defaults to 8080).
ENV PORT=8080
EXPOSE 8080
CMD ["sh", "-c", "java -jar app.jar"]
