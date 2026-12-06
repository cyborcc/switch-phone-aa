# Switch Phone

**English · [Deutsch](README.de.md) · [Español](README.md)**

Switch between several Android phones on a wireless Android Auto dongle, the **Carlinkit CPC200-2Air (5.0 / U2AC, AutoKit firmware)**, from the phone itself and from the car screen.

- See **which phone is in use** (ACTIVE), **which are in sight** (AVAILABLE) and **which are only saved** on the dongle (SAVED).
- **Switch phones** with one tap, on the Android Auto screen or in the app.
- The phone that wants the car **opens the app and requests the connection**; the active phone **accepts or declines** (notification on the phone and a prompt on the car screen).
- Permanent notification on the active phone with **Disconnect** and **Open app**.
- Button in the **quick settings** and an icon **shortcut**: "Use this phone".
- Bottom menu with **Phones · Settings · Monitor · Tools**.
- **Dongle settings** from the phone, as far as your firmware reports them: names (device, Bluetooth, WiFi), connection, audio and calls, video, WiFi channel, language.
- Live **monitor** (temperature, CPU, memory, WiFi) with a warning if the dongle gets hot.
- **Tools:** custom logo, car data, log download and restore.
- **Priority phone** (Settings → This app): if two phones are in the car, the chosen one requests the car by itself and the others hand it over without asking. Select the same phone on every phone.
- UI in **Spanish, English and German** (follows the phone language).

> Independent project. Not affiliated with Carlinkit, Google or Android Auto. It uses the web API the dongle itself exposes for its settings page. Use at your own risk: changing names or resolution restarts the dongle and may require pairing again.

## How it works, in one sentence

The dongle only knows which phones it has **saved**; it does not know which one is nearby or who wants the car. So every phone running the app **announces over Bluetooth Low Energy** its name and whether it is projecting Android Auto, and listens to the others. Switching works by asking the dongle to restart so that the phone that requested control connects first (about 30 s).

Details in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Installation

1. Download the APK from the latest [release](../../releases) onto **every** phone and install it (allow "install unknown apps").
2. Open the app and grant Bluetooth and notification permissions (needed to see the other phones).
3. Enable it in Android Auto (it is an app from outside the Play Store):
   - Settings → Connected devices → Connection preferences → **Android Auto**.
   - Tap **Version** 10 times → accept developer mode.
   - Menu ⋮ → **Developer settings** → enable **Unknown sources**.
4. Connect Android Auto to the car. **Switch Phone** appears in the car launcher.

Full usage guide (Spanish): [docs/USAGE.md](docs/USAGE.md). The remaining documentation is in Spanish.

## Building

```bash
JAVA_HOME=<jdk 17> ANDROID_SDK_ROOT=<sdk> ./gradlew assembleDebug
```

More in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md), including how to **test without a car** with Google's Desktop Head Unit emulator.

## License

[MIT](LICENSE). Independent project, not affiliated with Carlinkit, HeWei, Google or Android Auto; it contains no manufacturer binaries or code.
