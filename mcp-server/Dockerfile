# ----- 1. Build Stage -----
FROM eclipse-temurin:17-jdk AS builder
WORKDIR /app

COPY gradlew .
COPY gradle gradle
COPY mcp-server/build.gradle .
COPY mcp-server/settings.gradle .

RUN chmod +x ./gradlew
RUN ./gradlew dependencies --no-daemon

COPY mcp-server/src src
RUN ./gradlew bootJar -x test --no-daemon

# ----- 2. Run Stage -----
FROM amazoncorretto:17-al2-jdk
WORKDIR /app

ENV TZ=Asia/Seoul
COPY --from=builder /app/build/libs/*.jar /app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-Xmx256m", "-Duser.timezone=Asia/Seoul", "-jar", "/app.jar"]
