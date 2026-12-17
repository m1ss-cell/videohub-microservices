[CmdletBinding()]
param(
    [string]$EcsIp = '<YOUR_ECS_IP>',
    [string]$PostgresPassword = 'change_me_postgres_password',
    [switch]$SkipBuild,
    [switch]$SkipDbDump
)

$ErrorActionPreference = 'Stop'
$deployDir = $PSScriptRoot
$root = Split-Path -Parent $deployDir
$staging = Join-Path $deployDir '.staging'
$appsOut = Join-Path $staging 'apps'
$cfgOut  = Join-Path $staging 'config'
$webOut  = Join-Path $staging 'web\dist'
$dbOut   = Join-Path $staging 'db'

function Write-LfFile([string]$Path, [string]$Content) {
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($Path, ($Content -replace "`r`n", "`n"), $utf8NoBom)
}

Write-Host "=== Preparing VideoHub ECS deployment bundle in $staging ==="
if (Test-Path -LiteralPath $staging) {
    Remove-Item -LiteralPath $staging -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $appsOut, $cfgOut, $webOut, $dbOut | Out-Null

$services = @('hub-user', 'hub-video', 'hub-media-worker', 'hub-community', 'hub-analytics', 'hub-business', 'hub-gateway')

# 1. Build 7 microservice JARs
if (-not $SkipBuild) {
    Write-Host "`n[1/5] Building 7 microservice JARs (mvnw clean package -DskipTests)..."
    Push-Location $root
    try {
        & "$root\mvnw.cmd" -q clean package spring-boot:repackage -DskipTests
        if ($LASTEXITCODE -ne 0) { throw "Maven package failed." }
    } finally { Pop-Location }

    Write-Host "`n[2/5] Building Vue frontend (npm run build)..."
    Push-Location (Join-Path $root 'Video')
    try {
        & npm run build
        if ($LASTEXITCODE -ne 0) { throw "Frontend npm run build failed." }
    } finally { Pop-Location }
} else {
    Write-Host "`n[1-2/5] SkipBuild specified: reusing existing target JARs and Video/dist."
}

foreach ($svc in $services) {
    $jar = Get-ChildItem -Path (Join-Path $root "$svc\target") -Filter "$svc-*.jar" -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notmatch '\.original$' } | Select-Object -First 1
    if (-not $jar) { throw "JAR not found for $svc under $root\$svc\target" }
    Copy-Item -LiteralPath $jar.FullName -Destination (Join-Path $appsOut "$svc.jar")
    Write-Host "  Staged $($jar.Name) -> apps/$svc.jar"
}

$distDir = Join-Path $root 'Video\dist'
if (-not (Test-Path -LiteralPath $distDir)) { throw "Frontend dist not found at $distDir" }
Copy-Item -Path "$distDir\*" -Destination $webOut -Recurse -Force
Write-Host "  Staged Video/dist -> web/dist"

# 3. Export local PostgreSQL roles & video_hub database
if (-not $SkipDbDump) {
    Write-Host "`n[3/5] Exporting local PostgreSQL (127.0.0.1:55432) roles and video_hub database..."
    $pgBin = 'C:\Program Files\PostgreSQL\18\bin'
    $pgDumpAll = Join-Path $pgBin 'pg_dumpall.exe'
    $pgDump    = Join-Path $pgBin 'pg_dump.exe'
    if (-not (Test-Path -LiteralPath $pgDump)) {
        throw "pg_dump.exe not found at $pgDump"
    }

    # Ensure local PostgreSQL is running
    $pgTest = New-Object Net.Sockets.TcpClient
    $pgUp = $false
    try { $pgUp = $pgTest.ConnectAsync('127.0.0.1', 55432).Wait(400) -and $pgTest.Connected }
    catch { $pgUp = $false }
    finally { $pgTest.Dispose() }
    if (-not $pgUp) {
        Write-Host "  Local PostgreSQL (55432) is stopped; starting it temporarily..."
        & "$root\Start-VideoHubIdea.ps1" -ServicesOnly
    }

    # Read local postgres superuser password from VideoHub-Local
    $pgRuntime = Join-Path $env:LOCALAPPDATA 'VideoHub-Local'
    if (-not (Test-Path -LiteralPath (Join-Path $pgRuntime 'postgres-password'))) {
        $pgRuntime = Join-Path $env:LOCALAPPDATA 'Packages\OpenAI.Codex_2p2nqsd0c76g0\LocalCache\Local\VideoHub-Local'
    }
    $pgPassFile = Join-Path $pgRuntime 'postgres-password'
    if (Test-Path -LiteralPath $pgPassFile) {
        $env:PGPASSWORD = (Get-Content -LiteralPath $pgPassFile -Raw).Trim()
    }
    try {
        & $pgDumpAll -w -h 127.0.0.1 -p 55432 -U postgres --globals-only -f (Join-Path $dbOut 'globals.sql')
        if ($LASTEXITCODE -ne 0) { throw "pg_dumpall failed." }
        & $pgDump -w -h 127.0.0.1 -p 55432 -U postgres -d video_hub -Fc -f (Join-Path $dbOut 'video_hub.dump')
        if ($LASTEXITCODE -ne 0) { throw "pg_dump failed." }
    } finally {
        Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    }
    Write-Host "  Exported db/globals.sql and db/video_hub.dump"
} else {
    Write-Host "`n[3/5] SkipDbDump specified."
}

# 4. Generate Linux-adapted config/*.properties and .env (secrets never printed)
Write-Host "`n[4/5] Generating Linux-adapted service configs and .env..."
$localSvcCfgDir = Join-Path $env:USERPROFILE '.videohub\cloud\services'
foreach ($svc in $services) {
    $src = Join-Path $localSvcCfgDir "$svc.properties"
    if (-not (Test-Path -LiteralPath $src)) {
        throw "Local service config not found: $src"
    }
    $lines = Get-Content -LiteralPath $src
    $outLines = New-Object System.Collections.Generic.List[string]
    foreach ($line in $lines) {
        if ($line -match '^spring\.cloud\.nacos\.discovery\.(username|password)=') { continue }
        if ($line -match '^spring\.cloud\.nacos\.discovery\.namespace=') {
            $outLines.Add('spring.cloud.nacos.discovery.namespace=')
            continue
        }
        if ($line -match '^videohub\.ffmpeg\.path=') {
            $outLines.Add('videohub.ffmpeg.path=/usr/bin/ffmpeg')
            continue
        }
        if ($line -match '^videohub\.ffprobe\.path=') {
            $outLines.Add('videohub.ffprobe.path=/usr/bin/ffprobe')
            continue
        }
        $outLines.Add($line)
    }
    Write-LfFile (Join-Path $cfgOut "$svc.properties") ($outLines -join "`n")
}

# Decrypt local OSS credentials into staging/.env (for ECS /opt/videohub/.env)
$ossId = ''
$ossSecret = ''
$localRuntime = Join-Path $env:LOCALAPPDATA 'VideoHub-Local'
if (-not (Test-Path -LiteralPath (Join-Path $localRuntime 'oss-credentials.json'))) {
    $localRuntime = Join-Path $env:LOCALAPPDATA 'Packages\OpenAI.Codex_2p2nqsd0c76g0\LocalCache\Local\VideoHub-Local'
}
$ossCredFile = Join-Path $localRuntime 'oss-credentials.json'
if (Test-Path -LiteralPath $ossCredFile) {
    $credentials = Get-Content -LiteralPath $ossCredFile -Raw | ConvertFrom-Json
    $ossId = [System.Net.NetworkCredential]::new('', (ConvertTo-SecureString $credentials.id)).Password
    $ossSecret = [System.Net.NetworkCredential]::new('', (ConvertTo-SecureString $credentials.secret)).Password
}

$envContent = @"
POSTGRES_PASSWORD=$PostgresPassword
OSS_ACCESS_KEY_ID=$ossId
OSS_ACCESS_KEY_SECRET=$ossSecret
"@
Write-LfFile (Join-Path $staging '.env') $envContent
Write-Host "  Generated .env (with Aliyun OSS credentials) and 7 Linux config/*.properties"

# 5. Copy deploy scripts with LF line endings
Write-Host "`n[5/5] Copying docker-compose.yml, nginx.conf, and shell scripts (LF normalized)..."
foreach ($f in @('docker-compose.yml', 'nginx.conf', 'start-services.sh', 'stop-services.sh', 'restore-db.sh')) {
    $raw = Get-Content -LiteralPath (Join-Path $deployDir $f) -Raw
    Write-LfFile (Join-Path $staging $f) $raw
}

# Create a single compressed tar.gz for fast upload to ECS
$bundlePath = Join-Path $deployDir 'videohub-ecs-bundle.tar.gz'
if (Test-Path -LiteralPath $bundlePath) { Remove-Item -LiteralPath $bundlePath -Force }
Push-Location $staging
try {
    & tar -czf $bundlePath .
    if ($LASTEXITCODE -ne 0) { throw "tar failed." }
} finally { Pop-Location }

$sizeMB = [Math]::Round((Get-Item $bundlePath).Length / 1MB, 1)
Write-Host ""
Write-Host "========================================================================"
Write-Host "  Bundle ready: $bundlePath ($sizeMB MB)"
Write-Host "========================================================================"
Write-Host "Next steps:"
Write-Host "  1) Upload bundle to ECS (run in Windows PowerShell):"
Write-Host "     scp `"$bundlePath`" root@${EcsIp}:/opt/videohub/"
Write-Host ""
Write-Host "  2) Extract & launch on ECS (run in ECS Workbench / SSH):"
Write-Host "     cd /opt/videohub && tar -xzf videohub-ecs-bundle.tar.gz && chmod +x *.sh && chmod 600 .env"
Write-Host "     docker compose up -d"
Write-Host "     ./restore-db.sh"
Write-Host "     ./start-services.sh"
