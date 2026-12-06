# [Diubah oleh Gemini - 2026-12-06] Skrip build Stay Pro Android APK (auto-detect JDK 17 + Android SDK + client_secret*.json di memori + salin Stay Pro.apk ke paling depan)
param(
    [string]$GoogleClientJson = ""
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$androidDir = $PSScriptRoot

# 1. Pastikan JAVA_HOME mengarah ke JDK 17
if ([string]::IsNullOrWhiteSpace($env:JAVA_HOME) -or -not (Test-Path (Join-Path $env:JAVA_HOME "bin\java.exe"))) {
    $jdkBase = Join-Path $env:USERPROFILE ".jdks"
    $jdkDir = Get-ChildItem -Path $jdkBase -Directory -Filter "jdk-17*" -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if (-not $jdkDir) {
        throw "JDK 17 tidak ditemukan di $jdkBase. Pasang JDK 17 atau set JAVA_HOME."
    }
    $env:JAVA_HOME = $jdkDir.FullName
}
$env:PATH = "$(Join-Path $env:JAVA_HOME 'bin');$env:PATH"

# 2. Pastikan ANDROID_HOME & local.properties mengarah ke Android SDK
$sdkDir = if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME) -and (Test-Path $env:ANDROID_HOME)) {
    $env:ANDROID_HOME
} else {
    Join-Path $env:LOCALAPPDATA "Android\Sdk"
}
if (-not (Test-Path $sdkDir)) {
    throw "Android SDK tidak ditemukan di $sdkDir"
}
$env:ANDROID_HOME = $sdkDir
$env:ANDROID_SDK_ROOT = $sdkDir
$escapedSdk = $sdkDir.Replace("\", "\\")
Set-Content -Path (Join-Path $androidDir "local.properties") -Value "sdk.dir=$escapedSdk" -Encoding ASCII

# 3. Auto-detect client_secret*.json terbaru di Downloads (tanpa pernah menyalin ke Git)
if ([string]::IsNullOrWhiteSpace($GoogleClientJson)) {
    $dlDir = Join-Path $env:USERPROFILE "Downloads"
    if (Test-Path $dlDir) {
        $latest = Get-ChildItem -Path $dlDir -Filter "client_secret*.json" -File |
            Sort-Object LastWriteTime -Descending |
            Select-Object -First 1
        if ($latest) {
            $GoogleClientJson = $latest.FullName
            Write-Host "[Stay Pro Android] Mendeteksi Google OAuth JSON di Downloads: $($latest.Name)" -ForegroundColor Cyan
        }
    }
}

if (-not [string]::IsNullOrWhiteSpace($GoogleClientJson)) {
    if (-not (Test-Path $GoogleClientJson)) {
        throw "Berkas JSON tidak ditemukan: $GoogleClientJson"
    }
    $parsed = Get-Content -Raw -Path $GoogleClientJson | ConvertFrom-Json
    $node = if ($parsed.installed) { $parsed.installed } elseif ($parsed.web) { $parsed.web } else { $parsed }
    if (-not $node.client_id) {
        throw "Field client_id tidak ditemukan di $GoogleClientJson"
    }
    $env:STAYPRO_GOOGLE_CLIENT_ID = [string]$node.client_id
    $env:STAYPRO_GOOGLE_CLIENT_SECRET = if ($node.client_secret) { [string]$node.client_secret } else { "" }
    Write-Host "[Stay Pro Android] Google OAuth Client ID ditanamkan ke BuildConfig APK (mode 1-klik Login Google aktif)." -ForegroundColor Green
} else {
    Write-Host "[Stay Pro Android] Membangun APK tanpa Client ID tertanam (bisa impor JSON dari dalam aplikasi)." -ForegroundColor Yellow
}

Push-Location $androidDir
try {
    Write-Host "[Stay Pro Android] Menjalankan unit test JVM & membangun APK (testDebugUnitTest assembleDebug)..." -ForegroundColor Cyan
    & .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Unit test atau build APK Android gagal" }

    $apkSrc = Join-Path $androidDir "app\build\outputs\apk\debug\app-debug.apk"
    if (-not (Test-Path $apkSrc)) {
        throw "Berkas APK tidak ditemukan di $apkSrc"
    }
    $rootApk = Join-Path $repoRoot "Stay Pro.apk"
    Copy-Item -Path $apkSrc -Destination $rootApk -Force
    $sizeMb = [math]::Round((Get-Item $rootApk).Length / 1MB, 2)
    Write-Host "[Stay Pro Android] Build APK selesai & disalin paling depan: $rootApk ($sizeMb MB)" -ForegroundColor Green
} finally {
    Pop-Location
    Remove-Item Env:\STAYPRO_GOOGLE_CLIENT_ID -ErrorAction SilentlyContinue
    Remove-Item Env:\STAYPRO_GOOGLE_CLIENT_SECRET -ErrorAction SilentlyContinue
}
