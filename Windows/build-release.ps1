# [Diubah oleh Gemini - 2026-12-07] Skrip build rilis Stay Pro Windows + paket ZIP Browser Extension MV3 (PowerShell 5.1 kompatibel)
param(
    [string]$GoogleClientJson = ""
)

$ErrorActionPreference = "Stop"

# Auto-detect client_secret*.json terbaru di folder Downloads jika parameter tidak diisi
if ([string]::IsNullOrWhiteSpace($GoogleClientJson)) {
    $dlDir = Join-Path $env:USERPROFILE "Downloads"
    if (Test-Path $dlDir) {
        $latest = Get-ChildItem -Path $dlDir -Filter "client_secret*.json" -File |
            Sort-Object LastWriteTime -Descending |
            Select-Object -First 1
        if ($latest) {
            $GoogleClientJson = $latest.FullName
            Write-Host "[Stay Pro] Mendeteksi Google OAuth JSON di Downloads: $($latest.Name)" -ForegroundColor Cyan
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
    Write-Host "[Stay Pro] Google OAuth Client ID ditanamkan ke build rilis (mode 1-klik Login Google aktif)." -ForegroundColor Green
} else {
    Write-Host "[Stay Pro] Membangun tanpa Client ID tertanam (pengguna dapat mengimpor client_secret.json di aplikasi)." -ForegroundColor Yellow
}

Get-Process -Name "stay-pro","Stay Pro" -ErrorAction SilentlyContinue | Stop-Process -Force

$repoRoot = Split-Path -Parent $PSScriptRoot
$desktopDir = Join-Path $PSScriptRoot "desktop"
$extDir = Join-Path $PSScriptRoot "extension"
$distDir = Join-Path $PSScriptRoot "dist"

# 1. Uji unit Extension MV3
$extTest = Join-Path $extDir "tests\detector.test.mjs"
node --test $extTest
if ($LASTEXITCODE -ne 0) { throw "Unit test Extension MV3 gagal" }

Push-Location $desktopDir
try {
    # 2. Uji unit frontend Desktop
    npm run test:unit
    if ($LASTEXITCODE -ne 0) { throw "Unit test frontend gagal" }

    # 3. Uji unit Rust + Clippy strict
    Push-Location (Join-Path $desktopDir "src-tauri")
    try {
        cargo test --lib
        if ($LASTEXITCODE -ne 0) { throw "Unit test Rust gagal" }

        cargo clippy --all-targets -- -D warnings
        if ($LASTEXITCODE -ne 0) { throw "Cargo clippy menemukan warning" }
    } finally {
        Pop-Location
    }

    # 4. Build rilis native Stay Pro.exe
    npx tauri build --no-bundle
    if ($LASTEXITCODE -ne 0) { throw "Build Tauri gagal" }

    $exe = Join-Path $desktopDir "src-tauri\target\release\stay-pro.exe"
    $rootExe = Join-Path $repoRoot "Stay Pro.exe"
    Copy-Item -Path $exe -Destination $rootExe -Force
    $sizeMb = [math]::Round((Get-Item $rootExe).Length / 1MB, 2)
    Write-Host "[Stay Pro] Build Desktop selesai & disalin paling depan: $rootExe ($sizeMb MB)" -ForegroundColor Green

    # 5. Kemas paket ZIP Browser Extension MV3 (tanpa folder tests/)
    if (-not (Test-Path $distDir)) {
        New-Item -ItemType Directory -Path $distDir -Force | Out-Null
    }
    $extZip = Join-Path $distDir "Stay-Pro-Extension.zip"
    if (Test-Path $extZip) { Remove-Item $extZip -Force }

    $stageDir = Join-Path $distDir "_ext_stage"
    if (Test-Path $stageDir) { Remove-Item $stageDir -Recurse -Force }
    New-Item -ItemType Directory -Path $stageDir -Force | Out-Null
    try {
        Copy-Item -Path (Join-Path $extDir "manifest.json") -Destination $stageDir -Force
        Copy-Item -Path (Join-Path $extDir "icons") -Destination $stageDir -Recurse -Force
        Copy-Item -Path (Join-Path $extDir "mascot") -Destination $stageDir -Recurse -Force
        Copy-Item -Path (Join-Path $extDir "src") -Destination $stageDir -Recurse -Force
        Compress-Archive -Path (Join-Path $stageDir "*") -DestinationPath $extZip -Force
    } finally {
        if (Test-Path $stageDir) { Remove-Item $stageDir -Recurse -Force }
    }
    $zipKb = [math]::Round((Get-Item $extZip).Length / 1KB, 1)
    Write-Host "[Stay Pro] Paket Browser Extension MV3 siap rilis: $extZip ($zipKb KB)" -ForegroundColor Green
} finally {
    Pop-Location
    # Bersihkan variabel environment dari sesi ini
    Remove-Item Env:\STAYPRO_GOOGLE_CLIENT_ID -ErrorAction SilentlyContinue
    Remove-Item Env:\STAYPRO_GOOGLE_CLIENT_SECRET -ErrorAction SilentlyContinue
}
