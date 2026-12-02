FROM node:22-bookworm-slim AS frontend
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM eclipse-temurin:17-jdk AS backend
WORKDIR /api
COPY backend/pom.xml backend/mvnw ./
COPY backend/.mvn ./.mvn
COPY backend/src ./src
COPY --from=frontend /web/dist/ ./src/main/resources/static/
RUN sh mvnw -B package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=backend /api/target/*.jar app.jar
COPY deploy/start.sh /app/start.sh
USER 10001
ENTRYPOINT ["sh", "/app/start.sh"]
