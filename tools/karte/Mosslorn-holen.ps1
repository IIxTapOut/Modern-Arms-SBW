# Lädt die Karte "Mosslorn" (Planet Minecraft) von der offiziellen Google-Drive-Freigabe des Autors und
# entpackt sie in den saves-Ordner. Die Karte selbst liegt nicht in diesem Paket: Der Autor erlaubt das Weitergeben
# der Welt nicht, nur das Herunterladen von seiner Seite. https://www.planetminecraft.com/project/mosslorn/
#
# Aufruf: Mosslorn-holen.bat doppelklicken. Oder in PowerShell:
#   .\Mosslorn-holen.ps1                      -> %APPDATA%\.minecraft\saves\Mosslorn
#   .\Mosslorn-holen.ps1 -Saves "D:\Pfad\zu\saves"   (z. B. der saves-Ordner einer CurseForge- oder Prism-Instanz)

param(
    [string]$Saves = "",
    [string]$Name = "Mosslorn"
)

$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"   # der Fortschrittsbalken von Invoke-WebRequest bremst große Downloads stark
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

# Version für Java 1.20 bis 1.20.6 (passt zu Minecraft 1.20.1), etwa 550 MB
$DateiId = "1qtO2RXSSyv2U3cDzH8oRjTnnlsY0ootW"
$Url = "https://drive.usercontent.google.com/download?id=$DateiId&export=download&confirm=t"

# Was nicht in den Spielstand gehört: Distant-Horizons-Zwischenspeicher (225 MB, baut sich selbst neu auf),
# Spielerdaten und Fortschritte des Autors, Server-Dateien und die Übersichtskarten-Bilder
$Weglassen = @("DistantHorizons.sqlite", "playerdata/", "stats/", "advancements/", "session.lock", "uid.dat",
               "paper-world.yml", "CLICKME")

if ($Saves -eq "") {
    # Liegt das Skript in einem Profil (daneben ein mods-Ordner, so legt es das Modrinth-Paket ab), dann dessen saves.
    # Sonst ein Modrinth-App-Profil mit dem Addon, sonst der normale Launcher.
    $standard = Join-Path $env:APPDATA ".minecraft\saves"
    if (Test-Path (Join-Path $PSScriptRoot "mods")) {
        $standard = Join-Path $PSScriptRoot "saves"
    } else {
        $profile = Get-ChildItem (Join-Path $env:APPDATA "ModrinthApp\profiles") -Directory -ErrorAction SilentlyContinue |
            Where-Object { Get-ChildItem (Join-Path $_.FullName "mods") -Filter "masbw-*.jar" -ErrorAction SilentlyContinue } |
            Select-Object -First 1
        if ($profile) { $standard = Join-Path $profile.FullName "saves" }
    }
    Write-Host "Wohin soll die Karte? Enter = $standard"
    Write-Host "(Für eine andere Instanz deren saves-Ordner angeben.)"
    $eingabe = Read-Host "saves-Ordner"
    $Saves = if ($eingabe.Trim() -eq "") { $standard } else { $eingabe.Trim().Trim('"') }
}
New-Item -ItemType Directory -Force -Path $Saves | Out-Null
$Ziel = Join-Path $Saves $Name
if (Test-Path $Ziel) {
    Write-Host "$Ziel gibt es schon. Zum Neuladen den Ordner vorher löschen oder umbenennen." -ForegroundColor Yellow
    Read-Host "Enter zum Beenden"
    exit 1
}

$Zip = Join-Path $env:TEMP "Mosslorn-1.20.zip"
if (-not (Test-Path $Zip) -or (Get-Item $Zip).Length -lt 500MB) {
    Write-Host "Lade Mosslorn herunter (etwa 550 MB, das dauert ein paar Minuten) ..."
    $curl = Get-Command curl.exe -ErrorAction SilentlyContinue
    if ($curl) {
        & curl.exe -L --fail --progress-bar -o $Zip $Url
        if ($LASTEXITCODE -ne 0) { throw "Download fehlgeschlagen (curl $LASTEXITCODE)" }
    } else {
        Invoke-WebRequest -Uri $Url -OutFile $Zip -UseBasicParsing
    }
}
$groesse = (Get-Item $Zip).Length
if ($groesse -lt 100MB) {
    Remove-Item $Zip
    throw "Google Drive hat statt der Karte nur $groesse Bytes geliefert (vermutlich eine Hinweisseite). Die Karte dann von Hand laden: https://www.planetminecraft.com/project/mosslorn/"
}

Write-Host "Entpacke nach $Ziel ..."
# Im Zip steckt alles in einem Ordner "§aMosslorn v4.0_java1.20-1.20.6": den lassen wir weg, damit der Spielstand
# einen sauberen Namen hat
$zip = [System.IO.Compression.ZipFile]::OpenRead($Zip)
try {
    foreach ($e in $zip.Entries) {
        $teile = $e.FullName -split "/", 2
        if ($teile.Count -lt 2 -or $teile[1] -eq "") { continue }
        $rest = $teile[1]
        if ($Weglassen | Where-Object { $rest.StartsWith($_) -or $rest.EndsWith($_) }) { continue }
        $pfad = Join-Path $Ziel ($rest -replace "/", "\")
        if ($rest.EndsWith("/")) { New-Item -ItemType Directory -Force -Path $pfad | Out-Null; continue }
        New-Item -ItemType Directory -Force -Path (Split-Path $pfad) | Out-Null
        [System.IO.Compression.ZipFileExtensions]::ExtractToFile($e, $pfad, $true)
    }
} finally {
    $zip.Dispose()
}
Remove-Item $Zip

# Ist The Lost Cities im Profil, entstehen außerhalb der Karte (neues Gelände) Endzeit-Städte: unser Profil "endzeit"
# (tallbuildings mit etwa einem Drittel der Städte, liegt im Paket unter config/lostcities/profiles). Fehlt es, das
# Profil "tallbuildings", wie es Keerdm's Zombie Apocalypse Essentials empfiehlt. Die Karte selbst bleibt, wie sie ist.
$mods = Join-Path (Split-Path $Saves) "mods"
if (Get-ChildItem $mods -Filter "lostcities-*.jar" -ErrorAction SilentlyContinue) {
    $sc = Join-Path $Ziel "serverconfig"
    New-Item -ItemType Directory -Force -Path $sc | Out-Null
    $lcProfil = "tallbuildings"
    if (Test-Path (Join-Path (Split-Path $Saves) "config\lostcities\profiles\endzeit.json")) { $lcProfil = "endzeit" }
    Set-Content -Path (Join-Path $sc "lostcities-server.toml") -Encoding ASCII -Value "[profiles]`r`n`tselectedProfile = `"$lcProfil`"`r`n"
    Write-Host "The Lost Cities: außerhalb der Karte entstehen Endzeit-Städte."
}

Write-Host ""
Write-Host "Fertig: $Ziel" -ForegroundColor Green
Write-Host "Beim ersten Start legt Modern Arms SBW Stadt, Brücken und das Wasser drumherum als Sperrzone fest:"
Write-Host "Dort entstehen keine Missionen, Außenposten oder Basen, und die Kisten bekommen Stadt-Beute."
Write-Host "Die Karte gehört ihrem Autor (Planet Minecraft) - bei Videos oder Servern bitte den Autor nennen."
Read-Host "Enter zum Beenden"
