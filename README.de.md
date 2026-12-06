# Switch Phone

**[English](README.en.md) · Deutsch · [Español](README.md)**

Wechsle zwischen mehreren Android-Handys an einem kabellosen Android-Auto-Dongle, dem **Carlinkit CPC200-2Air (5.0 / U2AC, AutoKit-Firmware)**, vom Handy selbst und vom Auto-Display aus.

- Sieh, **welches Handy gerade genutzt wird** (AKTIV), **welche in der Nähe sind** (VERFÜGBAR) und **welche nur im Dongle gespeichert sind** (GESPEICHERT).
- **Handy wechseln** mit einem Tipp, im Android-Auto-Bildschirm oder in der App.
- Das Handy, das das Auto will, **öffnet die App und fordert die Verbindung an**; das aktive Handy **nimmt an oder lehnt ab** (Benachrichtigung auf dem Handy und Abfrage im Auto-Display).
- Dauerhafte Benachrichtigung auf dem aktiven Handy mit **Trennen** und **App öffnen**.
- Button in den **Schnelleinstellungen** und **Verknüpfung** am App-Symbol: „Dieses Handy verwenden“.
- Untere Leiste mit **Handys · Einstellungen · Monitor · Werkzeuge**.
- **Dongle-Einstellungen** vom Handy aus, soweit deine Firmware sie meldet: Namen (Gerät, Bluetooth, WLAN), Verbindung, Audio und Anrufe, Video, WLAN-Kanal, Sprache.
- **Monitor** live (Temperatur, CPU, Speicher, WLAN) mit Warnung, wenn der Dongle zu heiß wird.
- **Werkzeuge:** eigenes Logo, Fahrzeugdaten, Logs herunterladen und Wiederherstellen.
- **Vorrang-Handy** (Einstellungen → Diese App): Sind zwei Handys im Auto, fordert das gewählte das Auto selbstständig an, und die anderen geben es ohne Rückfrage ab. Wähle auf allen Handys dasselbe Handy.
- Oberfläche auf **Spanisch, Englisch und Deutsch** (folgt der Handysprache).

> Unabhängiges Projekt. Nicht mit Carlinkit, Google oder Android Auto verbunden. Es nutzt die Web-API, die der Dongle selbst für seine Einstellungsseite bereitstellt. Nutzung auf eigene Verantwortung: Das Ändern von Namen oder Auflösung startet den Dongle neu und kann ein erneutes Koppeln erfordern.

## So funktioniert es, in einem Satz

Der Dongle weiß nur, welche Handys er **gespeichert** hat; er weiß nicht, welches in der Nähe ist oder wer das Auto will. Deshalb **meldet jedes Handy mit der App per Bluetooth Low Energy** seinen Namen und ob es Android Auto projiziert, und hört auf die anderen. Der Wechsel geschieht, indem der Dongle neu gestartet wird, damit das anfordernde Handy zuerst verbindet (etwa 30 s).

Details in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Installation

1. Lade die APK aus dem neuesten [Release](../../releases) auf **jedes** Handy und installiere sie (erlaube „Apps aus unbekannten Quellen“).
2. Öffne die App und erteile die Bluetooth- und Benachrichtigungsberechtigungen (nötig, um die anderen Handys zu sehen).
3. Aktiviere sie in Android Auto (es ist eine App außerhalb des Play Stores):
   - Einstellungen → Verbundene Geräte → Verbindungseinstellungen → **Android Auto**.
   - Tippe 10-mal auf **Version** → Entwicklermodus bestätigen.
   - Menü ⋮ → **Entwicklereinstellungen** → **Unbekannte Quellen** aktivieren.
4. Verbinde Android Auto mit dem Auto. **Switch Phone** erscheint im Launcher des Autos.

Vollständige Anleitung (Spanisch): [docs/USAGE.md](docs/USAGE.md). Die übrige Dokumentation ist auf Spanisch.

## Bauen

```bash
JAVA_HOME=<jdk 17> ANDROID_SDK_ROOT=<sdk> ./gradlew assembleDebug
```

Mehr in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md), auch wie man **ohne Auto** mit dem Desktop-Head-Unit-Emulator von Google testet.

## Lizenz

[MIT](LICENSE). Unabhängiges Projekt, nicht mit Carlinkit, HeWei, Google oder Android Auto verbunden; es enthält keine Binärdateien oder Code des Herstellers.
