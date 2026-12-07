FROM node:24-bookworm-slim AS frontend
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
COPY src/main/resources/study-shifts.json /app/src/main/resources/study-shifts.json
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY pom.xml ./
COPY src/ ./src/
COPY --from=frontend /app/frontend/dist/ ./frontend/dist/
RUN mvn -B -Pproduction-web -DskipTests package && jar tf target/english-center-0.0.1-SNAPSHOT.jar | grep -q '^BOOT-INF/classes/web/index.html$'

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=backend /app/target/english-center-0.0.1-SNAPSHOT.jar ./app.jar
ENV SPRING_PROFILES_ACTIVE=production
USER 10001
ENTRYPOINT ["java","-XX:MaxRAMPercentage=50","-jar","/app/app.jar"]
