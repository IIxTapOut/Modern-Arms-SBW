@echo off
rem Startet Mosslorn-holen.ps1 (lädt die Karte Mosslorn von der Seite des Autors und entpackt sie in saves)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0Mosslorn-holen.ps1" %*
