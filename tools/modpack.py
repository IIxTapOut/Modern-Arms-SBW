#!/usr/bin/env python3
"""
Baut das Modrinth-Paket (.mrpack) für Modern Arms SBW: In der Modrinth App "Profil hinzufügen" -> "Aus Datei
importieren", dann lädt die App alle Mods, Shader und das Ressourcenpaket selbst von Modrinth. Im Paket selbst stecken
nur das Addon (es liegt nicht auf Modrinth), das Skript für die Karte Mosslorn und eine kleine options.txt, die das
Zombie-Ressourcenpaket einschaltet.

Die Versionen stehen fest in gradle.properties (dieselben, mit denen das Addon getestet wird). Die Datei-Adressen und
Prüfsummen holt das Skript von der Modrinth-API.

Aufruf (macht ./gradlew modpack): tools/modpack.py <gradle.properties> <addon.jar> <tools/karte> <ziel.mrpack>
"""
import hashlib
import json
import os
import sys
import urllib.request
import zipfile

BOTH = {"client": "required", "server": "required"}
CLIENT = {"client": "required", "server": "unsupported"}
CLIENT_OPT = {"client": "optional", "server": "unsupported"}

# (Eigenschaft in gradle.properties, Zielordner, Umgebung, fester Dateiname oder None)
ENTRIES = [
    # Pflicht
    ("sbw_version", "mods", BOTH, None),
    ("vvp_version", "mods", BOTH, None),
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
    ("bliss_version", "shaderpacks", CLIENT_OPT, None),
    ("hysteria_version", "shaderpacks", CLIENT_OPT, None),
]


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


def main():
    gp, jar, karte, out = sys.argv[1:5]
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
        # das Zombie-Ressourcenpaket gleich eingeschaltet (nur in einem neuen Profil; Minecraft ergänzt den Rest)
        # Bray's trägt die Formatnummer neuerer Versionen (läuft aber ab Format 10): als bestätigt eintragen, sonst wirft
        # 1.20.1 es beim Start wieder aus der Liste
        z.writestr("overrides/options.txt",
                   'resourcePacks:["vanilla","mod_resources","file/Brays-Zombie-Overhaul.zip"]\n'
                   'incompatibleResourcePacks:["file/Brays-Zombie-Overhaul.zip"]\n')
    size = sum(f["fileSize"] for f in files)
    print(f"{out}: {len(files)} Dateien von Modrinth ({size / 1e6:.0f} MB), dazu {os.path.basename(jar)}")


if __name__ == "__main__":
    main()
