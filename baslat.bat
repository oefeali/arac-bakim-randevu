@echo off
chcp 65001 >nul
title AutoServis - Arac Servis ve Bakim Randevu
cd /d "%~dp0"

echo ============================================================
echo    AutoServis - Arac Servis ve Bakim Randevu
echo ============================================================
echo.

rem --- Java kurulu mu? ---
where java >nul 2>nul
if errorlevel 1 (
  echo [HATA] Java bulunamadi. Java 17 kurulu olmalidir.
  echo.
  pause
  exit /b 1
)

rem --- Uygulama dosyasi var mi? ---
if not exist "target\servis-randevu-0.0.1-SNAPSHOT.jar" (
  echo [HATA] Uygulama dosyasi bulunamadi:
  echo        target\servis-randevu-0.0.1-SNAPSHOT.jar
  echo.
  echo Cozum: Komut isteminde su komutu calistirin -^> mvnw.cmd clean package
  echo.
  pause
  exit /b 1
)

echo Uygulama baslatiliyor, lutfen bekleyin...
echo Tarayici birkac saniye icinde otomatik acilacak.
echo.
echo    Arayuz   : http://localhost:8080/
echo    Swagger  : http://localhost:8080/swagger-ui.html
echo.
echo    Demo giris (yalnizca yerel gelistirme):
echo      Yonetici : admin@autoservis.com / Admin123!
echo      Musteri  : ahmet.yilmaz@example.com / Musteri123!
echo.
echo (Durdurmak icin bu pencereyi kapatin.)
echo ------------------------------------------------------------
echo.

rem --- 8 saniye sonra tarayiciyi otomatik ac (uygulama acilirken) ---
start "" cmd /c "timeout /t 8 >nul & start """" http://localhost:8080/"

rem --- Uygulamayi calistir (bu pencere acik kaldikca calisir) ---
java -jar "target\servis-randevu-0.0.1-SNAPSHOT.jar"

echo.
echo Uygulama durduruldu.
pause
