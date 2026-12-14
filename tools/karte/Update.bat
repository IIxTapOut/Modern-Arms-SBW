@echo off
rem Modern Arms SBW: Ein-Klick-Update. Liegt im Profilordner (Modrinth App: Profil -> drei Punkte -> Ordner oeffnen).
rem Holt die aktuelle Liste von GitHub und laedt nur, was sich geaendert hat. Vorher das Spiel schliessen.
rem "Update.bat leise" wartet am Ende nicht auf eine Taste (fuer den Pre-Launch-Hook der Modrinth App).
cd /d "%~dp0"
set "SKRIPT=%TEMP%\masbw-update.ps1"
powershell -NoProfile -ExecutionPolicy Bypass -Command "[Net.ServicePointManager]::SecurityProtocol='Tls12'; $ProgressPreference='SilentlyContinue'; Invoke-WebRequest -UseBasicParsing 'https://raw.githubusercontent.com/IIxTapOut/Modern-Arms-SBW/main/tools/update/Update.ps1' -OutFile $env:SKRIPT"
if errorlevel 1 (
  echo Update-Skript konnte nicht geladen werden. Internet da?
  if /i not "%~1"=="leise" pause
  exit /b 1
)
powershell -NoProfile -ExecutionPolicy Bypass -File "%SKRIPT%" -Ordner "%~dp0."
set "ERG=%ERRORLEVEL%"
if /i not "%~1"=="leise" pause
exit /b %ERG%
