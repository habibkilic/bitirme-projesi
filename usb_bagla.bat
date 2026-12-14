@echo off
echo ============================================================
echo   ESP32 Kestirimci Bakim - USB Telefon Port Yonlendirme
echo ============================================================
echo.
echo Bagli cihazlar kontrol ediliyor...
"C:\Users\habib\AppData\Local\Android\Sdk\platform-tools\adb.exe" devices
echo.
echo Port 3000 USB kablosu uzerinden telefona yonlendiriliyor...
"C:\Users\habib\AppData\Local\Android\Sdk\platform-tools\adb.exe" reverse tcp:3000 tcp:3000
echo.
if %ERRORLEVEL% EQU 0 (
    echo [BASARILI] Telefonunuz artik "http://localhost:3000" uzerinden bilgisayara bagli!
) else (
    echo [UYARI] Telefon baglantisi kurulamadi.
    echo 1. Telefonunuzun ekran kilidini acin.
    echo 2. Ekranda "USB Hata Ayiklamaya izin verilsin mi?" uyarisi cikarsa "Her zaman izin ver" deyin.
    echo 3. Telefon Ayarlarindan "USB Hata Ayiklama" seceneginin acik oldugundan emin olun.
)
echo.
pause
