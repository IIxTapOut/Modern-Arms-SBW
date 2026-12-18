# Übergabe: Stand und offene Aufgaben

Stand: 14.12.2026, Commit nach `a077c80` auf `main`. Diese Datei ist die Arbeitsliste für die nächsten Claude-Instanzen.
Erst `CLAUDE.md` lesen (Regeln), dann diese Datei. Erledigtes hier abhaken (Häkchen + Commit), Neues unten anfügen.

## Wie gearbeitet wird

* Repo: `https://github.com/IIxTapOut/Modern-Arms-SBW` (öffentlich), Klon nach `/home/claude/modern-arms-sbw`.
  Forge 1.20.1, ModDevGradle legacyforge, Java 17 (Gradle lädt das JDK selbst).
* Bauen und testen: `./gradlew compileJava` und `./gradlew runGameTestServer` (etwa 4 Minuten, 82 Tests).
  * **Nie zwei Testläufe gleichzeitig**: Sie teilen sich `run-gametest/` (die Welt wird jeweils neu angelegt) und die
    8 GB Arbeitsspeicher. Ein zweiter Lauf daneben lässt Tests zufällig scheitern oder wird vom Kernel beendet.
  * Große Läufe (Lost Cities, `-PmitEndzeit`): mit `-Pspeicher=3G`, mehr wird abgeschossen.
  * `soldierbeatsmercenary` ist seit B9 stabil. `baseSitsWhereYouStand` war am 14.12. zweimal rot („Basis auf Höhe 63,
    Boden -61“), sonst grün. Geklärt (15.12.): Das war vor fddfc69, als der Test noch auf Dorfwasser stieß; seitdem
    sucht er eine trockene Stelle.
* **Bildschirmfotos der Lagetisch-Menüs** (neu): erst `./gradlew runGameTestServer` (der Test `menuSnapshot` schreibt die
  echten Menüdaten nach `run-gametest/menu.dat`), dann
  `xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient -Pbilder -Pspeicher=3G`. Der Client öffnet
  nacheinander Bauen, Lage, Wache, Aufträge und Kaserne in GUI-Größe 3 und 2, speichert `run/screenshots/menu-*.png`
  und beendet sich (`src/devtest/java/de/masbw/devtest/Bilder.java`; neue Menüs dort in `plan()` ergänzen). Die
  Fotos ansehen (Read-Tool), bevor du dem Besitzer eine Menüänderung meldest.
* Der Besitzer spielt mit der Modrinth App (Profil aus unserer `.mrpack`), mit großer GUI-Skalierung: Menüs müssen bei
  GUI 3 auf 1280 × 720 passen (etwa 426 × 240 Pixel).

### Wer macht was

* **Zweiter Account (neue Sitzung):** Block B, Zweig `basis`. Danach, wenn A schon auf `main` ist, Block C.
* **Erster Account (diese Sitzung, sobald das Limit wieder frei ist):** Block A, Zweig `menues`. Danach C, falls noch
  offen.
* Wer mit seinem Block fertig ist, schaut hier, was noch offen ist, und hakt ab, was er übernimmt.

### Zwei Accounts gleichzeitig

Die offenen Aufgaben sind in Blöcke geteilt, die verschiedene Dateien anfassen. Jede Instanz nimmt **einen** Block.

* Arbeiten auf einem eigenen Zweig (`menues`, `basis`), kleine Commits.
* Vor jedem Push: `git fetch && git rebase origin/main`, Tests laufen lassen, dann `git push origin HEAD:main`.
* Gemeinsame Dateien sind die Sprachdateien (`de_de.json`, `en_us.json`) und `README.md`.
  * Sprachdateien nur per kleinem Skript ergänzen (laden, Schlüssel setzen, mit `indent=2, ensure_ascii=False`
    schreiben), nie von Hand umsortieren. Konflikte darin von Hand zusammenführen.
  * README: nur den eigenen Abschnitt ändern.
* Block C (Paket und Release) erst, wenn A und B auf `main` sind.

## Erledigt in dieser Sitzung (0.10.0, noch nicht veröffentlicht)

* Söldnerposten: Handelsposten mit Händler (Smaragde) und Banditenlager, auf der Karte (`fob/MercPosts.java`,
  `entity/MercTrades.java`).
* Start: Stützpunkt-Planer beim ersten Betreten. Mosslorn: Start draußen und Befehle an (`world/Start.java`).
* Xaero's Minimap und Corpse im Paket, Shader Complementary Unbound voreingestellt, Bray's als bestätigt eingetragen.
* Ein-Klick-Update: `tools/karte/Update.bat` lädt `tools/update/Update.ps1` von `main`, das liest
  `pack/manifest.json`. **Das Manifest gibt es noch nicht**: Es entsteht mit `./gradlew modpack` (Aufgabe C2).
  Das PowerShell-Skript ist nur gelesen, nicht unter Windows ausprobiert.
* Basis-Höhe: Die Basis kommt auf den Boden, auf dem man beim Vermessen steht (vorher mindestens Meereshöhe, deshalb
  das Plateau in flachen Welten).
* Schikane am Haupttor entfernt. Splitterschutz vor dem Gefechtsstand versperrt den Eingang nicht mehr.
* Stacheldraht: Die Schadensart fehlte, der Server stürzte ab, sobald jemand hindurchlief.
* Aufträge-Liste und Kaserne: Text gekürzt statt unter den Knöpfen, Mausrad blättert, Richtungstexte da.
  **Nur kompiliert, noch nicht angesehen**: Aufgabe A0.

## Block A: Menüs (Dateien: `client/FobScreen.java`, `client/MissionScreen.java`, `client/ClientHooks.java`, `devtest/Bilder.java`)

* [x] **A0** Bildschirmfotos machen (siehe oben) und Aufträge und Kaserne prüfen: nichts überlappt, nichts unter der
  Hotbar, bei GUI 3 und 2.
* [x] **A1** Baumenü nach Kategorien. Besitzer: „Baumenü bitte übersichtlicher machen nach Kategorien oder so“.
  * Jetzt: 23 Zeilen auf bis zu 8 Seiten (`FobScreen.initBuild/renderBuild`, Zeilen kommen vom Server in
    `FobManager.menuTag` als Liste `b` mit id, name, state 0 gebaut / 1 baubar / 2 gesperrt / 3 geplant, renew, cost).
  * Vorschlag: eine Knopfreihe unter den Reitern.
    * Unterkunft & Versorgung: barracks, medical, depot, power, refinery
    * Fahrzeuge & Luft: motor_pool, vehicle_park, helipads, airfield
    * Munition & Ausbildung: ammo, factory, range
    * Verteidigung: defense_*, silo
  * Zuordnung über das Präfix der id im Client. Gewählte Kategorie in einem statischen Feld merken wie `lastTab`.
* [x] **A2** Stufen zusammenlegen. Besitzer: „Unterkunft Stufe zwei nicht als extra Gebäude zeigen, sondern das kommt
  dann, nachdem Stufe 1 gebaut wurde“.
  * Je Familie (id ohne `_1`/`_2`: motor_pool, barracks, helipads, airfield) nur **eine** Zeile zeigen.
  * Ist Stufe 1 nicht gebaut: Stufe 1. Steht Stufe 1: Stufe 2. Stehen beide: Stufe 2 als „gebaut“.
  * Geht im Client, die Stufen stehen in `plan.json` (`requires`).
* [x] **A3** Lageplan (Reiter Lage) schöner. Besitzer: „Die Karte ist mir zu einfach, bitte mal schöner gestalten“.
  * Jetzt: farbige Zellen je Gebäude (`FobScreen.renderSituation`, Daten aus `FobLayout.layout`: Zellen 4 × 4 Blöcke,
    id → x*1000+z).
  * Ideen:
    * Gebäude mit dunklem Rand (Nachbarzelle anderer id) und Kurznamen klein darauf (Pose skaliert auf 0,5), wenn Platz.
    * Straßen und Zaun aus `found` grau.
    * Gelände-Hintergrund mit feinem Raster, Tor beschriftet, Nordpfeil, Maßstab.
    * Hover hebt das Gebäude hervor.
    * Karte breiter, wenn Platz ist.
* Erledigt (erster Account, 14.12. nachmittags):
  * A0: Fotos mit `-Pbilder` laufen jetzt (Bedienhilfen-Abfrage beim ersten Start übersprungen, Sprache Deutsch,
    wartet das Laden ab). Aufträge und Kaserne passen bei GUI 3.
  * A1/A2: Kategorie-Knöpfe unter den Reitern (`FobScreen.CATS`, Zuordnung in `category()`, ● = etwas ist baubar
    und bezahlbar), je Familie eine Zeile (`fill()`), sortiert baubar → gesperrt → gebaut. Unter 300 Pixel Höhe
    kompakt: Zeilen 30 hoch, Beschreibung als Tooltip am Namen, keine Hinweiszeile (`compact()`).
  * A3: Lageplan zeichnet je Familie die echten Zellen mit Rand, beschriftet dichte Gebäude und große Anlagen (halbe
    Schriftgröße, ohne Überlappung), Geplantes schraffiert, Maßstab 50 m, Haupttor, Hover umrandet das ganze Gebäude.
* [x] **A4** Fahrzeughalle (`client/WorkshopScreen.java`): Die Liste links ist lang. Nach dem Ausmisten (B3)
  prüfen, ob sie passt (Foto: in `Bilder.plan()` einen Workshop-Bildschirm ergänzen, Daten aus
  `VehicleWorkshop`-Menü per Test wie bei `menuSnapshot`).

## Block B: Basis und Fahrzeuge (Dateien: `fob/*` außer FobLayout-Darstellung, `tools/gen_fob.py`, `compat/Hidden.java`, `entity/SoldierEntity.java`)

* [x] **B1** Basisverteidigung lädt zu langsam nach. Besitzer saß im 30-mm-Flak (SBW HPJ-11, Station „Flugabwehr“ /
  „Nahbereichsschutz“): „lädt unglaublich langsam nach, einmal alle 2–3 Sekunden, und die Schüsse sind in einer halben
  Sekunde weg … ob die Basisverteidigung grundsätzlich deutlich schneller nachlädt oder vielleicht unendlich Munition hat“.
  * Ansehen: `fob/FobDefense.java` (wie Geschütze bestückt und nachgeladen werden), `FobAmmo` (Basisvorrat),
    `FobServices` (arm).
  * Vorschlag (casual, eigene Seite stärker): Geschütze der Basis bekommen unbegrenzt Munition, solange Strom da ist;
    höchstens Strom kostet etwas.
  * Wenn das SBW-Magazin selbst die Pause macht (Nachladezeit des Geschützes): per `propertyOverrideString` an diesem
    einen Fahrzeug verkürzen, nichts an SBW ändern.
  * Test: Station bauen, Ziel (Husk oder Fahrzeug-Attrappe), Schüsse über 10 Sekunden zählen.
  * **Erledigt:** Ursache war die Munition, nicht SBW: Das HPJ-11 hat kein Magazin (1200 Schuss/min), die Basis legte
    ihm 4 Granaten (Magazin 1 × `ARM_MAGS`) in den Laderaum und füllte alle 5 s nach. Jetzt `FobDefense.feedGuns`:
    jede Viertelsekunde 64 Schuss je Munitionssorte, umsonst, solange das Geschütz Strom hat. Test
    `baseGunsFireWithoutPause` (weit abseits, das HPJ-11 zielt 256 Blöcke weit): 119 Schuss in 10 s, die Pausen
    macht nur noch die SBW-Rohrhitze.
* [x] **B2** MG-Schützen der Basisverteidigung folgen bei Rechtsklick. Besitzer: „die sollen immer fest auf ihrem Platz
  bleiben und den verteidigen“.
  * Ansehen: wie die Besatzung der MG-Stellungen erzeugt wird (`FobDefense`/`FobGuards`, Stellungen in `plan.json`
    `defenses`) und `SoldierEntity.mobInteract` (Rechtsklick schaltet Folgen/Halten um).
  * Stellungsbesatzung (und Wachen auf Posten) dürfen per Rechtsklick nicht in Folgen wechseln, auch nicht per Funk.
  * Test: Besatzung anklicken, sie bleibt auf ihrem Platz.
  * **Erledigt:** `SoldierEntity.onPost()` (Besatzung `garrison != 0` oder Wache mit `guardPost`): Rechtsklick mit
    leerer Hand und mit Funkgerät wirkt nicht, Funkbefehle überspringen sie. Abziehen am Lagetisch (`FobGuards.recall`)
    geht weiter. Test `postsStayPut`.
* [x] **B3** Fahrzeughalle ausmisten. Raus aus der Bauliste der Halle:
  * 5"/54 Mk42, 138,6 mm Mle1934, 130 mm/58 BL-132 (Schiffsgeschütze)
  * Tiny Speedboat
  * Pautina
  * LAV-150 Commando („Modell sieht zu windschief aus“)
  * H/PJ-11 CIWS (bleibt als Geschütz der Basisverteidigung)

  Umsetzung:
  * `fob/VehicleWorkshop.builds()`: „ground“ nimmt heute LAND, CIVILIAN, WATER, DEFENSE.
  * WATER und DEFENSE raus. Pautina und LAV-150 per id ausschließen (ids im `run-gametest/inventar.txt` nachsehen).
  * LAV-150 wird auch bei Söldnerangriffen eingesetzt (`fob/FobAttacks.java`, Stufe 2 nach dem Pickup): durch ein
    anderes Radfahrzeug ersetzen (zum Beispiel BTR aus dem Vintage Vehicle Pack, wenn vorhanden, sonst BMP-2).
  * Überall im Hidden-Test (`HiddenGameTests`), in `serviceArmsEveryGun` (nutzt lav_150!) und im README anpassen.
  * **Erledigt:** `VehicleWorkshop.builds`: „ground“ nur LAND und CIVILIAN, dazu `NOT_BUILT` (vvp:pautina,
    superbwarfare:lav_150). Am SBW-Montagetisch bleiben sie baubar (Hidden-Test unverändert). Söldnerangriffe: `MRAP` =
    `vvp:btr_4`. Test `workshopListIsTidy`; `sbwVehiclesFitTheBase` überspringt, was kein Terminal baut. Für A4: Die
    Bodenliste hat jetzt 8 Einträge weniger.
* [x] **B4** M3A3 Bradley sieht kaputt aus (Bild: Texturen völlig zerstückelt, in der Fahrzeughalle).
  * Prüfen, ob das ein Modellfehler des Vintage Vehicle Packs ist (andere Bradley-Fassung vorhanden? `vvp:bradley`
    ist der, den wir nutzen).
  * Wenn ja: diese Fassung ausblenden (`compat/Hidden.java`) und überall auf eine heile umstellen.
  * Mit Shadern (Oculus) und ohne ansehen: `runClient -PmitAllem`, Fahrzeug spawnen, Foto.
  * **Erledigt:** Neues Werkzeug `xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient -Pfahrzeugbilder=vvp:bradley,superbwarfare:bradley -Pspeicher=3G`
    (`devtest/FahrzeugBilder.java`): flache Welt, jedes Fahrzeug schräg von vorn und von der Seite,
    `run/screenshots/fahrzeug-*.png`. Vorher `./gradlew --stop`, sonst reicht der Speicher nicht. Ergebnis ohne Shader:
    `vvp:bradley` (M3A3) zerstückelt (`docs/img/b4_bradley_vvp.png`), T-72B3M mit gleich großer Textur, M1A2 und BMP-2
    heil, SBWs eigener `superbwarfare:bradley` (M2) heil (`docs/img/b4_bradley_sbw.png`). UV-Daten des M3A3 liegen alle
    in der Textur; der Fehler steckt in Modell/Textur des VVP 0.2.1. `vvp:bradley` steht jetzt in `Hidden.BROKEN`, der
    SBW-Bradley ist nicht mehr ausgeblendet; Tests nutzen ihn. Mit Shadern nicht fotografiert (kein Shaderpaket in
    der Entwicklungsumgebung), ohne Shader reicht der Befund.
* [x] **Nebenbei:** `mgPostsAreManned` scheiterte je nach Rasterlage der Tests („besetzt bleibt besetzt“: eine andere
  Stellung bekam ihren Schützen, weil ihr Land zufällig geladen war), brach dann vor dem Aufräumen ab und ließ Basis
  und Schützen stehen: danach fielen `zombiesandmercenariesfight`, `cityreplacesothermonsters` und
  `soldiershootszombie` um. Jetzt prüft er nur seine Stellung und räumt im `finally` auf.
* [x] **B5** Flugfeld baut nur A-10 und Ju-87. Besitzer fragt, woran das liegt.
  * Wahrscheinlich gibt es bei SBW 0.8.9 + Vintage Vehicle Pack 0.2.1 nur diese zwei Flächenflugzeuge
    (`VehicleWorkshop.builds("fixed")` = `SbwVehicles.fixedWing`).
  * Im `inventar.txt` nachzählen und dem Besitzer sagen. Ausgeblendete Flugzeuge (Tom-6) bleiben draußen.
  * **Erledigt:** Gezählt in den Fahrzeugdaten (`Type: Airplane`): SBW hat A-10A, Ju 87, Tom-6, KV-16 (die letzten
    beiden ausgeblendet), das Vintage Vehicle Pack keine. README „Fahrzeuge in der Basis“ sagt das jetzt.
* [x] **B6** A-10 erscheint auf dem Vorfeld statt im Hangar, obwohl sie hineinpasst.
  * Plätze in `tools/gen_fob.py` `vehicle_spots()`: airfield_1 = Hangars (Art 3, Höhe 4,0) zuerst, dann Abstellplätze
    (Art 4).
  * Die Wahl des Platzes in `VehicleWorkshop` (Spot, maxHeight, along/across) prüfen. Vermutlich ist die A-10 mit
    Flügeln breiter als der Hangar innen (x0+1..x1-1) oder höher als 4,0.
  * Test `VehicleSizeGameTests` (passt die A-10 in den Hangar?) und `FobGameTests` „fob_fit“ schreibt eine Tabelle,
    wo jedes Fahrzeug Platz hat: dort nachsehen und die Hangarmaße in gen_fob anpassen oder die Prüfung korrigieren.
  * **Erledigt:** Maße passten, aber `rollOut` prüft auch Blöcke im Raum: Der rote Block (Feuerlöscher) im Hangar bei
    x0+2/z0+3 lag unter der Flügelspitze der A-10 (11,5 lang, 13,2 breit). Jetzt an der Wand (x0+1/z0+2). Neuer Test
    `aircraftRollIntoTheHangar` rechnet die Platzwahl mit den Blöcken der Flugfeld-Stücke nach.
* [x] **B7** Zaun zwischen Flugfeld und Hauptbasis hat Lücken und geht durch den Stacheldraht (Bild: Maschendraht mit
  Lücke, Stacheldrahtrolle quer durch).
  * In `tools/gen_fob.py`: die Zäune von `core_perimeter` (Süd-Zaun bei z1 = 79) und vom Flugfeld (`airfield_1`)
    treffen sich.
  * Wahrscheinlich bauen beide eine Zaunlinie, und die Lücken stammen aus dem Abriss beim Flugfeld-Bau.
  * Lösung: Wenn das Flugfeld gebaut wird, den alten Süd-Zaun zwischen Kern und Flugfeld sauber schließen oder bewusst
    mit Tor öffnen. Stacheldraht nicht in die Zaunlinie legen.
  * Nach `python3 tools/gen_fob.py` mit `git status` prüfen, dass nur die gewollten Stücke sich ändern.
  * Test wie `roadAndHqDoorAreOpen`.
  * **Erledigt:** Ursache waren nicht Kern und Flugfeld, sondern die Anbauten: Die äußere Drahtrolle des Fahrzeugparks
    (`vehicle_park`) und des Ostbereichs (`east_common`: Schießstand, Raffinerie, Fabrik) lief bei z = 81/82 durch die
    Verbindungszäune des Flugfelds (x = 25 und x = 164). Wurde ein Anbau nach dem Flugfeld gebaut, ersetzte die Rolle
    unten den Maschendraht. Jetzt endet die Rolle am Verbindungszaun; vor dem Flugfeld bleibt dort eine Rolle Lücke
    (der Zaun dahinter ist zu). Test `airfieldFenceStaysWhole`. Prüfskript `tools/zaunkreuz.py` für alle Stücke: Maschendraht, den ein
    anderes Stück überschreibt (Tore der Anbauten im Kernzaun sind gewollt). In bestehenden Welten: Flugfeld am
    Lagetisch „Erneuern“.
* [x] **B8** Fahrzeuge, die vor Gebäuden gebaut wurden, stehen nach dem Bau im Gebäude (Bild: T-90M steckt in der
  Wand der Halle). Besitzer: „wollen wir das so machen, dass die, wenn Platz ist, automatisch wieder in die Hallen
  etc. zurückgehen“.
  * Gemeint: Ein Gebäude wird gebaut, während ein Fahrzeug auf dessen Fläche steht.
  * Lösung: Vor dem Bau einer Stufe alle Fahrzeuge auf der Fläche finden und auf einen freien Platz ihrer Anlage
    versetzen (dieselbe Platzwahl wie beim Bauen im Terminal), sonst auf den Abstellplatz davor.
  * Ansehen: `FobManager` (Job TERRAFORM/BUILD) und `VehicleWorkshop.vehiclesAt`/Spot-Wahl.
  * Test: Fahrzeug auf die Fläche stellen, Stufe bauen, Fahrzeug steht danach frei.
  * **Erledigt:** `FobManager.complete` ruft nach jedem Bau (nicht bei der Gründung) `VehicleWorkshop.rehouse` für die
    Fläche der Stufe (`FobManager.footprint`): Wer in Blöcken steckt, kommt auf den ersten freien Platz einer gebauten
    Anlage seiner Art (gleiche Prüfung wie `rollOut`), sonst in Ringen bis 64 Blöcke auf festen, freien Boden außerhalb
    der Fläche. Meldung an den Bauenden. Test `vehiclesLeaveNewBuildings` (scheitert ohne die Änderung).
    Nicht gemacht: Fahrzeuge, die nur frei vor einer Halle stehen, fahren nicht von selbst hinein.
* [x] **B9** Kampftest `soldierbeatsmercenary` gelegentlich rot (Söldner mit Schrotflinte gewinnt). Entweder den Söldner
  im Test eine feste Waffe tragen lassen, oder Söldner-Schrotflinten im Nahkampf schwächer (Söldnerschaden gilt
  schon); casual: Der Soldat soll gewinnen.
  * **Erledigt:** Eigentliche Ursache: TaCZ rechnet die Ziehzeit in echten Millisekunden (PKM 1,17 s), der Testserver
    läuft schneller als 20 TPS, der MG-Schütze stand im Test hunderte Ticks ohne gezogene Waffe. Der Test lässt jetzt
    beide erst ziehen, der Söldner ist ein einfacher Schütze. Dazu fürs Spiel: Söldner-Schrotflinten 60 % des
    Söldnerschadens (`MercenaryEntity.SHOTGUN_DAMAGE`), Söldner-Handgranaten mit `MERCENARY_DAMAGE` (vorher voll).
  * **Achtung für alle Tests:** Tests laufen teils gleichzeitig nebeneinander. Was weit schießt (Geschütze, Mörser),
    gehört weit weg von den anderen (siehe `baseGunsFireWithoutPause`), sonst trifft es fremde Testfiguren.

## Block C: Paket und Veröffentlichung (Dateien: `tools/modpack.py`, `tools/karte/*`, `tools/lostcities/*`, `gradle.properties`, `README.md`)

* [x] **C1** Lost Cities dünner. Besitzer: „das Gefühl, dass die ganze Welt Stadt ist“. Gemessen
  (`-PmitEndzeit -PlcProfil=<Profil> -Pspeicher=3G`, Bericht „LC-DICHTE“ im Log, normale statt flache Welt):

  | Profil | Stadtanteil auf 6 × 6 km | Städte |
  |---|---|---|
  | `tallbuildings` (= default) | 34,8 % | 356 |
  | `endzeit` mit 0,002 / 80–200 | 17,9 % | 231 |
  | `endzeit` mit **0,0008 / 100–220** (jetzt in `tools/lostcities/endzeit.json`) | **11,5 %** | 141 |

  Noch zu tun:
  * `endzeit.json` ins Paket legen: mrpack-Overrides `config/lostcities/profiles/endzeit.json` und ins Manifest.
  * `Mosslorn-holen.ps1` auf `selectedProfile = "endzeit"` stellen.
  * README „Endzeit-Städte“: Profil `endzeit` beim Erstellen wählen (Reiter *Mehr* → *Cities*).
  * Dem Besitzer sagen: Seine Welt bekommt das neue Profil, wenn er in `saves/<Welt>/serverconfig/lostcities-server.toml`
    den Namen ändert. Nur neues Gelände ist betroffen.
  * **Erledigt:** `modpack.py` legt alle `tools/lostcities/*.json` nach `overrides/config/lostcities/profiles` und ins
    Manifest; `modsOrdner` nach `build/karte/config/...`. `Mosslorn-holen.ps1` nimmt `endzeit`, wenn das Profil im
    Profilordner liegt, sonst `tallbuildings`. README „Endzeit-Städte“ erklärt neue und bestehende Welten.
* [x] **C2** Chunky ins Paket (Vorgenerieren, Besitzer will vorab „ganz viele Chunks“ laden).
  * Modrinth-Projekt `chunky`, Fassung für Forge 1.20.1 per API suchen, in `gradle.properties` und
    `tools/modpack.py` (BOTH) eintragen.
  * README: `/chunky radius 3000`, `/chunky start`. 1000 × 1000 Chunks wären 16 × 16 km und viele Stunden; 3000–5000
    Blöcke Radius sind sinnvoll. Distant Horizons zeigt danach alles in der Ferne.
  * **Erledigt:** Chunky 1.3.146 (`chunky_version=4FTDk9wv`, neueste Forge-1.20.1-Fassung), in `modpack.py`, `-PmitAllem`
    und `modsOrdner`. Start mit allen Paket-Mods bis ins Menü geprüft. Distant Horizons warnt beim Start, Chunky könne
    Löcher in die LODs reißen (README sagt dazu etwas).
* [x] **C3** Veröffentlichung 0.10.0 (für den Besitzer, ohne GitHub-Release):
  * Es gibt keine GitHub-Releases (Wunsch des Besitzers: nur für ihn; Tags pushen geht aus der Sitzung ohnehin nicht).
    `./gradlew modpack` schreibt jetzt `pack/manifest.json` **und** `pack/dateien` (Addon-Jar, Skripte, Lost-Cities-
    Profile). Beides zusammen committen und nach `main` pushen: `Update.bat` lädt von `raw.githubusercontent.com/.../main/pack/dateien`.
  * Nach dem Push prüfen: jede URL im Manifest liefert 200 und die SHA-1 stimmt (am 14.12. für 0.10.0: 44 Dateien, 0 Fehler).
  * `.mrpack` und `modsOrdner`-Zip dem Besitzer schicken. Bestehendes Profil: `Update.bat` in den Profilordner legen und
    starten, kein Neuanlegen nötig.
* [x] **C4** README auf Stand 0.10 bringen: Söldnerposten-Tabelle prüfen, Fahrzeughalle ohne die ausgemisteten
  Fahrzeuge, Basisverteidigung (B1), Test-Zeile.

## Später (vom Besitzer genannt, nicht dran)

* Großmächte / Nationen (Fahrplan Punkt 5).
* Karte Tideworn (CurseForge, 8 km², Vanilla): Der Besitzer schickt die Datei. Dann Fassung für 1.20 nehmen, Wasser
  und Stadtgrenzen vermessen wie bei Mosslorn, Sperrzone automatisch erkennen; die Welt nie ins Paket.
* Nicht gewollt: Aufträge in der Stadt, Infektion für Soldaten, Fahrzeugwracks in der Stadt.
* **Grafikfehler nach dem TaCZ-Waffentisch (gemeldet 18.12., noch nicht untersucht):** Manchmal nach Benutzung des
  TaCZ-Waffentischs: ein waagerechter Streifen auf fester Höhe rund um den Spieler, durch den die Welt durch Blöcke
  durchscheint, dazu ein Artefakt im Himmel. Bleibt bis Welt speichern und neu laden. Spieler hat Complementary-Shader.
  Verdacht: Render-Zustand (Tiefe/Schablone/Framebuffer) aus der 3D-Waffenvorschau des Tischs, im Zusammenspiel mit
  Shadern; erst klären, ob es ohne Shader auch passiert. Unser Code greift nur in die Rezepte ein (`GunCrafting`).
* **Munition aller Fahrzeuge einzeln prüfen (gemeldet 18.12., noch nicht untersucht):** Der Ajax (Schützenpanzer) hatte
  nach dem Aufmunitionieren in der Basis nur etwa 40 Schuss 40 mm und 64 Schuss 7,62 mm, viel zu wenig fürs MG.
  Beim BMP Terminator genauso, also womöglich bei allen Schützenpanzern (oder einzelne Fahrzeuge vergessen).
  `FobServices.loads()` will Gewehrmunition 3200, Maschinenkanone 800 und skaliert gleichmäßig auf den Laderaum
  herunter: prüfen, ob der Laderaum des Ajax so klein ist, ob seine Munitionsart falsch eingeordnet wird, oder ob ein
  anderes Limit greift. Danach **jedes Fahrzeug** (SBW, Vintage Vehicle Pack, AshVehicle) einzeln mit allen Waffen
  durchgehen, als GameTest über alle Fahrzeugtypen mit Mindestmengen je Waffe, und eine Tabelle ins README.

## Nachtrag 14.12. (zweiter Account)

* [x] **Flugfeld-Terminals** (Wunsch des Besitzers): je Hangar ein Terminal an der Rückwand (x0+4/z0+1), je großer
  Abstellfläche eins am Rand zum Vorfeld (mit Laterne). `VehicleWorkshop.homeSpot` ordnet ein Terminal dem Platz zu, in
  oder bis zwei Blöcke neben dem es steht; `offersAt` filtert die Liste (Hangar: was hineinpasst; große Fläche: nur, was
  in keinen Hangar passt; Tower: alles); `rollOut` stellt zuerst auf den eigenen Platz. Test `airfieldTerminalsPerSpot`
  (auch: auf den großen Flächen steht kein Block).
* Dabei gefunden: Bei Stufe 2 standen die hinteren Wachtürme samt Dach auf den gespiegelten großen Flächen. Der hintere
  Zaun liegt jetzt 3 Blöcke weiter hinten (`AF2_BACK`); dafür ist der Plan 204 statt 200 tief (`W, D` in gen_fob,
  `AIRFIELD2` bis 204). **Für Block A:** `FobLayout`/Lageplan bekommt dadurch eine Zellenreihe mehr.
* Kampftest `soldierBeatsMercenary` läuft in Echtzeit (der Testserver tickt etwa 200 mal je Sekunde, TaCZ rechnet Zieh-
  und Schusspausen in echten Millisekunden). Merke für alle Kampftests: Wer TaCZ-Waffen gegeneinander testet, muss
  bremsen, sonst entscheidet der Zufall. `baseSitsWhereYouStand` sucht sich eine Stelle ohne Dorfwasser (die flache
  Testwelt hat Dörfer; mit Wasser im Kern kommt die Basis zu Recht auf Meereshöhe).
* **Flugzeug-Addons (Recherche für den Besitzer, nichts eingebaut):** AshVehicle 4.6 für SBW 0.8.9 (Modrinth
  `ashvehicle`, Version `6aRMLtaH`, GPL-3.0, Mixins) bringt 26 Flugzeuge mit Bauplänen für den Montagetisch, nach den
  OBB-Daten aber fast alle zu groß für unsere Hangars (Jäger 12–22 breit, 17–28 lang) und die großen für unsere
  Flächen (C-130/AC-130 41,5 × 31, B-52 63 × 50). Enthält ein Fahrzeug „Zelenskyy“ (reale Person, ausblenden) und eine
  Atombombe. Probelauf mit `-PmitAsh` hat der Auto-Modus blockiert (fremder Code); der Besitzer schaut es sich selbst an.
  Frontline Combat Pack: nur Hubschrauber, keine Flugzeuge.
* [x] **AshVehicle eingebaut** (Wunsch des Besitzers, 14.12.): Pflicht-Mod im Paket (`ashvehicle_version=6aRMLtaH`).
  Ausgeblendet (`Hidden.BROKEN`/`OTHER_ITEMS`): zelensky, mig_15, zumwalt, m_777, t_90, uh_60 (Datei t-90/uh-60, findet
  ihre Fahrzeugdaten nicht), Atombombe (wird auch nie aufmunitioniert). Eigene Baupläne für reaper und x-47b
  (`data/masbw/recipes/ashvehicle`). Die Doppelten (Abrams, Bradley, Pantsir, AH-64) bleiben (Besitzer).
  Test `ashVehiclesWorkWithTheBase`: jedes Fahrzeug baut ein Terminal, wird repariert, geladen, aufmunitioniert, nimmt
  Bausätze.
* [x] **Flugfeld neu** für AshVehicle: Hangars rechteckig 24 × 32 × 9 (`HANGAR_H`), große Flächen 51 × 32 (West
  gespiegelt mit Stufe 2, Ost nur Stufe 1), B-52-Fläche 66 × 52 östlich der Startbahn (`stands_east`, `taxi_east`). Zone
  `airfield` jetzt (0,84,266,186), `airfield2` (0,186,266,204), Zaun bis x 264, Stufe 2 `AF2_BACK = 5`. Kein Vorfeld
  mehr: Hangars öffnen direkt auf den Rollweg (z 119–125). Tower bei x 83–90, Windsack zwischen Rollweg und Startbahn.
  `docs/img/basis_layout.png` neu gerendert. **Für Block A:** Der Lageplan ist breiter belegt (Flugfeld bis x 264).
* [x] **Verteidigung umgebaut** (Wunsch des Besitzers, 14.12.): MG-Nester vor dem Hauptzaun (mg1, mg2, mg12, mg13), an
  den Flanken vor West- und Ostzaun (mg5–mg8), Torbunker vor dem Haupttor (bmg1/2 MG drinnen, at1/2 Kornet auf dem Dach;
  `Role.AT` ist jetzt `vvp:kornet`), Nahbereichsschutz und Flugabwehr als Stellungen rechts hinter dem Tor
  (`AA_SITES`). Plattformen bleiben hinten (mg3/4), am Flugfeld und am Silo. `DEFENSES` hat jetzt Höhe und Bauform.
  * Stellungen vor dem Plan haben **negative Planfelder** (`MARGIN` in gen_fob). Neue Zonen `vorfeld`, `westen`,
    `osten`; ein Gebäude kann mehrere Zonen einebnen (`level: 'westen,osten'`, `FobManager.zonesOf`).
  * Der Lageplan (Block A) wird um `FobLayout.SHIFT = 16` verschoben; das Menü bekommt die Torlage als `gx/gz`.
  * „Erneuern“ ebnet jetzt fehlende Zonen zuerst ein. Die Flugfeld-Zonen heißen `airfield_v2`/`airfield2_v2`, damit das
    größere Flugfeld in bestehenden Welten eingeebnet wird.
  * `FobDefense.retire`: räumt Schützen und Geschütze der Basis ab, die zu keiner Stellung mehr gehören (nur, was älter
    als 30 s ist).
  * Geländeübergang 15 statt 25 Blöcke (`BLEND`); das Wackeln im Übergang nur, wo das Gelände von der Basishöhe abweicht
    (auf ebenem Land entstanden sonst Erdstufen).
  * Tests `defencesStandRight`, `gateBunkersAreManned` (mit `FobManager.buildNowComplete`: Einebnen und Bauen in einem
    Tick; Basis nie über Ticks vortäuschen, das stört Nachbartests).
  * Fotos im Spiel: `xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient -Pbasisbilder -Pspeicher=3G`
    (`devtest/BasisBilder.java`, vorher `./gradlew --stop`), Bilder in `run/screenshots/basis-*.png`.

## Stand 14.12. abends (zweiter Account, Übergabe)

Block B und C sind fertig, Block A laut Besitzer auch. Letzter Testlauf: 69/69 grün. Offen:

* [x] **A4** (erster Account, 14.12. nachmittags): Terminal-Fenster passt sich dem Bildschirm an (bei GUI 3 lagen die
  Reiter Bauen/Aufrüsten außerhalb, rechts wurde Text abgeschnitten), Bauliste alphabetisch, Gruppen-Reihe nach
  SBW-Art (Alle, Panzer, Schützenpz., Räder, Flak/Artillerie, Flugzeuge, Drohnen, Hubschrauber, Sonstige; nur wenn
  mehr als eine vorkommt; Server schickt `vt`). Fotos: `menuSnapshot` schreibt auch `ws_motor` und `ws_hangar`
  (`VehicleWorkshop.menuTag`), `-Pbilder` fotografiert sie. Fahrzeughalle Stufe 2 hat 50 Fahrzeuge, Hangar 25.
* (alt) **A4**: Durch AshVehicle ist die Liste der Fahrzeughalle bzw. der Flugfeld-Terminals deutlich
  länger geworden (Hangar-Terminal ~27 Flugzeuge). Mit `-Pbilder` fotografieren, bei Bedarf Kategorien oder Blättern.
* [ ] **Ungetestet** (braucht den Besitzer): `Update.bat` unter Windows (nur die Online-Prüfung des Manifests lief: 45 Dateien, 0 Fehler);
  Kampf gegen echte Söldnerangriffe an Torbunkern und Nestern; AshVehicle mit Shadern und unter Spiel-Last.
* Für die Welt des Besitzers (ihm schon gesagt): am Lagetisch Verteidigung und Flugfeld „Erneuern“ (ebnet Vorfeld bzw.
  Osten ein), alte MG-Plattformen abreißen, Lost-Cities-Profil `endzeit` per `serverconfig/lostcities-server.toml`.
* Wackelige Tests im Blick behalten: `soldierBeatsMercenary` (Echtzeit-Bremse), `mgPostsAreManned` (räumt in `finally`
  auf). Wenn einer ausfällt, erst prüfen, ob ein anderer Test Reste hinterlassen hat.
* Danach „Später“: Großmächte/Nationen, Karte Tideworn (wartet auf die Datei).

## Stand 14.12. später Nachmittag (erster Account)

* [x] Alle Menüs bei GUI 3 (426 × 240) fotografiert (`-Pbilder`): Bauen (4 Kategorien), Lage, Wache, Lager, Aufträge,
  Kaserne, Fahrzeug-Terminals, Funkgerät am Außenposten, Einstellungen (4 Seiten). Behoben: Wache-Erklärung lief rechts
  hinaus, Funkgerät war 252 hoch (jetzt 230 auf kleinen Bildschirmen). Nicht fotografierbar ohne Welt: Militärkarte,
  Raketensilo, Bauvorschau (brauchen Spieler bzw. Welt).
* [x] Survival-Prüfung Fahrzeuge: Test `everyVehiclePartCanBeMade`. Triebwerksfan und Strahltriebwerk von AshVehicle gab
  es nur am SBW-Montagetisch; Werkbank-Rezepte in `data/masbw/recipes/ashvehicle/*_crafting.json`.
* [x] Testlauf mit `-PmitZombies -PmitEndzeit -PmitKomfort`: 70/70 grün.
* Zahlen für den Besitzer: ganze Basis ≈ 4.700 Bruchstein, 840 Eisenbarren + 16 Eisenblöcke, je ~200 Sand und Glas,
  170 Redstone, 160 Kohle. AshVehicle-M1A1 kostet 50 Stahlblöcke (Ausreißer, Rezept des Mods, nicht geändert).
* Offen zur Entscheidung des Besitzers: Zombie-Zahlen nach dem Spielen nachjustieren (Stadt 24 in 48 Blöcken, Rudel 8,
  Horde 6 × 12 alle 10 Tage um Mitternacht; Hordenzombies zählen in der Stadt zu den 24).


## Stand 14.12. abends (erster Account)

Neu auf `main`, alles mit Test (zuletzt 82/82 grün):

* [x] M1A1 kostet wie die anderen Panzer (`data/masbw/recipes/ashvehicle/m1a1abrams.json`, Test `abramsCostsLikeOtherTanks`).
* [x] **Lazarett** (`soldier/Lazarett.java`): feste Soldaten fallen nicht, sondern kommen verwundet ins Lazarett
  (Sanitätsstation 3 min, sonst Gefechtsstand 10 min, ohne Basis neben dem Kommandeur) und zählen weiter zum Limit.
* [x] **Ränge** (`SoldierEntity.RANK_XP`, `soldier/SoldierXp.java`): Nachname, Rekrut bis Feldwebel durch Abschüsse.
* [x] **Neue Mods im Paket**: Sound Physics Remastered, Sophisticated Backpacks (+Core), Flashier Flashlights.
* [x] **Plünderer** (`world/Looters.java`, `MercenaryEntity.makeLooter`): selten in der Sperrzone, 2–3, einfache Waffen.
* [x] **Schaden**: Faktor wird beim Treffer aus der Einstellung gelesen (`CombatEvents.liveFactor`), nicht mehr der in
  die Waffe gebackene. Soldaten 70 % (`compat/DamageMigration` stellt alte Welten einmal um, Merker
  `config/masbw-schaden.txt`), Söldner-Schrot ein Viertel. Schadensbericht: `DamageReportGameTests` (nicht Pflicht)
  schreibt `run-gametest/schaden.txt` (gerechnet) und `schaden-duelle.txt` (gemessen, ein Duell je Batch).
  Achtung bei Kampftests: Kämpfer mit `CombatGameTests.at(h, x, z)` stellen, `absolutePos(x, 1, z)` steckt am Rand der
  Teststrecke im Stein (keine Sicht, 0 Treffer).
* [x] **Stadtviertel säubern** (`world/Viertel.java`): 64er-Raster in Sperrzonen, 20 Abschüsse = 3 Tage ohne Nachschub,
  Karte rot/gelb/grün (`MapMarker.Kind.DISTRICT`, `MilitaryMapScreen.drawDistricts`). Die Kartendarstellung ist nicht
  fotografiert (Militärkarte braucht einen Spieler im Client); im Spiel einmal ansehen.
* Abgelehnt vom Besitzer: Funkunterstützung, Plündertrupp, VVP-Rüstung beschaffbar machen. Nationen „erstmal weg“.
* [x] **Beute und Wirtschaft** (14.12. abends): Stadtbeute mit Schrott und Schätzen (`CityLoot.Kind.SCRAP/TREASURE`,
  Thema `lostcity` für Lost Cities und Verliese), **Quartiermeister** im Nachschublager (`entity/QuartermasterEntity`,
  `QuartermasterTrades`, `fob/Quartermaster`, Test `quartermasterInTheDepot`), Söldnerhändler mit 2 Rohstoffen,
  schweres Waffenmodul ohne Netherit (`data/masbw/recipes/superbwarfare/heavy_armament_module.json`).
  Gezählt in Mosslorn: rund 62.000 Behälter (19.000 Büro, 22.500 Wohnung, 12.800 ohne Tabelle, 141 Megastruktur,
  115 Bücher). Skripte zum Nachrechnen gibt es nicht im Repo; die Zahlen stehen im README.
  Der Quartiermeister ist im Spiel nicht fotografiert (Client startet, Menüfotos laufen).
* Wackelige Tests am 14.12. abends je einmal rot, im nächsten Lauf grün: `antiTankPostHitsAnEnemyVehicle` (Stein in
  der Sichtlinie bei z=10 der Teststrecke) und `soldierBeatsMercenary` (Soldat schoss nur 7 Mal).
* [x] **Soldaten vertieft** (14.12. spät, erster Account): Rüstung geben/abnehmen (`SoldierEntity.mobInteract`),
  Rangvorteile ab Unteroffizier und Feldwebel-Aura (`veteran()`, `led()`), **Personalakte** (`soldier/Personal.java`,
  SavedData mit Meldung alle 5 s, Reiter 6 am Lagetisch `client/PersonnelScreen`), **Viertel säubern lassen**
  (`soldier/Einsatz.java`, gerechnet statt gekämpft; Karte: Umschalt + Rechtsklick, Aktion 4 in `MapPayloads`).
  Neue Fotos: `-Pkartenbilder` (Militärkarte mit Vierteln, flache Welt) und `menu-personal-*` in `-Pbilder`.
  Hinweis: `SoldierEntity.remove` streicht aus der Akte nur bei endgültigem Entfernen, nicht für Lazarett/Einsatz.
* [x] **15.12. (erster Account):** Soldatenlimit über die Personalakte (`Personal.count`), Viertelnamen ab der
  Stadtecke (`Viertel.name(sl, cx, cz)`), Umbenennen aus der Ferne (Feld `Rename` in der Akte), Einsatz zurückrufen
  (`Einsatz.recall`), Verwerten beim Quartiermeister (`QuartermasterTrades.salvage`, Schleichen + Rechtsklick).
  Menüs: Werkstatt-Terminal setzt die Teileliste unter den umbrochenen Hinweis (überlappte bei langen Namen), Hilfezeile
  der Militärkarte gekürzt. Alle Menüs bei GUI 3 durchgesehen (`-Pbilder`, `-Pkartenbilder`).
* [x] **Stadtkarte** (15.12., erster Account, Wunsch des Besitzers): `map/CityMap.java` vermisst alle Chunks der
  Sperrzonen aus der gespeicherten Welt (`getChunk(..., ChunkStatus.EMPTY, true)`, nur was schon FULL auf der Platte
  liegt; erzeugt nichts, lädt keine Lebewesen), 8 ms je Tick, PNG je 512er-Region in `data/masbw_stadtkarte`, Kacheln
  64 × 64 an jeden Spieler einmal (`Sent`). Client: `MapTiles.city`. Mosslorn: 11.832 Chunks, am Stück 27–34 s.
  Fotos mit echter Stadt: Welt nach `run/saves/<Name>` kopieren (nie committen), dann
  `./gradlew --stop; xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient -Pstadtkarte=<Name> -Pspeicher=3G`
  (`devtest/StadtkartenBilder.java`; mit 4G wurde der Prozess hier wegen Speicher abgeschossen).
  Viertel-Darstellung: unberührte nur als feines Raster, Namen mit dunklem Rand; Viertel bis 40 Zellen um den Spieler.
* `soldierBeatsMercenary` fällt auf der 2-Kern-Maschine ab und zu aus (Soldat schießt nur ~5 Mal in 70 s); nicht durch
  die heutigen Änderungen, im nächsten Lauf grün. Wäre einen eigenen Blick wert (Deckung/Niederhalten?).

## 15.12. abends (zweiter Account): Arbeit des ersten Accounts nachgebaut

Die Änderungen, die der erste Account am 15.12. beschrieben hat, sind **nie auf GitHub angekommen** (seine Sitzung
endete vor dem Push). Nach seiner Beschreibung neu gebaut, jeweils mit Test:

* [x] **Ausgeblendet:** B-52, KV-2, Gepard 1A2, Hrim-2 (Sapsan) von AshVehicle (`compat/Hidden.BROKEN`). Die
  B-52-Fläche bleibt als große Ostfläche.
* [x] **Abschussliste** (`combat/KillFeed.java`): SBW schickt jeden Abschuss mit Waffe an alle (`PreKillEvent.SendKillMessage`,
  abbrechbar). Abgebrochen wird alles außer Spielern; Abschüsse eigener Soldaten ohne Posten gehen neu an Spieler in
  64 Blöcken. Test `killFeedShowsOnlyOwnSoldiers`.
* [x] **Schilder über den Türen, T-Wände vor dem Gefechtsstand weg** (`gen_fob.py`: `door_sign`, `OLD_SIGNS`). Der
  **Tower** hatte seine Tür im Westen, wo seit den großen Hangars die Wand von Hangar 1 steht: Tür jetzt im Osten.
* [x] **Nachbesserung** (neu, allgemein): `plan.json` → `fixes` (Stufen `fix_1`, `fix_2`) mit Stücken
  `fix_N_<stufe>@<stufe>`. `gen_fob.py` rechnet `fix_1` als Unterschied alte/neue Fassung (`OLD_SIGNS`), `fix_2` setzt
  die Nester neu. `FobManager.applyFixes` legt eine fehlende Nachbesserung, sobald ein Spieler höchstens 160 Blöcke vom
  Lager weg ist (alle 5 s geprüft, eine je Aufruf); neue Basen haben sie über `with_found`. Für spätere Änderungen an
  stehenden Gebäuden: einfach `fix_3` nach demselben Muster.
* [x] **Zaun flicken** (`FobManager.mendFence`, nach jedem `complete`): Maschendraht, Tore, Stacheldraht, die nach dem
  zuletzt gebauten Stück an einer Stelle stehen sollen und fehlen, kommen wieder (nur auf Luft/Gras). Test
  `fenceAndSignsAreMended` (zwölf Stücke herausgerissen, nach dem nächsten Bau ganz; dazu die Nachbesserung).
  Der Test „alle Anbauten in ungünstiger Reihenfolge“ des ersten Accounts ist nicht nachgebaut.
* [x] **Soldaten und Stahltüren** (`SoldierEntity.SoldierNavigation`/`DoorWalker`/`tickDoors`): geschlossene
  Stahltüren gelten beim Wegeplanen als begehbar, der Soldat öffnet sie 2 Blöcke davor und schließt sie hinter sich.
  **Aufholen:** über 12 Blöcke vom Kommandeur und 3 s kaum bewegt → Teleport (`FollowGoal.stuck`). Test
  `soldiersUseSteelDoors` (Hütte mit Stahltür; eingemauerter Soldat holt auf).
* [x] **MG-Nester neu:** Brüstung rundum ein Block hoch, Tarndach aus Laub auf vier Pfosten. Test `mgNestGunnerHits`
  (Echtzeit, Wüstenzombie 14 Blöcke vor dem Nest). **Wichtig:** Der Test ist auch mit dem *alten* Nest grün. Die
  0,0 Schaden des ersten Accounts kamen sehr wahrscheinlich daher, dass `ZombieSpawns.joined` jeden Zombie, der im
  Bereich der Basis (Vorfeld inklusive) erscheint, nach draußen setzt: Der Testzombie stand 160 Blöcke weiter. Im Test
  wird er deshalb erst nach dem Erscheinen hingestellt. Ob im Spiel ein Nest-Schütze wirklich nicht schießt, ist damit
  nicht belegt; der Besitzer soll es beobachten.
* [x] **Wackelige Tests:** `antiTankPostHitsAnEnemyVehicle` räumt die Schusslinie vorher frei; `followInFormation`
  verlangt „hinter dem Kommandeur“ ab 0,5 statt 1 Block (die Plätze liegen 2,5 dahinter bei 2,5 Toleranz);
  `soldierBeatsMercenary` nennt beim Scheitern Sicht, Nachladen, Bereitschaft, Ducken und Abstand (Ursache noch offen).
* [x] **Nur einzelne Testgruppen:** `./gradlew runGameTestServer -Pnur=supply_nest,trupp` (`devtest/Nur.java`).

Offen:

* [ ] `soldierBeatsMercenary`: Wenn er wieder scheitert, steht in der Meldung jetzt, woran es lag.
* [ ] Im Spiel ansehen: Schilder über den Türen, Tarndach, Soldaten durch die Kasernentür (ohne Teleport?), die
  Nachbesserung in der bestehenden Welt des Besitzers.

## 15.12. spät (zweiter Account)

* [x] **Schiebetore für Soldaten:** `DoorWalker.getBlockPathType` macht aus einem Torflügel (`GateLeafBlock`) eine
  geschlossene Holztür (Achtung: `evaluateBlockPathType` bekommt die Position des Mobs, nicht die des Blocks).
  `gateAhead` fährt das Tor 5 Blöcke davor auf (nicht bei Alarm), `closeGates` schließt es nach 3 s, wenn niemand
  mehr davor steht. Test `soldiersOpenSlidingGates`.
* [x] Fotos (`-Pbasisbilder=mg-nest-nah,gefechtsstand-tuer,kaserne-tuer,tower-tuer`): Schilder über den Türen,
  T-Wände weg, Towertür im Osten, Nest mit Tarndach – sieht alles richtig aus. 95/95 Tests grün.
* [x] **Nationen:** siehe unten.

## 15.12. abends (zweiter Account): Großmächte (Fahrplan 5)

Wünsche des Besitzers: nur zu Fuß (keine Fahrzeuge, auch künftig nicht), nur außerhalb der Städte (Sperrzonen und
Lost Cities; *in* den Städten dürfen Zombies und Plünderer – das tun sie schon), am Anfang neutral, Söldner heißen
jetzt Banditen, Namen Westallianz/Ostblock/Volksrepublik, Handel als ausgewogene Alternative, Menüs geprüft.

* [x] `nation/Nation` (Waffen je Rolle, Feindschaften: West gegen beide), `nation/NationData` (Ruf -100..100, Stufen
  feindlich ≤-30 / neutral / geschätzt ≥15 / verbündet ≥40, +3 je Tag Erholung, Handel +1 bis 6 je Tag),
  `nation/Nations` (Gebiete 1024er-Quadrate aus dem Seed, Patrouillen 1/120 alle 5 s, Grenzgefechte 25 %, Ruf bei
  Treffer/Abschuss, Kartenmarker `TERRITORY`). Patrouillen nie bei FakePlayern (sonst schießen sie in Tests).
* [x] Kein eigener Wesenstyp: `MercenaryEntity` hat `NATION` (synchronisiert), `makeNation`, `sameSide`, `provoke`;
  `neutral()` hängt für Nationen am Ruf. Friedliche verlassen `MercTeam` (sonst schießen die HPJ-11 der Basis).
  Alarm durch `HurtByTargetGoal` nur für die eigene Seite.
* [x] `MercPosts`: friedliche Posten sind Stützpunkte (`Post.nation`), alte Handelsposten werden beim Näherkommen
  umgestellt, ein feindlicher Stützpunkt beruhigt sich nach einem Tag. Handel: `entity/NationTrades` (Stufe neu beim
  Öffnen, wenn sich der Ruf geändert hat).
* [x] Uniformen aus `tools/gen_nations.py` (Vorlage `soldier_rifleman.png`), Karte: `MilitaryMapScreen.drawTerritories`.
* [x] Texte: „Söldner“ in den Spieltexten → „Banditen“ (de und en). In der README steht noch oft „Söldner“.
* [x] Tests `NationGameTests` (7), Fotos `-Pnationbilder`. Dabei behoben: `squadClearsDistrict` lud das Nachbarviertel
  nicht (scheiterte je nach Last). 102/102 grün.
* [x] Aufträge der Mächte, Angriffe feindlicher Mächte, Hilfe verbündeter, Ruf am Lagetisch: siehe unten.

## 15.12. spät (zweiter Account): Wegpunkte für Xaero's Minimap

* [x] `compat/XaeroWaypoints`: kein Eingriff in Xaero (All Rights Reserved, keine API). Stattdessen ein Chat-Link mit
  `/xaero_waypoint_add:Name:Kürzel:x:y:z:Farbe:false:0:Internal-overworld-waypoints` – Xaero fängt den Befehl ab und
  öffnet sein Fenster „Neuer Wegpunkt“ (geprüft mit `-Pxaeroprobe -PmitKomfort`; ohne „/“ lehnt Minecraft den Klick ab).
  Angeboten bei Gründung, fertigem Außenposten, entdecktem Posten, angenommenem Auftrag. Schalter `xaeroWaypoints`.
  Bei einem Xaero-Update die Probe wiederholen.

## 15.12. spät (zweiter Account): Großmächte verzahnt

* [x] **Lagetisch, Reiter Lage:** Ruf je Macht (`menuTag` → `nations`, `FobScreen.renderSituation`). Foto `menu-tab1-gui3`.
* [x] **Aufträge:** `Missions.refresh` gibt mit 35 % einer Macht den Auftrag (`Mission.patron`, das Feld gab es schon),
  nie einer feindlichen; `end` +10 / -3 Ruf und Chatzeile. `MissionScreen.title/pay` zeigen Macht und „+ 10 Ruf“.
* [x] **Angriffe:** `FobAttacks.tick`: bei feindlicher Macht jeder zweite Angriff `nationAttack` (zu Fuß, 4–7).
  `allies`: verbündete, mit den Angreifern verfeindete Mächte schicken mit 60 % eine Patrouille an die Flanke; Merker
  `Nations.LEAVE`, nach 5 min ohne Ziel ziehen sie ab (`Nations.tick`).
* [x] Tests `powersGiveMissions`, `hostilePowersAttackAlliesHelp`. 105/105 grün. Der Besitzer testet jetzt länger im
  Spiel: danach Zahlen nachjustieren (Patrouillen 1/120, Ruf -12/+3, Preise, Angriffsgröße).

## 15.12. spät (zweiter Account): Ruf entschärft (Wunsch des Besitzers)

* [x] Vorher kostete ein Abschuss 12, sieben Abschüsse machten eine Macht für Wochen feindlich, und der Kampf gegen sie
  zog weiter nach unten. Jetzt: Angriff auf eine friedliche Gruppe einmal −5, je Abschuss −2, gegen eine schon
  feindliche Macht nichts (Notwehr); Untergrenze −50; Erholung +5 je Tag. Test `reputationDecidesWhoFights` prüft das.

## 16.12. (zweiter Account): Ökonomie und Menüs vor dem ersten echten Spiel

* [x] **Bericht** `devtest/EconomyReport` (Testgruppe `report_economy`, schreibt `run-gametest/oekonomie.txt`): rechnet
  jedes Fahrzeug und Gebäude rekursiv über die billigsten Werkbankrezepte in Smaragde um (Preise des Quartiermeisters).
* [x] Befund: Kampfpanzer 320–437, Mi-24 414, B-2 961 Smaragde, bei grob 150 Smaragden je Stunde aus Aufträgen. Treiber
  waren großer Akku (139), schweres Waffenmodul (145) und Netherit. Munition und Strom kosten nichts (Basis).
* [x] **Bauteile beim Quartiermeister** (`QuartermasterTrades.PARTS`): großer Motor 6, Akku 8/28, Waffenmodul 6/16/32,
  Ancient CPU 24, TOW-Werfer 8, GMLRS 2; Hartmetall 2 statt 3. Jetzt: Pickup 24, Schützenpanzer 61–66, Kampfpanzer
  91–163, Hubschrauber 52–126, Jäger 63–155, C-130 270, B-2 510. Test `vehiclePartsAreForSale`.
* [x] Terminal: PLZ-05, TOS-1A, HIMARS unter Flak/Artillerie statt Panzer; zu lange Namen in der Liste gekürzt.
* [x] README: AshVehicle im Kopf, „Söldner“ → „Banditen“, Bauteilpreise und Fahrzeugkosten. 107/107 grün. Paket 0.19.0.
* [ ] Nach dem Spieltest des Besitzers: Einnahmen pro Stunde messen statt schätzen, Preise nachziehen.

## 16.12. (zweiter Account): Zombie-Beute, Skills, Einstellungen, Leistung

* [x] **Zombie-Beute** (`world/ZombieLoot`): 30 % (Stadt ×1,5, Skill Plünderer), ein Fund; Patronen einzeln (4–10) zur
  Waffe des Schützen. In der Basis nur bei eigenen Treffern. `zombieLoot`, `zombieLootChance`.
* [x] **Skills** (`skill/SkillDefs`, `skill/Skills`, `client/SkillScreen`, Taste J): Datenpakete
  `data/*/masbw_skills/*.json` (Ast oder Erweiterung `"tree"`), Fortschritt in den bleibenden Spielerdaten
  (`PlayerPersisted.masbw_skills`: xp, carry, ranks, secondChance). Wirkung über `stat` (ausgewertet in CombatEvents,
  Skills, ZombieLoot, Missions, RecruitPayload, SoldierEntity.aiStep) oder Attribute (vorübergehende Modifikatoren, bei
  Anmeldung, Wiedereinstieg, Dimensionswechsel und /reload neu). Kurve 30 + 10·(n−1), Stufe 30 = 5250 EP.
* [x] Nebenbei: `RecruitPayload` nahm nur `soldierLimit` aus der Einstellung, ohne Unterkunft und Außenposten; jetzt
  `FobManager.soldierLimit` + Truppführer.
* [x] **Einstellungen:** sieben Reiter (Kampf, Zombies, Gegner, Basis, Karte, Beute, Skills), neu `nationPatrolRate`,
  `nationReputationLoss`, `parkedVehiclesSleep`, Skill-Werte.
* [x] **Leistung:** `devtest/Lastprobe` (-Plastprobe -Pjfr) mit JFR ausgewertet: SBW-Fahrzeugticks und GeckoLib fressen am
  meisten, unser Code kaum. `fob/ParkedVehicles` (+ `client/ParkedVehiclesClient`): geparkte Fahrzeuge rechnen jeden
  4. Tick (Forge `canUpdate`, nur innerhalb des Ticks aus). Server 11 % → 5,8 %, Client 12 % → 5,4 %.
  `MapTiles.currentKey` gepuffert. Shader: `ENTITY_SHADOW=-1` (war an: jedes Modell doppelt), zweite Stufe
  „Complementary-Unbound-Leistung“ (Profil Niedrig, gleiche Farben), MakeUp – Ultra Fast. Shader-Voreinstellungen im
  Manifest mit `nurWennUnveraendert`: Update.ps1 ersetzt sie nur, wenn sie noch die alte Voreinstellung sind.
* [x] Tests `SkillGameTests` (7), `LeistungGameTests`. `followInFormation` schlug einmal im vollen Lauf fehl, einzeln
  zweimal grün (lastabhängig, schon früher wackelig).
* [ ] Nach dem Spieltest: EP-Tempo und Beutechance nachziehen; ob die Leistungsstufe reicht.

## 16.12. Mittag (zweiter Account): Rückmeldungen aus dem ersten echten Spiel

* [x] **Zaunlücken an Anbauten:** Ursache: das Einebnen späterer Zonen (j.keep) zog seine Böschung bis an den Zaun der
  früheren und verschüttete ihn; `mendFence` ließ Erde liegen. Jetzt `FobManager.target`: Streifen `APRON` (5) um
  frühere Zonen bleibt, vor der eigenen Zone eben ohne Unruhe; `natural()` wird beim Flicken ersetzt; `mendLater` flickt
  jeden Chunk der Basis einmal, sobald geladen (`Data.mended/mendAll`, nach jedem Bau neu, alte Basen einmal).
  Test `ZaunGameTests.fenceClosedOnHills` (Hügel bis 10 hoch, echtes Gründen über `testFoundComplete`): vorher 337
  Lücken, jetzt 0.
* [x] **Nachbesserung 3** (`gen_fob.fix3_pieces`, Flag `OLD_3`, Unterschied alt/neu je Stück): Flak-Sandsäcke 1 hoch,
  Ostdraht doppelt, Kampfstände Ost (mit Ostbereich) und hinten (mit `defense_mg_1`) weg, Hangarschilder in
  Augenhöhe, Silo: Terminals → Schreibtische, Schild aus der Wand.
* [x] Lautsprecher seitlich am Mast (`FobRadio.moved`, alte einmal umgehängt).
* [x] Militärkarte: `map/WorldId` (Kennung im Spielstand, beim Anmelden zuerst geschickt), `MapTiles` speichert je Kennung.
* [x] Silo-Menü: Knöpfe zweispaltig, Text weicht, `Kartenziel` aus `MapIntel.target` (vom Server), **Rakete laden**
  (Aktion 3, `SiloPayloads.build`, Kosten wie das Rezept). Test `buildMissileAtConsole`. 117/117 grün.

## 16.12. Mittag, Teil 2 (zweiter Account): Zaun wirklich zu

* [x] Die eigentliche Ursache der Lücken an den Nähten: Stücke werden mit `UPDATE_KNOWN_SHAPE` gesetzt, ein schon
  stehender Maschendraht (wie Eisenstangen) bekam keine Verbindung zum neuen Nachbarn → sichtbare Lücke, begehbar.
  `FobManager.reshape` (`Block.updateFromNeighbourShapes`) nach dem Flicken, auch in `mendLater`; `MEND_VERSION` 2
  flickt jede bestehende Basis einmal neu. Test misst `testFenceUnconnected`: ohne Verbinden 401, mit 0.
* [x] Skill-EP nach Gegnerstärke (Lebenspunkte/10, mind. 2), Bosse fest (Großer Wächter 60, Warden 150, Wither 300,
  Enderdrache 500).

## 16.12. Nachmittag (zweiter Account): kleine Basis (0.21.0)

* [x] **Zwei Grundrisse:** `FobManager.Data.layout` ("gross"/"klein"), `FobPlan.get(server)` liest den Plan aus
  `fob/` oder `fob_klein/` (Cache je Grundriss), `FobPiece` sucht erst im Ordner des Grundrisses, dann in `fob/`
  (Außenposten). Caches an den Plan gebunden (`FobRepair.depotFor`, `FobAmmo.CRATES` mit Grundriss im Schlüssel,
  `FobLayout.cachedPlan`, `fenceWant`). Planfeld `stand` (wo der Spieler beim Vermessen steht), `ecp.barrier` optional.
* [x] **Wahl am Planer:** `LayoutChoice` (Open/Choose) + `client/LayoutScreen`; `FobManager.setLayout` nur vor der
  Gründung. Foto `menu-basiswahl`.
* [x] **Generator** `tools/gen_fob_klein.py`: holt Hangar, Halle, Unterkunft, Gefechtsstand, Landeplätze, Sanität aus
  `gen_fob.py` und dreht/verschiebt sie (`T`, `place`; facing, axis, rotation, Seiten-Eigenschaften). Eigene Stücke:
  Boden mit Startbahn, Zaun mit Eckbunkern, Versorgungshof, Flakstellungen. Stufen-IDs wie in der großen Basis, wo Java
  sie fest kennt (`depot_1`, `medical_1`, `barracks_1/2`). `barracks_1` und `defense_mg_1` stehen leer in
  `with_found`, ihre Bauten sind Teil von `found`. `depot_1` ist zugleich Strom-, Treibstoff- und Fabrikstufe.
* [x] `FobWorkshop`: Lieferung alle 6000 Ticks in `plan.workshopChests`.
* [x] Feuersektor: `SoldierEntity.setSector/inSector` (NBT `SectorYaw/SectorHalf`), Plan `defenses[].arc`;
  `FobDefense` setzt ihn für Schützen mit `arc`.
* [x] Schiebetor bis 28 lang (`MAX_LENGTH`), das Haupttor der kleinen Basis ist 27 breit.
* [x] Tests `KleineBasisGameTests` (Plan stimmig; gründen + alles bauen auf Hügeln: 0 Lücken, Tor 27, Terminals in
  ihren Bereichen, Werkstatt liefert; Sektor). Fotos: `-Pbasisbilder -Pbasislayout=klein`.
* [x] `Net.sendToServer` ohne Verbindung (Menüfotos im Hauptmenü) tut nichts; das Silo-Foto stürzte sonst ab.
* [x] **Fahrzeugdepot (0.22.0):** `fob/VehicleDepot` (SavedData `masbw_vehicle_depot`: `out` Typ → UUID bzw. `CRATED`,
  `stored` mit voller Entity-NBT). Einlagern = `saveWithoutId` + Merker `masbw_storing` + `discard`; Ausrollen =
  `load` + `VehicleWorkshop.freeSpot`. Frei wird ein Typ bei `EntityLeaveLevelEvent` mit `shouldDestroy()` (zerstört
  per Schaden getestet). `Config.VEHICLE_ONCE` (Basis-Reiter). Terminal: Aktionen 2 (einlagern, entity = Id) und 3
  (ausrollen, entity = Index), Menüdaten `have`, `busy`, `depot`. `WorkshopScreen` Reiter 3 „Depot“. Test
  `DepotGameTests`, Fotos `menu-motor-depot`, `menu-motor-gebaut`.
* [x] **Depot 0.22.1:** Einlagern überall in der Basis (`VehicleWorkshop.inBase`: Zonen + `FobPeace.inBase`, ohne
  Geschütze), Reiter heißt „Fahrzeuge“ (`where` spot/base/away). **Zurückrufen** (Aktion 4, id = Typ):
  `VehicleDepot.recall`, 40 MFE, lädt das Gebiet der letzten Position (`Data.last`, alle 100 Ticks) bis 200 Ticks per
  `setChunkForced` (`PENDING`), dann auf einen freien Platz (`freeSpot`) oder ins Depot; nicht gefunden → abgeschrieben.
  Test `recallBringsVehicleHome`. Voller Lauf 123/123.
* [ ] `soldiersOpenSlidingGates` war im vollen Lauf einmal rot („beim Kommandeur“), allein zweimal grün (lastabhängig).
* [x] **Truppenmenü (0.23.0):** `soldier/TruppMenu` (Action cmd/soldier, -1 = anfordern; Open mit Daten),
  `client/TruppScreen`, Taste H (`ModKeys.TRUPP`). „Alle“ = Trupp, sonst alle gezeigten (`everyone`). Test
  `TruppGameTests.squadMenuOrders`, Foto `menu-trupp`. `powersGiveMissions` war einmal rot (Zufall), allein 2× grün.
* [x] 0.23.1: SBW-Ladestation beim Quartiermeister (10 Smaragde). Test `kleine_basis_bau` prüft den Quartiermeister im
  Versorgungshof. `powersGiveMissions` würfelt jetzt, bis das letzte Angebot einen Auftraggeber hat (war zufällig rot).

## 16.12. später Nachmittag: Rückmeldungen zur kleinen Basis (0.23.2)

* [x] **Ungeplant gebliebene Teile** (Hügel rechts, Bäume, schwebendes Laub): `Level.getHeight` meldet in nicht
  geladenen Chunks den Weltboden; `survey` lädt jetzt jeden Chunk (`level.getChunk`). Bestehende Basen: `FobRelevel`
  (einmal je Chunk, `Data.relevelVersion/relevelled`, nicht im Testserver), schützt alle Blöcke der gebauten Stücke.
* [x] **Lange Panzer kamen als Container** (Challenger, M1A2 SEPv2, M1A2 HV): `VehicleWorkshop.room` lag mittig um den
  Drehpunkt statt von Heck bis Mündung, das Heck stieß an die Hallenrückwand. Galt auch in der großen Basis. Test prüft
  jetzt für jedes Fahrzeug, das passt, einen freien Platz.
* [x] **Werkstatt Stufe 2 (0.24.0):** Stufe `depot_2` (`gen_fob_klein.workshop2`, hinter den Landeplätzen), Plan
  `workshop.stage2/chests2`, `FobWorkshop` liefert doppelt, `FobRepair.depot` zählt die Kisten mit.
* [ ] `fenceAndSignsAreMended` war in zwei vollen Läufen rot (5 bzw. 27 Lücken nach `found`), allein grün, im dritten
  vollen Lauf grün. Die Meldung nennt jetzt die ersten Lücken (Plan-Koordinaten): beim nächsten Rot ansehen.
* [x] **Feldküche mit Gewächshaus (0.25.0)** hinter der Fahrzeughalle: Stufe `kitchen_1` (`gen_fob_klein.kitchen`),
  Plan `kitchen.stage/chests`, `FobWorkshop.cook` (alle 6000 Ticks, `MEALS`) und `healSoldiers` (alle 40 Ticks 2 HP
  für Soldaten in der Basis ohne Ziel). Test in `smallBaseFoundsAndBuilds`, Fotos `basis-k-kueche`, `basis-k-werkstatt2`.

## 17.12. Nacht: fünf neue Dinge (0.26.0)

* [x] **Zombie-Horden** `fob/FobHordes` (SavedData `masbw_hordes`, `Config.HORDES/HORDE_NIGHTS`, Wellen über
  `FobAttacks.outFrom`, Sirene über `FobAlarm.start/stop`, Belohnung ins Lager). Test `HordenGameTests`.
* [x] **Versorgungsabwürfe** `world/SupplyDrops` + `SupplyDropEntity` (+ `client/SupplyDropRenderer`, `client/Parachute`),
  Kartenmarker `MapMarker.Kind.EVENT`, Xaero-Wegpunkt, `Config.SUPPLY_DROPS/SUPPLY_DROP_MINUTES`. Test `AbwurfGameTests`.
  Nebenbei: Sprachschlüssel `direction.masbw.n/ne/...` fehlten (auch bei Aufträgen), jetzt da.
* [x] **Fallschirm** `gear/Parachutes` (+ `ParachuteItem`, `client/ParachuteClient`): Sprungtaste im freien Fall,
  Sinken/Gleiten auf dem Client, `SLOW_FALLING` und Fallhöhe auf dem Server. Test `FallschirmGameTests`.
* [x] **Schnellreise** `fob/FastTravel` + `client/TravelScreen` (Lagetisch-Reiter 7, Knopf am Funkgerät). Test
  `ReiseGameTests`. Testspieler (FakePlayer) springen nicht per `teleportTo`: im Code `moveTo` für FakePlayer.
* [x] **Hubschrauber-Taxi** `fob/HeliTaxi` (AH-6, Pilot = Soldat ohne KI auf Sitz 0, Flug serverseitig per `setPos`
  nach dem Tick, `setPower` für den Rotor), Knopf im Truppenmenü (`TruppMenu.TAXI`). Test `TaxiGameTests`. Im Spiel
  noch nicht geflogen: ob der Flug auf dem Client ruckelt, beim Besitzer nachfragen.
* Fotos: `-Pbasisbilder -Pbasislayout=klein` hat jetzt `k-abwurf`, `k-taxi`, `k-schirm`. Voller Lauf 129/129.

## 17.12. Vormittag: Rückmeldungen aus dem Spiel (0.26.1)

* [x] **Erz schwebte nach dem Ebnen:** `FobManager.natural` kennt `Tags.Blocks.ORES`, `FobRelevel.grown` dazu Kalzit,
  Tropfstein, Amethyst, (bemooster) Bruchstein, Eis; `FobRelevel.VERSION = 2` räumt bestehende Basen noch einmal nach.
* [x] **Kleine Basis** (`gen_fob_klein`): Lagertor in der Nordwand (`WAREHOUSE_GATE`), Kistenregal an der Ostwand,
  keine Fässer über Kisten (Test in `smallPlanIsConsistent`), Schild der Werkstatt 2 über dem Tor (`door_sign` mit
  Tür-y 1), Zaunstummel am Hofeingang weg, Plattenweg Tor → Hof → Platz, freie Flächen Rasen.
* [x] **Licht** `tools/klein_licht.py`: rechnet Blocklicht der voll ausgebauten Basis, stellt Laternen (Rand von
  Wegen), Flutlichtmasten (immer an: `masbw:floodlight[lit=true]` + `minecraft:light` 3 Blöcke davor, freie Rasenflächen)
  und Deckenleuchten (Seelaterne statt `smooth_stone` der Decke, jedes Stockwerk). Sperrflächen in `gen_fob_klein.light`.
* [x] **Nachbesserung 1 der kleinen Basis:** `retrofit()` vergleicht mit `tools/fob_klein_alt/` (Stand 0.26.0) und
  schreibt `fix_1_<stück>@<stufe>`; ein Feld, das auch ein anderes Stück setzt, bleibt aus. Für eine spätere
  Nachbesserung 2: den dann aktuellen Stand nach `tools/fob_klein_alt2/` kopieren und `retrofit` verallgemeinern.
* [x] **Außenposten wie die Basis:** Höhe = Boden am Standpunkt (`Outposts.height`), `BLEND` 15 statt 8, `terraform`
  wie bei der Basis (Bäume fällen, Boden der Gegend, Fels an steilen Stellen, Höhlen verfüllen). Ein Außenposten, der
  noch mit dem alten Rand vermessen ist, überspringt das Ebnen. Laternen an den Rand (`OUTPOST_LAMPS` /
  `Outposts.LAMPS`), alte werden über `Outpost.lamps` + `moveLamps` umgestellt. Test in `outpostWorks`.
* Chunks luden beim Fliegen langsam: F3 zeigte 7 ms Server-Tick, es ist die Weltgenerierung (Lost Cities). Chunky ist
  im Paket; dem Besitzer `/chunky radius 3000` + `/chunky start` an der Basis empfohlen.
* `tools/render_layout.py` nimmt mit `FOB_DIR=fob_klein` die kleine Basis.
* [ ] `fenceAndSignsAreMended` (große Basis) jetzt auch allein rot (10 bzw. 16 fehlende Stacheldrahtstücke nach `found`,
  jedes Mal andere). Hat mit 0.26.1 nichts zu tun (nur die kleine Basis und Außenposten geändert), sieht nach Resten in
  der bleibenden Testwelt an derselben Stelle aus. Übrige Tests im vollen Lauf grün.
* [x] **0.26.2:** Laternen am Gang nicht vor den Buchten der Fahrzeughalle (`MOTOR_FRONT`). Weil 0.26.1 schon draußen
  war: `retrofit(pieces, stage, alt)` macht jetzt `fix_1` (gegen `tools/fob_klein_alt`, Stand 0.26.0) und `fix_2`
  (gegen `tools/fob_klein_alt2`, Stand 0.26.1). Nächste Nachbesserung: Stand nach `fob_klein_alt3` kopieren, `fix_3`.
* [x] `FobManager.renewable`: Werkstatt Stufe 2 (`plan.workshopStage2`, kleine Basis) sperrt das Erneuern der
  Lagerhalle nicht mehr (`beside`). Loch oben in der Wand der Werkstatt 2 beim Besitzer: Ursache unklar (Pläne sind
  ganz), vermutlich ein SBW-Fahrzeug oder eine Explosion; Abhilfe „Erneuern“.
* [x] **0.26.3 Aufmunitionieren:** `FobServices.loads(v)` bestimmt je Munitionssorte die volle Menge nach Kaliber
  (`rounds(id)`: MG 800/400, Maschinenkanone 200, Kanone 40 verteilt, Flugkörper 12, sonst 4 Magazine) und kürzt
  gleichmäßig auf den Laderaum. Vorher `mag * 4`, und SBW-Fahrzeugwaffen ohne `Magazine` haben 1 → 4 Schuss.
  Test in `serviceArmsEveryGun` (Bradley).
* [x] **Werkstatt-Menü:** Nachrüstsätze eine Zeile (19 hoch) mit Kosten rechtsbündig vor dem Knopf, Name gekürzt,
  Beschreibung als Tooltip; Werte in der rechten Spalte umbrochen, Energie in MFE, „Schaden: −x %“. Teileliste
  4 Spalten. Foto `menu-motor-fahrzeug` (neu in `Bilder`).
* [x] **Auf die Startbahn:** Plan-Schlüssel `runway` (Stufe + Rechteck, beide Generatoren), `VehicleWorkshop.toRunway`
  (Aktion 5, Knopf im Reiter Fahrzeuge für Flugzeuge), setzt den Spieler auf den Pilotensitz. Test `jetGoesToRunway`.
  Im Spiel noch nicht geprüft: ob SBW/AshVehicle-Jets in der gesetzten Richtung stehen (Modell-Vorne = Yaw?).
* [x] **0.26.4:** Aufmunitionieren viermal so viel (Wunsch: lange Erkundung): MG 3200/1600, Maschinenkanone 800,
  Kanone 160 verteilt (min. 48), Flugkörper 48, `ARM_MAGS` 16. Der Laderaum begrenzt (SBW-Bradley: 24 TOW, je 384
  Kanonenschuss, 1664 Schuss MG).
* [x] **Warzone-Gunpack (0.27.0)** (TuziBeier, CurseForge 1196617/8811574, 1.1.8B): nie ins Paket oder Repo
  („All Rights Reserved“, Repo ist öffentlich). `tools/modpack.py` `EXTERN` schreibt einen Eintrag mit `extern: true`
  ins Manifest, `Update.ps1` lädt ihn beim Besitzer von CurseForge (zwei Adressen, SHA-1-Prüfung, nichts, wenn dieselbe
  Datei schon da ist; sonst Hinweis mit Link). `combat/Warzone.java`: 52 Waffen-IDs, an die Listen von `SoldierRole`,
  `Nation`, `MercenaryEntity`, `CityLoot`, `MercTrades` angehängt; `TaczGuns.pick` überspringt sie ohne Paket. Test
  `WarzoneGameTests` (prüft die IDs nur, wenn das Paket da ist: lokal in `run-gametest/tacz/`, git-ignoriert; die Zip
  gibt es nur beim Besitzer). Ob der CurseForge-Download aus PowerShell klappt, konnte ich nicht prüfen (CurseForge ist
  von hier gesperrt): beim Besitzer nachfragen.
* [x] **Einheitliches Waffen-Crafting (0.28.0):** `combat/GunCrafting` ersetzt nach jedem Laden der Datenpakete
  (`ServerStartedEvent`, `TagsUpdatedEvent` SERVER_DATA_LOAD) in der `RecipeManager` jedes `GunSmithTableRecipe`, das eine
  Waffe macht, durch eines aus `masbw:gun_steel`/`gun_mechanism`/`precision_part` (Kosten `BASE` × Stärke 1–2) und
  entfernt `wz:buy_station`. Munition/Aufsätze unverändert. `Config.UNIFIED_GUNS`. Test `gunsUseThreeParts`.
* [x] **Munition und Aufsätze vereinheitlicht (0.28.1):** `GunCrafting` ersetzt auch Munitionsrezepte (Kupfer/Pulver/Eisen
  über Tags `forge:ingots/copper`, `forge:gunpowder`, `forge:ingots/iron`, Menge nach `AmmoClass`, die `ammoClasses()`
  aus den Waffen ableitet) und Aufsatzrezepte (`ATTACHMENT` je `AttachmentType`, Magazine × Stufe). Munition, die keine
  Waffe nutzt und kein Rezept mehr verlangt (`wz:cod_points`), fällt weg. 220 Waffen, 51 Munition, 184 Aufsätze.
  Neuer Test `npcWarzoneGunsFire` (Batch `warzone_schuss`, ~2 min): jede Warzone-NPC-Waffe muss einen Husk auf 10 Blöcke
  treffen. static_hv, vaznev9k, akita, kv_broadside taten es nicht und sind aus den NPC-Listen raus (Fundgut bleibt).
  `fenceAndSignsAreMended` wackelt im Gesamtlauf weiter (alleine grün), Ursache offen.
* [x] **Update.ps1 repariert:** doppeltes BOM (Zeile 1 wurde Befehl, `param` scheiterte) und `$ordner` im Warzone-Teil
  überschrieb `$Ordner` (PowerShell-Variablen kennen keine Groß-/Kleinschreibung), danach suchte es in `tacz\mods`.
  `modpack.py` prüft jetzt das BOM. Bei Variablennamen in Update.ps1 auf solche Doppelungen achten.
* [x] **0.28.2: Warzone raus, Basis explosionsfest, HPJ-11-Türme:**
  * Warzone-Paket: Modelle/Texturen liegen verschlüsselt in `recursion/taczpack.dat`, brauchen den Mod TaCZ:Arcana
    (verschlüsselter Code, greift tief in TaCZ ein, TaCZ-1.2.0-Tauglichkeit unklar). Ohne ihn lila-schwarze Würfel.
    `EXTERN` in `modpack.py` leer, dadurch steht die Zip unter `remove` und Update.bat löscht sie. Code (`Warzone.java`,
    Rezeptteil von `GunCrafting`) bleibt, greift nur mit Paket. NPCs tauschen Waffen ohne Index
    (`TaczGuns.missing`) in `aiStep` gegen vorhandene; `TaczGuns.present` filtert Listen (NationTrades). Lokale Kopie
    des Pakets nicht mehr in `run-gametest/tacz` (Warzone-Tests überspringen sich). Waffenvergleich-Doc ist damit veraltet.
  * `combat/GentleShells`: SBW-`small_cannon_shell` mit HPJ-11 in 5 Blöcken bekommt Tag `masbw_ohne_gelaende`;
    Blocktreffer per `ProjectileImpactEvent` abgefangen (SBWs `onHitBlock` bricht Blöcke mit `destroyBlock`, kein
    Forge-Ereignis), stattdessen privates `causeExplode(vec, true)` per Reflection; aus der Explosion Blöcke raus.
  * `fob/FobBlastProof` (`Config.BASE_BLAST_PROOF`): `ExplosionEvent.Detonate` nimmt Blöcke in `FobPeace.inBase` raus;
    Einschläge in der Basis: Würfel ±3 gemerkt, am Tickende zurückgesetzt (mit Blockentity-NBT), Drops im Würfel im
    selben Tick verworfen. SBW bricht Blöcke direkt in: SmallCannonShell, CannonShell, AerialBomb, MediumRocket, C4,
    Tm62, MelonBomb, FastThrowableProjectile; Fahrzeuge (VehicleMotionUtils, Annihilator) nicht abgedeckt.
  * Kleine Basis: `gun_tower()` in `gen_fob_klein.aa`, `TOWER_H = 4`, Stellungen `pos` y = 4, Laternen-Sperrkreis 12
    um die HPJ-11, Radarmast gekürzt. Nachbesserung 3 (`tools/fob_klein_alt3` = Stand 0.28.1). `FobDefense.lift` stellt
    ein altes Geschütz unten hinauf; `standing` zählt nur Geschütze auf Stellungshöhe (±1,5), `retire` lässt sie stehen.
    Große Basis unverändert (HPJ-11 am Boden hinter Sandsäcken).
  * Werkstatt-Vorschau: `Preview3D.bounds` misst das Modell (Puffer, der nur Eckpunkte mitschreibt), passt es in den
    Rahmen (Diagonale und Höhe samt Kippen), Schnitt endet über den Bausätzen. Im Fotoclient ohne Welt nicht prüfbar
    (`dummy` braucht `mc.level`), im Spiel ansehen lassen.
  * Tests `HpjGameTests` (Batch `hpj`: HPJ ohne Geländeschaden, explosionsfeste Basis, Soldat tauscht fehlende Waffe),
    `KleineBasisGameTests.hpjTowersSeeOverFence` (Batch `kleine_basis_turm`).
* [x] **0.28.3: Warzone-Code ganz entfernt** (Wunsch des Besitzers): `Warzone.java`, `WarzoneGameTests` gelöscht, alle
  Listen (SoldierRole, Nation, MercenaryEntity, MercTrades, CityLoot) wieder reine TaCZ-Listen, `GunCrafting` ohne
  Kaufstation. Der Crafting-Test heißt jetzt `GunCraftingGameTests.gunsUseThreeParts` (Batch `waffen_bau`; 70 Waffen,
  23 Munition, 104 Aufsätze). Bleibt: `TaczGuns.missing/present` und der Tausch in `aiStep` für Welten, in denen noch
  Warzone-Waffen liegen. Turmbilder: `/home/claude/skripte/turmbild.py` (isometrisch aus den json.gz, nicht im Repo).
