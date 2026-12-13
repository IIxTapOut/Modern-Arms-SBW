# Modern Arms SBW

Addon für **Superb Warfare** (SBW): Die Strategie-Ebene aus [Modern Arms](https://github.com/IIxTapOut/Minecraft-Guns-) –
Soldaten, Söldner, Stützpunkt mit Raketensilo, Militärkarte, Außenposten und Aufträge, später die Großmächte – mit den Waffen und Fahrzeugen von SBW.
Nur für den eigenen Gebrauch.

## Voraussetzungen

| Mod | Version |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.203 oder neuer |
| Superb Warfare | **0.8.9.2-hotfix** (NeoForge 1.21.1) |
| Kotlin for Forge | 5.x (SBW braucht ihn) |

Alle vier Jars in den `mods`-Ordner, dazu `masbw-<version>.jar` aus `build/libs`.

## Was drin ist (Stand 0.4)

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

### Stützpunkt (Basis)

Die Basis aus Modern Arms, umgebaut auf SBW-Fahrzeuge, SBW-Energie und SBW-Geschütze.

![Die voll ausgebaute Basis](docs/img/basis_layout.png)

* **Stützpunkt-Planer:** Stell dich dorthin, wo das Haupttor stehen soll, und schau in Richtung Basis. Ein Rechtsklick
  vermisst das Gelände und zeigt die Umrisse, ein zweiter Rechtsklick an derselben Stelle gründet die Basis.
  Schleichen + Rechtsklick bricht ab. Du hast eine Basis pro Welt. Gelände mit über 15 % Wasser wird abgelehnt.
  Der Kern (140 × 84) wird eingeebnet und läuft über 25 Blöcke ins Gelände aus.
* **Gründung:** Zaun mit Stacheldraht und HESCO-Wand, Wachtürme, Torwache mit Schranke, Straßen und Gefechtsstand mit
  Lagetisch.
* **Lagetisch:** Hat die Reiter Bauen, Lage, Wache und Lager. Bezahlt wird zuerst aus dem Inventar, der Rest aus dem
  Nachschublager. „Ansehen“ zeigt ein Gebäude vorher als Hologramm. „Erneuern“ baut ein stehendes Gebäude für die
  halben Kosten neu.
* **Wache:** Soldaten auf Posten stellen. Alarm, Sirene und Durchsagen.
* **Angriffe:** Söldner greifen die Basis an, standardmäßig alle 3 Tage und in der Stärke *leicht*. Sie kommen mit
  SBW-Fahrzeugen: zuerst ein Pickup mit MG, dann ein LAV-150, bei großer Basis ein BMP-2 und später ein T-90A.
  Ab Stärke *normal* bringen sie manchmal einen SBW-Mörser mit. Es gibt
  keinen Blockschaden, und Angriffe lassen sich im Lagetisch oder in der Config abschalten.
* **Werkbänke:** In der Fahrzeughalle steht der SBW-Umschmiedetisch, im Gefechtsstand eine SBW-Ladestation.

#### Diesel, Strom und Munition

Alles läuft über die Systeme der Basis, ohne dass du selbst tanken oder laden musst:

* **Diesel:** Jede Basis startet mit 1000 Litern, bis zur Raffinerie kommen 4 Liter alle 5 Sekunden aus der Heimat
  nach (bis 1000). Die **Raffinerie** fördert dann 180 Liter pro Minute aus ihren Ölquellen, ganz ohne Zutaten, dazu
  2 Liter je Einheit Biomasse aus den Futterkisten. Das Tanklager fasst 3000 Liter, mit Raffinerie 15000.
* **Strom (FE):** SBW-Fahrzeuge und -Geschütze fahren und zielen mit Energie. Die Aggregate der Basis machen aus
  1 Liter Diesel 200 000 FE: **50 Liter laden einen Kampfpanzer voll** (10 Mio. FE). Unter **jedem Fahrzeugplatz liegt
  eine SBW-Ladestation im Boden** (in den Hallen, im Fahrzeugpark, auf dem Abstellplatz, den Landeplätzen und im
  Flugfeld). Die Basis hält jede SBW-Ladestation auf ihrem Gelände voll, auch eine, die du selbst aufstellst, und die
  Station lädt wie in SBW üblich alles in 8 Blöcken Umkreis.
* **Munition:** Der Vorrat der Basis zählt Punkte (Start 400, Lager 1000, mit Fabrik 3000). Bis zur
  **Munitionsfabrik** kommen 5 Punkte alle 10 Sekunden aus der Heimat. Die Fabrik macht dann **12 Punkte alle 10
  Sekunden ganz ohne Zutaten** (nur etwas Diesel), mit Schwarzpulver und Metall in den Eingangskisten bis zu 128 Punkte
  mehr. Eine volle Ladung einer Munitionssorte kostet 3 Punkte.
* **Automatisch versorgt:** Ein Fahrzeug, das still auf einem Platz steht (Hallenbucht, Fahrzeugpark, Abstellplatz,
  Landeplatz, Hangar), wird alle 2 Sekunden **repariert** (10 % der Hülle), **geladen** (25 % der Energie) und
  **aufmunitioniert**: Für **jede Munitionssorte jeder Waffe** (beim M1A2 also Wuchtgeschoss, Sprenggranate und
  MG-Munition) liegen bis zu 4 Magazine im Laderaum, 35 % pro Runde. Fahrzeuge mit Söldnerbesatzung werden nicht
  versorgt.

#### Verteidigung

Am Lagetisch baust du feste Stellungen. Auf ihnen stellt die Basis **SBW-Geschütze** auf, die **selbst zielen**: auf
Monster, auf Söldner und auf Fahrzeuge mit Söldnerbesatzung (die Söldner stehen dafür im Scoreboard-Team
`masbw_soeldner`). Eigene Soldaten, Dorfbewohner und Mitspieler lassen sie in Ruhe. Die Geschütze gehören dem Gründer
der Basis, ihr Strom kommt aus dem Diesel, die Granaten des HPJ-11 aus dem Munitionsvorrat. Außerhalb eines Alarms
werden sie repariert. Ein zerstörtes Geschütz steht nach einer Minute Ruhe wieder. Du kannst dich jederzeit an ein
Geschütz setzen und selbst schießen.

| Anlage | Geschütz | Zahl | Reichweite | Wofür |
|---|---|---|---|---|
| Laserstellungen (vorn, hinten, Flanken, Flugfeld, Silo) | SBW-Laserturm | 4 + 4 + 2 + 1 | 72 | Infanterie, Monster; nur Strom |
| Nahbereichsschutz | SBW-HPJ-11 (30-mm-Gatling) | 2 | 256 | holt Mörsergranaten und Raketen herunter, trifft Hubschrauber und Fahrzeuge |
| Flugabwehr | SBW-HPJ-11 | 2 | 256 | Hubschrauber und alles aus der Luft, an der Rückseite zum Flugfeld |
| Panzerabwehr | SBW-Wellenturm | 2 | 128 | schwerer Treffer (350 + Explosion mit Radius 10) gegen Fahrzeuge |

![Reichweite der Geschütze](docs/img/basis_reichweiten.png)

#### Raketensilo

Im Ostbereich hinter der Raffinerie, nach Stromversorgung und Munitionslager (512 Bruchstein, 96 Eisen, 8 Eisenblöcke,
32 Redstone, 16 Obsidian, 8 Glas, 4 Komparatoren). Das ist das Silo aus Modern Arms mit dem eigenen Marschflugkörper
und seinem Modell:

* **Marschflugkörper** (`SBW-Panzerplatte, Komparator, SBW-Panzerplatte` / `TNT TNT TNT` / `TNT, SBW-Raketentriebwerk,
  TNT`): Das Silo fasst einen. Mit der Rakete in der Hand **Rechtsklick aufs Startpult** lädt sie.
* **Startpult:** Es zeigt die Militärkarte mit Mindest- und Höchstreichweite (**200 bis 8000 Blöcke**). Rechtsklick auf
  die Karte setzt das Ziel, oder du übernimmst dein Kartenziel. Dann Startfreigabe und **STARTEN**. Jeder Start kostet
  20 Liter Diesel.
* **Ablauf:** Der Deckel fährt auf, der Booster zündet, die Rakete steigt aus dem Schacht. Sie kippt zum Ziel, klappt
  die Flügel aus und fliegt mindestens 45 Blöcke über Grund. Außer Sicht fliegt sie ungesehen weiter und taucht 320
  Blöcke vor dem Ziel wieder auf. Zum Schluss stürzt sie sich steil darauf.
* **Einschlag:** Er ist die größte SBW-Explosion (600 Schaden, Radius 18, Feuer). Blöcke gehen nur kaputt, wenn das in
  SBW eingeschaltet ist (`explosion_destroy`). Fahrzeuge bis 32 Blöcke weit trifft der Gefechtskopf zusätzlich: Ein
  M1A2 am Einschlagpunkt und einer 9 Blöcke daneben sind zerstört, auf 24 Blöcke verliert er etwa ein Zehntel.

#### Fahrzeuge in der Basis

Am **Fahrzeug-Terminal** der Halle, der Landeplätze und des Flugfelds baust du jedes SBW-Fahrzeug, für das SBW einen
Bauplan hat, mit denselben Zutaten wie an der SBW-Montagebank (Faktor `buildCost`). Das Fahrzeug rollt auf einem
freien Platz heraus, der groß genug ist. Was nirgends hinpasst oder ein Boot oder Geschütz ist, bekommst du als
SBW-Container ins Inventar und stellst es selbst auf.

| Platz | Größe (L × B × H) | Was passt (gemessen an den SBW-Fahrzeugen) |
|---|---|---|
| Fahrzeughalle, je Bucht | 14 × 9 × 5,9, Tore 6 hoch | alle Kampf- und Schützenpanzer, auch YX-100 (11,9 × 6,1) und Prism Tank (4,6 hoch); LAVs, LKW, Pickups |
| Fahrzeugpark (10 Carports) | 14 × 6 | Pickups, LKW, LAV, Bradley |
| Langer Abstellplatz | 24 lang | FH-77 (19,4 lang) |
| Landeplätze | 15 × 15, Rotor darf 4 Blöcke überstehen | AH-6, Mi-28 (Rotor 15,2) |
| Hangar | 16 × 16 | A-10, Ju 87 |
| verladen (Container) | – | AC-130, Kirov, Annihilator, Boote, Geschütze und Türme |

Kettenfahrzeuge (SBW-Typ Panzer) brauchen **Fahrzeughalle Stufe 2**.

**Aufrüsten** (zweiter Reiter am Terminal) wirkt auf das einzelne Fahrzeug. Die Werte bleiben beim Fahrzeug, auch
nach dem Neuladen. Die Teile sieht man am Modell nicht.

| Bausatz | Für | Wirkung |
|---|---|---|
| Zusatzpanzerung | Bodenfahrzeuge | +25 % Hülle, 15 % schwerer |
| Reaktivpanzerung | Panzer und Schützenpanzer | 20 % weniger Schaden |
| Nebelwurfanlage | Bodenfahrzeuge | 6 Nebeltöpfe |
| Täuschkörper | Luftfahrzeuge | 8 Flares |
| Feldreparatur | alle | repariert sich langsam selbst (1 % pro Sekunde) |
| Zusatzbatterie | alle | +50 % Energie |

**Versorgung:** Siehe *Diesel, Strom und Munition* oben. Ein Fahrzeug auf einem Platz wird repariert, geladen und
aufmunitioniert.

### Außenposten

* **Außenposten-Planer** (Papier, Karte, Eisenblock, Kompass): Damit baust du einen kleinen befestigten Posten abseits
  der Basis. Er muss mindestens 300 und höchstens 4000 Blöcke von der Basis entfernt sein und 200 Blöcke von anderen
  Außenposten. Du kannst bis zu 4 Außenposten haben (einstellbar).
* **Aufbau:** HESCO-Ring mit Wachturm, **zwei Fahrzeughallen** (14 x 11 innen, Tore 5 hoch, für jeden SBW-Panzer),
  ein **Landeplatz**, eine Unterkunft mit dem **Funkgerät** und ein Nachschubhof.
* **Versorgung wie in der Basis:** In den Hallen und auf dem Landeplatz liegt je eine SBW-Ladestation im Boden. Fahrzeuge
  dort werden repariert, geladen und aufmunitioniert, und zwar aus dem Diesel und der Munition der Basis.
* **Nachschub:** Alle 5 Minuten schickt jeder arbeitende Außenposten Diesel und Munition an die Basis. Ausgewogen sind
  das 300 Liter und 120 Punkte, mit Schwerpunkt Diesel 500 Liter und 40 Punkte, mit Schwerpunkt Munition 100 Liter
  und 200 Punkte. Den Schwerpunkt stellst du am Funkgerät ein.
* **Verteidigung:** Zwei SBW-Lasertürme (am Eingang und auf dem Wachturm) und zwei eigene Wachen, die nicht zum
  Soldatenlimit zählen. Jeder Außenposten erlaubt 2 Soldaten mehr.
* **Aufklärung:** Rund um jeden Außenposten werden 250 Blöcke für die Militärkarte erkundet.
* Ohne Funkgerät ist der Außenposten verloren, bis wieder eines an seinem Platz steht.

### Aufträge

Am Lagetisch im Reiter **Aufträge** gibt es Angebote:

| Auftrag | Was zu tun ist |
|---|---|
| Söldnerlager | einen Söldnertrupp ausheben |
| Absturzstelle | die Wrackteile und die Kiste mit SBW-Beute bergen |
| Rettung | einen gefangenen Piloten befreien und in die Basis bringen (er bekommt eine SBW-Pistole) |
| Dorf verteidigen | zwei oder drei Söldnerwellen an einem Dorf abwehren |
| Aufklärung | drei Punkte erkunden, auch mit einer SBW-Drohne |

* **Lohn:** Smaragde, je nach Entfernung und Trupp. Dazu kommt eine Beigabe, zum Beispiel SBW-Granaten,
  Stahlbarren oder ein Medkit, und manchmal ein SBW-Bauplan-Datenchip für den Forschungstisch.
* **Noch nicht dabei:** Geleitzug und Versorgungsabwurf. SBW-Fahrzeuge lassen sich nicht von Soldaten fahren.

### Militärkarte

* **Militärkarte** (Rezept formlos: Karte, Kompass, Leder, schwarzer Farbstoff): Rechtsklick oder **B** öffnet sie,
  solange sie irgendwo im Inventar ist. M ist bei SBW die taktische Karte, darum liegt sie auf B (in den Tasten
  änderbar). Am Lagetisch und an den Lagekarten im Gefechtsstand geht es auch ohne Karte.
* **Gelände:** Die Karte zeigt das Gelände überall, wo du warst. Rund um die Basis erkundet die **Aufklärung**
  500 Blöcke im Voraus, von der Mitte nach außen. Das läuft im Hintergrund und ist etwas gröber gezeichnet, bis du
  selbst dort warst.
* **Was darauf steht:**
  * die Basis, egal wie weit weg
  * deine Soldaten und die Fahrzeuge, in denen sie oder du sitzen
  * Mitspieler aus deinem Team
  * markierte (leuchtende) Gegner
  * SBW-Fahrzeuge mit Söldnerbesatzung, wenn sie markiert oder näher als 96 Blöcke sind
* **Ziel:** Rechtsklick auf die Karte setzt ein Ziel, ein zweiter löscht es. Oben im Bild zeigt ein Kompassbalken
  Richtung und Entfernung zum Ziel. Ziehen verschiebt die Karte, das Mausrad zoomt, die Leertaste springt zu dir.
* Wo du schon warst, wird auf der Festplatte gespeichert (`masbw/maps`), auch über Neustarts hinweg.

## Einstellungen

`config/masbw-common.toml`: Söldner an/aus, Schaden der Söldner- und Soldatenwaffen, Streuung aller KI-Schützen,
Soldatenlimit, Verwundet statt tot, Flankieren, kein Eigenbeschuss, Söldnerüberfälle, Basisangriffe (an/aus,
Abstand in Tagen, Stärke), Basisdienste (Diesel, Munition, Reparatur, Basisleben, Funk), Baukosten-Faktor, Aufklärung, Außenposten (Anzahl,
Nachschub, Verteidigung) und Lohn der Aufträge.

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
durch einen Kameraden hindurch ins Ziel. Alle Stücke des Basisplans laden ohne unbekannte Blöcke. Jedes SBW-Fahrzeug
wird vermessen und bekommt einen Platz (oder den Container); Panzer passen in die Halle, Hubschrauber auf die
Landeplätze. Bausätze verändern Hülle, Schaden und Täuschkörper. Die Versorgung repariert und belädt. Die Karte zeigt eigene Soldaten, nur markierte Söldner, feindliche
Fahrzeuge und die Basis; das Kartenziel geht nur mit Karte; die Aufklärung erkundet von der Mitte aus. Die Basis lädt SBW-Ladestationen aus
Diesel. Aufmunitionieren füllt jede Granatsorte. Ein Laserturm der Basis trifft Söldner und Monster, aber keine
eigenen Soldaten. Silo: Tor, Start, Flug, Langstrecke außer Sicht, Einschlag gegen drei M1A2. Außenposten: Plan,
Regeln, Versorgung in der Halle, Nachschub, Verlust. Aufträge: Angebote, Lager, Rettung.

Die Bilder der Basis erzeugt `python3 tools/render_layout.py <minecraft-resources.jar> <sbw.jar> docs/img` aus dem Plan.

## Fahrplan

1. ✔ Soldaten und Söldner mit SBW-Waffen
2. ✔ Basis (Lagetisch, Wachen, Alarm, Angriffe) mit SBW-Fahrzeugen, Terminal, Bausätzen, Strom, Munition,
   SBW-Geschützen und Raketensilo
3. ✔ Militärkarte, Aufklärung
4. ✔ Außenposten und Aufträge (Geleitzug und Abwurf fehlen noch)
5. Großmächte: Westallianz (M1A2, Bradley, AH-6, A-10), Ostblock (T-90A, BMP-2, Mi-28),
   Volksrepublik (ZTZ-99A, PLZ-05, Type 63)
6. Infanterie-Mechaniken (Hinlegen, Lehnen) und Ausrüstung

## Herkunft

Code und Texturen stammen aus Modern Arms und sind umgebaut. Von SBW wird nichts kopiert: Das Addon spricht SBW nur
über dessen Klassen an (Waffendaten, Schuss, Projektile, Fahrzeuge).
