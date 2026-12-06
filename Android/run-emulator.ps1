# [Diubah oleh Gemini - 2026-12-06] Skrip 1-klik jalankan & update Stay Pro di Android Emulator (auto-attach panel Emulator Orca + delta install APK + buka aplikasi)
param(
    [switch]$Rebuild,
    [string]$AvdName = "medium_phone",
    [string]$OrcaWorktree = "path:D:\Project Engineering",
    [switch]$NoOrca
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$apkPath = Join-Path $repoRoot "Stay Pro.apk"
$cli = Join-Path $env:USERPROFILE "AppData\AndroidCLI\android.exe"
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"

if (-not (Test-Path $cli)) {
    throw "Android CLI tidak ditemukan di $cli"
}
if (-not (Test-Path $adb)) {
    throw "adb tidak ditemukan di $adb"
}

if ($Rebuild -or -not (Test-Path $apkPath)) {
    & (Join-Path $PSScriptRoot "build-apk.ps1")
    if ($LASTEXITCODE -ne 0) { throw "Build APK gagal" }
}

function Get-RunningEmulator {
    $lines = & $adb devices | Select-String -Pattern "^(emulator-\d+)\s+device$"
    if ($lines) {
        return $lines[0].Matches[0].Groups[1].Value
    }
    return $null
}

$orcaExe = Get-Command orca -ErrorAction SilentlyContinue
$useOrca = (-not $NoOrca) -and ($null -ne $orcaExe)

$runningDevice = Get-RunningEmulator
if (-not $runningDevice) {
    Write-Host "[Stay Pro Emulator] Menyalakan AVD '$AvdName'..." -ForegroundColor Cyan
    if ($useOrca) {
        & orca emulator attach $AvdName --worktree $OrcaWorktree --focus --json | Out-Null
    } else {
        & $cli emulator start $AvdName
    }

    # Tunggu sampai sys.boot_completed = 1 (maks 240 detik untuk cold boot pertama)
    for ($i = 0; $i -lt 120; $i++) {
        $runningDevice = Get-RunningEmulator
        if ($runningDevice) {
            $boot = (& $adb -s $runningDevice shell getprop sys.boot_completed 2>$null)
            if ($boot -and ($boot.ToString().Trim() -eq "1")) {
                break
            }
        }
        Start-Sleep -Seconds 2
    }
    if (-not $runningDevice) {
        throw "Emulator '$AvdName' tidak terdeteksi di adb."
    }
}

if ($useOrca) {
    Write-Host "[Stay Pro Emulator] Menyambungkan $runningDevice ke panel Emulator Orca ($OrcaWorktree)..." -ForegroundColor Cyan
    & orca emulator attach $runningDevice --worktree $OrcaWorktree --focus --json | Out-Null
}

# Jaga layar tetap menyala & sembunyikan dialog error sistem bawaan emulator saat development
& $adb -s $runningDevice shell svc power stayon true 2>$null | Out-Null
& $adb -s $runningDevice shell settings put global hide_error_dialogs 1 2>$null | Out-Null
& $adb -s $runningDevice shell input keyevent 224 2>$null | Out-Null

Write-Host "[Stay Pro Emulator] Memasang update Stay Pro.apk ke $runningDevice..." -ForegroundColor Cyan
& $cli install --device $runningDevice --apks $apkPath
if ($LASTEXITCODE -ne 0) { throw "Gagal memasang APK ke emulator" }

Write-Host "[Stay Pro Emulator] Membuka aplikasi Stay Pro..." -ForegroundColor Green
& $adb -s $runningDevice shell am start -n com.staypro.android/.MainActivity
if ($LASTEXITCODE -ne 0) { throw "Gagal membuka Stay Pro di emulator" }
Write-Host "[Stay Pro Emulator] Selesai! Stay Pro live di $runningDevice." -ForegroundColor Green
