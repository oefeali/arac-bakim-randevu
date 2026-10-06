#!/usr/bin/env sh
# AutoServis - Linux/macOS baslatici (gelistirme: h2 profili)
# Kullanim:  ./baslat.sh
set -e
cd "$(dirname "$0")"

if ! command -v java >/dev/null 2>&1; then
  echo "[HATA] Java bulunamadi. JDK 17 kurulu olmali." >&2
  exit 1
fi

JAR="$(ls target/servis-randevu-*.jar 2>/dev/null | grep -v '\.original$' | head -n 1 || true)"
if [ -z "$JAR" ]; then
  echo "Uygulama dosyasi yok; derleniyor (./mvnw clean package -DskipTests)..."
  chmod +x ./mvnw
  ./mvnw -B -q clean package -DskipTests
  JAR="$(ls target/servis-randevu-*.jar | grep -v '\.original$' | head -n 1)"
fi

echo "============================================================"
echo "  AutoServis  ->  http://localhost:8080/"
echo "  Swagger     ->  http://localhost:8080/swagger-ui.html"
echo "  Demo giris (yalnizca yerel gelistirme):"
echo "    Yonetici : admin@autoservis.com / Admin123!"
echo "    Musteri  : ahmet.yilmaz@example.com / Musteri123!"
echo "============================================================"
exec java -jar "$JAR"
