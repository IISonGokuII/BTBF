# BTBF – TV-Browser

Schlanker Webbrowser für Fire TV und Android TV, komplett per Fernbedienung bedienbar.
Läuft auch auf Smartphones (dort mit Touch und ☰-Knopf).

## Fernbedienung

| Taste | Auf einer Seite |
|---|---|
| Pfeile | Runden Mauszeiger bewegen, halten = schneller, am Rand wird gescrollt |
| OK | Klick |
| OK halten | Kontextmenü (Link öffnen/merken, Seite merken, Menüleiste) |
| ☰ (Fire TV) oder INFO | Menüleiste unten |
| Zurück | Leiste zu → Vollbild aus → vorige Seite → Startbildschirm → Beenden |
| Play/Pause | Video anhalten/fortsetzen |

Der Zeiger muss nicht eingeschaltet werden. Er erscheint beim ersten Tastendruck und
blendet sich nach 5 Sekunden aus.

In der Menüleiste: Start, Zurück, Vor, Neu laden, Adresse, Merken, Kleiner, Größer, Optionen.
Unter Optionen: Pop-up- und Werbeblocker, Zeigergeschwindigkeit, eigene Startseite, Daten löschen.

## Aufbau

| Datei | Aufgabe |
|---|---|
| `MainActivity` | Zustände, Tasten, Leiste, Dialoge |
| `Browser` | WebView, Blocker, Zoom, Vollbild |
| `CursorView` / `CursorMotion` | Zeiger zeichnen / Bewegung berechnen |
| `PointerInput` | Zeiger → echte Touch- und Scroll-Ereignisse |
| `Store` | Einstellungen und Favoriten |
| `Address`, `AdBlocker` | Adresseingabe, Werbe-Hosts |

Alle Tasten werden in `dispatchKeyEvent` behandelt, bevor der WebView sie verbraucht.

## Bauen

```bash
./gradlew testDebugUnitTest assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions baut sie bei jedem Push
und legt sie als Artefakt `btbf-app-debug` ab.
