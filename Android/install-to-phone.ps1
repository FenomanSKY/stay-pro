# [Diubah oleh Gemini - 2026-12-08] Skrip pemasangan 1-klik Stay Pro Signed Release APK ke HP Android fisik lewat ADB (USB atau Wireless Debugging)
param(
    [string]$ApkPath = "",
    [string]$Serial = "",
    [string]$WirelessPair = "",
    [string]$PairCode = "",
    [string]$WirelessConnect = "",
    [switch]$ReplaceDebug
)

$ErrorActionPreference = "Continue"

$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($ApkPath)) {
    $ApkPath = Join-Path $repoRoot "Stay Pro.apk"
}
if (-not (Test-Path $ApkPath)) {
    throw "Berkas APK tidak ditemukan: $ApkPath. Jalankan Android\build-apk.ps1 terlebih dahulu."
}

$sdkDir = if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME) -and (Test-Path $env:ANDROID_HOME)) {
    $env:ANDROID_HOME
} else {
    Join-Path $env:LOCALAPPDATA "Android\Sdk"
}
$adb = Join-Path $sdkDir "platform-tools\adb.exe"
if (-not (Test-Path $adb)) {
    throw "adb.exe tidak ditemukan di $adb. Pastikan Android SDK platform-tools terpasang."
}

if (-not [string]::IsNullOrWhiteSpace($WirelessPair)) {
    if ([string]::IsNullOrWhiteSpace($PairCode)) {
        throw "Parameter -PairCode wajib diisi saat memakai -WirelessPair <IP:PORT>."
    }
    Write-Host "[Stay Pro ADB] Memasangkan Wireless Debugging ke $WirelessPair..." -ForegroundColor Cyan
    & $adb pair $WirelessPair $PairCode
    if ($LASTEXITCODE -ne 0) { throw "adb pair gagal" }
}

if (-not [string]::IsNullOrWhiteSpace($WirelessConnect)) {
    Write-Host "[Stay Pro ADB] Menyambungkan Wireless Debugging ke $WirelessConnect..." -ForegroundColor Cyan
    & $adb connect $WirelessConnect
    if ($LASTEXITCODE -ne 0) { throw "adb connect gagal" }
}

$rawDevices = & $adb devices
$online = @()
foreach ($line in $rawDevices) {
    if ($line -match "^([^\s]+)\s+device$") {
        $online += $Matches[1]
    }
}

if ([string]::IsNullOrWhiteSpace($Serial)) {
    # Prioritaskan HP fisik (bukan emulator-*)
    $physical = @($online | Where-Object { $_ -notlike "emulator-*" })
    if ($physical.Count -gt 0) {
        $Serial = $physical[0]
    } elseif ($online.Count -gt 0) {
        $Serial = $online[0]
    }
}

if ([string]::IsNullOrWhiteSpace($Serial)) {
    Write-Host ""
    Write-Host "[Stay Pro ADB] Belum ada HP Android yang terdeteksi." -ForegroundColor Yellow
    Write-Host "Langkah cepat menyambungkan HP Anda (USB atau Wi-Fi tanpa kabel):" -ForegroundColor White
    Write-Host "  1. Buka Pengaturan -> Tentang Ponsel -> ketuk 'Nomor Build' 7x hingga Opsi Developer aktif."
    Write-Host "  2. Buka Opsi Developer -> aktifkan 'USB Debugging' (colok kabel USB) ATAU 'Wireless Debugging' (1 Wi-Fi)."
    Write-Host "  3. Jika pakai kabel USB: izinkan pop-up 'Allow USB debugging' di layar HP, lalu jalankan ulang skrip ini."
    Write-Host "  4. Jika pakai Wi-Fi tanpa kabel:"
    Write-Host "     & `"$PSCommandPath`" -WirelessPair <IP:PORT_PAIR> -PairCode <KODE_6_DIGIT> -WirelessConnect <IP:PORT_CONNECT>"
    exit 2
}

$model = (& $adb -s $Serial shell getprop ro.product.model 2>$null | Out-String).Trim()
$androidVer = (& $adb -s $Serial shell getprop ro.build.version.release 2>$null | Out-String).Trim()
Write-Host "[Stay Pro ADB] Perangkat terdeteksi: $Serial ($model, Android $androidVer)" -ForegroundColor Green

if ($ReplaceDebug) {
    Write-Host "[Stay Pro ADB] Menghapus versi debug lama (com.staypro.android) agar bisa memasang Signed Release APK..." -ForegroundColor Yellow
    & $adb -s $Serial uninstall com.staypro.android | Out-Null
}

Write-Host "[Stay Pro ADB] Memasang $ApkPath ke $Serial..." -ForegroundColor Cyan
$installOut = & $adb -s $Serial install -r $ApkPath 2>&1 | Out-String
if ($LASTEXITCODE -ne 0) {
    if ($installOut -match "INSTALL_FAILED_UPDATE_INCOMPATIBLE") {
        Write-Host "[Stay Pro ADB] Versi debug sebelumnya masih terpasang dengan kunci berbeda." -ForegroundColor Yellow
        Write-Host "Jalankan ulang dengan -ReplaceDebug untuk mengganti ke Signed Release APK:" -ForegroundColor Cyan
        Write-Host "  & `"$PSCommandPath`" -Serial $Serial -ReplaceDebug"
        exit 3
    }
    if ($installOut -match "INSTALL_FAILED_USER_RESTRICTED") {
        Write-Host "[Stay Pro ADB] Instalasi ditahan oleh pengaturan keamanan HP (umum di Xiaomi MIUI / HyperOS)." -ForegroundColor Yellow
        Write-Host "Cara mengizinkan di HP:" -ForegroundColor White
        Write-Host "  1. Buka Pengaturan -> Setelan Tambahan -> Opsi Developer."
        Write-Host "  2. Aktifkan 'Instal melalui USB' (Install via USB) tepat di bawah USB Debugging."
        Write-Host "  3. Jalankan ulang skrip ini, lalu ketuk 'Instal / Izinkan' bila pop-up muncul di layar HP."
        exit 4
    }
    throw "adb install gagal: $installOut"
}

Write-Host "[Stay Pro ADB] Instalasi berhasil! Membuka Stay Pro di HP..." -ForegroundColor Green
& $adb -s $Serial shell am start -n com.staypro.android/.MainActivity | Out-Null
Write-Host "[Stay Pro ADB] Selesai. Aktifkan 'Stay Pro — Sensor Anti-Doomscrolling' di tab Koneksi -> Aktifkan Sensor." -ForegroundColor Green
