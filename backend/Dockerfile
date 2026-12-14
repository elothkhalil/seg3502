FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
COPY backend ./backend
RUN chmod +x gradlew && ./gradlew :backend:bootJar --no-daemon
FROM eclipse-temurin:17-jre-jammy
RUN useradd --uid 10001 --create-home cairn && mkdir -p /data/keys && chown -R cairn:cairn /data
WORKDIR /app
COPY --from=build /workspace/backend/build/libs/backend-0.1.0.jar /app/app.jar
USER cairn
ENV SERVER_PORT=8090 KEY_FILE=/data/keys/aes.key
EXPOSE 8090
ENTRYPOINT ["java","-jar","/app/app.jar"]
