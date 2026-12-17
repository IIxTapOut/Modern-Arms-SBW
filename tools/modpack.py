#!/usr/bin/env python3
"""
Baut das Modrinth-Paket (.mrpack) für Modern Arms SBW: In der Modrinth App "Profil hinzufügen" -> "Aus Datei
importieren", dann lädt die App alle Mods, Shader und das Ressourcenpaket selbst von Modrinth. Im Paket selbst stecken
nur das Addon (es liegt nicht auf Modrinth), das Skript für die Karte Mosslorn, unser Lost-Cities-Profil "endzeit"
(weniger Städte, tools/lostcities) und eine kleine options.txt, die das Zombie-Ressourcenpaket einschaltet.

Die Versionen stehen fest in gradle.properties (dieselben, mit denen das Addon getestet wird). Die Datei-Adressen und
Prüfsummen holt das Skript von der Modrinth-API.

Außerdem schreibt es pack/manifest.json: die Liste für Update.bat (Ein-Klick-Update im Profilordner). Das Addon, die
Skripte und die Lost-Cities-Profile legt es nach pack/dateien (kommt mit ins Repo, kein GitHub-Release nötig); Update.bat
lädt sie von dort über raw.githubusercontent.com (Zweig main), alles andere von Modrinth. Manifest und pack/dateien
entstehen zusammen und werden zusammen committet, deshalb passen die Prüfsummen immer. Dateien, die in früheren
Fassungen dabei waren und jetzt fehlen, stehen unter "remove" (Update.bat löscht sie).

Aufruf (macht ./gradlew modpack): tools/modpack.py <gradle.properties> <addon.jar> <tools/karte> <ziel.mrpack> <manifest.json>
"""
import hashlib
import json
import os
import shutil
import sys
import urllib.request
import zipfile

REPO = "IIxTapOut/Modern-Arms-SBW"
SHADER = "Complementary-Unbound.zip"
# Shader-Voreinstellung: Profil "Mittel", etwas entsättigt (düsterer), weniger Dunst als üblich, keine Polarlichter
SHADER_SETTINGS = """SHADOW_QUALITY=2
shadowDistance=128.0
WATER_REFLECT_QUALITY=2
BLOCK_REFLECT_QUALITY=1
LIGHTSHAFT_QUALI_DEFINE=1
SSAO_QUALI_DEFINE=2
FXAA_DEFINE=1
DETAIL_QUALITY=2
CLOUD_QUALITY=2
T_SATURATION=0.80
T_VIBRANCE=0.85
ATM_FOG_MULT=0.65
AURORA_CONDITION=0
ENTITY_SHADOW=-1
"""
# Frühere Fassungen dieser Voreinstellung: Update.bat ersetzt die Datei nur, wenn sie noch eine davon ist (nicht selbst geändert)
SHADER_SETTINGS_OLD = ["90504b5679126aadcd206f1b4fb7883db2695a33"]
# Dasselbe Paket ein zweites Mal als "Leistung": Profil "Niedrig" mit demselben Aussehen, deutlich schneller
SHADER_FAST = "Complementary-Unbound-Leistung.zip"
SHADER_FAST_SETTINGS = """SHADOW_QUALITY=0
shadowDistance=96.0
WATER_REFLECT_QUALITY=2
BLOCK_REFLECT_QUALITY=1
LIGHTSHAFT_QUALI_DEFINE=0
SSAO_QUALI_DEFINE=2
FXAA_DEFINE=-1
DETAIL_QUALITY=2
CLOUD_QUALITY=2
T_SATURATION=0.80
T_VIBRANCE=0.85
ATM_FOG_MULT=0.65
AURORA_CONDITION=0
ENTITY_SHADOW=-1
"""

# Dateien, die nicht ins Paket dürfen (Lizenz des Autors), aber auf dem eigenen Rechner gebraucht werden: Update.bat
# lädt sie selbst von der Seite des Autors und prüft die Prüfsumme. Nicht in der .mrpack (Modrinth erlaubt dort nur
# Modrinth und GitHub als Quelle). Liegt dieselbe Datei schon unter anderem Namen im Ordner, lädt Update.bat nichts.
EXTERN = [
    {
        # TaCZ-Waffenpaket „Call of Duty Warzone“ von TuziBeier (CurseForge, Projekt 1196617, Datei 8811574, Fassung
        # 1.1.8B vom 5.9.2026): 151 Waffen, Kaufstation, COD-Punkte als Währung
        "path": "tacz/Warzone-Ver1.1.8B.zip",
        "urls": ["https://www.curseforge.com/api/v1/mods/1196617/files/8811574/download",
                 "https://mediafilez.forgecdn.net/files/8811/574/%5BTaCZ%26Arcana%5DWarzone%20Ver1.1.8B.zip"],
        "sha1": "f8ffa31c4ae7f9562beaeb3282d5d7d6d50cb4f3",
        "size": 59274876,
        "seite": "https://www.curseforge.com/minecraft/customization/tacz-call-of-duty-warzone-gunpack/files/8811574",
    },
]

BOTH = {"client": "required", "server": "required"}
CLIENT = {"client": "required", "server": "unsupported"}
CLIENT_OPT = {"client": "optional", "server": "unsupported"}

# (Eigenschaft in gradle.properties, Zielordner, Umgebung, fester Dateiname oder None)
ENTRIES = [
    # Pflicht
    ("sbw_version", "mods", BOTH, None),
    ("vvp_version", "mods", BOTH, None),
    ("ashvehicle_version", "mods", BOTH, None),
    ("tacz_version", "mods", BOTH, None),
    ("kff_version", "mods", BOTH, None),
    ("curios_version", "mods", BOTH, None),
    ("geckolib_version", "mods", BOTH, None),
    ("snassets_version", "mods", BOTH, None),
    ("xaero_wm_version", "mods", BOTH, None),
    # empfohlen von SBW und TaCZ
    ("patchouli_version", "mods", BOTH, None),
    ("cloth_config_version", "mods", BOTH, None),
    ("playeranimator_version", "mods", BOTH, None),
    ("embeddium_version", "mods", CLIENT, None),
    ("oculus_version", "mods", CLIENT, None),
    # Zombies
    ("zombie_awareness_version", "mods", BOTH, None),
    ("coroutil_version", "mods", BOTH, None),
    ("hordes_version", "mods", BOTH, None),
    ("atlas_lib_version", "mods", BOTH, None),
    # Endzeit: Lost Cities + Keerdm
    ("lostcities_version", "mods", BOTH, None),
    ("immersive_weathering_version", "mods", BOTH, None),
    ("moonlight_version", "mods", BOTH, None),
    ("keerdm_version", "mods", BOTH, None),
    # Aussehen
    ("etf_version", "mods", CLIENT, None),
    ("emf_version", "mods", CLIENT, None),
    ("brays_version", "resourcepacks", CLIENT, "Brays-Zombie-Overhaul.zip"),
    # Komfort
    ("xaero_minimap_version", "mods", CLIENT, None),
    ("corpse_version", "mods", BOTH, None),
    ("sound_physics_version", "mods", CLIENT, None),
    ("backpacks_version", "mods", BOTH, None),
    ("sophisticated_core_version", "mods", BOTH, None),
    ("flashlights_version", "mods", BOTH, None),
    ("ambientsounds_version", "mods", CLIENT, None),
    ("creativecore_version", "mods", CLIENT, None),
    ("jade_version", "mods", BOTH, None),
    ("chunky_version", "mods", BOTH, None),
    # Leistung und Komfort (aus dem Profil "Modded Military")
    ("ferritecore_version", "mods", BOTH, None),
    ("modernfix_version", "mods", BOTH, None),
    ("immediatelyfast_version", "mods", CLIENT, None),
    ("entityculling_version", "mods", CLIENT, None),
    ("memoryleakfix_version", "mods", BOTH, None),
    ("badoptimizations_version", "mods", CLIENT, None),
    ("jei_version", "mods", BOTH, None),
    ("mezzconfig_version", "mods", BOTH, None),
    ("distanthorizons_version", "mods", CLIENT, None),
    ("complementary_unbound_version", "shaderpacks", CLIENT_OPT, SHADER),
    ("complementary_unbound_version", "shaderpacks", CLIENT_OPT, SHADER_FAST),
    ("makeup_version", "shaderpacks", CLIENT_OPT, None),
    ("bliss_version", "shaderpacks", CLIENT_OPT, None),
    ("hysteria_version", "shaderpacks", CLIENT_OPT, None),
]


def sha1(path):
    h = hashlib.sha1()
    with open(path, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


# Lost-Cities-Profile aus tools/lostcities: liegen im Spiel unter config/lostcities/profiles
LC_PROFILES = "config/lostcities/profiles"


def lc_files(karte):
    """Die Profile neben tools/karte (tools/lostcities/*.json)."""
    d = os.path.join(os.path.dirname(os.path.abspath(karte)), "lostcities")
    return [os.path.join(d, fn) for fn in sorted(os.listdir(d)) if fn.endswith(".json")] if os.path.isdir(d) else []


def write_manifest(path, version, files, jar, karte):
    """Liste für Update.bat. Eigene Dateien kommen nach pack/dateien. Was eine frühere Liste hatte und jetzt fehlt, kommt
    nach "remove"."""
    entries = [{"path": f["path"], "url": f["downloads"][0], "sha1": f["hashes"]["sha1"], "size": f["fileSize"]} for f in files]
    own = [("mods/" + os.path.basename(jar), jar)]
    own += [(fn, os.path.join(karte, fn)) for fn in sorted(os.listdir(karte))]
    own += [(f"{LC_PROFILES}/{os.path.basename(fp)}", fp) for fp in lc_files(karte)]
    dateien = os.path.join(os.path.dirname(os.path.abspath(path)), "dateien")
    shutil.rmtree(dateien, ignore_errors=True)
    for rel, src in own:
        dst = os.path.join(dateien, rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copyfile(src, dst)
        entries.append({"path": rel, "url": f"https://raw.githubusercontent.com/{REPO}/main/pack/dateien/{rel}",
                        "sha1": sha1(src), "size": os.path.getsize(src)})
    # Shader-Voreinstellungen: nur anlegen oder ersetzen, solange sie niemand selbst geändert hat
    for name, text, olds in ((SHADER, SHADER_SETTINGS, SHADER_SETTINGS_OLD), (SHADER_FAST, SHADER_FAST_SETTINGS, [])):
        rel = f"shaderpacks/{name}.txt"
        dst = os.path.join(dateien, rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        with open(dst, "w", encoding="utf-8", newline="\n") as f:
            f.write(text)
        entries.append({"path": rel, "url": f"https://raw.githubusercontent.com/{REPO}/main/pack/dateien/{rel}",
                        "sha1": sha1(dst), "size": os.path.getsize(dst), "nurWennUnveraendert": olds})
    for e in EXTERN:
        entries.append({"path": e["path"], "url": e["urls"][0], "urls": e["urls"], "sha1": e["sha1"], "size": e["size"],
                        "extern": True, "seite": e["seite"]})
    remove = set()
    if os.path.exists(path):
        old = json.load(open(path, encoding="utf-8"))
        remove = set(old.get("remove", [])) | {e["path"] for e in old.get("files", [])}
    now = {e["path"] for e in entries}
    data = {"version": version, "files": entries, "remove": sorted(remove - now)}
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=1, ensure_ascii=False)
        f.write("\n")


def props(path):
    out = {}
    for line in open(path, encoding="utf-8"):
        line = line.strip()
        if line and not line.startswith("#") and "=" in line:
            k, v = line.split("=", 1)
            out[k.strip()] = v.strip()
    return out


def api(url):
    req = urllib.request.Request(url, headers={"User-Agent": "IIxTapOut/Modern-Arms-SBW modpack builder"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.load(r)


def check_update_script():
    """Update.ps1 muss genau eine UTF-8-Kennung (BOM) haben: Windows PowerShell 5 liest Umlaute sonst falsch, und eine
    doppelte macht aus dem Kommentar in Zeile 1 einen Befehl (dann scheitert auch param())."""
    p = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'update', 'Update.ps1')
    b = open(p, 'rb').read()
    if not b.startswith(b'\xef\xbb\xbf') or b.startswith(b'\xef\xbb\xbf\xef\xbb\xbf'):
        sys.exit('tools/update/Update.ps1 braucht genau ein UTF-8-BOM am Anfang')


def main():
    check_update_script()
    gp, jar, karte, out, manifest = sys.argv[1:6]
    p = props(gp)
    ids = [p[e[0]] for e in ENTRIES]
    versions = {v["id"]: v for v in api("https://api.modrinth.com/v2/versions?ids=" + urllib.request.quote(json.dumps(ids)))}
    files = []
    for key, folder, env, name in ENTRIES:
        v = versions[p[key]]
        f = next((f for f in v["files"] if f["primary"]), v["files"][0])
        files.append({
            "path": f"{folder}/{name or f['filename']}",
            "hashes": {"sha1": f["hashes"]["sha1"], "sha512": f["hashes"]["sha512"]},
            "env": env,
            "downloads": [f["url"]],
            "fileSize": f["size"],
        })
    write_manifest(manifest, p["mod_version"], files, jar, karte)
    index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": p["mod_version"],
        "name": "Modern Arms SBW",
        "summary": "Superb Warfare, Vintage Vehicle Pack und TaCZ mit Basis, Soldaten, Zombies und Endzeit-Städten",
        "files": files,
        "dependencies": {"minecraft": p["minecraft_version"], "forge": p["forge_version"]},
    }
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2, ensure_ascii=False))
        z.write(jar, "overrides/mods/" + os.path.basename(jar))
        for fn in sorted(os.listdir(karte)):
            z.write(os.path.join(karte, fn), "overrides/" + fn)
        for fp in lc_files(karte):
            z.write(fp, f"overrides/{LC_PROFILES}/{os.path.basename(fp)}")
        # das Zombie-Ressourcenpaket gleich eingeschaltet (nur in einem neuen Profil; Minecraft ergänzt den Rest)
        # Shader Complementary Unbound gleich eingeschaltet, mit der Voreinstellung oben
        z.writestr("overrides/config/oculus.properties", f"enableShaders=true\nshaderPack={SHADER}\n")
        z.writestr(f"overrides/shaderpacks/{SHADER}.txt", SHADER_SETTINGS)
        z.writestr(f"overrides/shaderpacks/{SHADER_FAST}.txt", SHADER_FAST_SETTINGS)
        # Bray's trägt die Formatnummer neuerer Versionen (läuft aber ab Format 10): als bestätigt eintragen, sonst wirft
        # 1.20.1 es beim Start wieder aus der Liste
        z.writestr("overrides/options.txt",
                   'resourcePacks:["vanilla","mod_resources","file/Brays-Zombie-Overhaul.zip"]\n'
                   'incompatibleResourcePacks:["file/Brays-Zombie-Overhaul.zip"]\n')
    size = sum(f["fileSize"] for f in files)
    print(f"{out}: {len(files)} Dateien von Modrinth ({size / 1e6:.0f} MB), dazu {os.path.basename(jar)}")


if __name__ == "__main__":
    main()
