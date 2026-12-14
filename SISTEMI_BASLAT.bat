@echo off
chcp 65001 >nul
title Kestirimci Bakim - Baslatici
color 0b

echo ======================================================================
echo       KESTIRIMCI BAKIM SISTEMI - OTOMATIK BASLATICI
echo ======================================================================
echo.

set "PROJECT_DIR=%~dp0"
set "ADB_PATH=C:\Users\habib\AppData\Local\Android\Sdk\platform-tools\adb.exe"

echo [1/3] Backend Sunucusu baslatiliyor (Port 3000)...
start "Kestirimci Bakim - Sunucu" cmd /k "cd /d "%PROJECT_DIR%backend" && title Backend Sunucu && node server.js"

timeout /t 2 /nobreak >nul

echo [2/3] Telefon USB baglantisi koprusu (ADB Watchdog) baslatiliyor...
if exist "%ADB_PATH%" (
    "%ADB_PATH%" reverse tcp:3000 tcp:3000 >nul 2>&1
    start "Kestirimci Bakim - USB Watchdog" powershell -ExecutionPolicy Bypass -File "%PROJECT_DIR%watch_adb_reverse.ps1"
    echo      ^> USB koprusu kuruldu ve otomatik canli tutma baslatildi.
) else (
    echo      ^> [UYARI] ADB bulunamadi, sadece WiFi uzerinden erisilebilir.
)

echo [3/3] Web Paneli tarayicida aciliyor...
start http://localhost:3000

echo.
echo ======================================================================
echo                     SISTEM BASARIYLA BASLATILDI!
echo ======================================================================
echo.
echo  Simdi yapmaniz gereken 3 kucuk adim:
echo   1. Telefonunuzu USB kablosuyla bilgisayara baglayin (ekran kilidini acin).
echo   2. Telefonunuzdaki "Kestirimci Bakim" uygulamasini acin (admin / admin123).
echo   3. Tarayicinizda kayitli Wokwi projenizi acip "Play" (Yesil baslat butonu) dugmesine basin.
echo.
echo  (Bu pencereyi kapatabilirsiniz, arka plandaki sunucu pencereleri calismaya devam eder.)
echo ======================================================================
echo.
pause
