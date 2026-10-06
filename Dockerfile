# ---------- 1) Derleme aşaması ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
# Önce bağımlılıklar: pom.xml değişmedikçe bu katman önbellekten gelir
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- 2) Çalışma aşaması ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
# root olmayan kullanıcı ile çalış
RUN groupadd --system app && useradd --system --gid app --home-dir /app app \
    && mkdir -p /app/uploads && chown -R app:app /app
COPY --from=build --chown=app:app /workspace/target/servis-randevu-*.jar /app/app.jar
USER app
EXPOSE 8080
VOLUME ["/app/uploads"]
# Varsayılan: üretim (mysql) profili. JWT_SECRET, DB_USERNAME, DB_PASSWORD (+ APP_ADMIN_EMAIL/APP_ADMIN_PASSWORD) ZORUNLUDUR.
# Herkese açık demo (Render) için SPRING_PROFILES_ACTIVE=demo verilir (bkz. render.yaml, docs/DEPLOYMENT.md).
ENV SPRING_PROFILES_ACTIVE=mysql
# JVM bayrakları ortam değişkeniyle ayarlanır (küçük bellekli ücretsiz planlarda render.yaml düşük değerler verir).
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
# PORT (Render/Heroku vb.) uygulama tarafından okunur: server.port=${PORT:8080}. exec: SIGTERM doğrudan JVM'e gider (düzgün kapanış).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
