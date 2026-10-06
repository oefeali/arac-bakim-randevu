@echo off
chcp 65001 >nul
title AutoServis - Verileri Sifirla
cd /d "%~dp0"

echo ============================================================
echo    AutoServis - Veritabanini ve fotograflari sifirlar
echo ============================================================
echo.
echo Bu islem SU AN kayitli olan TUM:
echo   - Musteri / Arac / Usta / Randevu kayitlarini
echo   - Yuklenmis fotograflari
echo silecek ve uygulamayi yeniden basta kurulu gibi hale getirecek.
echo.
echo (Baslangic ornek verisi -8 musteri, 20 arac vb.- bir sonraki
echo  acilista otomatik olarak tekrar yuklenecek.)
echo.
set /p ONAY=Devam etmek icin Y, vazgecmek icin N yazip Enter:

if /i not "%ONAY%"=="Y" (
  echo Vazgecildi.
  pause
  exit /b 0
)

echo.
if exist "data" (
  rmdir /s /q "data"
  echo [OK] Veritabani silindi: data\
) else (
  echo data\ klasoru zaten yok.
)
if exist "uploads" (
  rmdir /s /q "uploads"
  echo [OK] Yuklenen fotograflar silindi: uploads\
) else (
  echo uploads\ klasoru zaten yok.
)
echo.
echo Tamamlandi. Simdi baslat.bat ile uygulamayi acabilirsiniz.
echo.
pause
