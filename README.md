# Modern Arms SBW

Addon für **Superb Warfare** (SBW): Die Strategie-Ebene aus [Modern Arms](https://github.com/IIxTapOut/Minecraft-Guns-) –
Soldaten, Söldner, später Basis, Außenposten und Großmächte – mit den Waffen und Fahrzeugen von SBW.
Nur für den eigenen Gebrauch.

## Voraussetzungen

| Mod | Version |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.203 oder neuer |
| Superb Warfare | **0.8.9.2-hotfix** (NeoForge 1.21.1) |
| Kotlin for Forge | 5.x (SBW braucht ihn) |

Alle vier Jars in den `mods`-Ordner, dazu `masbw-<version>.jar` aus `build/libs`.

## Was drin ist (Stand 0.1)

### Soldaten

* **Kaserne** (Block): Rechtsklick öffnet die Anwerbeliste. Bezahlt wird mit Smaragden, im Kreativmodus gratis.
  Der Soldat erscheint vor der Tür der Kaserne. Höchstens 8 Soldaten je Spieler (einstellbar).
* **Rollen** mit SBW-Waffen (die erste, die es in der installierten SBW-Version gibt):

| Rolle | Preis | Waffe | Besonderheit |
|---|---|---|---|
| Schütze | 8 | M4 / HK416 / QBZ-95 / AK-12 | Allrounder |
| MG-Schütze | 14 | M60 / RPK | lange Feuerstöße |
| Scharfschütze | 14 | M98B / SWD / Mk 14 | kämpft auf 20-70 Blöcke |
| Sanitäter | 10 | MP5 / Vector | verbindet Kameraden und dich |
| Panzerabwehr | 16 | M4 / HK416 + RPG | 3 Raketen gegen Fahrzeuge mit Feindbesatzung und große Monster |
| Pionier | 12 | M870 / AA-12 | repariert SBW-Fahrzeuge der eigenen Seite |
| Funker | 15 | M4 / HK416 / QBZ-95 | Mörserfeuer (SBW-Mörsergranaten) auf Gegner ab 24 Blöcken |

* **Kampf:** Abstand halten, seitlich ausweichen, Deckung zum Nachladen, flankieren, SBW-Splittergranaten werfen,
  M18-Rauch, wenn festgenagelt. Das Schießen selbst macht SBW (Magazin, Nachladen, Verschluss, Projektil, Sound).
  Die Reserve ist virtuell: Soldaten müssen nachladen, gehen aber nie leer aus.
* **Niederhalten:** Kugeln, die dicht neben einem Kämpfer einschlagen, drücken ihn in die Hocke und machen ihn
  ungenauer.
* **Verwundet statt tot:** Unter 30 % Leben gehen Soldaten zu Boden. Ein Kamerad zieht sie aus der Schusslinie und
  flickt sie zusammen. Nach 20 Sekunden ohne Hilfe verbinden sie sich selbst.
* **Keine Kugeln in die eigenen Leute:** SBW-Projektile fliegen durch dich und deine Soldaten (abschaltbar).
* **Rechtsklick auf einen eigenen Soldaten:** Mit leerer Hand schaltest du zwischen Folgen und Halten um. Mit einer
  SBW-Waffe in der Hand tauschst du sie gegen seine.
* **Funkgerät:** Schleichen + Rechtsklick wählt den Befehl, Rechtsklick sendet ihn an alle Soldaten in 128 Blöcken.
  Befehle: Folgen, Halten, Vorrücken (zum Blickpunkt), Angreifen (Ziel im Visier), Aufsitzen (ins anvisierte
  SBW-Fahrzeug oder in deins), Absitzen. Im Fahrzeug räumen Soldaten den Fahrersitz für dich.

### Söldner

* Spawnen selten unter freiem Himmel (abschaltbar), tragen SBW-Waffen mit **45 % Schaden** (einstellbar).
* Rollen: Schütze, Scharfschütze (Zielfernrohr blitzt vor dem Schuss), Schwerer (MG, zäh), Sanitäter, Offizier
  (funkt sein Ziel an alle Söldner in der Nähe).
* Beute: SBW-Munition passend zur Waffe, mal eine Granate, ein Medkit, Smaragde. Selten die Waffe selbst, dann als
  ganz normale SBW-Waffe ohne Abschwächung.

## Einstellungen

`config/masbw-common.toml`: Söldner an/aus, Schaden der Söldner- und Soldatenwaffen, Streuung aller KI-Schützen,
Soldatenlimit, Verwundet statt tot, Flankieren, kein Eigenbeschuss.

## Bauen und Testen

```
./gradlew build                # Jar nach build/libs
./gradlew runClient            # Spiel mit SBW und Kotlin for Forge
./gradlew runGameTestServer    # automatische Tests ohne Fenster
```

SBW und Kotlin for Forge kommen über das Modrinth-Maven. Die Versionen stehen in `gradle.properties`
(`sbw_version` und `kff_version` sind Modrinth-Versions-IDs).

**Automatische Tests** (`src/devtest`): Alle Rollen tragen geladene SBW-Waffen. Söldnerwaffen sind abgeschwächt und
fallen gelassen wieder normal. Ein Schütze trifft einen Zombie. Ein MG-Schütze besiegt einen Söldner. Kugeln fliegen
durch einen Kameraden hindurch ins Ziel.

## Fahrplan

1. ✔ Soldaten und Söldner mit SBW-Waffen
2. Basis und Außenposten (Lagetisch, Wachen, Alarm, Angriffe, Aufträge) mit SBW-Fahrzeugen
3. Großmächte: Westallianz (M1A2, Bradley, AH-6, A-10), Ostblock (T-90A, BMP-2, Mi-28),
   Volksrepublik (ZTZ-99A, PLZ-05, Type 63)
4. Militärkarte, Aufklärung, Strukturen, Aufträge
5. Infanterie-Mechaniken (Hinlegen, Lehnen) und Ausrüstung

## Herkunft

Code und Texturen stammen aus Modern Arms und sind umgebaut. Von SBW wird nichts kopiert: Das Addon spricht SBW nur
über dessen Klassen an (Waffendaten, Schuss, Projektile, Fahrzeuge).
