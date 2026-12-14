# Regeln für die Arbeit an Modern Arms SBW

Dieses Repo wird von wechselnden Claude-Instanzen weitergeführt. Jede hält sich an diese Regeln.

## Was das Projekt ist

* Addon für Superb Warfare (SBW) auf NeoForge 1.21.1, nur für den Eigengebrauch des Besitzers (IIxTapOut).
* Es portiert die Strategie-Ebene aus Modern Arms (`IIxTapOut/Minecraft-Guns-`, Paket `de.modernarms`) nach
  `de.masbw`: Soldaten, Söldner, Basis, Außenposten, Großmächte, Karte. Waffen, Munition, Aufsätze und Fahrzeuge
  liefert SBW, die eigenen aus Modern Arms werden **nicht** übernommen.
* Mod-ID `masbw`. Code-Kommentare, Spieltexte und Doku auf Deutsch, Spieltexte zusätzlich in `en_us.json`.

## Spielgefühl

* Casual: Die eigene Seite (Spieler, Soldaten, Basis) darf stärker sein als die Gegner. Söldner bekommen über
  `Config.MERCENARY_DAMAGE` abgeschwächte Waffen.
* Angriffe auf den Spieler sind ein Zusatzelement: selten, klein, abschaltbar, ohne Blockschäden.

## SBW ansprechen

* SBW ist in Kotlin geschrieben. Von Java aus: `GunData.from(stack)`, `data.shoot(new ShootParameters(...))`,
  `data.tick(mob, true)`, `shouldStartReloading/startReload`, `virtualAmmo` für die Reserve, `propertyOverrideString`
  für Wertänderungen an einer einzelnen Waffe. Hilfsfunktionen in `combat/SbwGuns.java`.
* Die SBW-Version ist in `gradle.properties` festgenagelt. SBW ändert seine Klassen oft. Bei einem Update erst die
  Quellen des neuen Jars ansehen (Modrinth liefert ein `-sources.jar`), dann anpassen, dann Tests laufen lassen.
* Nichts aus SBW kopieren (Code GPL-3.0, Assets All Rights Reserved).

## Arbeitsweise

* Nach jeder Änderung: `./gradlew compileJava` und `./gradlew runGameTestServer`. Neue Spielmechanik bekommt einen
  Test in `src/devtest`. Kämpfer in Tests mit dem Helfer `at(h, x, z)` auf den Boden stellen und Wüstenzombies
  (Husk) als Ziel nehmen: normale Zombies verbrennen in der Sonne und verfälschen das Ergebnis.
* README aktuell halten: Was ein Feature macht, steht dort für den Spieler, Zahlen inklusive.
* Commits auf Deutsch, klein und thematisch.

## Übergabe

* Offene Aufgaben, Stand und wie zwei Instanzen parallel arbeiten: `docs/UEBERGABE.md`. Erledigtes dort abhaken.
* Nie zwei `runGameTestServer` gleichzeitig (gemeinsames `run-gametest/`, 8 GB Speicher).
