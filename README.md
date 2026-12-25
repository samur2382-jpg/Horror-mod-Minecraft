# The Forgotten (Fabric, Minecraft 1.21.11)

**Stand:** Quellprojekt, noch **nicht gegen Minecraft kompiliert** und nicht im Spiel getestet.
Getestet ist nur die KI-Entscheidungslogik (`test/BrainTest.java`). Klassen- und Methodennamen wurden
stichprobenartig mit den Yarn-Mappings 1.21.11 abgeglichen, Signaturen nicht vollständig.
Beim ersten Build sind einzelne Compilerfehler möglich.

## JAR bauen
**Ohne Installation (GitHub):** neues Repository anlegen, den *Inhalt* dieses Ordners hochladen
(inklusive `.github`), Reiter *Actions* öffnen, grünen Lauf anklicken, Artefakt `theforgotten-jar` laden.

**Lokal:** JDK 21 installieren, dann `./gradlew build` (Windows: `gradlew.bat build`).
Ergebnis: `build/libs/theforgotten-1.0.0.jar` (die Datei ohne `-sources`).
Schlägt eine Version fehl, die aktuellen Werte von fabricmc.net/develop in `gradle.properties` eintragen.

## Installieren
Fabric Loader für 1.21.11, Fabric API und die JAR in den Ordner `mods`. Auf Servern müssen Server **und** Clients die Mod haben.

## Architektur
| Teil | Aufgabe |
|---|---|
| `brain` | Reines Java: Bedrohungswert, Phasen, Pausen, Entscheidung. Testbar ohne Minecraft |
| `director` | Serverautorität: Profile, Spawnorte, Geräusche, Türen, Licht; höchstens eine Gestalt je Spieler(gruppe) |
| `entity` | Verhalten: Beobachten, Anschleichen, Jagen, Angriff, Verschwinden |
| `net` | Ein Paket Server → Client für Bildschirm- und Halluzinationseffekte |
| `client` | Modell, Animationen, Leuchtaugen, Effekte |
| `tools` | Erzeugt Modell, Texturen (`gen_model.py`) und Sounds (`gen_sounds.py`) |

## Verhalten
Die ersten 15 Minuten passiert nichts. Danach steigt ein verborgener Bedrohungswert (schneller nachts und im Wald):
ab 3 Beobachten, ab 18 Manipulation, ab 38 Verfolgung, ab 62 Jagd (nur nachts, im Freien, mit 40 Minuten Abklingzeit).
Die Jagd kündigt sich durch einen Schrei an. Wer 20 Sekunden außer Sicht bleibt, entkommt. Ein Treffer, dann verschwindet es.
Es lässt sich nicht töten. Kreativ- und Zuschauermodus sind ausgenommen.

## Testen (Operator)
`/forgotten status`, `/forgotten reset`, `/forgotten trigger watch|stalk|hunt|door|flicker|phantom|...`
(im Survival-Modus; `watch`/`stalk`/`hunt` brauchen offenes Gelände).

Einstellungen: `config/theforgotten.json`.

## Grenzen
- Die Sounds sind synthetisch erzeugt, keine Aufnahmen. Zum Ersetzen Mono-OGGs mit gleichem Namen verwenden.
- Kein eigener Nebel-Renderer (kollidiert leicht mit Shadern); bei der Jagd wird der Vanilla-Effekt Dunkelheit genutzt.
- Ob es mit Iris und bestimmten Shaderpacks sauber aussieht, ist ungetestet; die Mod nutzt nur Vanilla-Render-Layer.
- Lichtflackern ist nur eine Anzeige beim betroffenen Spieler, die Welt bleibt unverändert.
- Vom Gedächtnis: Gemerkt wird das „Zuhause“ (meistgenutzter Innenraum); beim Anschleichen wartet es auf dem Weg dorthin. Häufige Wege werden gespeichert, aber noch nicht genutzt.
