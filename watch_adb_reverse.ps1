# ADB Reverse Otomatik Canli Tutma Servisi (Watchdog)
$adb = "C:\Users\habib\AppData\Local\Android\Sdk\platform-tools\adb.exe"
Write-Host ">>> ADB Reverse Watchdog Baslatildi (Port 3000 izleniyor)..."

while ($true) {
    try {
        $devs = & $adb devices 2>$null
        if ($devs -match "\tdevice") {
            $rev = & $adb reverse --list 2>$null
            if ($rev -notmatch "3000") {
                & $adb reverse tcp:3000 tcp:3000 2>$null
                Write-Host "[WATCHDOG] Port 3000 koprusu telefona otomatik baglandi."
            }
        }
    } catch {
        # ignore transient errors
    }
    Start-Sleep -Seconds 3
}
