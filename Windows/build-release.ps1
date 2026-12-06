# [Diubah oleh Gemini - 2026-12-06] Skrip build rilis Stay Pro Windows (menanamkan Google OAuth Client ID ke .exe tanpa menyimpan file rahasia di repo Git)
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
    $node = if ($parsed.installed) { $parsed.installed } elseif ($parsed.web) { $parsed.web } else { $parsed }
    if (-not $node.client_id) {
        throw "Field client_id tidak ditemukan di $GoogleClientJson"
    }
    $env:STAYPRO_GOOGLE_CLIENT_ID = [string]$node.client_id
    $env:STAYPRO_GOOGLE_CLIENT_SECRET = if ($node.client_secret) { [string]$node.client_secret } else { "" }
    Write-Host "[Stay Pro] Google OAuth Client ID ditanamkan ke build rilis (mode 1-klik Login Google aktif)." -ForegroundColor Green
} else {
    Write-Host "[Stay Pro] Membangun tanpa Client ID tertanam (pengguna dapat mengimpor client_secret.json di aplikasi)." -ForegroundColor Yellow
}

Get-Process -Name "stay-pro","Stay Pro" -ErrorAction SilentlyContinue | Stop-Process -Force

$repoRoot = Split-Path -Parent $PSScriptRoot
$desktopDir = Join-Path $PSScriptRoot "desktop"
Push-Location $desktopDir
try {
    npm run test:unit
    if ($LASTEXITCODE -ne 0) { throw "Unit test frontend gagal" }

    Push-Location (Join-Path $desktopDir "src-tauri")
    try {
        cargo test --lib
        if ($LASTEXITCODE -ne 0) { throw "Unit test Rust gagal" }
    } finally {
        Pop-Location
    }

    npx tauri build --no-bundle
    if ($LASTEXITCODE -ne 0) { throw "Build Tauri gagal" }

    $exe = Join-Path $desktopDir "src-tauri\target\release\stay-pro.exe"
    $rootExe = Join-Path $repoRoot "Stay Pro.exe"
    Copy-Item -Path $exe -Destination $rootExe -Force
    $sizeMb = [math]::Round((Get-Item $rootExe).Length / 1MB, 2)
    Write-Host "[Stay Pro] Build rilis selesai & disalin paling depan: $rootExe ($sizeMb MB)" -ForegroundColor Green
} finally {
    Pop-Location
    # Bersihkan variabel environment dari sesi ini
    Remove-Item Env:\STAYPRO_GOOGLE_CLIENT_ID -ErrorAction SilentlyContinue
    Remove-Item Env:\STAYPRO_GOOGLE_CLIENT_SECRET -ErrorAction SilentlyContinue
}
