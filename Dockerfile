FROM node:24-alpine AS frontend
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-17 AS backend
WORKDIR /app
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
COPY --from=frontend /frontend/dist ./frontend/dist
RUN mvn -B -ntp package -DskipTests

FROM eclipse-temurin:17-jre-alpine
RUN adduser -S payledger
USER payledger
WORKDIR /app
COPY --from=backend /app/target/pay-ledger-1.0.0.jar app.jar
# Sized for a 512 MB container.
ENV JAVA_TOOL_OPTIONS="-Xmx220m -Xss512k -XX:MaxMetaspaceSize=170m -XX:ReservedCodeCacheSize=48m -XX:+UseSerialGC"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
