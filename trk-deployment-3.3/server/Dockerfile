# server/Dockerfile (заняття 1.2)

# ---------- Стадія 1: збірка ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Спершу лише pom.xml і залежності: шар береться з кешу, поки pom.xml не змінився
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Код і збірка. Тести пропускаємо: їх запускає етап test у CI
COPY src ./src
RUN mvn -B -DskipTests package && cp target/*.jar target/app.jar

# ---------- Стадія 2: виконання ----------
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Не від root
RUN addgroup -S app && adduser -S app -G app
USER app

COPY --from=build /build/target/app.jar ./app.jar

# ARG: версія на етапі збірки (CI передає хеш коміту), ENV: застосунок показує її в /health
ARG APP_VERSION=dev
ENV APP_VERSION=${APP_VERSION}

ENV APP_PORT=8000
EXPOSE 8000

# JVM бере не більше 75% пам'яті контейнера
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
