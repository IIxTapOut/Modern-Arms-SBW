# Modern Arms SBW

Addon für **Superb Warfare** (SBW), das **SBW Vintage Vehicle Pack** (VVP), **AshVehicle** und **Timeless and Classics
Zero** (TaCZ):
Die Strategie-Ebene aus [Modern Arms](https://github.com/IIxTapOut/Minecraft-Guns-) – Soldaten, Banditen, Stützpunkt mit
Raketensilo, Militärkarte, Außenposten und Aufträge – dazu drei Großmächte als Gegner und Handelspartner, in einer
Zombie-Endzeit mit den Städten von The Lost Cities. Die Handwaffen kommen von TaCZ, die
Fahrzeuge von SBW, dem Vintage Vehicle Pack und **AshVehicle** (vor allem Flugzeuge). Diese Mods bleiben unverändert,
das Addon setzt nur auf ihnen auf.
Nur für den eigenen Gebrauch.

## Voraussetzungen

Minecraft **1.20.1** mit **Forge 47.4** (getestet mit 47.4.29).

| Mod | Version | |
|---|---|---|
| Superb Warfare | **0.8.9** (genau diese: das Vintage Vehicle Pack verlangt sie) | Pflicht |
| SBW Vintage Vehicle Pack | 0.2.1 | Pflicht |
| AshVehicle | 4.6 (für SBW 0.8.9) | Pflicht (Flugzeuge, weitere Panzer und Hubschrauber) |
| Timeless and Classics Zero (TaCZ) | 1.2.0 | Pflicht |
| Kotlin for Forge, Curios, GeckoLib | 4.13 / 5.14 / **4.8.4** (neuere passen nicht zu SBW 0.8.9) | Pflicht (für SBW) |
| SnAssets Particles, Xaero's World Map | 1.0.1 / 1.47 | Pflicht (für das Vintage Vehicle Pack) |
| Patchouli, Cloth Config | 1.20.1-85 / 11.1 | empfohlen (SBW-Handbuch, Einstellungen) |
| Player Animator | 1.0.2 | empfohlen (TaCZ-Animationen in der dritten Person) |
| Embeddium + Oculus | 0.3.31 / 1.8.0 | empfohlen (Shader, von TaCZ empfohlen) |
| Accelerated Rendering + MixinBooster | 1.0.9 / 0.1.3 | Zusatz, nur mit OpenGL 4.6 (sonst startet Forge nicht, auf dem Mac nie) |

**Am einfachsten: das Modrinth-Paket.** `./gradlew modpack` baut `build/Modern-Arms-SBW-<Version>.mrpack`. In der
Modrinth App links auf **+** (Profil hinzufügen) → **Aus Datei importieren** → die `.mrpack` wählen. Die App legt ein
neues Profil mit Forge 1.20.1 an und lädt alle Mods, die Shader und das Zombie-Ressourcenpaket selbst von Modrinth; das
Addon, das Karten-Skript und unser Lost-Cities-Profil `endzeit` stecken im Paket. Danach im Profilordner (*Ordner öffnen*) `Mosslorn-holen.bat`
doppelklicken: Es findet den `saves`-Ordner des Profils von selbst.

**Ein-Klick-Update:** Im Profilordner liegt `Update.bat`. Spiel schließen, doppelklicken: Es holt die aktuelle Liste
(`pack/manifest.json` hier im Repo) und lädt nur, was sich geändert hat. Das Addon und die Skripte kommen aus
`pack/dateien` hier im Repo, die anderen Mods von Modrinth, jede Datei mit Prüfsumme. Was eine frühere Fassung mitgebracht hat und nicht
mehr dazugehört, löscht es, auch alte `masbw-…jar`. Eigene Mods, Welten, Einstellungen und Shader-Einstellungen bleiben,
wie sie sind. Wer will, trägt es in der Modrinth App beim Profil unter *Einstellungen → Launch hooks → Pre-launch* ein
(`Update.bat leise`), dann läuft es vor jedem Start (nicht ausprobiert). Für ein Profil aus einem älteren Paket ohne
`Update.bat`: die Datei einmal aus `tools/karte` hier im Repo in den Profilordner legen.

**Warzone-Waffen (nicht mehr dabei):** Bis 0.28.1 lud `Update.bat` das TaCZ-Waffenpaket „Call of Duty Warzone“.
Seit 0.28.2 nicht mehr, und `Update.bat` löscht `tacz/Warzone-Ver1.1.8B.zip` wieder: Modelle und Texturen des Pakets
liegen verschlüsselt darin und brauchen den Zusatzmod TaCZ:Arcana, ohne ihn ist jede Waffe ein lila-schwarzer Würfel.

| Im Modrinth-Paket | |
|---|---|
| Pflicht | Superb Warfare, Vintage Vehicle Pack, AshVehicle, TaCZ, Kotlin for Forge, Curios, GeckoLib, SnAssets Particles, Xaero's World Map |
| empfohlen | Patchouli, Cloth Config, Player Animator, Embeddium, Oculus |
| Zombies | Zombie Awareness (+ CoroUtil), The Hordes (+ Atlas Lib) |
| Endzeit | The Lost Cities, Keerdm's Zombie Apocalypse Essentials (TaCZ), Immersive Weathering, Moonlight |
| Aussehen | Entity Texture Features, Entity Model Features, Bray's Zombie Overhaul (Ressourcenpaket) |
| Komfort | Xaero's Minimap, Corpse (beim Tod bleibt eine Leiche mit allen Sachen liegen), Sophisticated Backpacks (Rucksäcke für Beute), Flashier Flashlights (Taschenlampe mit Batterie, echte Schatten, läuft mit Shadern), Sound Physics Remastered (Hall und Dämpfung: Schüsse klingen in Häuserschluchten und Gebäuden echt), AmbientSounds (Umgebungsgeräusche: Wind, Vögel, Grillen, Höhlen; mit CreativeCore), Jade (zeigt oben, worauf du schaust: Block, Mod, Leben eines Gegners), Chunky (Gelände vorab erzeugen) |
| Leistung | FerriteCore, ModernFix, ImmediatelyFast, Entity Culling, Memory Leak Fix, BadOptimizations, JEI (+ MezzConfig), Distant Horizons |
| Shader | **Complementary Unbound** (eingeschaltet, dazu als schnellere Stufe *Leistung*), MakeUp – Ultra Fast (am schnellsten), Bliss, Hysteria |

Nicht dabei, obwohl im Profil *Modded Military*: Sinytra Connector, Forgified Fabric API und Continuity. Connector lädt
Fabric-Mods in Forge; mit SBW, TaCZ und GeckoLib ist das ein häufiger Absturzgrund, und Continuity (verbundene
Glastexturen) braucht das Paket nicht. Accelerated Rendering liegt nur auf CurseForge und kommt nicht mit.
Getestet: Das Spiel startet mit allen Mods des Pakets bis ins Hauptmenü, außer ImmediatelyFast, Entity Texture Features
und Entity Model Features, die sich in der Entwicklungsumgebung nicht laden lassen (ihre Jars sind nur für das echte
Spiel gemacht).

**Alles auf einmal ohne Modrinth:** `./gradlew modsOrdner` legt das Addon, die Pflicht- und die empfohlenen Mods in `build/mods` ab:
den Inhalt in den `mods`-Ordner kopieren. Accelerated Rendering und MixinBooster liegen getrennt in
`build/mods-zusatz`; die nur dazulegen, wenn die Grafikkarte OpenGL 4.6 kann. `LIESMICH.txt` sagt, was wozu gehört.
Getestet: Das Spiel startet mit allen Pflicht- und empfohlenen Mods bis ins Hauptmenü.

**Was ausgeblendet ist** (ohne SBW zu ändern: kein Rezept, kein Bauplan in der Beute, nicht im Kreativinventar und
nicht im Terminal der Basis; was du schon hast, behältst du):

* die futuristischen SBW-Fahrzeuge: Prism Tank, Kirov, Annihilator, Laserturm, Wellenturm, KV-16, YX-100, Air Sheep,
  Happiest Ghast, Rollstuhl, TOM-6;
* die SBW-Fassungen von BMP-2, Mi-28, M1A2 und T-90A (das Vintage Vehicle Pack hat sie besser: BMP-2, Mi-28,
  M1A2 HV und SEPv2 mit 650 statt 500 Trefferpunkten, T-90M);
* alle SBW-Handwaffen außer **Javelin** und **Igla** (die TaCZ nicht hat) und dem Reparaturwerkzeug. Die Handwaffen
  kommen von TaCZ (71 Waffen im Standardpaket);
* ihr Zubehör: Pistolen-, Scharfschützen- und Schrotmunition samt Kisten, Taser-Elektroden, 40-mm-Granaten, die
  Tandem-RPG-Rakete, der Umschmiedetisch und alle Perks. **Gewehr- und schwere Munition bleiben**, damit laden die
  Fahrzeug-MGs; die normale RPG-Rakete bleibt für die Pautina;
* SBW-Spaßinhalte: die Waffe BEAST, die Spawn-Eier von Senpai und Stahlrolle, der Glückscontainer (er würfelt auch
  ausgeblendete Fahrzeuge aus);
* das **NH90** des Vintage Vehicle Pack 0.2.1: Ihm fehlen die Fahrzeugdaten (Datei `nh90`, Fahrzeug `nh_90`), es wäre
  ein Kasten ohne Sitze und Rotor. Mit einem VVP-Update wieder prüfen;
* der **M3A3 Bradley** des Vintage Vehicle Pack 0.2.1: Seine Textur sitzt zerstückelt auf dem Modell (mit und ohne
  Shader). Statt seiner gibt es wieder den heilen **M2 Bradley** von SBW;
* von **AshVehicle 4.6**: „Zelenskyy“ (ein Spaßfahrzeug, das eine reale Person zeigt), die Atombombe, die USS Zumwalt
  (Kriegsschiff), MiG-15 und M777 (ohne Fahrzeugdaten), T-90 und UH-60 (finden ihre Fahrzeugdaten nicht: keine
  Energie, keine Bausätze; dafür gibt es T-90M und MH-60M);
* auf Wunsch aussortiert: **B-52**, **KV-2**, **Flakpanzer Gepard 1A2** und **Hrim-2 (Sapsan)** von AshVehicle.

**Tastenkonflikte:** Beim ersten Start macht das Addon einmal Tasten frei, die sich im Spiel stören, wenn sie noch auf
der Werksbelegung stehen: Oculus R (Shader neu laden, R ist Nachladen), K (Shader aus, K ist bei SBW die Wärmebildkamera),
O (Shaderauswahl, O ist bei TaCZ Interagieren) und Curios G (Inventar, G ist bei TaCZ der Feuermodus). Die Shaderauswahl
bleibt unter *Grafik*, Curios über den Knopf im Inventar. Was geändert wurde, steht in `config/masbw-tasten.txt`; die
Datei löschen heißt beim nächsten Start noch einmal prüfen. Danach bleibt, was du selbst belegst.

Ju 87, Mle 1934 und Type 63 bleiben.

## Was drin ist (Stand 0.28.2)

### Soldaten

* **Kaserne** (Block): Rechtsklick öffnet die Anwerbeliste. Bezahlt wird mit Smaragden, im Kreativmodus gratis.
  Der Soldat erscheint vor der Tür der Kaserne. Höchstens 8 Soldaten je Spieler (einstellbar), dazu 4 je Ausbaustufe
  der Unterkunft, die Wachen arbeitender Außenposten und der Skill *Truppführer* (bis 2).
* **Teleport:** Springst du weit (Teleport-Befehl, Wegpunkt der Minikarte, Enderperle, Dimensionswechsel), kommen die
  Soldaten mit, die dir folgen und bis 48 Blöcke um die alte Stelle waren. Wer einen Posten hält, bleibt.
* **Rollen** mit TaCZ-Waffen (eine aus der Liste, zufällig):

| Rolle | Preis | Waffe | Besonderheit |
|---|---|---|---|
| Schütze | 8 | M4A1 / HK416D / SCAR-L / G36K | Allrounder |
| MG-Schütze | 14 | M249 / PKM | lange Feuerstöße |
| Scharfschütze | 14 | AI AWP / Mk 14 / SCAR Mk 20 | kämpft auf 20-70 Blöcke |
| Sanitäter | 10 | MP5A5 / Vector .45 | verbindet Kameraden und dich |
| Panzerabwehr | 16 | M4A1 / HK416D + Javelin (SBW) | 3 Flugkörper gegen Fahrzeuge mit Feindbesatzung und große Monster, ab 18 Blöcken |
| Pionier | 12 | M870 / AA-12 / M1014 | repariert Fahrzeuge der eigenen Seite |
| Funker | 15 | M4A1 / HK416D / SCAR-L | Mörserfeuer (SBW-Mörsergranaten) auf Gegner ab 24 Blöcken |

* **Kampf:** Abstand halten, seitlich ausweichen, Deckung zum Nachladen, flankieren, SBW-Splittergranaten werfen,
  M18-Rauch, wenn festgenagelt. Das Schießen selbst macht TaCZ (Ziehen, Magazin, Nachladen, Durchladen, Kugel, Klang).
  Stehend legen sie an, im Laufen schießen sie aus der Hüfte. Die Reserve ist TaCZ' Dummy-Munition an der Waffe:
  Soldaten müssen nachladen, gehen aber nie leer aus.
* **Schaden:** Deine Soldaten treffen mit **70 %** des Schadens, den die Waffe in deiner Hand macht (einstellbar,
  Voreinstellungen leicht 85 %, schwer 60 %). Du bist damit der Stärkste, und sie gewinnen trotzdem klar gegen Banditen
  (45 %). Gemessen auf 10 Blöcke: ein Soldat mit M4A1 legt einen Zombie mit 5 Treffern um (du mit 3).
* **Niederhalten:** Kugeln, die dicht neben einem Kämpfer einschlagen, drücken ihn in die Hocke und machen ihn
  ungenauer.
* **Verwundet statt tot:** Unter 30 % Leben gehen Soldaten zu Boden. Ein Kamerad zieht sie aus der Schusslinie und
  flickt sie zusammen. Nach 20 Sekunden ohne Hilfe verbinden sie sich selbst.
* **Lazarett statt Tod** (`soldiersSurvive`, an): Fällt einer deiner Soldaten, stirbt er nicht, sondern kommt verwundet
  ins Lazarett, mit Namen, Rang und Waffe. Steht die Sanitätsstation, ist er nach **3 Minuten** wieder fit und wartet
  dort, sonst nach **10 Minuten** am Gefechtsstand (ohne Basis: bei dir). Solange er im Lazarett liegt, zählt er zu
  deinen 8 Soldaten. Wachen der Außenposten fallen wie bisher.
* **Ränge:** Jeder Soldat hat einen Nachnamen und steigt durch Abschüsse auf (Zombie und andere Gegner 1 Punkt,
  Bandit 3): Rekrut, Gefreiter (10), Obergefreiter (30), Unteroffizier (75), Feldwebel (150). Jeder Rang gibt
  **4 Leben mehr** und streut **8 % weniger**; eine Meldung sagt dir, wer befördert wurde. Über dem Kopf steht Rang und
  Name, solange du ihn nicht selbst umbenannt hast.
* **Rangvorteile:** Ab Unteroffizier hat jede Rolle einen Vorteil (eine Meldung sagt ihn dir):

  | Rolle | Vorteil ab Unteroffizier |
  |---|---|
  | Schütze | längere Feuerstöße (5–8 statt 3–5 Schuss) |
  | MG-Schütze | hält doppelt so stark nieder |
  | Scharfschütze | trifft bis 90 statt 70 Blöcke, sieht weiter |
  | Sanitäter | flickt schneller (fast doppelt so schnell) und ganz statt zu 80 %, heilt 12 statt 8 Leben |
  | Panzerabwehr | 4 statt 3 Flugkörper |
  | Pionier | repariert doppelt so schnell |
  | Funker | Mörserfeuer alle 35 statt 60 Sekunden |

  Ein **Feldwebel** macht zusätzlich alle deine Soldaten in 24 Blöcken um ihn ruhiger (10 % weniger Streuung).
* **Personalakte** (Lagetisch, Reiter *Personal*): alle deine Soldaten mit Rang und Fortschritt zur nächsten
  Beförderung (★ ab Unteroffizier), Rolle, Abschüssen, Leben, Rüstung, Auftrag (folgt dir, hält Stellung, im Trupp, auf
  Wache, im Lazarett mit Restzeit) und Ort (in der Basis oder wie weit weg). Auch wer weit draußen in nicht geladenem
  Land steht, ist drin, mit dem Stand von seiner letzten Meldung (alle 5 Sekunden). Ein Klick wählt einen aus: unten
  umbenennen (leer lassen gibt ihm wieder „Rang Nachname“; ist er gerade weg, gilt der Name, sobald er zurück ist) und
  in den Trupp holen oder entlassen, solange er in geladenem Land steht. Wer endgültig fällt, verschwindet aus der Akte.
* **Rüstung geben:** Rechtsklick mit einem Helm, Brustpanzer, einer Hose oder Stiefeln auf einen deiner Soldaten zieht
  sie ihm an; was er vorher trug, bekommst du zurück. Schleichen + Rechtsklick mit leerer Hand: Er gibt dir seine ganze
  Rüstung. Neue Soldaten tragen Eisenhelm (außer Scharfschützen) und Schützen, MG-Schützen und Panzerabwehr ein
  Kettenhemd. Die Rüstung geht nicht kaputt und bleibt auch im Lazarett an ihm.
* **Keine Kugeln in die eigenen Leute** (abschaltbar): Treffer auf dich und deine Soldaten richten nichts an, und wer
  einen Kameraden in der Schusslinie hat, schießt nicht, sondern tritt zur Seite.
* **Rechtsklick auf einen eigenen Soldaten:** Mit leerer Hand schaltest du zwischen Folgen und Halten um (schleichend:
  Rüstung abgeben, siehe oben). Mit einer
  TaCZ-Waffe in der Hand tauschst du sie gegen seine (seine bekommst du ohne die Reserve). Wachen auf ihrem Posten
  (Wachhäuschen, Wachtürme, MG-Stellungen, Außenposten) bleiben dort: Rechtsklick und Funk lassen sie nicht folgen,
  abziehen kannst du deine Wachen nur am Lagetisch.
* **Funkgerät:** Schleichen + Rechtsklick wählt den Befehl, Rechtsklick sendet ihn. Befehle: Folgen, Halten,
  Vorrücken (zum Blickpunkt), Angreifen (Ziel im Visier), Aufsitzen (ins anvisierte SBW-Fahrzeug oder in deins),
  Absitzen, **Feuer frei**, **Nur erwidern**. Im Fahrzeug räumen Soldaten den Fahrersitz für dich.
* **Trupp:** Rechtsklick mit dem Funkgerät auf einen eigenen Soldaten nimmt ihn in deinen Trupp auf (er folgt dir) oder
  entlässt ihn (er bleibt, wo er ist). Gibt es einen Trupp, gehen Funkbefehle nur an ihn, egal wie weit weg; sonst an
  alle eigenen Soldaten in 128 Blöcken. So nimmst du drei mit auf Erkundung, und der Rest bleibt in der Basis.
* **Truppenmenü (Taste H, frei belegbar):** Links der Trupp (★, wo er auch ist) und alle eigenen Soldaten in 128 Blöcken
  (ohne Wachen) mit Waffe, Name, Lebensbalken, Auftrag und Entfernung; rechts der gewählte mit Rang und Rolle,
  Erfahrung bis zum nächsten Rang, Leben, Rüstung, Abschüssen, Waffe und Fahrzeug. Befehle an ihn: Folgen, Halten,
  **Zu mir** (kommt sofort her, auch aus einer anderen Dimension, und folgt dann), Feuer frei bzw. Feuer halten,
  Einsteigen (in dein Fahrzeug oder das anvisierte) bzw. Aussteigen, in den Trupp holen bzw. entlassen. Unten die
  gleichen Befehle an alle: an den Trupp, ohne Trupp an alle gezeigten. Das Menü frischt sich alle 2 Sekunden auf.
* **Formation:** Wer folgt, läuft an einem festen Platz: zwei schräg hinter dir links und rechts (2,5 Blöcke), einer
  5 Blöcke dahinter als Rückendeckung, weitere in einer zweiten Reihe. Die Formation dreht sich mit deiner Laufrichtung,
  nicht mit deinem Blick. Bleibst du stehen, sichern alle nach außen (vorne links, vorne rechts, hinten); im Laufen
  schaut die Rückendeckung immer wieder zurück. Drinnen und wo ein Platz nicht begehbar ist, gehen sie in Reihe, jeder
  2 Blöcke hinter seinem Vordermann, statt sich im Flur zu stauen. Über 40 Blöcke zurück holen sie per Teleport auf;
  ebenso, wer über 12 Blöcke weg ist und 3 Sekunden festhängt (hinter einer Wand, einem Zaun).
* **Türen und Tore:** Soldaten planen ihren Weg auch durch Stahltüren und die Schiebetore der Basis. Türen machen sie
  2 Blöcke davor auf und eine Sekunde nach dem Durchgehen wieder zu; ein Schiebetor fahren sie schon 5 Blöcke davor
  auf und schließen es, sobald niemand mehr davor steht. Bei Alarm bleiben die Tore zu.
* **Abschussliste** (oben rechts, von SBW): Es erscheinen nur deine eigenen Abschüsse und die deiner Soldaten, wenn du
  höchstens 64 Blöcke von ihnen weg bist. Basisschützen, Wachen und Banditen tauchen dort nicht auf.
* **Feuerdisziplin:** Bei *Nur erwidern* suchen sich Soldaten selbst keine Ziele weiter als 8 Blöcke, schießen aber auf
  alles, was sie, dich oder ihre Kameraden angreift, und auf das, was du triffst. Die Panzerabwehr schießt dann nur
  auf befohlene Ziele. Gut zum Schleichen, denn Schüsse locken Zombies an.

### Waffen aus dem Warzone-Paket

**Seit 0.28.2 nicht mehr im Paket** (siehe Ein-Klick-Update: ohne den Mod TaCZ:Arcana fehlen alle Modelle und
Texturen). Der Code bleibt: Legt man das Paket samt Arcana selbst dazu, gilt das Folgende. Mit dem Paket gibt es 151 Waffen mehr: Sturmgewehre, MPs, MGs,
Scharfschützengewehre, Flinten, Pistolen und Werfer aus Warzone, Black Ops 6/7 und Modern Warfare 2/3.

* **Bauen:** Waffen, Munition und Aufsätze entstehen wie alle anderen am TaCZ-Waffentisch (siehe „Waffen bauen“):
  Waffen und Aufsätze aus den drei Waffenteilen, Munition aus Kupfer und Schwarzpulver. Die COD-Punkte und die
  Kaufstation des Pakets gibt es nicht mehr.
* **Bei uns eingebaut:** Soldaten, Großmächte (West: M4, M13B, XM4, MCW, Holger …; Ost: Kastov, AEK-973, SVA 545 …;
  Volksrepublik: CR-56, BAL-27, Chimera), Banditen, Plünderer, Händler und die Beute in Stadtkisten, auch die seltenen
  starken Funde (M13B, MK35, Holger 26, TR2, Hawker HX, VEL 46, Feng82) in Stadtkisten und Versorgungsabwürfen, führen
  bzw. haben auch Warzone-Waffen, etwa die Hälfte ihrer Waffen kommt dann aus dem Paket (58 Waffen sind zugeordnet, ohne die übermächtigen JAK-Umbauten und
  ohne Waffen, die auf Distanz auf 1 Schaden fallen). Ohne Paket bleibt alles bei den
  TaCZ-Waffen.
* **Munition:** Munitionskisten der Basis geben für jede Waffe im Inventar Magazine ihrer eigenen Munition, also auch
  für die Warzone-Waffen.
* Laut den Autoren ist das Paket auf PvP abgestimmt; manche Waffen treffen härter als die TaCZ-Waffen.

### Waffen bauen

Jede Schusswaffe, aus TaCZ wie aus dem Warzone-Paket, baut der **TaCZ-Waffentisch aus drei Waffenteilen** statt aus
den 28 verschiedenen Zutaten der Pakete. Die Teile entstehen an der normalen Werkbank:

| Teil | Rezept (formlos) | Wofür |
|---|---|---|
| Waffenstahl | 2 Eisen + 1 Kohle | Lauf und Gehäuse jeder Waffe |
| Waffenmechanik | 1 Eisen + 1 Kupfer + 2 Redstone | Verschluss, Abzug, Zuführung |
| Präzisionsteil | 1 Gold + 1 Glasscheibe + 1 Redstone | Präzisions- und Scharfschützengewehre, Werfer |

Wie viele Teile eine Waffe braucht, hängt von ihrer Art ab, starke Waffen kosten bis doppelt so viel (Schaden pro
Sekunde gegenüber dem Üblichen der Art):

| Art | Stahl | Mechanik | Präzision | Beispiel |
|---|---|---|---|---|
| Pistole | 3 | 1 | 0 | Glock 17 (Hand Cannon: 16 / 8 / 4) |
| Maschinenpistole | 4 | 2 | 0 | VEL 46, AMR9 Ettin 5 / 2 |
| Sturmgewehr | 6 | 3 | 0 | M4, AK; BAS-M 7 / 3 |
| Kampf- und Präzisionsgewehr | 6 | 3 | 2 | TR2, SCAR-H; Deathmarch 12 / 6 / 4 |
| Flinte | 5 | 2 | 0 | SPAS-12; Marine SP 8 / 3 |
| Maschinengewehr | 10 | 5 | 0 | M249; Minigun 11 / 5 |
| Scharfschützengewehr | 8 | 3 | 3 | AWM; Antimaterial (ab 60 Schaden) 12 / 4 / 4 |
| Werfer | 8 | 4 | 2 | RPG-7; Grim Reaper 16 / 8 / 4 |

Ein Sturmgewehr kostet so etwa 15 Eisen, 6 Kohle, 3 Kupfer und 6 Redstone.

**Munition** braucht nur Kupfer und Schwarzpulver, schwere Munition dazu Eisen. Die Menge richtet sich nach dem
Kaliber, also danach, welche Waffen sie verschießen; der Tisch macht so viele Schuss wie im Rezept des Pakets:

| Kaliber | je | Kupfer | Schwarzpulver | Eisen | Beispiel |
|---|---|---|---|---|---|
| Pistole/MP (9 mm, .45 …) | 30 Schuss | 1 | 1 | 0 | 50 × 9 mm: 2 Kupfer, 2 Pulver |
| Gewehr (5,56, 7,62 …) | 30 Schuss | 2 | 1 | 0 | 60 × 5,56 mm: 4 Kupfer, 2 Pulver |
| Schrot | 12 Patronen | 1 | 1 | 0 | |
| Schwer (ab 24 Schaden, .50, .338 …) | 10 Schuss | 2 | 1 | 1 | |
| Raketen und Granaten | 1 Stück | 0 | 2 | 1 | 3 RPG-Raketen: 6 Pulver, 3 Eisen |

**Aufsätze** entstehen aus den Waffenteilen, je nach Art:

| Aufsatz | Stahl | Mechanik | Präzision |
|---|---|---|---|
| Visier, Zielfernrohr | 1 | 0 | 2 |
| Mündung (Schalldämpfer, Kompensator) | 2 | 1 | 0 |
| Schaft | 2 | 0 | 0 |
| Griff | 2 | 0 | 0 |
| Laser, Lampe | 0 | 1 | 1 |
| Erweitertes Magazin | 2 je Stufe | 1 je Stufe | 0 |

Munition, die keine Waffe verschießt (die COD-Punkte des Warzone-Pakets), fällt weg. Einstellung *Einheitliches
Waffen-Crafting* (Reiter Rohstoffe, an); aus gelten wieder die Rezepte der Pakete (nach /reload).

### Banditen (früher Söldner)

* Spawnen selten unter freiem Himmel (abschaltbar), tragen TaCZ-Waffen (AK-47, AK-74M, SKS, Typ 81, QBZ-95, Uzi,
  UMP45, MP5, Glock 17, M1911, M870, SWD, Kar98k, M700, RPK, PKM) mit **45 % Schaden** (einstellbar). Ihre
  Schrotflinten treffen davon nur ein Viertel (also gut 11 %), damit ein Schuss aus der Nähe nicht gleich die Hälfte
  deines Lebens nimmt. Ihre Handgranaten sind genauso abgeschwächt wie ihre Waffen. Wie schnell sie dich erwischen,
  gemessen mit Treffern, die alle sitzen (du hast 20 Leben; im Spiel gehen viele Kugeln daneben, und du bewegst dich):

  | Banditen mit | ohne Rüstung | in Eisen | in Diamant |
  |---|---|---|---|
  | AK-47 (10 Blöcke) | 5 Treffer, gut 3 s | 9 Treffer, knapp 5 s | etwa 12 Treffer |
  | Glock 17 (10 Blöcke) | 7 Treffer, knapp 5 s | 17 Treffer | 33 Treffer |
  | M870 (3 Blöcke) | 6 Schüsse, knapp 8 s | etwa 10 Schüsse | etwa 13 Schüsse |

  Die Sekunden zählen ab dem Moment, in dem er dich sieht (mit Reaktionszeit und Anlegen).

  Zum Vergleich: Ein Zombie braucht 7 Schläge gegen dich ohne Rüstung, 15 in Eisen.
* **Plünderer** (abschaltbar): nur in der Stadt (Sperrzone), im Schnitt alle sieben Minuten, die du dort bist, zwei bis
  drei zusammen, 36 bis 56 Blöcke von dir und nie zwei Gruppen dicht beieinander. Zerlumpte Kleidung, keine Rüstung, 18 Leben, keine Granaten und kein
  Verbandszeug. Sie tragen einfache Waffen (Glock 17, M1911, CZ75, Uzi, TEC-9, SKS, Kar98k) mit drei Vierteln des
  Banditenschadens und greifen dich, deine Soldaten und Zombies an. Deine Soldaten schießen auf sie wie auf Banditen.
* Rollen: Schütze, Scharfschütze (Zielfernrohr blitzt vor dem Schuss), Schwerer (MG, zäh), Sanitäter, Offizier
  (funkt sein Ziel an alle Banditen in der Nähe).
* Beute: TaCZ-Patronen passend zur Waffe, mal eine Granate, ein Medkit, Smaragde. Selten die Waffe selbst, dann als
  ganz normale TaCZ-Waffe ohne Abschwächung und ohne Reserve.

### Großmächte

Drei Armeen draußen im Land: **Westallianz**, **Ostblock** und **Volksrepublik**. Sie kämpfen zu Fuß, ohne Fahrzeuge,
mit derselben Kampf-KI wie die Banditen (Deckung, Flankieren, Sanitäter, Granaten) und mit demselben abgeschwächten
Schaden (`mercenaryDamage`, 45 %). Westallianz gegen Ostblock und Volksrepublik; Ostblock und Volksrepublik verstehen
sich. Banditen sind Gegner aller.

| | Westallianz | Ostblock | Volksrepublik |
|---|---|---|---|
| Uniform | Coyote-Tarn, sandfarbener Helm, blaues Abzeichen | grünes Flecktarn, dunkelgrüner Helm, rotes Abzeichen | blaugrünes Digitaltarn, graugrüner Helm, gelbes Abzeichen |
| Offiziere | blaues Barett | rotes Barett | rotes Barett |
| Schützen | M4A1, HK416, SCAR-L, M16A4 | AK-74M, AK-12, AK-47 | QBZ-95, QBZ-191, Typ 81 |
| MG | M249 | PKM, RPK | RPK |
| Präzision | Mk 14, M700 | SWD | SWD, SKS |

* **Gebiete:** Das Land ist in Quadrate von 1024 × 1024 Blöcken geteilt, jedes gehört einer Macht (fest aus dem
  Weltseed). Die Militärkarte zeigt sie leicht getönt in ihrer Farbe mit Namen; mit der Maus darüber steht dein Ruf.
* **Nur außerhalb der Städte:** Nichts von ihnen entsteht in einer Sperrzone oder einer Stadt von Lost Cities, und
  Patrouillen halten 64 Blöcke Abstand zum Stadtrand, 220 zur Basis, 150 zu Außenposten, 120 zu Posten. Die Stadt
  gehört den Zombies und Plünderern.
* **Patrouillen** (abschaltbar, `nationPatrols`): im Schnitt alle zehn Minuten, die du draußen bist, eine Gruppe von 4–6
  (Offizier, MG-Schütze, Sanitäter, Schützen, manchmal ein Scharfschütze), 56–88 Blöcke von dir und außer Sicht, nie
  zwei dicht beieinander. Jede vierte trifft auf eine feindliche Patrouille: ein **Grenzgefecht**, in das du eingreifen
  kannst.
* **Ruf** je Macht, von −50 bis 100, am Anfang 0:

  | Ruf | Stufe | Was das heißt |
  |---|---|---|
  | bis −30 | feindlich | Patrouillen und Stützpunkte greifen dich und deine Soldaten an, die Basisgeschütze schießen auf sie |
  | −29 bis 14 | neutral | sie lassen dich in Ruhe; der Quartiermeister verkauft Munition und Versorgung |
  | 15 bis 39 | geschätzt | dazu ihre Waffen und Aufsätze |
  | ab 40 | verbündet | dazu MG und Präzisionsgewehr, bessere Preise |

  Eine friedliche Gruppe angreifen kostet einmal 5, jeder Abschuss danach 2: Eine ganze Patrouille von 7 Mann kostet
  19, die Macht bleibt neutral; erst wer zwei Gruppen aufreibt, macht sie zum Feind. **Ist sie schon feindlich, kostet
  der Kampf gegen sie nichts mehr** (Notwehr), und tiefer als −50 sinkt der Ruf nicht. Schlechter Ruf erholt sich um 5
  je Tag Richtung 0: Nach spätestens fünf Tagen ist eine Macht wieder neutral. Ruf bringen: Abschüsse ihrer Feinde (+3),
  Banditen in ihrem Gebiet (+1), Handel (+1, höchstens 6 je Tag und Macht) und ihre Aufträge (+10). Wer angegriffen
  wird, wehrt sich mit seinem Trupp, auch bei neutralem Ruf. Kippt der Ruf in eine andere Stufe, steht es im Chat.
* **Stützpunkte** (zwei von drei Posten draußen im Land): HESCO-Wall, Stacheldraht, Drachenzähne vor dem Tor,
  Wachturm, fünf Mann der Macht, der das Gebiet gehört, darunter ein **Quartiermeister** (Rechtsklick: Handel gegen
  Smaragde). Wer auf sie schießt, macht den Stützpunkt feindlich; nach einem Tag beruhigt er sich wieder, wenn dein
  Ruf nicht feindlich ist. Ein Handelsposten aus einer älteren Welt wird zum Stützpunkt, sobald du in die Nähe kommst.

  | Der Quartiermeister verkauft | Smaragde | ab |
  |---|---|---|
  | 20 Schuss für ihr Gewehr (verbündet 25) | 1 | neutral |
  | Medkit (verbündet 3) | 4 | neutral |
  | Splittergranate, Rauchgranate | 2 | neutral |
  | 4 Brot, 3 Steak | 1 | neutral |
  | 20 Schuss für ihr MG (verbündet 25) | 1 | geschätzt |
  | ein Aufsatz | 6 | geschätzt |
  | Seitenwaffe (M9A4, CZ75) | 10 | geschätzt |
  | ein Gewehr ihrer Armee | 18 | geschätzt |
  | zwei Rohstoffe wie beim Quartiermeister der Basis | gleicher Preis | geschätzt |
  | ihr MG (M249, PKM, RPK) | 26 | verbündet |
  | ihr Präzisionsgewehr (Mk 14, SWD) | 24 | verbündet |

  Er kauft 24 verrottetes Fleisch, 6 Eisenbarren (verbündet 5), 3 Goldbarren oder 8 Schwarzpulver für je 1 Smaragd.
  Die Grundpreise sind die der früheren Handelsposten: Neutral bekommst du weniger als dort, mit gutem Ruf dieselben
  Waffen zu denselben Preisen, nur aus ihrer Armee, und verbündet mehr. Waffen, die du Gegnern abnimmst, bleiben
  billiger (aber selten).
* **Lagetisch:** Im Reiter *Lage* steht dein Ruf bei allen drei Mächten (Name in ihrer Farbe, Stufe, Wert).
* **Aufträge der Mächte:** Gut jeder dritte Auftrag am Lagetisch kommt von der Macht, der das Zielgebiet gehört (nie von
  einer feindlichen); er steht mit ihrem Namen davor da. Geschafft bringt er zum Lohn **+10 Ruf**, gescheitert kostet er
  3. Die Gegner sind wie sonst Banditen; alles bleibt draußen, keine Aufträge in der Stadt.
* **Angriffe auf die Basis:** Ist eine Macht feindlich, kommt jeder zweite Angriff von ihr statt von Banditen: ein
  Trupp zu Fuß in ihren Uniformen, so groß wie der Fußtrupp eines Banditenangriffs, höchstens 7 Mann, ohne Fahrzeuge,
  Mörser und Scharfschützen draußen. Abschaltbar wie alle Angriffe (`baseAttacks`).
* **Verbündete helfen:** Bei einem Angriff schickt jede verbündete Macht, die mit den Angreifern verfeindet ist
  (Banditen: alle), in 60 % der Fälle eine Patrouille von 4–6 Mann. Sie bezieht seitlich vor dem Tor Stellung, und
  wenn nach fünf Minuten kein Gegner mehr da ist, zieht sie weiter.
* Abschaltbar auf der Seite *Gegner* (`nations`).

### Posten und Banditenlager

* **Banditenlager** (einer von drei Posten): sechs bis sieben Banditen (Offizier, MG-Schütze, Scharfschütze auf dem
  Turm, Sanitäter, Schützen), feindlich, mit drei Mal so viel Beute in den vier Fässern.
* **Wo:** 250 bis 600 Blöcke von dir, mindestens 500 Blöcke auseinander, höchstens zwei im Umkreis von 1200 Blöcken;
  nie in einer Sperrzone oder Stadt, nicht näher als 350 Blöcke an der Basis und 250 an einem Außenposten. Gebaut wird
  ein Posten erst, wenn du auf 112 Blöcke herankommst.
* **Karte:** Auf 80 Blöcke hast du ihn entdeckt; dann steht er auf der Militärkarte (Stützpunkte als Zelt in der Farbe
  ihrer Macht, Banditen als Lager). Sind alle tot, ist er geräumt.
* Abschaltbar auf der Seite *Gegner* (`mercPosts`).

### Stützpunkt (Basis)

Die Basis aus Modern Arms, umgebaut auf die Fahrzeuge von SBW und dem Vintage Vehicle Pack, SBW-Energie und
SBW-Geschütze.

![Die voll ausgebaute Basis](docs/img/basis_layout.png)

* **Start:** Beim ersten Betreten einer Welt bekommst du den Stützpunkt-Planer, solange es noch keine Basis gibt
  (craften geht auch: Papier, Karte, Eisenbarren, Kompass).
* **Große oder kleine Basis:** Beim ersten Rechtsklick mit dem Planer fragt ein Menü, welche Basis es werden soll
  (Abschnitt „Kleine Basis“ unten). Die Wahl gilt bis zur Gründung; Schleichen + Rechtsklick bricht ab und fragt
  beim nächsten Mal wieder.
* **Stützpunkt-Planer:** Stell dich dorthin, wo das Haupttor stehen soll, und schau in Richtung Basis. Ein Rechtsklick
  vermisst das Gelände und zeigt die Umrisse, ein zweiter Rechtsklick an derselben Stelle gründet die Basis.
  Schleichen + Rechtsklick bricht ab. Du hast eine Basis pro Welt. Gelände mit über 15 % Wasser wird abgelehnt.
  Der Kern (140 × 84) wird eingeebnet und läuft über 15 Blöcke ins Gelände aus. Auf ebenem Land bleibt der Übergang
  glatt; nur wo Hügel oder Senken angeglichen werden, ist die Böschung etwas unruhig, damit sie natürlich aussieht.
* **Nachplanieren:** Bis 0.23.1 vermaß der Planer Chunks außerhalb der Simulationsweite falsch; dort blieben Hügel,
  Bäume und schwebendes Laub stehen. Jetzt lädt er jeden Chunk zum Vermessen. Eine schon stehende Basis wird einmal
  Chunk für Chunk nachgearbeitet (sobald er geladen ist, drei Chunks pro Sekunde): Auf dem eingeebneten Gelände kommt
  alles Gewachsene über der Basishöhe weg (Erde, Stein, Erze, Felsbrocken, Tropfstein, Bäume, Laub, Pflanzen), in der
  Böschung alles, was steiler als 45 Grad ist. Seit 0.26.1 wird jede Basis noch einmal so nachgeräumt, weil vorher
  Erze schwebend stehen blieben. Was die Basis gebaut hat, bleibt. Achtung: Auch selbst gepflanzte Bäume oder aufgeschüttete Erde auf dem
  Gelände der Basis verschwinden dabei.
* **Gründung:** Zaun mit Stacheldraht und HESCO-Wand, Wachtürme, Torwache mit Schranke, Straßen und Gefechtsstand mit
  Lagetisch. Die Gebäudeschilder hängen über der Eingangstür.
* **Zaun:** Nach jedem fertigen Bau setzt die Basis fehlende Stücke Maschendraht, Tore und Stacheldraht wieder, wo der
  Plan sie vorsieht (das Einebnen eines Anbaus kann sonst eine Lücke in einen schon stehenden Zaun reißen). Was ein
  Anbau bewusst offen lässt (seine Zufahrt), bleibt offen.
* **Nachbesserung:** Eine Basis aus einer älteren Fassung bekommt Änderungen an stehenden Gebäuden einmal von selbst,
  sobald du höchstens 160 Blöcke vom Lager weg bist: die Schilder über den Türen, die T-Wände vor dem Gefechtsstand
  weg, die Tür des Towers auf der Ostseite (im Westen steht die Wand von Hangar 1 davor) und die neuen MG-Nester.
* **Lagetisch:** Hat die Reiter Bauen, Lage, Wache und Lager. Bezahlt wird zuerst aus dem Inventar, der Rest aus dem
  Nachschublager. „Ansehen“ zeigt ein Gebäude vorher als Hologramm. „Erneuern“ baut ein stehendes Gebäude für die
  halben Kosten neu.
* **Wache:** Soldaten auf Posten stellen. Alarm, Sirene und Durchsagen.
* **Angriffe:** Banditen greifen die Basis an, standardmäßig alle 3 Tage und in der Stärke *leicht*. Sie kommen mit
  Fahrzeugen: zuerst ein Pickup mit MG, dann ein BTR-4 (Vintage Vehicle Pack), bei großer Basis ein BMP-2 (Vintage Vehicle Pack) und später
  ein T-90M (Vintage Vehicle Pack).
  Ab Stärke *normal* bringen sie manchmal einen SBW-Mörser mit. Es gibt
  keinen Blockschaden, und Angriffe lassen sich im Lagetisch oder in der Config abschalten.
* **Werkbänke:** In der Fahrzeughalle steht der SBW-Umschmiedetisch, im Gefechtsstand eine SBW-Ladestation.
* **Quartiermeister:** Sobald das Nachschublager steht, steht dort ein Quartiermeister neben den Kisten (fehlt er, kommt
  nach spätestens 10 Sekunden ein neuer). Er ist unverwundbar und verkauft zu festen Preisen, nie ausverkauft, was die
  Basis nicht selbst herstellt. Munition macht die Fabrik, Strom die Raffinerie; die Smaragde aus der Stadt werden hier
  zu Baumaterial:

  | Ware | Smaragde |
  |---|---|
  | 3 Eisenbarren, 4 Kupferbarren, 2 Stahlbarren | je 1 |
  | 6 Redstone, 6 Lapislazuli | je 1 |
  | 8 Kohle, 8 Glas, 32 Bruchstein | je 1 |
  | 1 Wolframbarren | 2 |
  | 1 Hartmetallbarren | 2 |
  | 1 Diamant | 6 |
  | 1 Bauplan-Datenchip | 10 |
  | 1 Netherit-Schmiedevorlage | 12 |
  | 1 Netheritbarren | 12 |
  | Medkit | 3 |
  | Splitter- oder Rauchgranate | 2 |

  Netherit gibt es hier, damit niemand in den Nether muss.

  **Fahrzeug-Bauteile** gibt es fertig, weil sie in SBW sehr teuer sind (der große Akku braucht 36 Akkuzellen, das
  schwere Waffenmodul drei Materialpakete und Netherit). Die Rezepte an der Werkbank bleiben.

  | Bauteil | Smaragde |
  |---|---|
  | großer Motor | 6 |
  | mittlerer / großer Akku | 8 / 28 |
  | leichtes / mittleres / schweres Waffenmodul | 6 / 16 / 32 |
  | Ancient CPU (F-22, B-2) | 24 |
  | TOW-Werfer (Pickup TOW) | 8 |
  | GMLRS-Rakete (HIMARS) | 2 |
  | SBW-Ladestation (für unterwegs: neben das Fahrzeug stellen, Kohle oder Holz hinein, lädt Fahrzeuge im Umkreis) | 10 |

  **Verwerten:** Schleichen + Rechtsklick auf ihn mit einer Waffe oder einem Aufsatz in der Hand zerlegt das Stück:
  Jede TaCZ-Waffe gibt **4 Stahlbarren** (je Aufsatz darauf einen mehr), jeder lose Aufsatz **3 Eisenbarren**. So wird
  aus überzähligen Funden Baumaterial.

  **Was ein Fahrzeug kostet** (Zutaten am Terminal, alles in Smaragden gerechnet, mit den Bauteilen von hier): Pickup
  24, Tigr und Humvee 34, Bushmaster 38, Schützenpanzer (BMP-3, Puma, CV90, BTR-4) 61–66, M1A1 91, Kampfpanzer
  (T-90M, Leopard 2, Challenger, M1A2) 127–163, Hubschrauber 52–126 (Ka-52 52, AH-64 61 bzw. 107, Mi-24 126), Jäger
  63–155, A-10 107, C-130 270, B-2 510. Ein Auftrag bringt etwa 20–30 Smaragde, dazu kommen Stadtkisten, Banditen und
  das Verwerten. Ein Kampfpanzer sind damit gut eine Stunde Spiel, ein Geländewagen ein bis zwei Aufträge. Die Basis
  braucht zusammen rund 980 Eisen (gut 300 Smaragde), über alle Ausbaustufen verteilt. Munition und Strom für die
  Fahrzeuge kosten nichts: Die Basis lädt und munitioniert auf, die Fabrik macht ihre Munition ohne Zutaten.

#### Kleine Basis

![Die kleine Basis von vorn](docs/img/basis_klein.png)

Kompakt (Zaun 129 × 121, mit Startbahn und Böschung etwa 210 × 190), sonst wie die große: Eingeebnet wird der ganze
Kern samt Startbahn (185 × 159), auslaufend über 15 Blöcke ins Gelände. Zaunflicken, Strom, Munition, Reparieren,
Laden und Aufmunitionieren auf den Plätzen funktionieren genauso.

* **Aufbau:** Vor dem Haupttor liegt quer die Startbahn (177 × 15). Das Haupttor ist 27 breit (ein Schiebetor) und
  führt in den Mittelgang bis zum Platz vor der Unterkunft. Links am Gang Hangar 1 und die Fahrzeughalle, rechts
  Hangar 2, der Gefechtsstand, die Hubschrauberlandeplätze und die Sanitätsstation (längs am Ostzaun). Hinten quer die
  Unterkunft, hinten links der Versorgungshof. Alle Tore und Öffnungen zeigen zum Gang: Flugzeuge rollen aus dem Hangar
  über den Gang durchs Tor auf die Bahn, Panzer aus der Halle direkt hinaus.
* **Bei der Gründung fertig:** Zaun, zwei Rollen Stacheldraht, HESCO hinter dem vorderen Zaun, Schiebetor, zwei
  Wachtürme am Tor, die Torwache draußen vor dem Tor, an jeder Ecke ein Betonbunker mit MG-Schützen, zwei MG-Nester
  vorn, Gefechtsstand (Lagetisch: Einsatz, Bauen) und Unterkunft mit Rekrutierung (+4 Soldaten).
* **Ausbau:** Hangars (2, je 24 × 32 innen, 9 hoch, je ein Terminal), Fahrzeughalle (3 Hallen, Stufe 2: 5),
  Hubschrauberlandeplätze (2), Sanitätsstation, Versorgungshof, Unterkunft Stufe 2 (+4), Nahbereichsschutz (eine HPJ-11
  vorn links) und Flugabwehr (eine HPJ-11 hinten rechts, beide brauchen den Versorgungshof). Jedes HPJ-11 steht dort
  auf einem **Geschützturm** (5 × 5, 4 Blöcke hoch, Leiter zur Basis hin, oben ohne Brüstung): gerade hoch genug, um
  über den Zaun auf Gegner ab etwa 5 bis 8 Blöcken vor dem Zaun zu schießen, rundum frei; Laternen stehen erst 13
  Blöcke weiter. Schon gebaute Stellungen bekommen den Turm als Nachbesserung, das Geschütz wird hinaufgestellt. Kein Silo, kein
  Schießstand, keine Raffinerie und Fabrik, kein Fahrzeugpark; C-130, B-2 und B-52 passen nur in die große Basis.
* **Versorgungshof:** Lagerhalle mit Werkstatt (breites Tor in der Nordwand, zur Basis hin; ein Plattenweg führt durch
  den Hof zum Platz), Munitionsbunker, zwei Generatoren und Tankstelle. Die Werkstatt legt
  alle 5 Minuten eine Lieferung in ihre Kisten (32 Bruchstein, 6 Eisen, 4 Kupfer, 4 Redstone, 6 Kohle, 4 Schwarzpulver,
  4 Glas, 8 Bretter, 8 Sand), solange Platz ist. Das Kraftwerk macht wie die Raffinerie 36 MFE Strom pro Minute, die
  Munition füllt sich wie mit der Fabrik nach (72 Punkte pro Minute, mehr mit Schwarzpulver und Metall in den ersten
  vier Kisten an der Ostwand). Über keiner Kiste steht etwas, sie gehen alle auf.
* **Werkstatt Stufe 2** (Ausbau, braucht den Versorgungshof): eine zweite Werkhalle hinter den Landeplätzen mit Öfen,
  Amboss und 13 weiteren Kisten. Jede Lieferung der Werkstatt ist dann doppelt so groß (alle 5 Minuten 152 statt
  76 Teile). Ihre Kisten zählen beim Bauen und beim Quartiermeister zum Lager.
* **Feldküche mit Gewächshaus** (Ausbau, hinter der Fahrzeughalle): Gewächshaus aus Glas mit Beeten (Weizen, Karotten,
  Kartoffeln, Rote Bete) und Wassergräben, die Küche mit Herden und Vorratskisten, ein Speisezelt mit Tischen. Alle
  5 Minuten legt sie Essen in die Vorratskisten: 8 Brot, 4 Steak, 6 Ofenkartoffeln, 4 Brathähnchen, 6 Karotten,
  4 Äpfel. Solange sie steht, heilen Soldaten in der Basis (nicht im Gefecht, nicht verwundet) 1 Herz alle 2 Sekunden.
* **Quartiermeister:** Er steht in der Lagerhalle des Versorgungshofs und handelt dort wie in der großen Basis. Was die
  Werkstatt in ihre Kisten legt, zählt beim Bauen als Lagerbestand.
* **Eckbunker:** Der Schütze schießt nach vorn und zu beiden Seiten (110° links und rechts der Ecke), nie in die Basis.
* **Licht:** Die Basis ist nachts überall wenigstens schwach beleuchtet (Blocklicht 4 draußen, 8 in den Räumen), auch
  ohne Strom. Draußen stehen 45 Laternen am Rand der Wege und am Gang (alle 8 Blöcke, nicht vor den Toren der Hangars
  und den Buchten der Fahrzeughalle) und 7 Flutlichtmasten auf freien
  Rasenflächen (sie leuchten immer, anders als die 5 Masten der Stromversorgung). In dunklen Räumen sitzen 27 Leuchten
  mehr in der Decke. Nichts davon steht auf Wegen, Straßen, Fahrzeug- oder Landeplätzen oder vor Türen. Freie Flächen
  im Zaun sind Rasen statt Waldboden.
* **Nachbesserung (0.26.1):** Eine schon gebaute kleine Basis bekommt das alles von selbst, sobald du in der Nähe bist:
  Lagertor nach Norden (die Kisten der Nordwand wandern an die Ostwand, ihr Inhalt kommt mit), keine Fässer mehr über
  den Kisten, das Schild der Werkstatt Stufe 2 über dem Tor statt in der Luft, das Zaunstück vor dem Hof weg, Rasen,
  Laternen, Masten und Deckenleuchten. Mit 0.26.2 kommen die Laternen vor den Buchten der Fahrzeughalle weg.
* **Erneuern:** Die Lagerhalle lässt sich am Lagetisch erneuern (halbe Kosten, baut fehlende Blöcke nach), auch wenn
  die Werkstatt Stufe 2 steht. Die steht als eigenes Gebäude daneben, deshalb sperrt sie die Lagerhalle nicht mehr.

#### Strom und Munition

SBW-Fahrzeuge und -Geschütze laufen mit Energie (FE), Diesel gibt es nicht mehr. Die Basis zählt ihren Strom in
**MFE** (Millionen FE). Alles läuft über die Systeme der Basis, ohne dass du selbst laden musst:

* **Strom:** Jede Basis startet mit **200 MFE**. Bis zur Raffinerie kommen 0,8 MFE alle 5 Sekunden aus der Heimat
  nach (bis 200). Die **Raffinerie** fördert Öl und macht in ihrem Kraftwerk **36 MFE pro Minute** daraus, ganz ohne
  Zutaten, dazu 0,4 MFE je Einheit Biomasse aus den Beschickungskisten. Der Speicher fasst 600 MFE, mit Raffinerie
  3000. **Ein Kampfpanzer lädt mit 10 MFE voll.**
* **Ladestationen:** Unter **jedem Fahrzeugplatz liegt eine SBW-Ladestation im Boden** (Hallen, Fahrzeugpark,
  Abstellplatz, Landeplätze, Flugfeld). Die Basis hält jede SBW-Ladestation auf ihrem Gelände voll, auch eine, die du
  selbst aufstellst. Die Station lädt wie in SBW üblich alles in 8 Blöcken Umkreis.
* **Ladesäulen** (früher Zapfsäulen): Mit einem Gerät mit Akku in der Hand (SBW-Akkupacks, Drohnen, Energiewaffen)
  lädt ein Rechtsklick es aus dem Strom der Basis.
* **Biogas-Generator** (der kleine Block, früher Diesel-Destille): Er macht aus Biomasse und Hitze von unten Strom. Auf
  dem Gelände der Basis gibt er ihn an ihren Speicher ab, sonst lädt man direkt an ihm.
* **Munition:** Der Vorrat der Basis zählt Punkte (Start 400, Lager 1000, mit Fabrik 3000). Bis zur
  **Munitionsfabrik** kommen 5 Punkte alle 10 Sekunden aus der Heimat. Die Fabrik macht dann **12 Punkte alle 10
  Sekunden ganz ohne Zutaten** (nur etwas Strom), mit Schwarzpulver und Metall in den Eingangskisten bis zu 128 Punkte
  mehr. Eine volle Ladung einer Munitionssorte kostet 3 Punkte.
* **Günstige SBW-Munition** (Einstellung, an): SBW macht Munition aus Stahl, Kupferplatten, Zündhütchen, Wolfram und
  Gefechtsköpfen, das ist im Überleben kaum zu bezahlen. Zusätzlich gibt es formlose Rezepte aus Eisen, Kupfer,
  Schwarzpulver und TNT, zum Beispiel 3 Eisen + Schwarzpulver + TNT = 4 Sprenggranaten für Panzer, 3 Eisen + Redstone
  + TNT + Feuerwerksrakete = 2 Javelin. Insgesamt sind es 15 Sorten. Patronen für die Handwaffen macht der
  TaCZ-Waffentisch (zum Beispiel 45 Schuss 5,56 mm aus 15 Kupfer und 3 Schwarzpulver).
* **Munitionskisten** der Basis geben für jede TaCZ-Waffe in deinem Inventar zwei Magazine Patronen (bis vier im
  Inventar liegen), für Javelin und Igla zwei Flugkörper, und eine Granate.
* **Automatisch versorgt:** Ein Fahrzeug, das still auf einem Platz steht (Hallenbucht, Fahrzeugpark, Abstellplatz,
  Landeplatz, Hangar), wird alle 2 Sekunden **repariert** (10 % der Hülle), **geladen** (25 % der Energie) und
  **aufmunitioniert**: Für **jede Munitionssorte jeder Waffe** (beim M1A2 also Wuchtgeschoss, Sprenggranate und
  MG-Munition) kommt je Runde gut ein Drittel der vollen Ladung in den Laderaum, voll ist es nach etwa 6 Sekunden.
  Voll heißt, nach Kaliber: **MG 7,62 mm 3200 Schuss, MG 12,7 mm 1600, Maschinenkanone (20–40 mm) 800 je Sorte,
  Kanone 160 Granaten auf alle Sorten verteilt** (mindestens 48 je Sorte), **Lenkflugkörper 48**, Raketen und Bomben
  16 Magazine. Der Laderaum ist die Grenze: Passt das nicht hinein, bekommt jede Sorte gleichmäßig weniger. MGs, die SBW-Gewehr- oder
  schwere Munition verschießen, bekommen sie als Munitionsstücke in den Laderaum. Fahrzeuge mit Banditenbesatzung
  werden nicht versorgt. (Bis 0.26.2 waren es 4 Magazine je Sorte, und weil die meisten Fahrzeugwaffen gar kein
  Magazin haben, nur 4 Schuss.)

#### Verteidigung

Am Lagetisch baust du feste Stellungen, alles ohne Science-Fiction. Alle Anlagen kämpfen gegen Monster, Banditen und
Fahrzeuge mit Banditenbesatzung (die Banditen stehen dafür im Scoreboard-Team `masbw_soeldner`). Eigene Soldaten,
Dorfbewohner und Mitspieler lassen sie in Ruhe. Ein gefallener Schütze oder ein zerstörtes Geschütz wird nach einer
Minute Ruhe ersetzt.

| Anlage | Was dort steht | Zahl | Reichweite | Wofür |
|---|---|---|---|---|
| MG-Nester | Nester vor dem Hauptzaun (5 × 5, halbhohe Sandsack-Brüstung, Tarndach aus Laub), je ein MG-Schütze; dazu 2 Feuerplattformen am hinteren Zaun | 4 + 2 | ca. 60 | Zombies, Banditen und Monster vor dem Zaun |
| MG-Nester an den Flanken | dieselben Nester vor dem West- und dem Ostzaun | 4 | ca. 60 | vor Fahrzeugpark und Ostbereich |
| Torbunker | zwei Betonbunker vor dem Haupttor, links und rechts der Straße: drinnen ein MG-Schütze hinter der Schießscharte, auf dem Dach eine **Kornet** (Vintage Vehicle Pack) | 2 + 2 | 60 / 160 | MG gegen alles vor dem Tor, Kornet: gelenkte Flugkörper gegen feindliche Fahrzeuge und große Monster |
| Nahbereichsschutz | Stellung mit 2 SBW-HPJ-11 (30-mm-Gatling mit Radar) rechts hinter dem Haupttor, Sandsackwall einen Block hoch (die Rohre schießen darüber) | 2 | 256 | holt Mörsergranaten und Raketen herunter, trifft Hubschrauber und Fahrzeuge |
| Flugabwehr | Stellung mit 2 HPJ-11 und Radarmast daneben | 2 | 256 | Hubschrauber und alles aus der Luft |
| MG-Stellungen am Flugfeld, am Silo | Feuerplattformen | 2 + 1 | ca. 60 | Startbahn, Silo |

Nester und Torbunker stehen vor dem Zaun: Das Vorfeld (und für die Flanken die Streifen davor) wird beim Bau zuerst
eingeebnet. Die Basis räumt eigene Schützen und Geschütze ab, die zu keiner Stellung mehr gehören (nach einem Umbau der
Verteidigung: die alten Plattformen bleiben stehen, ihre Besatzung und das alte TOW-Gestell gehen). **In einer
bestehenden Welt** die Verteidigungsgebäude am Lagetisch „Erneuern“: Dann wird das Vorfeld eingeebnet und die neuen
Stellungen entstehen.

* **MG-Schützen:** Sie zählen nicht zum Soldatenlimit und lassen sich weder per Funk noch per Rechtsklick befehligen.
  Sie bleiben in ihrem Nest, Bunker oder auf ihrer Plattform.
* **HPJ-11:** Er gehört dem Gründer der Basis und schießt nur, solange dieser online ist. Solange er Strom hat, schießt
  er **ohne Munitionsgrenze**: Die Basis legt ihm jede Viertelsekunde 64 Schuss 30 mm in den Laderaum, umsonst. Er
  feuert in Stößen, bis das Rohr heiß ist (gut 100 Schuss in 10 Sekunden). Ohne Strom lädt er nur langsam aus dem
  Munitionsvorrat nach.
* **Kein Geländeschaden:** Die 30-mm-Granaten des HPJ-11 explodieren mit Flächenwirkung gegen Gegner, Fahrzeuge und
  Flugkörper, brechen aber keinen Block, weder beim Einschlag noch in der Explosion (überall, nicht nur in der Basis;
  auch wenn du selbst darin sitzt).
* **Explosionsfeste Basis:** In der Basis (Zaun plus 12 Blöcke) zerstören Explosionen keine Blöcke mehr: Granaten der
  Soldaten, Creeper, TNT, SBW-Granaten, Raketen und Bomben. Lebewesen und Fahrzeuge nehmen weiter Schaden. Bricht ein
  Geschoss beim Einschlag selbst Blöcke (SBW-Kanonen), steht im Umkreis von 3 Blöcken am Ende desselben Ticks alles
  wieder da, mit Inhalt, und es fällt nichts heraus. Von Hand abbauen geht wie immer. Einstellung *Basis explosionsfest*
  (Reiter Basis, an). Löcher von vorher flickt „Erneuern“ am Lagetisch oder die Pioniere.
* **Kornet (Torbunker):** Die Feuerleitung sucht ein Ziel in Sichtlinie (18 bis 160 Blöcke, darunter kann der Javelin nicht
  mehr einschwenken) und schießt alle 8 Sekunden
  einen Flugkörper. Ab 40 Blöcken greift er von oben an. Jeder Schuss kostet 2 Munitionspunkte und 0,6 MFE. Die
  Tandem-Hohlladung nimmt zusätzlich 30 % der Hülle: Ein Pickup ist nach zwei Treffern hin, ein Kampfpanzer nach vier.
  Setzt sich ein Spieler an die Kornet (Leiter außen am Bunker aufs Dach), schießt er selbst.

![Reichweite der Geschütze](docs/img/basis_reichweiten.png)

#### Raketensilo

Im Ostbereich hinter der Raffinerie, nach Stromversorgung und Munitionslager (512 Bruchstein, 96 Eisen, 8 Eisenblöcke,
32 Redstone, 16 Obsidian, 8 Glas, 4 Komparatoren). Das ist das Silo aus Modern Arms mit dem eigenen Marschflugkörper
und seinem Modell:

* **Marschflugkörper** (`SBW-Panzerplatte, Komparator, SBW-Panzerplatte` / `TNT TNT TNT` / `TNT, SBW-Raketentriebwerk,
  TNT`): Das Silo fasst einen. Mit der Rakete in der Hand **Rechtsklick aufs Startpult** lädt sie. Einfacher: Im Menü
  des Startpults **Rakete laden** nimmt eine fertige aus dem Inventar oder baut sie gleich aus den Teilen (2
  Panzerplatten, 1 Komparator, 7 TNT, 1 Raketentriebwerk; was im Inventar fehlt, aus dem Nachschublager).
* **Startpult:** Es zeigt die Militärkarte mit Mindest- und Höchstreichweite (**200 bis 8000 Blöcke**). Rechtsklick auf
  die Karte setzt das Ziel, oder **Kartenziel** übernimmt das Ziel, das du auf deiner Militärkarte gesetzt hast. Dann Startfreigabe und **STARTEN**. Jeder Start kostet
  4 MFE Strom.
* **Ablauf:** Der Deckel fährt auf, der Booster zündet, die Rakete steigt aus dem Schacht. Sie kippt zum Ziel, klappt
  die Flügel aus und fliegt mindestens 45 Blöcke über Grund. Außer Sicht fliegt sie ungesehen weiter und taucht 320
  Blöcke vor dem Ziel wieder auf. Zum Schluss stürzt sie sich steil darauf.
* **Einschlag:** Er ist die größte SBW-Explosion (600 Schaden, Radius 18, Feuer). Blöcke gehen nur kaputt, wenn das in
  SBW eingeschaltet ist (`explosion_destroy`). Fahrzeuge bis 32 Blöcke weit trifft der Gefechtskopf zusätzlich: Ein
  M1A2 am Einschlagpunkt und einer 9 Blöcke daneben sind zerstört, auf 24 Blöcke verliert er etwa ein Zehntel.

#### Fahrzeuge in der Basis

Am **Fahrzeug-Terminal** der Halle, der Landeplätze und des Flugfelds baust du **jedes Fahrzeug** von SBW und dem
Vintage Vehicle Pack mit denselben Zutaten wie an der SBW-Montagebank (Faktor `buildCost`). Für die acht Fahrzeuge,
für die das Vintage Vehicle Pack keinen Bauplan mitbringt (BTR-3, CV90, Ajax, Bushmaster, Pautina, Oplot, M1A2 HV,
M1A2 SEPv2), liefert das Addon einen, mit Zutaten wie bei ihresgleichen. Das Fahrzeug rollt auf einem
freien Platz heraus, der groß genug ist. Was nirgends hinpasst, bekommst du als SBW-Container ins Inventar und stellst
es selbst auf. **Nicht im Terminal:** Boote (Speedboat, Tiny Speedboat), Schiffsgeschütze (5"/54 Mk42, 138,6 mm
Mle1934, 130 mm BL-132), das HPJ-11 (steht als Basisverteidigung bereit), die Pautina und der LAV-150. Am
SBW-Montagetisch lassen sie sich weiter bauen.

**Fahrzeugdepot:** Am Terminal hat das Menü drei Reiter: **Bauen**, **Fahrzeuge** und **Depot**.

* **Fahrzeuge** listet die Fahrzeuge dieser Art (Boden, Hubschrauber, Flugzeug): auf den Plätzen der Anlage (dort
  Bausätze einbauen), sonst irgendwo auf dem Gelände der Basis („Gelände“) und die eigenen, die draußen in der Welt
  stehen („Unterwegs“, mit Entfernung).
* **Auf die Startbahn** (nur Flugzeuge, sobald die Basis eine Startbahn hat: große Basis mit Flugfeld, kleine Basis
  von Anfang an): Das Flugzeug steht sofort am Anfang der Startbahn, 16 Blöcke vom näheren Ende, die Nase die ganze
  Bahn entlang, und du sitzt im Cockpit. Steht dort schon ein Fahrzeug, geht es nicht.
* **Nachrüstsätze:** je eine Zeile mit Name, Kosten und Knopf; die Beschreibung zeigt der Tooltip über der Zeile.
* **Einlagern** geht für jedes Fahrzeug in der Basis, in dem niemand sitzt: Es verschwindet aus der Welt und bleibt
  ganz erhalten, mit Hülle, Strom, Munition und Bausätzen. Draußen in der Welt geht es nicht.
* **Zurückrufen** holt ein eigenes Fahrzeug von „Unterwegs“ (zu weit weg, festgefahren, in einer anderen Dimension) auf
  einen freien Platz dieser Anlage, ist keiner frei, gleich ins Depot. Kostet 40 MFE Strom der Basis (ohne
  Stromzählung umsonst). Steht es in einem nicht geladenen Gebiet, wird das kurz geladen (höchstens 10 Sekunden). Ist
  es dort nicht mehr, wo es zuletzt gesehen wurde (alle 5 Sekunden gemerkt), wird es abgeschrieben und kann neu
  gebaut werden. Sitzt ein Spieler drin, geht es nicht.
* **Depot** zeigt, was dieses Terminal ausrollen kann (gleiche Art, passt an den Platz), mit Hülle, Strom, Bausätzen und
  wie lange es schon eingelagert ist. **Ausrollen** stellt es genau so auf den ersten freien passenden Platz, den des
  Terminals zuerst. So kannst du auch in der kleinen Basis mit zwei Hangars beliebig viele Flugzeuge haben.
* **Jedes Fahrzeug nur einmal** (Einstellung, Reiter Basis, an): Ein Typ, den die Basis schon gebaut hat, lässt sich
  nicht noch einmal bauen, solange er draußen steht (✔ in der Bauliste) oder im Depot liegt (▣). Erst wenn er zerstört
  ist, geht es wieder. Auch ein als Container verladenes Fahrzeug zählt; es wird beim Aufstellen zugeordnet.

| Platz | Größe (L × B × H) | Was passt (gemessen an den SBW-Fahrzeugen) |
|---|---|---|
| Fahrzeughalle, je Bucht | 14 × 9 × 5,9, Tore 6 hoch | alle Kampf- und Schützenpanzer: M1A2 SEPv2 (12,5 × 5,3), Leopard 2, T-90M, Challenger, Puma, BMP-3; Stryker, BTR-4, Pantsir, HIMARS, LKW, Pickups |
| Fahrzeugpark (10 Carports) | 14 × 6 | Radfahrzeuge: Humvee, Tigr, FMTV, Ural, Stryker, Centauro |
| Langer Abstellplatz | 24 lang | FH-77 (19,4 lang) |
| Landeplatz kurz | 15 × 16, Rotor darf auf jeder Seite 4 Blöcke überstehen | AH-6, Cobra, AH-64 (17,1 lang, Rotor 18,5), Mi-28 |
| Landeplatz lang | 15 × 22, ebenso | Mi-8 (21,8 lang, Rotor 25,9), Mi-24 (Rotor 23,5) |
| Hangar | 24 × 32 × 9 | alle Jäger und Kampfflugzeuge: F-16, F-15, F-18, F-22 (27,7 lang), F-35, Eurofighter, Gripen, MiG-29, Su-25 (22,3 Spannweite), Su-27/33/34/57, J-20, F-117, V-22, Reaper, A-10, Ju 87 |
| Große Abstellfläche (West, Ost) | 51 × 32, unter freiem Himmel | C-130, AC-130 (41,5 Spannweite), B-2 (50,5 Spannweite) |
| Große Ostfläche (östlich der Startbahn) | 66 × 52 | wie die große Abstellfläche (gebaut für die B-52, die inzwischen ausgeblendet ist) |
| verladen (Container) | – | was sonst nirgends Platz findet (zurzeit nichts) |

Kettenfahrzeuge (SBW-Typ Panzer) brauchen **Fahrzeughalle Stufe 2**.

Steht ein Fahrzeug dort, wo du ein Gebäude baust, und steckt danach in einer Wand, wird es **umgeparkt**: auf einen
freien Platz seiner Anlage (Halle, Landeplatz, Hangar), sonst auf freien Boden gleich neben dem Gebäude.

**Flugfeld-Terminals:** Jeder Hangar hat an der Rückwand ein eigenes Terminal. Es baut, was in einen Hangar passt, und
stellt es in **seinen** Hangar (ist der belegt, in einen anderen freien). Am Rand jeder großen Abstellfläche, zum Vorfeld
hin, steht ein Terminal mit Laterne: Es baut nur Flugzeuge, die in keinen Hangar passen, und stellt sie auf seine
Fläche. Das Terminal im Tower baut weiter alles auf den ersten freien Platz. Hangars und große Flächen sind leer: Kein
Block steht im Weg (geprüft im Test). Beim ausgebauten Flugfeld (Stufe 2) liegt der hintere Zaun drei Blöcke weiter
hinten, damit die Wachtürme nicht in die großen Flächen ragen.

Die Teile dafür entstehen in Survival an der Werkbank: SBW-Motoren, Stahl- und Hartmetallblöcke, Akkus und
Waffenmodule (aus Eisen, Bleiglanz, Scheelit/Wolfram und Silber, die Erze bringt SBW mit). Akkus, Waffenmodule und
Motoren verkauft auch der Quartiermeister fertig (siehe *Quartiermeister*). Die **Triebwerksfans** und
**Strahltriebwerke** von AshVehicle gab es nur am SBW-Montagetisch; das Addon fügt Werkbank-Rezepte hinzu (4 große
Propeller um einen Stahlbarren = 2 Fans; 2 Stahlbarren, 2 Fans, Wolframstab und großer Motor = 1 Strahltriebwerk).
Der M1A1 Abrams von AshVehicle wollte 50 Stahlblöcke, 8 Ketten und ein Strahltriebwerk; das Addon gibt ihm einen
eigenen Bauplan wie den anderen Kampfpanzern (großer Motor, großer Akku, schweres Waffenmodul, 4 Stahlblöcke, 2 Ketten).
Gibt es für ein Fahrzeug einen Bauplan des Addons, nehmen die Terminals immer diesen.

**Schweres Waffenmodul ohne Netherit:** Alle Kampfpanzer, die A-10, Mi-24/28, AH-64, Pantsir, Centauro und BMP-2M
brauchen das schwere Waffenmodul. Das SBW-Rezept kostet über das legendäre Materialpaket zusammen 10 Netheritbarren und
4 Netherit-Schmiedevorlagen (nur in Bastionen). Das Addon fügt ein zweites Rezept hinzu: dieselbe Form, aber 6
Hartmetallbarren statt der Netheritbarren und das epische statt des legendären Materialpakets. Das SBW-Rezept bleibt.

Das **Flugfeld** baut 28 Flugzeuge: A-10 und Ju 87 von SBW, alle anderen von **AshVehicle**. Was in einen Hangar passt,
baut das Hangar-Terminal; C-130, AC-130 und B-2 bauen die Terminals an den großen Flächen. Die Hangars sind
rechteckige Schutzbauten mit flachem Dach, die Flugzeuge rollen von dort direkt auf den Rollweg. Stufe 2 des Flugfelds
spiegelt die vier Hangars und die Westfläche auf die andere Seite der Startbahn. Weitere Panzer (M1A2 Abrams,
TOS-1A, M3A3 Bradley, Pantsir) baut die Fahrzeughalle, die Hubschrauber (AH-64, Ka-52,
MH-60M, RAH-66 Comanche) die Landeplätze. Alle werden in der Basis repariert, betankt und aufmunitioniert, und alle
Bausätze passen wie bei den anderen Fahrzeugen (geprüft im Test).

**Aufrüsten** (zweiter Reiter am Terminal) wirkt auf das einzelne Fahrzeug. Die Werte bleiben beim Fahrzeug, auch
nach dem Neuladen. Die Teile sieht man am Modell nicht. Bausätze ändern nur Grundwerte: Was ein Fahrzeug ab Werk
kann (Nebelwerfer von M1A2, Leopard, T-90 und Co., Flares der Hubschrauber, Waffen), bleibt unverändert.

| Bausatz | Für | Wirkung |
|---|---|---|
| Zusatzpanzerung | Bodenfahrzeuge | +25 % Hülle, 15 % schwerer |
| Reaktivpanzerung | Panzer und Schützenpanzer | 20 % weniger Schaden |
| Feldreparatur | alle | repariert sich langsam selbst (1 % pro Sekunde; kann das Fahrzeug es ab Werk besser, bleibt das) |
| Zusatzbatterie | alle | +50 % Energie |

**Versorgung:** Siehe *Strom und Munition* oben. Ein Fahrzeug auf einem Platz wird repariert, geladen und
aufmunitioniert.

### Außenposten

* **Außenposten-Planer** (Papier, Karte, Eisenblock, Kompass): Damit baust du einen kleinen befestigten Posten abseits
  der Basis. Er muss mindestens 300 und höchstens 4000 Blöcke von der Basis entfernt sein und 200 Blöcke von anderen
  Außenposten. Du kannst bis zu 4 Außenposten haben (einstellbar).
* **Aufbau:** HESCO-Ring mit Wachturm, **zwei Fahrzeughallen** (14 x 11 innen, Tore 5 hoch, für jeden SBW-Panzer),
  ein **Landeplatz**, eine Unterkunft mit dem **Funkgerät** und ein Nachschubhof. Neun Laternen stehen am Rand (innen
  am Wall, zwischen den Hallen, an den Ecken des Vorfelds, hinten), keine auf der Fahrfläche; ältere Außenposten
  werden beim nächsten Besuch so umgestellt.
* **Höhe und Gelände wie bei der Basis:** Der Außenposten liegt auf dem Boden, auf dem du beim Vermessen stehst (vor
  der Einfahrt). Hügel werden abgetragen, Senken aufgefüllt, der Rand läuft über 15 Blöcke ins Gelände aus (bis 0.26.0:
  mittlere Höhe des Platzes, 8 Blöcke, oft ein Sockel). Steile Böschungen zeigen Fels, Bäume fallen ganz.
* **Versorgung wie in der Basis:** In den Hallen und auf dem Landeplatz liegt je eine SBW-Ladestation im Boden. Fahrzeuge
  dort werden repariert, geladen und aufmunitioniert, und zwar aus dem Strom und der Munition der Basis.
* **Nachschub:** Alle 5 Minuten schickt jeder arbeitende Außenposten Strom und Munition an die Basis. Ausgewogen sind
  das 60 MFE und 120 Punkte, mit Schwerpunkt Strom 100 MFE und 40 Punkte, mit Schwerpunkt Munition 20 MFE und 200
  Punkte. Den Schwerpunkt stellst du am Funkgerät ein.
* **Verteidigung:** Zwei MG-Stellungen mit je einem MG-Schützen (am Eingang und auf dem Wachturm) und zwei eigene
  Wachen. Keiner von ihnen zählt zum Soldatenlimit. Jeder Außenposten erlaubt 2 Soldaten mehr.
* **Aufklärung:** Rund um jeden Außenposten werden 250 Blöcke für die Militärkarte erkundet.
* Ohne Funkgerät ist der Außenposten verloren, bis wieder eines an seinem Platz steht.

### Unterwegs: Schnellreise, Hubschrauber-Taxi, Fallschirm

* **Schnellreise:** Am Lagetisch der Basis (Reiter **Reisen**) und am Funkgerät jedes Außenpostens (Knopf **Reisen**)
  reist du direkt zur Basis (vor den Gefechtsstand) oder zu einem anderen arbeitenden Außenposten (in die Unterkunft).
  Kostet 40 MFE Strom der Basis (ohne Stromzählung umsonst). Dein Trupp kommt mit. Geht nur von der Basis oder bis
  48 Blöcke um einen Außenposten, nicht in einem Fahrzeug.
* **Hubschrauber-Taxi:** Im Truppenmenü (Taste H) oben rechts **Hubschrauber rufen**. Ein Pilot der Basis kommt mit
  einer AH-6 Little Bird angeflogen und landet bei dir. Steig ein (der Pilotensitz ist besetzt), dein Trupp in der Nähe
  steigt mit ein. Dann fliegt er über Gelände und Gebäude hinweg zum ersten Hubschrauberlandeplatz der Basis und landet
  dort. Steigst du aus, fliegt er wieder weg; nach 90 Sekunden ohne dich fliegt er auch weg. Unverwundbar, kostet 40 MFE,
  braucht die Hubschrauberlandeplätze. Aus dem fliegenden Taxi kannst du auch mit dem Fallschirm abspringen.
* **Fallschirm** (beim Quartiermeister für 6 Smaragde; Rezept: 3 weiße Wolle oben, 2 Fäden, 1 Leder unten in der Mitte):
  Liegt er im Inventar, öffnest du ihn im freien Fall (ab 4 Blöcken) mit der **Sprungtaste**. Dann sinkst du mit gut
  4 Blöcken je Sekunde, gleitest in Blickrichtung (etwa 6 Blöcke je Sekunde, lenken mit den Bewegungstasten) und nimmst
  keinen Fallschaden. Am Boden oder im Wasser legt er sich ab. 64 Sprünge.

### Aufträge

Am Lagetisch im Reiter **Aufträge** gibt es Angebote:

| Auftrag | Was zu tun ist |
|---|---|
| Banditenlager | einen Banditentrupp ausheben |
| Absturzstelle | die Wrackteile und die Kiste mit SBW-Beute bergen |
| Rettung | einen gefangenen Piloten befreien und in die Basis bringen (er bekommt eine SBW-Pistole) |
| Dorf verteidigen | zwei oder drei Banditenwellen an einem Dorf abwehren |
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
  * SBW-Fahrzeuge mit Banditenbesatzung, wenn sie markiert oder näher als 96 Blöcke sind
  * in der Stadt die Viertel, rot, gelb oder grün (siehe *Viertel säubern*), blau mit deinem Trupp im Einsatz, bis
    24 Viertel (gut 1,5 km) um dich
* **Ziel:** Rechtsklick auf die Karte setzt ein Ziel, ein zweiter löscht es. Oben im Bild zeigt ein Kompassbalken
  Richtung und Entfernung zum Ziel. Ziehen verschiebt die Karte, das Mausrad zoomt, die Leertaste springt zu dir.
* Wo du schon warst, wird auf der Festplatte gespeichert (`masbw/maps`), auch über Neustarts hinweg.

### Stadtkarte, Sperrzonen und Zombies

* **Mosslorn** (verlassene Großstadt von Planet Minecraft, Java 1.20): Die Karte liegt nicht im Paket, weil ihr Autor das
  Weitergeben der Welt nicht erlaubt. `Mosslorn-holen.bat` (im Ordner `karte` des Mod-Pakets) lädt sie von seiner
  Google-Drive-Freigabe (etwa 550 MB) und entpackt sie in `saves/Mosslorn`. Fragt nach dem `saves`-Ordner: Enter nimmt
  den normalen Launcher, sonst den Ordner einer CurseForge- oder Prism-Instanz angeben. Der Distant-Horizons-Speicher
  und die Spielerdaten des Autors bleiben weg. Für `runClient` macht `./gradlew karteHolen` dasselbe.
* **Start draußen:** Wer Mosslorn zum ersten Mal betritt und in der Stadt steht, wird hinausgebracht: auf trockenes
  Land mindestens 1300 Blöcke von der Stadtmitte und 200 Blöcke von jeder Sperrzone und Lost-Cities-Stadt, mit Platz für
  die Basis. Dort liegt dann auch der Weltspawn; eine Meldung sagt, in welcher Richtung die Stadt liegt.
* **Befehle:** Die Karte hat Cheats aus. Beim ersten Start schaltet das Addon sie einmal ein (`/tp`, `/gamemode`); wie
  sonst auch gelten sie für die Welt, nicht nur für eine Sitzung.
* **Sperrzone:** Erkennt das Addon beim ersten Start die Karte (ihr Datenpaket `mosslorn_loot`), legt es Stadt, Brücken
  und das Wasser drumherum als Sperrzone fest, aus den Regionsdateien der Karte vermessen:

  | Bereich | x | z |
  |---|---|---|
  | Stadtinsel mit Norddistrikt, 100 Blöcke Rand | −750 bis 645 | −935 bis 1060 |
  | Brücke nach Westen | −1010 bis −750 | 140 bis 415 |
  | Brücke nach Osten | 645 bis 1040 | 48 bis 290 |
  | Steg nach Süden | −700 bis −560 | 1060 bis 1170 |

  Darin entstehen keine Aufträge (48 Blöcke Abstand) und keine Außenposten (40 Blöcke Abstand), und die Basis lässt
  sich nicht so planen, dass sie hineinragt; selbst bauen kannst du dort alles. Die Stadt liegt auf einer Insel, die
  Brücken führen nach Westen und Osten aufs Festland: Dort, oder außerhalb der Karte im normalen Gelände, baust du die
  Basis. Spielstände mit der ersten, kleineren Zone werden beim Start erweitert. Für andere Karten (Operator): `/masbw sperrzone neu <x1> <z1> <x2> <z2>`,
  `hier <radius>` (8–5000 um dich), `liste`, `weg <nr>`, `leeren`.
* **Stadtbeute:** Die Kisten und Fässer der Stadt bekommen zu ihrer eigenen Beute mit 75 % Wahrscheinlichkeit 1–3 Funde
  dazu, je nach Art der Kiste:

  | Kiste | vor allem |
  |---|---|
  | Wohnung, ohne Art | TaCZ-Munition (8–30 Schuss), Essen, Material, Schrott |
  | Büro | Munition, Smaragde, Material, Schrott, selten ein Schatz (Tresor) |
  | Küche, Kühlschrank, Fisch | Essen |
  | Bad | Medkits (SBW) |
  | Auto | Munition, viel Schrott, Granaten, mal ein Aufsatz oder eine Waffe |
  | Bücher (Bibliothek) | Smaragde, Aufsätze, Schätze (8 % je Kiste) |
  | Megastruktur | Munition, Aufsätze, Waffen, Granaten, goldene Äpfel, **Schätze (15 % je Kiste)** |

  * **Schrott:** Stahlbarren, Kupfer, Redstone, Eisen, Lapislazuli oder Kohle, für Basis und Fahrzeuge.
  * **Schätze:** 1–3 Diamanten, ein Netherit-Bruchstück, Wolfram- oder Hartmetallbarren, ein Bauplan-Datenchip oder
    eine starke Waffe mit vollem Magazin (HK416D, SCAR-L, G36K, M249, PKM, Mk 14, SCAR Mk 20, AWP). Die ganze Stadt
    hat knapp 300 davon, die meisten in Bürotürmen, der Megastruktur und den Bibliotheken.
  * **Pro Viertel** (rund 90 Behälter) findest du etwa 750 Schuss in 14 Kalibern, 35 Smaragde, 20 Eisen, 35 Kupfer,
    25 Redstone, ein paar Stahlbarren, 2–3 Waffen und 4 Aufsätze. Munition gibt es absichtlich reichlich, damit du
    draußen nicht ständig zurück musst; die Smaragde tauschst du beim Quartiermeister gegen Baumaterial.
  * **Außerhalb von Mosslorn:** Kisten der Lost-Cities-Städte und Verliese bekommen dieselben Funde (mit etwas mehr
    Schrott und Schätzen), U-Bahn-Kisten wie Autos, Antike Städte wie die Megastruktur, Festungsbibliotheken wie
    Bücherkisten.

  Gefundene Waffen sind Pistolen oder einfache Langwaffen mit teilweise gefülltem Magazin. Behälter ohne eigene Beute in einer
  Sperrzone werden beim ersten Öffnen gefüllt, selbst gestellte nie. Abschaltbar und einstellbar auf der Seite
  *Ressourcen* (`cityLoot`, `cityLootChance`).
* **Zombies:** Zombies greifen auch Banditen und deine Soldaten an, und beide schießen zurück (*Gegner*, `zombiesVsAll`).
  Dazu gibt es mehr Zombies (alles auf der Seite *Gegner*):
  * **Stadt:** In einer Sperrzone hält das Addon um dich 24 Zombies im Umkreis von 48 Blöcken, Tag und Nacht, in
    Gruppen von 2 bis 4, meist auf der Straße und in den unteren Stockwerken, nie näher als 24 Blöcke und nicht vor
    deinen Augen (`cityZombies`, 0 bis 80). Skelette, Creeper, Spinnen, Endermen und Hexen werden dort zu 85 % durch
    Zombies ersetzt (`cityOnlyZombies`).
  * **Draußen:** Rudel von 4 bis 7 Zombies ziehen gemeinsam von Punkt zu Punkt, bis 8 im Umkreis von 64 Blöcken (tagsüber
    4), höchstens ein neues Rudel pro Minute (`wildZombies`, 0 bis 40).
  * **Schüsse locken:** Ein Schuss holt Zombies ohne Ziel bis 40 Blöcke heran, mit Schalldämpfer 10 (`shotAlert`). Das
    gilt auch für die Schüsse deiner Soldaten und der Banditen.
  * **Nie in der Basis:** Weder die zusätzlichen noch die normalen Monster spawnen in der Basis (samt 12 Blöcken Rand).
    Zombies, die dort trotzdem zur Welt kämen (Horde, Umwandlung, Spawn-Ei), stehen sofort hinter dem Basisrand, vom
    nächsten Spieler aus gesehen, und greifen von dort an.
  * Ohne The Hordes verbrennen Zombies in der Sonne; tagsüber unter freiem Himmel kommen dann Wüstenzombies.
  * **Viertel säubern** (`districts`): Die Stadt ist in Viertel von 64 × 64 Blöcken geteilt, benannt wie Planquadrate
    ab der Nordwestecke der Stadt (Buchstaben für die Spalte, A–Z, dann AA …, Zahl für die Zeile ab 1, etwa „C7“). Jeder Zombie, den du, deine Soldaten oder ein Fahrzeug mit
    einem von euch darin in einem Viertel erledigt, zählt für dieses Viertel. Nach **20** (`districtKills`) ist es
    gesäubert: Eine Meldung sagt es, und **3 Tage** (`districtDays`) lang kommen dort keine neuen Zombies nach, auch die
    Ersatz-Zombies für Skelette und Creeper nicht. Stehst du selbst in einem gesäuberten Viertel, sind statt 24 nur 6
    Zombies um dich (Nachzügler aus den Nachbarvierteln). Horden kommen trotzdem. Wer einen Tag lang im Viertel nichts
    erledigt, fängt dort wieder bei null an. Die Militärkarte zeigt die Viertel rot (unberührt), gelb (angefangen, mit
    Stand) und grün (gesäubert, mit den Stunden, die die Ruhe noch hält).
  * **Stadtkarte** (`cityMap`): Unter den Vierteln liegt auf der Militärkarte die echte Stadt, Block für Block (Dächer,
    Straßen, Wasser, Höhenlinien), auch wo du noch nie warst. Dafür vermisst das Addon die Stadt einmal aus der
    gespeicherten Welt: beim ersten Start mit Mosslorn etwa vier Minuten im Hintergrund (Mosslorn hat knapp 12.000
    Chunks), dann liegt sie gespeichert in der Welt (`data/masbw_stadtkarte`). Erzeugt wird dabei nichts; Land, das es
    noch nicht gibt (Lost-Cities-Städte, bevor du dort warst), kommt wie bisher auf die Karte, sobald du es siehst.
    Unberührte Viertel sind nur ein feines Raster, damit die Stadt darunter zu sehen bleibt; ab mittlerem Zoom stehen
    die Namen darin.
  * **Trupp hinschicken:** Auf der Militärkarte Umschalt + Rechtsklick auf ein rotes oder gelbes Viertel schickt deinen
    Trupp ohne dich hin (die Soldaten, die du mit dem Funkgerät oder in der Personalakte in den Trupp genommen hast und
    die in deiner Nähe sind). Er zieht ab, ist in der Personalakte „im Einsatz“ und auf der Karte färbt sich das Viertel
    blau. Gerechnet wird, nicht gekämpft, weil das Land ohne dich nicht geladen ist:
    * Marsch: 4 Blöcke je Sekunde hin und zurück (je höchstens 5 Minuten).
    * Kampf: 20 Zombies; jeder Soldat schafft einen alle 10 Sekunden, je Rang 15 % mehr. Drei Rekruten brauchen gut eine
      Minute, dazu der Marsch.
    * Danach ist das Viertel gesäubert (wie mit 20 eigenen Abschüssen), die Abschüsse gehen als Erfahrung an die
      Soldaten (Beförderungen inklusive).
    * Jeder Soldat kann verwundet werden: 15 %, je Rang 3 und je Rüstungspunkt 1 Prozentpunkt weniger, mindestens 3 %.
      Wer verwundet ist, kommt ins Lazarett.
    * Zurück kommen sie am Gefechtsstand (ohne Basis bei dir) und halten dort Stellung, nicht mehr im Trupp. Ist die
      Basis gerade nicht geladen, tauchen sie auf, sobald du in ihre Nähe kommst.
    * **Zurückrufen:** Umschalt + Rechtsklick auf das blaue Viertel. Der Trupp kehrt um (zurück braucht er so lange,
      wie er schon unterwegs war), das Viertel bleibt, wie es war; die Abschüsse bis dahin zählen als Erfahrung, und
      verwundet wird nur, wer schon gekämpft hat.

  Im Mod-Paket liegen dazu optional **Zombie Awareness** (Zombies riechen Blut, sehen Licht und hören Explosionen,
  Pfeile sowie aufgehende Kisten und Fässer; TaCZ-Schüsse übernimmt das Addon, siehe oben) und **The Hordes**, mit
  CoroUtil und Atlas Lib, die sie brauchen. The Hordes in Kürze (Werkseinstellungen, `config/hordes-common.toml`): Alle
  10 Tage Spielzeit kommt um Mitternacht eine Horde, 5 Minuten lang alle 50 Sekunden eine Welle rund 75 Blöcke von dir,
  die direkt auf dich zuläuft, jede Horde 5 % größer; Zombies verbrennen nicht in der Sonne; ein Biss kann dich anstecken
  (4 Stufen, ein Heilmittel hilft), wer infiziert stirbt, steht als Zombie wieder auf. Beim ersten Start setzt das Addon
  die Welle einmal von 25 auf **12** Zombies, wenn der Wert noch auf Werkseinstellung steht (`config/masbw-horden.txt`
  löschen = noch einmal prüfen).

### Endzeit-Städte (The Lost Cities)

Optional, im Modrinth-Paket dabei: **The Lost Cities** baut in neu erzeugtem Gelände verlassene Städte,
**Keerdm's Zombie Apocalypse Essentials** (TaCZ-Fassung) macht daraus Ruinen mit Autowracks auf den Autobahnen,
Stromleitungen und Windrädern und legt TaCZ-Waffen und -Munition in die Stadtkisten. Keerdm braucht Immersive
Weathering und Moonlight.

* **Profil `endzeit`** (im Paket, `config/lostcities/profiles/endzeit.json`): wie `tallbuildings`, aber mit
  weniger und kleineren Städten. Gemessen auf 6 × 6 km normaler Welt: **11,5 %** Stadtfläche und 141 Städte statt
  34,8 % und 356 bei `tallbuildings`. Draußen bleibt also Platz für Basis, Außenposten und Aufträge.
* **Mosslorn:** Die Karte bleibt, wie sie ist; nur das Gelände außerhalb, das erst beim Spielen entsteht, bekommt
  Städte. `Mosslorn-holen.bat` schreibt dazu, wenn Lost Cities im Profil ist, in die Welt
  `serverconfig/lostcities-server.toml` das Profil `endzeit` (fehlt es, `tallbuildings`, das empfiehlt Keerdm).
  Ausprobiert auf der echten Karte: Lost Cities ist aktiv, die Karte wird als Sperrzone erkannt, weit draußen
  entstehen Stadt-Chunks.
* **Bestehende Welt umstellen:** In `saves/<Welt>/serverconfig/lostcities-server.toml` bei `selectedProfile` den Namen
  auf `"endzeit"` ändern (Spiel vorher schließen). Das gilt nur für Gelände, das danach neu entsteht; was schon erzeugt
  ist, bleibt, wie es ist.
* **Neue Welten:** Unter *Welttyp* steht Lost Cities nicht. Beim Erstellen im Reiter *Mehr* den Knopf *Cities*
  drücken und das Profil **`endzeit`** wählen (oder ein anderes: `tallbuildings`, `wasteland`, …); ohne Profil entsteht
  eine normale Welt.
* **Lost-Cities-Städte zählen wie die Stadt einer Karte:** keine Aufträge, Außenposten oder Basis darin (die Gebäude
  bleiben heil), dichtere Zombies, Stadtbeute in den Stadtkisten (`lostcitychest`) und U-Bahn-Kisten.
* Die Basis also außerhalb einer Stadt planen; der Planer lehnt Flächen ab, die eine Stadt berühren.

### Gelände vorab erzeugen (Chunky)

**Chunky** (im Paket) erzeugt Gelände im Voraus, damit beim Spielen nichts mehr nachlädt und Distant Horizons die
Ferne vollständig zeigt. Im Spiel (Cheats an oder als Operator):

* `/chunky radius 3000` und `/chunky start`: alles im Umkreis von 3000 Blöcken um den Weltmittelpunkt (6 × 6 km).
  Mit Lost Cities und den Mods kann das je nach Rechner Stunden dauern (nicht gemessen); 5000 Blöcke Radius ist
  knapp das Dreifache an Fläche. `/chunky center` setzt die Mitte auf deine Position.
* `/chunky pause` hält an, `/chunky continue` macht weiter (auch nach einem Neustart), `/chunky cancel` bricht ab.
* 1000 × 1000 Chunks wären 16 × 16 km: viele Stunden und mehrere GB Spielstand. 3000 bis 5000 Blöcke Radius reichen.
* **Distant Horizons** meldet beim Start, dass Chunky Löcher in die Fernsicht (LODs) reißen kann. Für die reine Fernsicht
  braucht es Chunky nicht: Distant Horizons erzeugt die Ferne mit seinem eigenen Generator von selbst. Chunky lohnt sich
  für das spielbare Gelände um die Basis; zeigen sich danach Löcher in der Ferne, in den Distant-Horizons-Einstellungen
  mehr CPU-Threads geben.

### Zombie-Horden und Versorgungsabwürfe

* **Zombie-Horden gegen die Basis** (Einstellungen, Reiter Zombies, an; im Schnitt jede 6. Nacht): Bei Einbruch der
  Nacht zieht, wenn du in der Basis bist, eine Horde aus einer Richtung (meist von vorn) gegen sie, in **drei Wellen**
  im Abstand von 40 Sekunden: 15 / 24 / 36 / 48 Zombies je nach Stärke der Angriffe (leicht bis extrem). Die Sirene
  geht, ein Balken zählt die Zombies, die Wachen kämpfen von ihren Posten. Fallen 9 von 10, ist sie abgewehrt: Im Lager
  liegen Smaragde (ein Drittel der Hordengröße), Eisen, Schwarzpulver und ein goldener Apfel, jeder Spieler in der Basis
  bekommt 60 Erfahrung. Sonst ist bei Tagesanbruch Schluss. Die Zombies brechen keine Türen auf, Blöcke bleiben heil.
  Unabhängig davon kommen die Horden von The Hordes (alle 10 Tage, auf dich zu, egal wo du bist).
* **Versorgungsabwürfe** (an; im Schnitt alle 40 Minuten): 150 bis 450 Blöcke von einem Spieler sinkt eine Kiste am
  olivgrünen Fallschirm herab (eine halbe Minute). Funkspruch mit Entfernung, Himmelsrichtung und Koordinaten, auf der
  Militärkarte ein gelber Ring, mit Xaeros Minimap ein Wegpunkt. Am Boden markiert roter Rauch die Kiste: Munition für
  die Waffe in deiner Hand (sonst gängige Kaliber), 2 Verbandskästen, 2–3 Granaten, 6–12 Smaragde, ein Aufsatz, etwas
  Seltenes (Diamanten, Wolfram, Hartmetall, ein Bauplan oder eine starke Waffe) und Essen. Zombies im Umkreis von
  80 Blöcken laufen hin, und 5 kommen dazu. Nach 20 Minuten oder sobald die Kiste leer ist, ist der Abwurf vom Radar.

### Zombie-Beute

Zombies, die du oder deine Soldaten erlegen, lassen in 30 % der Fälle etwas fallen, in der Stadt in 45 % (einstellbar
auf der Seite *Beute*, `zombieLoot`, `zombieLootChance`). Immer nur ein Fund:

| Fund | Anteil |
|---|---|
| 4 bis 10 Patronen, meist für die Waffe, mit der getroffen wurde (sonst eine häufige Sorte) | 45 % |
| Eisennuggets, Schwarzpulver, Kupfer, Faden oder Knochen (1–4) | 20 % |
| Essen | 12 % |
| Schrott wie in der Stadt (Stahl, Kupfer, Redstone, Eisen, Lapis, Kohle) | 8 % |
| Medkit | 5 % |
| Smaragd | 5 % |
| Splittergranate | 3 % |
| Waffenaufsatz | 2 % |

TaCZ zählt Munition in einzelnen Patronen: Was ein Zombie fallen lässt, lädt die Waffe direkt aus dem Inventar nach.
In der Basis gibt es nur Beute, wenn du selbst triffst, damit die Geschütze keine Beutehaufen vor das Tor legen.

### Skills (Taste J)

Abschüsse und Aufträge bringen Erfahrung (EP), jede Stufe einen Skillpunkt. Die Taste **J** öffnet die Fähigkeiten:
oben Stufe, EP-Balken und freie Punkte, darunter drei Äste. Ein Klick lernt einen Rang; die Linien zeigen, was ein Skill
voraussetzt, ein Tooltip zeigt, was er jetzt und mit dem nächsten Rang bewirkt. *Neu verteilen* gibt alle Punkte zurück
(einstellbar).

* **EP:** Monster nach Stärke, ein Zehntel ihrer Lebenspunkte und mindestens 2 (Zombie, Skelett, Creeper 2, Enderman 4,
  Verwüster 10), Bandit 10, Banditenoffizier 20, Soldat einer Großmacht 10, Auftrag 50. Bosse: Großer Wächter 60,
  Warden 150, Wither 300, Enderdrache 500. Erlegt
  ein Soldat von dir einen Gegner, bekommst du die Hälfte.
* **Stufen:** Stufe 1 braucht 30 EP, jede weitere 10 mehr (Stufe 10: 750 EP insgesamt, Stufe 20: 2500, Stufe 30:
  5250). Mit Stadtausflügen und Aufträgen sind das grob 300 bis 500 EP je Stunde: die ersten Stufen an einem Abend,
  Stufe 30 nach etwa 10 bis 15 Stunden. Höchste Stufe, Punkte je Stufe und Tempo sind einstellbar.
* **45 Ränge für 30 Punkte:** Man muss sich entscheiden.

| Ast | Skill | Ränge | ab Stufe | Wirkung je Rang |
|---|---|---|---|---|
| Schütze | Treffsicher | 5 | 0 | +3 % Waffenschaden (TaCZ) |
| | Kopfjäger (nach Treffsicher) | 3 | 5 | +10 % Kopftrefferschaden |
| | Zombiejäger (nach Treffsicher) | 3 | 3 | +5 % Schaden gegen Zombies, jede Waffe |
| | Sprengmeister (nach Kopfjäger) | 2 | 8 | +10 % Explosionsschaden |
| | Adrenalin (nach Zombiejäger) | 2 | 12 | jeder Abschuss heilt ein halbes Herz |
| Überleben | Zäh | 4 | 0 | +1 Herz |
| | Schutzweste | 3 | 2 | +1 Rüstung |
| | Feldsanitäter (nach Zäh) | 3 | 4 | +10 % Heilung (Medkits, Essen, Erholung) |
| | Läufer (nach Schutzweste) | 3 | 3 | +4 % Tempo |
| | Zweite Chance (nach Feldsanitäter, 2 Punkte) | 1 | 15 | ein tödlicher Treffer lässt dich mit 3 Herzen stehen, 5 s Schutz und Regeneration, dann 10 min Pause |
| | Plünderer (nach Läufer) | 3 | 6 | +15 % Beutechance bei Zombies |
| Führung | Ausbilder | 3 | 0 | +10 % Leben deiner Soldaten |
| | Verhandler | 2 | 0 | +10 % Smaragde aus Aufträgen |
| | Feuerleitung | 3 | 2 | +5 % Schaden deiner Soldaten |
| | Truppführer (nach Ausbilder) | 2 | 8 | +1 Soldat |
| | Rückendeckung (nach Feuerleitung) | 2 | 12 | deine Soldaten im Umkreis von 24 Blöcken heilen alle 3 s ein halbes Herz |

Ganz ausgebaut bist du etwa ein Drittel stärker (+15 % Waffenschaden, +4 Herzen, +3 Rüstung), aber nicht
unverwundbar: Eine Horde in der Stadt bleibt gefährlich.

**Erweitern:** Die Skills stehen in Datenpaketen (`data/<namensraum>/masbw_skills/*.json`). Eine Datei ist entweder ein
neuer Ast mit seinen Skills (`name`, `icon`, `color`, `order`, `skills`) oder erweitert einen vorhandenen
(`"tree": "masbw:survival"`, `skills`). Ein Skill hat `id`, `name`, `description` (Übersetzungsschlüssel oder Klartext),
`icon`, `row`/`col` (Platz im Ast), `max`, `cost`, `level`, `requires` und `effects`: entweder ein Wert des Addons
(`{"stat": "gun_damage", "per_rank": 0.03, "show": "percent"}`; dazu `headshot`, `undead_damage`, `explosion_damage`,
`kill_heal`, `heal`, `loot_chance`, `second_chance`, `squad_health`, `squad_damage`, `squad_size`, `squad_regen`,
`mission_pay`) oder ein beliebiges Minecraft-Attribut (`{"attribute": "minecraft:generic.max_health", "per_rank": 2,
"operation": "add"}`). Neue Skills und Äste gehen auch in einer laufenden Welt: Der Fortschritt speichert nur Namen und
Ränge, `/reload` lädt sie. Fällt ein Skill weg, sind seine Punkte wieder frei.

### Aussehen

Optional, im Modrinth-Paket dabei: **Entity Texture Features** und **Entity Model Features** und das Ressourcenpaket
**Bray's Zombie Overhaul**: Zombies sehen verschieden aus, je nach Zufall, Biom und Höhe. Das Paket ist im
Modrinth-Profil gleich eingeschaltet (sonst *Optionen → Ressourcenpakete*). Es trägt die Formatnummer neuerer
Minecraft-Versionen, läuft laut seiner eigenen Angabe aber ab Format 10 (1.20.1 ist 15): Die Warnung „für eine neuere
Version“ mit *Ja* bestätigen, im Paket ist es schon als bestätigt eingetragen.

**Shader:** Complementary Unbound, im Paket gleich eingeschaltet und voreingestellt: Profil *Mittel* (Schatten 128
Blöcke weit, einfache Spiegelungen), Farben auf 80 % entsättigt (Vibranz 85 %), Dunst auf 65 %, keine Polarlichter.
Düsterer als Vanilla, aber nachts und im Nebel bleibt die Sicht gut, und es läuft deutlich leichter als Bliss.
Ändern unter *Optionen → Grafik → Shader-Pakete → Einstellungen*. Zur Wahl stehen drei Stufen:

| Shader | Aussehen | Leistung |
|---|---|---|
| Complementary-Unbound | wie oben, Profil *Mittel* | Grundwert |
| Complementary-Unbound-Leistung | dasselbe Aussehen und dieselben Farben, Profil *Niedrig*: einfachere Schatten (96 Blöcke), keine Lichtstrahlen, keine Kantenglättung | deutlich schneller |
| MakeUp – Ultra Fast | eigener, schlichterer Stil, Schatten und Wasser schön, kaum Nachbearbeitung | am schnellsten |

**Zaun an Anbauten:** Das Einebnen eines späteren Anbaus (Flugfeld, Fahrzeugpark, Ostbereich, Vorfeld) lässt einen
Streifen von 5 Blöcken um alles, was schon steht, unberührt; so schüttet es Zaun und Stacheldraht nicht mehr zu. Nach
jedem Bau wird der Zaun geflickt, auch wo Erde oder Stein ihn verschüttet hat, und zwar in jedem Chunk der Basis einmal,
sobald er geladen ist (auch weit draußen), und jedes Zaunteil wird danach mit seinen Nachbarn verbunden: Die Gebäude
werden ohne Nachbar-Updates gesetzt, an der Naht zwischen zwei Bauten zeigte der Maschendraht sonst nicht zum Nachbarn
(sichtbare Lücke, durch die man ging). Danach bleibt, was du selbst am Zaun änderst. Eine Basis von vor 0.20.1
bekommt die Nachbesserung 3, sobald du in der Nähe bist: Zaun geflickt, Stacheldraht hinter dem Ostbereich doppelt, die
Kampfstände am Ostzaun (sobald der Ostbereich steht) und am hinteren Zaun (mit den MG-Plattformen) weg, Sandsäcke der
Flugabwehr einen Block hoch, Hangarschilder in Augenhöhe (außen an der Wand und über dem Terminal), im Silo die zwei
Terminals ohne Aufgabe und das Schild in der Wand weg. Die Lautsprecher hängen jetzt seitlich am Lichtmast statt an
seiner Stelle.

**Militärkarte je Welt:** Die Karte speichert, was du gesehen hast, unter einer Kennung der Welt. Eine neue Welt mit
demselben Namen wie eine gelöschte zeigt deren Karte nicht mehr.

**Schatten von Objekten aus:** Complementary zeichnet sonst für jedes Fahrzeug, jeden Soldaten und jedes Geschütz einen
Schatten, also jedes Modell zweimal. Mit vollem Fuhrpark in der Basis kostet das am meisten. Beide Complementary-Stufen
haben es aus (`ENTITY_SHADOW=-1`); Block- und Spielerschatten bleiben. `Update.bat` setzt die Voreinstellung nur, wenn
du sie nicht selbst geändert hast; sonst *Shader-Einstellungen → Leistung → Entity Shadows: Off*.

**Geparkte Fahrzeuge schlafen:** SBW rechnet jedes abgestellte Fahrzeug in jedem Tick komplett durch (Waffen, Motor,
Gelände). Das Addon lässt ein Fahrzeug, in dem niemand sitzt, das steht und heil ist und dem kein Spieler näher als
16 Blöcke kommt, nur jeden vierten Tick rechnen, auf Server und Client. Gemessen mit vollem Fuhrpark (17 Fahrzeuge,
18 Geschütze, 8 Soldaten): Die Fahrzeuge brauchen auf dem Server statt 11 % nur noch 5 bis 6 % der Rechenzeit, auf dem
Client statt 12 % nur 5 %. Geschütze wie das HPJ-11 bleiben immer wach. Steigst du ein oder kommst näher, rechnet es
sofort wieder voll. Abschaltbar auf der Seite *Basis* (`parkedVehiclesSleep`).

**Minikarte:** Xaero's Minimap oben in der Ecke, passend zur Weltkarte von Xaero (die das Vintage Vehicle Pack ohnehin
braucht). Das Addon greift nicht in Xaero ein, bietet aber Wegpunkte an: Bei der Gründung der Basis, wenn ein
Außenposten fertig ist, wenn du einen Stützpunkt oder ein Banditenlager entdeckst und wenn du einen Auftrag annimmst,
steht im Chat **[Wegpunkt in Xaero]**. Ein Klick öffnet Xaeros eigenes Fenster „Neuer Wegpunkt“, schon ausgefüllt
(Name, Kürzel, Farbe: Basis blau, Außenposten grün, Stützpunkt türkis, Lager rot, Auftrag gold); dort bestätigen.
Abschaltbar auf der Seite *Basis* (`xaeroWaypoints`). Gebiete, Stadtviertel, Trupp-Einsätze und Aufklärung bleiben auf
der Militärkarte. **Corpse:** Beim Tod bleibt eine Leiche mit all deinen Sachen liegen, statt dass alles verstreut wird.

**Keine Baby-Zombies:** Das Addon macht jeden Zombie erwachsen (auch Wüstenzombies und Ertrunkene, auch die schon da
sind); einstellbar auf der Seite *Gegner* (`babyZombies`).

## Einstellungen

**Menü mit Schwierigkeit:** Es ist erreichbar über den Knopf *Konfiguration* in der Mod-Liste, über *Modern Arms SBW –
Einstellungen* im Pausenmenü oder über eine Taste (in den Steuerungseinstellungen belegen).

* **Schwierigkeit:**

  | Stufe | Banditenschaden | Soldatenschaden | Basisangriffe | Soldaten | Baukosten | Lohn |
  |---|---|---|---|---|---|---|
  | Entspannt | ×0,35 | ×1,2 | alle 5 Tage, leicht | 12 | ×0,75 | ×1,25 |
  | Normal | ×0,45 | ×1,0 | alle 3 Tage, normal | 8 | ×1,0 | ×1,0 |
  | Schwer | ×0,8 | ×0,8 | alle 2 Tage, schwer | 6 | ×1,25 | ×0,8 |
  | Eigene | lässt alle Werte, wie du sie einstellst | | | | | |

* **Sieben Seiten:** Kampf (Schaden, Streuung, Soldaten), Zombies (Anzahl, Stadtviertel, Lärm), Gegner (Banditen,
  Überfälle, Basisangriffe, Großmächte samt Häufigkeit der Patrouillen und Rufverlust), Basis (Versorgung, Funk,
  Außenposten, geparkte Fahrzeuge), Karte (Stadtkarte, Aufklärung, Xaero-Wegpunkte), Beute (Baukosten, Lohn,
  Stadtbeute, Zombie-Beute) und Skills (an/aus, Tempo, höchste Stufe, Punkte je Stufe, kostenlos neu verteilen). Dort
  stellst du jeden Wert einzeln ein.
* **Wer ändern darf:** Im Mehrspieler nur Operatoren. Im Einzelspieler darfst du es immer.

Alles steht auch in `config/masbw-common.toml`.

## Bauen und Testen

```
./gradlew build                # Jar nach build/libs (für das Spiel umbenannt)
./gradlew modsOrdner           # Addon und alle Mods (Pflicht und empfohlen) nach build/mods
./gradlew runClient            # Spiel mit SBW, Vintage Vehicle Pack, TaCZ und allem, was sie brauchen
./gradlew runGameTestServer    # automatische Tests ohne Fenster (in einer flachen Testwelt)
./gradlew karteHolen           # Mosslorn nach run/saves (für runClient)
./gradlew modpack              # das Modrinth-Paket build/Modern-Arms-SBW-<Version>.mrpack
```

`-PmitZombies` lädt bei `runClient` und `runGameTestServer` Zombie Awareness und The Hordes mit, `-PmitEndzeit`
Lost Cities und Keerdm, `-PmitAllem` (bei `runClient`) fast alles aus dem Modrinth-Paket; `-Pspeicher=3G` gibt dem Spiel
mehr Arbeitsspeicher. `-Pbasisbilder=mg-nest-nah,tower-tuer` fotografiert nur diese Blickpunkte (`devtest/BasisBilder.java`). `-Pnationbilder` fotografiert die drei Großmächte, den Handel beim Quartiermeister (neutral und verbündet) und die Gebiete auf der Militärkarte (`devtest/NationBilder.java`). `-Plastprobe` baut die volle Basis mit 17 Fahrzeugen, Geschützen und 8 Soldaten und schreibt alle 5 Sekunden Tickzeit und FPS ins Log (`devtest/Lastprobe.java`); mit `-Pjfr` zeichnet Java Flight Recorder nach `run/aufnahme.jfr` auf. `-Pnur=supply_nest,trupp` lässt bei `runGameTestServer` nur die Testgruppen laufen,
deren Name so beginnt (eine Gruppe in gut 20 Sekunden statt alle in vier Minuten).

Alle Mods kommen über das Modrinth-Maven, Accelerated Rendering über CurseForge (Curse Maven). Die Versionen stehen in
`gradle.properties` (Modrinth-Versions-IDs).

**Automatische Tests** (`src/devtest`): Skills laden, Stufen, Lernen und Zurücksetzen, Zweite Chance, Trupp-Skills, Erweiterung durch Datenpakete; Zombie-Beute; geparkte Fahrzeuge schlafen, wachen mit Besatzung auf und werden nie schlafend gespeichert. Alle Rollen tragen geladene TaCZ-Waffen mit Reserve. Banditenwaffen sind
abgeschwächt und fallen gelassen wieder normal. Ein Schütze trifft einen Zombie. Ein MG-Schütze besiegt einen Banditen. Wachen und MG-Schützen bleiben bei
Rechtsklick und Funk auf dem Posten.
Ein Kamerad in der Schusslinie bleibt heil, das Ziel dahinter wird trotzdem getroffen. Kein Rezept macht etwas
Ausgeblendetes, die SBW-Beute enthält es nicht, und jedes Fahrzeug (SBW und Vintage Vehicle Pack) hat einen Bauplan. Alle Stücke des Basisplans laden ohne unbekannte Blöcke. Jedes SBW-Fahrzeug
wird vermessen und bekommt einen Platz (oder den Container); Panzer passen in die Halle, Hubschrauber auf die
Landeplätze. Die Halle baut keine Boote, Geschütze, Pautina und LAV-150. A-10 und Ju 87 rollen in einen Hangar, ohne
an etwas im Hangar zu stoßen. Kein anderes Gebäude legt Draht oder Blöcke in den Flugfeldzaun. Ein Fahrzeug, das beim
Bau in der neuen Wand stecken würde, steht danach frei in einer Hallenbucht. Bausätze verändern Hülle und Schaden, die Nebelwerfer ab Werk bleiben. Die Versorgung repariert und belädt. Die Karte zeigt eigene Soldaten, nur markierte Banditen, feindliche
Fahrzeuge und die Basis; das Kartenziel geht nur mit Karte; die Aufklärung erkundet von der Mitte aus. Die Basis lädt SBW-Ladestationen und
SBW-Akkus aus ihrem Strom. Aufmunitionieren füllt jede Granatsorte. MG-Stellungen werden besetzt. Ein HPJ-11 der Basis schießt mit Strom über 10 Sekunden ohne
Munitionspause. Die Panzerabwehr trifft
ein Fahrzeug mit Banditenbesatzung, aber kein leeres. Günstige Munitionsrezepte laden. Die Schwierigkeit setzt ihre Werte. Silo: Tor, Start, Flug, Langstrecke außer Sicht, Einschlag gegen drei M1A2. Außenposten: Plan,
Regeln, Versorgung in der Halle, Nachschub, Verlust. Aufträge: Angebote, Lager, Rettung. In einer Sperrzone entsteht
kein Auftrag; Fässer der Stadt und die Beutetabellen der Karte bekommen Stadtbeute; Zombies und Banditen bekämpfen sich.
In der Stadt kommen bis zu 24 Zombies, draußen ein Rudel, das gemeinsam weiterzieht; Skelette werden in der Stadt meist
zu Zombies; ein Zombie, der in der Basis zur Welt käme, steht hinter dem Rand; ein Schuss lockt nahe Zombies an, ferne
nicht.
Trupp: Funkgerät nimmt auf und entlässt, Befehle nur an den Trupp; drei Soldaten folgen in Formation (nicht auf einem
Haufen, Rückendeckung hinten); *Nur erwidern* lässt einen Zombie in 11 Blöcken in Ruhe, *Feuer frei* nicht.
Posten: Stützpunkt mit HESCO-Wall, Drachenzähnen und fünf Mann einer Macht, der Quartiermeister handelt gegen Smaragde; friedlich
gegenüber Soldaten, nach einem Schuss feindlich; Großmächte: Gebiete fest aus dem Seed, nur außerhalb der Städte,
Ruf entscheidet über Freund und Feind, verfeindete Mächte bekämpfen sich, Handel wächst mit dem Ruf; Banditen greifen an; Posten entstehen 250 bis 600 Blöcke entfernt, nicht
zu dicht. Stacheldraht sticht. Start: Planer einmal, Mosslorn draußen mit Befehlen.
Aufmunitionieren füllt auch die MGs mit Gewehr- und schwerer Munition (ZTZ-99A, BTR-4, Bradley). Das Zubehör der
ausgeblendeten Waffen ist weg, Fahrzeugmunition bleibt. `inventar.txt` im Testordner listet jeden Gegenstand von SBW,
Vintage Vehicle Pack und TaCZ mit ausgeblendet, Kreativinventar und Rezepten, dazu Fahrzeug-Zutaten ohne Rezept.

Die Bilder der Basis erzeugt `python3 tools/render_layout.py <minecraft-resources.jar> <sbw.jar> docs/img` aus dem Plan.

## Fahrplan

1. ✔ Soldaten und Söldner mit TaCZ-Waffen (bis 0.5 mit SBW-Waffen auf NeoForge 1.21.1, Stand im Zweig
   `neoforge-1.21.1`)
2. ✔ Basis (Lagetisch, Wachen, Alarm, Angriffe) mit SBW-Fahrzeugen, Terminal, Bausätzen, Strom, Munition,
   SBW-Geschützen und Raketensilo
3. ✔ Militärkarte, Aufklärung
4. ✔ Außenposten und Aufträge (Geleitzug und Abwurf fehlen noch)
5. ✔ Großmächte zu Fuß (Gebiete, Patrouillen, Ruf, Stützpunkte mit Handel, Aufträge, Angriffe und Hilfe an der
   Basis); ohne Fahrzeuge (so gewollt)
6. Infanterie-Mechaniken (Hinlegen, Lehnen) und Ausrüstung

## Herkunft

Code und Texturen stammen aus Modern Arms und sind umgebaut. Von SBW, dem Vintage Vehicle Pack und TaCZ wird nichts
kopiert: Das Addon spricht sie nur über ihre Klassen an (SBW: Fahrzeuge, Javelin, Projektile; TaCZ: das Waffen-API für
Lebewesen und seine Ereignisse) und ergänzt eigene Daten (Baupläne, Beute-Filter). Die Rotorkreise der
VVP-Hubschrauber sind aus deren Modellen gemessen, nicht übernommen.
