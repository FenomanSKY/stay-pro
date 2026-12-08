# [Diubah oleh Gemini - 2026-12-08] Skrip build Dual-Edition Stay Pro Android Signed Release APK (Standard bebas Play Protect + Full AccessibilityService + PowerShell 5.1)
param(
    [string]$GoogleClientJson = "",
    [switch]$DebugBuild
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
    if ($parsed.installed) {
        $node = $parsed.installed
    } elseif ($parsed.web) {
        $node = $parsed.web
    } else {
        $node = $parsed
    }
    if (-not $node.client_id) {
        throw "Field client_id tidak ditemukan di $GoogleClientJson"
    }
    $env:STAYPRO_GOOGLE_CLIENT_ID = [string]$node.client_id
    if ($node.client_secret) {
        $env:STAYPRO_GOOGLE_CLIENT_SECRET = [string]$node.client_secret
    } else {
        $env:STAYPRO_GOOGLE_CLIENT_SECRET = ""
    }
    Write-Host "[Stay Pro Android] Google OAuth Client ID ditanamkan ke BuildConfig APK (mode 1-klik Login Google aktif)." -ForegroundColor Green
} else {
    Write-Host "[Stay Pro Android] Membangun APK tanpa Client ID tertanam (bisa impor JSON dari dalam aplikasi)." -ForegroundColor Yellow
}

# 4. Siapkan Release Keystore permanen di luar repo Git (%USERPROFILE%\.staypro-keys\)
$keysDir = Join-Path $env:USERPROFILE ".staypro-keys"
$keystorePath = Join-Path $keysDir "staypro-release.jks"
$credPath = Join-Path $keysDir "signing.env.json"

if (-not $DebugBuild) {
    if (-not (Test-Path $keysDir)) {
        New-Item -ItemType Directory -Path $keysDir -Force | Out-Null
    }
    if (-not (Test-Path $keystorePath) -or -not (Test-Path $credPath)) {
        Write-Host "[Stay Pro Android] Membuat Release Keystore permanen di $keystorePath (di luar Git)..." -ForegroundColor Cyan
        $rng = New-Object System.Security.Cryptography.RNGCryptoServiceProvider
        $bytes = New-Object byte[] 24
        $rng.GetBytes($bytes)
        $genPass = [Convert]::ToBase64String($bytes) -replace '[^A-Za-z0-9]', 'A'
        $alias = "staypro-release"

        if (Test-Path $keystorePath) { Remove-Item $keystorePath -Force }
        $keytool = Join-Path $env:JAVA_HOME "bin\keytool.exe"
        & $keytool -genkeypair -v `
            -keystore $keystorePath `
            -storetype PKCS12 `
            -alias $alias `
            -keyalg RSA `
            -keysize 2048 `
            -sigalg SHA256withRSA `
            -validity 10000 `
            -storepass $genPass `
            -keypass $genPass `
            -dname "CN=Stay Pro Open Source, OU=FenomanSKY, O=Stay Pro, L=Indonesia, C=ID"
        if ($LASTEXITCODE -ne 0) { throw "keytool gagal membuat release keystore" }

        $credObj = @{
            keystore_path = $keystorePath
            store_password = $genPass
            key_alias = $alias
            key_password = $genPass
        }
        $credObj | ConvertTo-Json | Set-Content -Path $credPath -Encoding UTF8
    }

    $cred = Get-Content -Raw -Path $credPath | ConvertFrom-Json
    $env:STAYPRO_KEYSTORE_PATH = [string]$cred.keystore_path
    $env:STAYPRO_KEYSTORE_PASSWORD = [string]$cred.store_password
    $env:STAYPRO_KEY_ALIAS = [string]$cred.key_alias
    $env:STAYPRO_KEY_PASSWORD = [string]$cred.key_password
}

Push-Location $androidDir
try {
    if ($DebugBuild) {
        Write-Host "[Stay Pro Android] Menjalankan unit test & build Debug (Standard + Full)..." -ForegroundColor Cyan
        & .\gradlew.bat testStandardDebugUnitTest testFullDebugUnitTest assembleStandardDebug assembleFullDebug --no-daemon
        if ($LASTEXITCODE -ne 0) { throw "Unit test atau build Debug APK gagal" }
        $stdSrc = Join-Path $androidDir "app\build\outputs\apk\standard\debug\app-standard-debug.apk"
        $fullSrc = Join-Path $androidDir "app\build\outputs\apk\full\debug\app-full-debug.apk"
    } else {
        Write-Host "[Stay Pro Android] Menjalankan unit test & build Signed Release (Standard + Full)..." -ForegroundColor Cyan
        & .\gradlew.bat testStandardDebugUnitTest testFullDebugUnitTest assembleStandardRelease assembleFullRelease --no-daemon
        if ($LASTEXITCODE -ne 0) { throw "Unit test atau build Signed Release APK gagal" }
        $stdSrc = Join-Path $androidDir "app\build\outputs\apk\standard\release\app-standard-release.apk"
        $fullSrc = Join-Path $androidDir "app\build\outputs\apk\full\release\app-full-release.apk"
    }

    if (-not (Test-Path $stdSrc)) { throw "Standard APK tidak ditemukan: $stdSrc" }
    if (-not (Test-Path $fullSrc)) { throw "Full APK tidak ditemukan: $fullSrc" }

    $rootStdApk = Join-Path $repoRoot "Stay Pro (Standard).apk"
    $rootFullApk = Join-Path $repoRoot "Stay Pro.apk"
    Copy-Item -Path $stdSrc -Destination $rootStdApk -Force
    Copy-Item -Path $fullSrc -Destination $rootFullApk -Force

    $btDir = Get-ChildItem -Path (Join-Path $sdkDir "build-tools") -Directory |
        Sort-Object Name -Descending |
        Select-Object -First 1
    $apksigner = if ($btDir) { Join-Path $btDir.FullName "apksigner.bat" } else { "" }
    $aapt2 = if ($btDir) { Join-Path $btDir.FullName "aapt2.exe" } else { "" }

    foreach ($pair in @(
        @{ Label = "STANDARD (Bebas Play Protect)"; Path = $rootStdApk; RequireNoAcc = $true },
        @{ Label = "FULL (Accessibility + HUD)"; Path = $rootFullApk; RequireNoAcc = $false }
    )) {
        $p = $pair.Path
        $mb = [math]::Round((Get-Item $p).Length / 1MB, 2)
        $sha = (Get-FileHash -Path $p -Algorithm SHA256).Hash.ToLowerInvariant()
        Write-Host ""
        Write-Host "=== $($pair.Label) ===" -ForegroundColor Green
        Write-Host "  File   : $p ($mb MB)"
        Write-Host "  SHA-256: $sha"
        if ($apksigner -and (Test-Path $apksigner)) {
            & $apksigner verify --print-certs $p
            if ($LASTEXITCODE -ne 0) { throw "Verifikasi apksigner gagal untuk $p" }
        }
        if ($aapt2 -and (Test-Path $aapt2)) {
            $perms = (& $aapt2 dump permissions $p | Out-String)
            $manifestXml = (& $aapt2 dump xmltree $p --file AndroidManifest.xml | Out-String)
            Write-Host "  Izin APK:"
            $perms.Trim() -split "`n" | ForEach-Object { Write-Host "    $_" }
            if ($pair.RequireNoAcc) {
                if ($manifestXml -match "BIND_ACCESSIBILITY_SERVICE|DoomscrollAccessibilityService|SYSTEM_ALERT_WINDOW") {
                    throw "PELANGGARAN KEAMANAN: Standard APK masih mengandung AccessibilityService atau SYSTEM_ALERT_WINDOW!"
                }
                Write-Host "  [AUDIT STANDARD OK] 0 BIND_ACCESSIBILITY_SERVICE, 0 SYSTEM_ALERT_WINDOW!" -ForegroundColor Green
            }
        }
    }
} finally {
    Pop-Location
    Remove-Item Env:\STAYPRO_GOOGLE_CLIENT_ID -ErrorAction SilentlyContinue
    Remove-Item Env:\STAYPRO_GOOGLE_CLIENT_SECRET -ErrorAction SilentlyContinue
    Remove-Item Env:\STAYPRO_KEYSTORE_PATH -ErrorAction SilentlyContinue
    Remove-Item Env:\STAYPRO_KEYSTORE_PASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:\STAYPRO_KEY_ALIAS -ErrorAction SilentlyContinue
    Remove-Item Env:\STAYPRO_KEY_PASSWORD -ErrorAction SilentlyContinue
}
