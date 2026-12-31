# Startet Stellenlotse komplett: Docker, Datenbank, Mock-Service, API und Vue-Oberfläche.
# Außerdem holt es neue Stellen von der Arbeitsagentur (Suchen aus job_search\searches.txt).
# Was schon läuft, wird nicht noch einmal gestartet.
#
#   .\start-all.ps1                alles starten und den Browser öffnen
#   .\start-all.ps1 -NoBrowser     ohne Browser
#   .\start-all.ps1 -NoJobSearch   ohne neue Stellen zu holen
param([switch]$NoBrowser, [switch]$NoJobSearch)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$uiUrl = 'http://localhost:5173'
# /channels liest aus der Datenbank: Eine Antwort heißt, dass API und Datenbank zusammen laufen
$apiCheckUrl = 'http://localhost:8080/channels'

function Write-Step([string]$text) { Write-Host "==> $text" -ForegroundColor Cyan }

function Stop-WithError([string]$text) {
    Write-Host "FEHLER: $text" -ForegroundColor Red
    exit 1
}

function Test-Url([string]$url) {
    try {
        $null = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 5
        return $true
    } catch {
        return $false
    }
}

function Test-Docker {
    # Über cmd, weil PowerShell 5.1 umgeleitete Fehlerausgaben als eigene Fehler behandelt
    cmd /c 'docker info >nul 2>&1'
    return $LASTEXITCODE -eq 0
}

function Wait-Until([scriptblock]$condition, [int]$seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        if (& $condition) { return $true }
        Start-Sleep -Seconds 2
    }
    return $false
}

function Test-PortInUse([int]$port) {
    return [bool](Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue)
}

function Test-Jdk21([string]$path) {
    if (-not $path) { return $false }
    $release = Join-Path $path 'release'
    if (-not (Test-Path $release)) { return $false }
    return [bool](Select-String -Path $release -Pattern '^JAVA_VERSION="21[."]' -Quiet)
}

# Öffnet ein eigenes Fenster. -NoExit lässt es nach einem Absturz offen, damit die Meldung lesbar bleibt.
function Start-Window([string]$title, [string]$folder, [string]$command) {
    Start-Process powershell.exe -WorkingDirectory (Join-Path $root $folder) -ArgumentList @(
        '-NoExit', '-ExecutionPolicy', 'Bypass', '-Command',
        "`$Host.UI.RawUI.WindowTitle = '$title'; $command"
    )
}

# --- Voraussetzungen ---
if (-not (Test-Path (Join-Path $root '.env'))) {
    Stop-WithError 'Die Datei .env fehlt. Kopiere .env.example nach .env und trage Passwort und Token ein.'
}
foreach ($tool in 'docker', 'npm.cmd') {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) {
        Stop-WithError "'$tool' wurde nicht gefunden. Siehe Voraussetzungen in der README."
    }
}

# --- Docker, Datenbank und Mock-Service ---
if (-not (Test-Docker)) {
    $dockerDesktop = Join-Path $env:ProgramFiles 'Docker\Docker\Docker Desktop.exe'
    if (-not (Test-Path $dockerDesktop)) { Stop-WithError 'Docker läuft nicht. Bitte Docker starten.' }
    Write-Step 'Docker Desktop startet (kann ein paar Minuten dauern) ...'
    Start-Process $dockerDesktop
    if (-not (Wait-Until { Test-Docker } 240)) { Stop-WithError 'Docker ist nach 4 Minuten nicht bereit.' }
}

Write-Step 'Datenbank und Mock-Service ...'
docker compose --project-directory $root up -d
if ($LASTEXITCODE -ne 0) { Stop-WithError 'docker compose up ist fehlgeschlagen.' }

$databaseReady = Wait-Until {
    # Über TCP geprüft: Beim allerersten Start läuft kurz ein Hilfsserver, der nur den Socket bedient
    docker compose --project-directory $root exec -T db pg_isready -q -h 127.0.0.1
    $LASTEXITCODE -eq 0
} 60
if (-not $databaseReady) { Stop-WithError 'Die Datenbank antwortet nicht. Siehe: docker compose logs db' }

# --- Neue Stellen holen ---
# Läuft in einem eigenen Fenster neben API und Oberfläche her, braucht nur die Datenbank
if ($NoJobSearch) {
    Write-Step 'Stellensuche übersprungen (-NoJobSearch).'
} elseif (-not (Test-Path (Join-Path $root 'job_search\searches.txt'))) {
    Write-Step 'Stellensuche übersprungen: job_search\searches.txt fehlt (Vorlage: searches.example.txt).'
} else {
    Write-Step 'Stellensuche startet in einem eigenen Fenster ...'
    Start-Window 'Stellenlotse Stellensuche' 'job_search' '.\run-searches.ps1'
}

# --- API ---
if (Test-Url $apiCheckUrl) {
    Write-Step 'API läuft schon.'
} else {
    if (Test-PortInUse 8080) {
        Stop-WithError 'Port 8080 ist belegt, aber die API antwortet dort nicht richtig. Schau ins API-Fenster oder beende das andere Programm.'
    }
    if (-not (Test-Jdk21 $env:JAVA_HOME)) {
        # JAVA_HOME zeigt auf eine andere Version, z. B. in einem alten Terminal
        $jdk = Get-ChildItem (Join-Path $env:ProgramFiles 'Eclipse Adoptium') -Directory -ErrorAction SilentlyContinue |
            Where-Object { Test-Jdk21 $_.FullName } | Select-Object -Last 1
        if (-not $jdk) { Stop-WithError 'JDK 21 wurde nicht gefunden. Installieren oder JAVA_HOME darauf setzen.' }
        $env:JAVA_HOME = $jdk.FullName
    }
    Write-Step 'API startet in einem eigenen Fenster ...'
    Start-Window 'Stellenlotse API' 'api' '.\mvnw.cmd spring-boot:run'
}

# --- Oberfläche ---
if (Test-Url $uiUrl) {
    Write-Step 'Oberfläche läuft schon.'
} else {
    if (Test-PortInUse 5173) { Stop-WithError 'Port 5173 ist von einem anderen Programm belegt.' }
    Write-Step 'Oberfläche startet in einem eigenen Fenster ...'
    $command = 'npm.cmd run dev'
    if (-not (Test-Path (Join-Path $root 'frontend-vue\node_modules'))) {
        $command = "npm.cmd install; if (`$?) { $command }"
    }
    Start-Window 'Stellenlotse Oberfläche' 'frontend-vue' $command
}

# --- Warten, bis alles antwortet ---
Write-Step 'Warte, bis alles bereit ist ...'
if (-not (Wait-Until { Test-Url $apiCheckUrl } 180)) {
    Stop-WithError 'Die API antwortet nicht. Schau ins API-Fenster; bei einer neuen Datenbank fehlt evtl. noch das Schema (siehe README).'
}
if (-not (Wait-Until { Test-Url $uiUrl } 120)) {
    Stop-WithError 'Die Oberfläche antwortet nicht. Schau ins Fenster der Oberfläche.'
}

Write-Host ''
Write-Host 'Alles läuft.' -ForegroundColor Green
Write-Host "  Oberfläche: $uiUrl"
Write-Host '  API:        http://localhost:8080/swagger-ui.html'
Write-Host 'Beenden: in den beiden Fenstern Strg+C drücken. Datenbank anhalten: docker compose stop'
if (-not $NoBrowser) { Start-Process $uiUrl }
