# Arbeitet alle Suchaufträge aus searches.txt ab und speichert neue Stellen in der Datenbank.
# Wird von start-all.ps1 in einem eigenen Fenster gestartet, geht aber auch allein:
#   .\run-searches.ps1
$ErrorActionPreference = 'Stop'
$python = Join-Path $PSScriptRoot '.venv\Scripts\python.exe'
$searchFile = Join-Path $PSScriptRoot 'searches.txt'

if (-not (Test-Path $python)) {
    Write-Host 'Die venv fehlt. Einrichten wie in job_search\README.md beschrieben.' -ForegroundColor Red
    exit 1
}
if (-not (Test-Path $searchFile)) {
    Write-Host 'searches.txt fehlt. Kopiere searches.example.txt nach searches.txt und trag deine Suchen ein.' -ForegroundColor Red
    exit 1
}

# -Encoding UTF8, sonst liest PowerShell 5.1 Umlaute wie in "Köln" falsch
$searches = Get-Content $searchFile -Encoding UTF8 | Where-Object { $_.Trim() -and -not $_.TrimStart().StartsWith('#') }
$failed = 0
Set-Location $PSScriptRoot
foreach ($line in $searches) {
    $parts = $line.Split(';') | ForEach-Object { $_.Trim() }
    if ($parts.Count -ne 3 -or -not ($parts[2] -match '^\d+$')) {
        Write-Host "Zeile übersprungen, erwartet 'Suchbegriff; Ort; Umkreis': $line" -ForegroundColor Yellow
        $failed++
        continue
    }
    $query, $location, $radius = $parts
    Write-Host "==> $query in $location ($radius km)" -ForegroundColor Cyan
    & $python -m job_search $query --location $location --radius $radius
    if ($LASTEXITCODE -ne 0) { $failed++ }
}

Write-Host ''
if ($failed -eq 0) {
    Write-Host "Fertig: $($searches.Count) Suche(n) ohne Fehler. Das Fenster kann geschlossen werden." -ForegroundColor Green
} else {
    Write-Host "Fertig, aber $failed von $($searches.Count) Suche(n) mit Fehler (siehe oben)." -ForegroundColor Yellow
    exit 1
}
