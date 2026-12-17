# Modern Arms SBW: Ein-Klick-Update (gestartet von Update.bat im Profilordner).
# Liest pack/manifest.json aus dem GitHub-Repo, lädt fehlende oder geänderte Dateien (mit SHA-1-Prüfung) und löscht,
# was eine frühere Fassung mitgebracht hat und jetzt nicht mehr dazugehört. Eigene Mods, Welten, Einstellungen und
# Shader-Einstellungen bleiben unangetastet.
param([string]$Ordner = (Get-Location).Path)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$Liste = 'https://raw.githubusercontent.com/IIxTapOut/Modern-Arms-SBW/main/pack/manifest.json'

function Pfad([string]$p) { return Join-Path $Ordner ($p -replace '/', '\') }
function Sha1([string]$f) { return (Get-FileHash -Algorithm SHA1 -LiteralPath $f).Hash.ToLowerInvariant() }

Write-Host 'Modern Arms SBW: suche Updates ...'
$Ordner = (Resolve-Path -LiteralPath $Ordner).Path
if (-not (Test-Path (Join-Path $Ordner 'mods'))) {
    Write-Host "Hier ist kein mods-Ordner: $Ordner"
    Write-Host 'Update.bat gehoert in den Profilordner (Modrinth App: Profil -> drei Punkte -> Ordner oeffnen).'
    exit 1
}
try {
    $m = (Invoke-WebRequest -UseBasicParsing $Liste).Content | ConvertFrom-Json
} catch {
    Write-Host "Liste nicht erreichbar: $($_.Exception.Message)"
    exit 1
}

$neu = 0; $weg = 0; $fehler = 0; $hinweis = @()
foreach ($f in $m.files) {
    $ziel = Pfad $f.path
    if ((Test-Path -LiteralPath $ziel) -and ((Sha1 $ziel) -eq $f.sha1)) { continue }
    if ($f.extern) {
        # von der Seite des Autors (nicht in unserem Paket). Heißt $zielOrdner, nicht $ordner: PowerShell unterscheidet
        # keine Groß-/Kleinschreibung, $ordner wäre derselbe wie der Profilordner $Ordner.
        # Liegt dieselbe Datei schon unter anderem Namen da, nichts tun.
        $zielOrdner = Split-Path $ziel
        $schon = $false
        if (Test-Path -LiteralPath $zielOrdner) {
            foreach ($d in Get-ChildItem -LiteralPath $zielOrdner -File) {
                if ($d.Length -eq $f.size -and (Sha1 $d.FullName) -eq $f.sha1) { $schon = $true; break }
            }
        }
        if ($schon) { continue }
        Write-Host "  lade $($f.path) (von CurseForge)"
        New-Item -ItemType Directory -Force -Path $zielOrdner | Out-Null
        $tmp = "$ziel.laden"
        $ok = $false
        foreach ($u in @($f.urls)) {
            try {
                Invoke-WebRequest -UseBasicParsing -UserAgent 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)' $u -OutFile $tmp
                if ((Sha1 $tmp) -eq $f.sha1) { $ok = $true; break }
                Remove-Item -LiteralPath $tmp
            } catch {
                if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp }
            }
        }
        if ($ok) {
            Move-Item -Force -LiteralPath $tmp -Destination $ziel
            $neu++
        } else {
            $hinweis += "$($f.path): Download ging nicht. Bitte selbst laden: $($f.seite) und die Zip-Datei in den Ordner $zielOrdner legen."
        }
        continue
    }
    # Voreinstellungen (Shader): nur ersetzen, wenn sie noch eine frühere Voreinstellung sind, nie eigene Änderungen
    if (($null -ne $f.nurWennUnveraendert) -and (Test-Path -LiteralPath $ziel) -and -not (@($f.nurWennUnveraendert) -contains (Sha1 $ziel))) { continue }
    Write-Host "  lade $($f.path)"
    try {
        New-Item -ItemType Directory -Force -Path (Split-Path $ziel) | Out-Null
        $tmp = "$ziel.laden"
        Invoke-WebRequest -UseBasicParsing $f.url -OutFile $tmp
        if ((Sha1 $tmp) -ne $f.sha1) { Remove-Item -LiteralPath $tmp; throw 'Pruefsumme stimmt nicht' }
        Move-Item -Force -LiteralPath $tmp -Destination $ziel
        $neu++
    } catch {
        Write-Host "    FEHLER: $($_.Exception.Message) (laeuft das Spiel noch?)"
        $fehler++
    }
}

$aktuell = @{}
foreach ($f in $m.files) { $aktuell[(Pfad $f.path).ToLowerInvariant()] = $true }
$alt = @()
foreach ($p in $m.remove) { $alt += Pfad $p }
# alte Fassungen des Addons selbst (masbw-*.jar), auch die aus dem ersten Modrinth-Paket
$alt += Get-ChildItem -LiteralPath (Join-Path $Ordner 'mods') -Filter 'masbw-*.jar' | ForEach-Object { $_.FullName }
foreach ($z in $alt) {
    if ($aktuell.ContainsKey($z.ToLowerInvariant())) { continue }
    if (Test-Path -LiteralPath $z) {
        try {
            Remove-Item -LiteralPath $z
            Write-Host "  entfernt $(Split-Path $z -Leaf)"
            $weg++
        } catch {
            Write-Host "    FEHLER beim Loeschen von $(Split-Path $z -Leaf) (laeuft das Spiel noch?)"
            $fehler++
        }
    }
}

foreach ($h in $hinweis) { Write-Host "  HINWEIS: $h" }
if ($fehler -gt 0) {
    Write-Host "Nicht fertig: $fehler Fehler. Spiel schliessen und Update.bat noch einmal starten."
    exit 2
}
if ($neu -eq 0 -and $weg -eq 0) { Write-Host "Alles aktuell (Version $($m.version))." }
else { Write-Host "Fertig: Version $($m.version), $neu Dateien neu, $weg entfernt." }
exit 0
