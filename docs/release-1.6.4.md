# TeutonLib 1.6.4

Für Minecraft 1.21.1, NeoForge ab 21.1.251, Java 21 und KotlinForForge ab 5.11.0
und unter 6. Die optionale Create-Aeronautics-Integration wurde mit Sable 2.0.6
und Aeronautics/Simulated 1.3.2 geprüft.

## Änderungen

Das eigene `gyroscopic_propeller_bearing`-Peripheral exportiert `adjustTilt` und
`setTargetDirection` jetzt selbst mit `@LuaFunction(mainThread = true)`. CC:Tweaked
wendet generische Quellen nicht auf ein bereits ausdrücklich registriertes
Peripheral an. Die bisherige GenericSource allein reichte für den direkten und
kabelgebundenen Zugriff deshalb nicht aus. Generische Quellen für Unterklassen
und der Peripheral-Link-Pfad bleiben erhalten.

Welt-/Lokaltransformation, 12°-Neigungskegel, 20-Tick-Timeout, Typen und bestehende
Gimbalmethoden bleiben kompatibel. Fremde oder zusätzliche Felder und Nullvektoren
werden weiterhin als Lua-Fehler abgewiesen.

- Portalübergänge berücksichtigen den Freiraum entlang der Durchfahrt. Die
  wiederverwendete Ein- und Ausfahrgeometrie hält Vorschau und Transfer konsistent.
- Der geöffnete Itemablauf bezieht seine Oberflächentextur zur Laufzeit aus dem
  installierten Create. Der Rahmen ist als Modellgeometrie umgesetzt.

## Spieltests vom 29. November 2026

Am 29.11.2026 bestand `python3 tools/verify_peripheral_links.py cc --simulated
--heli-addition` auf einem separaten lokalen Minecraft-Server: echtes CraftOS,
Gyrosteuerung direkt, über Wired Modem und Peripheral Link, jeweils für Aeronautics'
normales Lager und Simulated Additions Directional Bearing 1.0.2. Je Variante
wurden alle drei Pfade, drei native Gimbals, die alten zweiachsigen Rückgaben,
Yaw-/Rotationsmethoden, die optische lokale Richtung und das Ablaufen der
Gyrovorgabe geprüft. Die übrigen Link-/Kanal-, tatsächlichen Chunk-Unload- und
Neustartprüfungen bestanden im selben Lauf.

Nachweis: `build/reports/smoke/peripheral-cc-simulated.json` und zugehöriges Log.
Die neue Testmod bleibt außerhalb der ausgelieferten JAR. Das optionale
`-PheliTests` lädt ausschließlich für diese Abnahme die unveränderte lokale
Simulated-Addition-JAR. Der Spieltest ersetzt keine Flugabnahme des Gesamthelis.

Die reale Flug- und Landeabnahme sowie der Dauerbetrieb gehören zur
separaten Freigabe des Heli-Skriptpakets.

Weitere frische Abnahmen am 29.11.2026: 115 Docking-Anordnungen und 36 Motoranordnungen
mit 252 Seitenabfragen, Energie-/Fluidtransfer, Konfigurationsreload, tatsächlicher
Entladung und Neustart bestanden. Die zuvor offene Zwei-Client-Schlauchprüfung
bestand vollständig: sechs echte Clientaufnahmen, Beobachtervergleich und
Pause/Wiederaufnahme bei entladenem Schlauchabschnitt. Nachweis:
`build/reports/hose-cable-client/20261129-170649-767dbe4b/report.json`.

Der erweiterte Lauf prüfte anschließend auch die kanonischen Heli-CLI-Dateien
auf einem echten Minecraft-Computer: `land` und `abort` entdeckten eine private
Controllersitzung über CraftOS-Ereignisse zwischen getrennten Programmen.
Dies prüft den Befehlsweg; Sensoren und Flugphysik sind kein Teil dieses Falls.
