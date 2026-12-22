@echo off
setlocal EnableDelayedExpansion
title Kestirimci Bakim Sistemi - Tek Tikla Baslatici
color 0b

set "PROJECT_DIR=%~dp0"
set "BACKEND_DIR=%PROJECT_DIR%backend"
set "ADB_PATH=C:\Users\habib\AppData\Local\Android\Sdk\platform-tools\adb.exe"

echo ======================================================================
echo      AKILLI KESTIRIMCI BAKIM SISTEMI - HEPSI BIR ARADA BASLATICI
echo ======================================================================
echo.

:: [1/5] Port 3000 uzerinde eski sunucu varsa kapat
echo [1/5] Port 3000 kontrol ediliyor...
for /f "tokens=5" %%a in ('netstat -aon ^| findstr ":3000" ^| findstr "LISTENING"') do (
    if not "%%a"=="0" (
        echo      ^> Eski sunucu (PID: %%a) kapatiliyor...
        taskkill /F /PID %%a >nul 2>&1
    )
)
echo      ^> Port 3000 hazir.
echo.

:: [2/5] Windows Guvenlik Duvari TCP 3000 (Mobil Wi-Fi / Hotspot erisimi icin)
echo [2/5] Wi-Fi / Hotspot erisimi icin Guvenlik Duvari kontrol ediliyor...
netsh advfirewall firewall show rule name="Kestirimci Bakim Port 3000" >nul 2>&1
if %errorlevel% neq 0 (
    echo      ^> Port 3000 izni ekleniyor (Yonetici onayi istenebilir)...
    powershell -NoProfile -Command "try { Start-Process netsh -ArgumentList 'advfirewall firewall add rule name=\"Kestirimci Bakim Port 3000\" dir=in action=allow protocol=TCP localport=3000' -Verb RunAs -Wait } catch {}" >nul 2>&1
) else (
    echo      ^> Port 3000 guvenlik duvari izni zaten aktif.
)
echo.

:: [3/5] Node.js paket kontrolu ve Backend + SQLite + MQTT Sunucusunu baslatma
echo [3/5] Backend Sunucusu (Node.js + SQLite + MQTT) baslatiliyor...
pushd "%BACKEND_DIR%"
if not exist "node_modules" (
    echo      ^> Gerekli paketler yukleniyor (npm install)...
    call npm install
)
start "Kestirimci Bakim - Backend Sunucu" cmd /k node server.js
popd

timeout /t 3 /nobreak >nul

:: Sunucunun gercekten 3000 portunu dinledigini dogrula
netstat -aon | findstr ":3000" | findstr "LISTENING" >nul 2>&1
if %errorlevel% equ 0 (
    echo      ^> Backend sunucusu aktif (http://localhost:3000).
) else (
    echo      ^> [UYARI] Sunucu henuz 3000 portunda gorunmedi, yeni acilan siyah pencereyi kontrol edin.
)
echo.

:: [4/5] Mobil Wi-Fi / Hotspot IP tespiti ve opsiyonel USB (ADB) koprusu
echo [4/5] Mobil baglanti bilgileri hazirlaniyor...
set "WIFI_URL=Bulunamadi (Wi-Fi/Hotspot bagli degil)"
for /f "usebackq delims=" %%i in (`node -e "const os=require('os');let w='',o='';for(const [k,v] of Object.entries(os.networkInterfaces())){for(const a of v){if(a.family==='IPv4'){if(a.internal===false){const u='http://'+a.address+':3000/';if(/wi-?fi/i.test(k)){if(w==='')w=u}else{if(o==='')o=u}}}}}console.log(w?w:o);"`) do (
    if not "%%i"=="" set "WIFI_URL=%%i"
)
echo      ^> Mobil Wi-Fi / Hotspot Adresi: !WIFI_URL!

if exist "%ADB_PATH%" (
    "%ADB_PATH%" reverse tcp:3000 tcp:3000 >nul 2>&1
    if exist "%PROJECT_DIR%watch_adb_reverse.ps1" (
        start "Kestirimci Bakim - USB Watchdog" /min powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJECT_DIR%watch_adb_reverse.ps1"
        echo      ^> Opsiyonel USB koprusu (ADB Watchdog) arka planda acildi.
    )
)
echo.

:: [5/5] Web Kontrol Panelini tarayicida ac
echo [5/5] Web Kontrol Paneli tarayicida aciliyor...
start "" "http://localhost:3000"
echo.

echo ======================================================================
echo                     SISTEM BASARIYLA BASLATILDI
echo ======================================================================
echo.
echo   Web Kontrol Paneli        : http://localhost:3000
echo   Mobil Wi-Fi/Hotspot Adresi: !WIFI_URL!
echo.
echo   Simdi yapmaniz gerekenler:
echo     1. Telefonun 2.4 GHz Hotspot'unu acin ve bilgisayari baglayin.
echo     2. ESP32 devresini guce (Type-C veya Powerbank) takin.
echo     3. Mobil uygulamada Sunucu Wi-Fi Adresi kismina yukaridaki adresi
echo        yazip "Baglan" ve "Sisteme Giris Yap" butonuna basin.
echo        (Giris: admin / admin123 veya hizli rol butonlari)
echo.
echo   * Bu pencereyi kapatabilirsiniz; arka plandaki "Backend Sunucu"
echo     penceresi acik kaldigi surece sistem calismaya devam eder.
echo ======================================================================
echo.
pause
