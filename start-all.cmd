@echo off
rem Zum Doppelklicken: startet start-all.ps1 und zeigt am Ende das Ergebnis an.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-all.ps1" %*
pause
