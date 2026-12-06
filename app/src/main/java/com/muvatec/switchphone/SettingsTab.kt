package com.muvatec.switchphone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val RESOLUTIONS = listOf(800 to 480, 1280 to 720, 1920 to 1080)
private val CH_5G = listOf(36, 40, 44, 48, 149, 153, 157, 161, 165)

/** Keys this screen knows how to present. Anything else the firmware reports is listed read-only at the end. */
private val KNOWN = setOf(
    "fastConnect", "autoConn", "syncMode", "bgMode", "returnMode", "startDelay", "carLinkType", "autoUpdate",
    "mediaDelay", "mediaSound", "CallQuality", "NaviAudio", "naviVolume", "btCall", "echoDelay", "autoPlay", "micGain",
    "resolutionWidth", "resolutionHeight", "bitRate", "fps", "ScreenDPI", "displaySize", "autoDisplay", "transMode",
    "squareCorner", "autoRefresh", "mouseMode", "KnobMode", "backRecording", "gps", "wifiChannel", "wifi5GSwitch", "lang",
)

/** Settings the firmware exposes, grouped. Only rows whose key exists in `infos` are shown, like the dongle's own web UI. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTab(c: Ctl, aggressive: Boolean, onAggressive: (Boolean) -> Unit) {
    val s = c.state
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle(tr("Ajustes", "Settings", "Einstellungen"), tr("Solo aparece lo que tu firmware permite cambiar", "Only what your firmware allows changing is shown", "Es wird nur angezeigt, was deine Firmware ändern lässt"), c.refresh) }
        item { SectionTitle(tr("Este celular", "This phone", "Dieses Handy")) }
        item { ThisPhoneCard(c) }
        // ---- This app ----------------------------------------------------------------------------
        item { SectionTitle(tr("Esta app", "This app", "Diese App")) }
        item {
            SoftCard {
                var lang by remember { mutableStateOf(Prefs.language(c.ctx)) }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Idioma", "Language", "Sprache"), fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("" to tr("Sistema", "System", "System"), "de" to "Deutsch", "en" to "English", "es" to "Español").forEach { (code, label) ->
                            FilterChip(selected = lang == code, onClick = {
                                lang = code; Prefs.setLanguage(c.ctx, code); langOverride = code
                                (c.ctx as? android.app.Activity)?.recreate()
                            }, label = { Text(label) })
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .4f))
                var autostart by remember { mutableStateOf(Prefs.autostart(c.ctx)) }
                SettingRow(tr("Iniciar en segundo plano", "Start in background", "Im Hintergrund starten"), tr("Inicia el servicio solo, sin abrir la app: al conectar con un dispositivo Bluetooth de la lista y, si quieres, al encender el celular", "Starts the service by itself without opening the app: when a Bluetooth device from the list connects and, if you like, when the phone boots", "Startet den Dienst von selbst, ohne die App zu öffnen: bei Verbindung mit einem Bluetooth-Gerät aus der Liste und, wenn gewünscht, beim Einschalten des Handys"), autostart) { autostart = it; Prefs.setAutostart(c.ctx, it) }
                var bootStart by remember { mutableStateOf(Prefs.bootStart(c.ctx)) }
                SettingRow(tr("También al encender el celular", "Also when the phone boots", "Auch beim Einschalten des Handys"), tr("Más fiable que solo Bluetooth, pero el servicio queda activo siempre", "More reliable than Bluetooth alone, but the service then stays active all the time", "Zuverlässiger als nur Bluetooth, der Dienst läuft dann aber dauerhaft"), bootStart) { bootStart = it; Prefs.setBootStart(c.ctx, it) }
                var stopDisc by remember { mutableStateOf(Prefs.stopOnDisconnect(c.ctx)) }
                SettingRow(tr("Detener al desconectar", "Stop when disconnected", "Beim Trennen beenden"), tr("Detiene el servicio 3 minutos después de perder el Bluetooth del dongle. Ahorra batería; desactivado por defecto", "Stops the service 3 minutes after the dongle's Bluetooth is lost. Saves battery; off by default", "Beendet den Dienst 3 Minuten nach Verlust der Bluetooth-Verbindung zum Dongle. Spart Akku; standardmäßig aus"), stopDisc) { stopDisc = it; Prefs.setStopOnDisconnect(c.ctx, it) }
                var trig by remember { mutableStateOf(Prefs.triggers(c.ctx)) }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(value = trig, onValueChange = { trig = it; Prefs.setTriggers(c.ctx, it) }, singleLine = true,
                        label = { Text(tr("Nombres Bluetooth que inician la app", "Bluetooth names that start the app", "Bluetooth-Namen, die die App starten")) }, modifier = Modifier.fillMaxWidth())
                    Text(tr("Separados por coma, sin distinguir mayúsculas; basta una parte del nombre. Ejemplo: AutoKit_, Skoda BT",
                        "Comma separated, case-insensitive, part of the name is enough. Example: AutoKit_, Skoda BT",
                        "Mit Komma getrennt, Groß-/Kleinschreibung egal, ein Teil des Namens genügt. Beispiel: AutoKit_, Skoda BT"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .4f))
                var auto by remember { mutableStateOf(Prefs.autoAccept(c.ctx)) }
                SettingRow(tr("Aceptar solicitudes automáticamente", "Accept requests automatically", "Anfragen automatisch annehmen"), tr("Cede el carro sin preguntar cuando otro celular lo pide", "Hands over the car without asking when another phone requests it", "Gibt das Auto ohne Rückfrage ab, wenn ein anderes Handy es anfordert"), auto) { auto = it; Prefs.setAutoAccept(c.ctx, it) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .4f))
                var preferred by remember { mutableStateOf(Prefs.preferredName(c.ctx)) }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Celular con prioridad", "Priority phone", "Vorrang-Handy"), fontWeight = FontWeight.SemiBold)
                    Text(
                        tr("Si dos celulares están en el carro, este se queda con Android Auto: pide el carro solo y acepta a los demás sin preguntar. Elige el mismo celular en todos los teléfonos.",
                            "If two phones are in the car, this one gets Android Auto: it requests the car by itself and the others hand it over without asking. Choose the same phone on every phone.",
                            "Sind zwei Handys im Auto, bekommt dieses Android Auto: Es fordert das Auto selbstständig an, die anderen geben es ohne Rückfrage ab. Wähle auf allen Handys dasselbe Handy."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = preferred.isBlank(), onClick = { preferred = ""; Prefs.setPreferredName(c.ctx, "") }, label = { Text(tr("Ninguno", "None", "Keines")) })
                        (Prefs.knownNames(c.ctx) + preferred + Presence.myName).filter { it.isNotBlank() }.toSortedSet().forEach { n ->
                            FilterChip(selected = preferred == n, onClick = { preferred = n; Prefs.setPreferredName(c.ctx, n) }, label = { Text(n) })
                        }
                    }
                    var typed by remember { mutableStateOf("") }
                    Text(tr("Sin dongle: escribe el nombre Bluetooth del otro celular (tal como aparece en sus ajustes de Bluetooth).",
                        "Without the dongle: type the Bluetooth name of the other phone (exactly as shown in its Bluetooth settings).",
                        "Ohne Dongle: Trage den Bluetooth-Namen des anderen Handys ein (genau wie in dessen Bluetooth-Einstellungen)."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.OutlinedTextField(value = typed, onValueChange = { typed = it }, singleLine = true,
                        label = { Text(tr("Nombre Bluetooth", "Bluetooth name", "Bluetooth-Name")) }, modifier = Modifier.fillMaxWidth())
                    androidx.compose.material3.Button(enabled = typed.isNotBlank(), onClick = {
                        preferred = typed.trim(); Prefs.setPreferredName(c.ctx, preferred); typed = ""
                    }) { Text(tr("Usar como prioridad", "Use as priority", "Als Vorrang setzen")) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .4f))
                SettingRow(tr("Cambio agresivo", "Aggressive switch", "Aggressiver Wechsel"), tr("Al cambiar, olvida el celular actual (hay que re-emparejarlo)", "When switching, forgets the current phone (it has to be paired again)", "Beim Wechsel wird das aktuelle Handy vergessen (muss neu gekoppelt werden)"), aggressive) { onAggressive(it) }
            }
        }

        if (s == null) {
            item { OfflineCard(loading = false, error = tr("Conecta el celular al WiFi del dongle (AutoKit_xx).", "Connect the phone to the dongle's WiFi (AutoKit_xx).", "Verbinde das Handy mit dem WLAN des Dongles (AutoKit_xx).")) }
            return@LazyColumn
        }
        val set = s.settings
        fun has(k: String) = set.containsKey(k)

        fun sw(k: String, title: String, sub: String): (@Composable () -> Unit)? =
            if (!has(k)) null else {
                { SettingRow(title, sub, (set[k] ?: 0) == 1) { on -> c.act("$title: ${if (on) tr("sí", "yes", "ja") else tr("no", "no", "nein")}") { c.client.set(k, if (on) 1 else 0) } } }
            }

        fun slider(k: String, title: String, sub: String, min: Int, max: Int, step: Int, unit: String, zero: String? = null): (@Composable () -> Unit)? =
            if (!has(k)) null else {
                { SliderSetting(c, k, title, sub, min, max, step, unit, zero, set[k] ?: min) }
            }

        fun choice(k: String, title: String, sub: String, options: List<Pair<Int, String>>): (@Composable () -> Unit)? =
            if (!has(k)) null else {
                { ChoiceSetting(c, k, title, sub, options, set[k]) }
            }

        // ---- Names -------------------------------------------------------------------------------
        item { SectionTitle(tr("Nombres del dongle", "Dongle names", "Dongle-Namen")) }
        item {
            SoftCard {
                NameRow(Icons.Filled.Tune, tr("Dispositivo", "Device", "Gerät"), s.boxName) { c.editName(NameField("boxName", tr("Nombre del dispositivo", "Device name", "Gerätename"), s.boxName)) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .4f))
                NameRow(Icons.Filled.Bluetooth, "Bluetooth", s.btName) { c.editName(NameField("btName", tr("Nombre Bluetooth", "Bluetooth name", "Bluetooth-Name"), s.btName)) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .4f))
                NameRow(Icons.Filled.Wifi, "WiFi", s.wifiName) { c.editName(NameField("wifiName", tr("Nombre del WiFi", "WiFi name", "WLAN-Name"), s.wifiName)) }
            }
        }

        // Labels and help text come from the dongle's own web UI (English language file + its "?" popups).

        // ---- Connection --------------------------------------------------------------------------
        val connection = listOfNotNull(
            sw("autoConn", tr("Conectar automáticamente", "Connect automatically", "Automatisch verbinden"), tr("El dongle busca y conecta al celular por su cuenta", "The dongle searches for and connects to the phone on its own", "Der Dongle sucht und verbindet das Handy selbstständig")),
            sw("fastConnect", tr("Modo de alta velocidad", "High-speed mode", "Hochgeschwindigkeitsmodus"), "\"High speed Mode\" del dongle: acelera la conexión"),
            choice("carLinkType", tr("Tipo de enlace (HULink)", "Link type (HULink)", "Verbindungstyp (HULink)"), tr("Cómo se presenta el dongle a la unidad principal del carro", "How the dongle presents itself to the car's head unit", "Wie sich der Dongle dem Autoradio gegenüber ausgibt"), listOf(30 to tr("Automático", "Automatic", "Automatisch"), 2 to "CarPlay", 4 to "Android Auto")),
            choice("returnMode", tr("Al terminar la conexión", "When the connection ends", "Wenn die Verbindung endet"), tr("A qué pantalla vuelve el carro", "Which screen the car returns to", "Zu welchem Bildschirm das Auto zurückkehrt"), listOf(0 to tr("Carro original", "Original car system", "Original-Fahrzeugsystem"), 1 to "Dongle")),
            slider("startDelay", tr("Retardo de arranque", "Startup delay", "Startverzögerung"), tr("Espera antes de iniciar la conexión", "Wait before starting the connection", "Wartezeit vor Verbindungsaufbau"), 0, 120, 5, " s", tr("sin retardo", "no delay", "keine Verzögerung")),
            sw("bgMode", tr("Segundo plano", "Background mode", "Hintergrundmodus"), tr("No muestra la pantalla de conexión del dongle; actívalo si el carro se ve borroso tras conectar el celular", "Hides the dongle's connection screen; turn it on if the car display looks blurry after connecting the phone", "Blendet den Verbindungsbildschirm des Dongles aus; einschalten, wenn das Auto-Display nach dem Verbinden unscharf wirkt")),
            sw("syncMode", tr("Sincronizar tablero", "Sync dashboard", "Armaturenbrett synchronisieren"), tr("Para tableros de algunos carros antiguos; normalmente no hace falta", "For the dashboards of some older cars; normally not needed", "Für Armaturenbretter mancher älterer Autos; normalerweise nicht nötig")),
            sw("autoUpdate", tr("Actualización automática", "Automatic update", "Automatische Aktualisierung"), tr("El dongle puede cambiar de versión solo", "The dongle may change firmware version on its own", "Der Dongle kann die Version selbstständig wechseln")),
        )
        if (connection.isNotEmpty()) { item { SectionTitle(tr("Conexión", "Connection", "Verbindung")) }; item { Group(connection) } }

        // ---- Audio -------------------------------------------------------------------------------
        val audio = listOfNotNull(
            slider("mediaDelay", tr("Retardo del audio multimedia", "Media audio delay", "Verzögerung Medienaudio"), tr("Por defecto 1000 ms. Más retardo = menos cortes; menos retardo = música más sincronizada con la imagen. Solo cámbialo si hay problemas", "Default 1000 ms. More delay = fewer dropouts; less delay = music better synced with the picture. Only change it if there are problems", "Standard 1000 ms. Mehr Verzögerung = weniger Aussetzer; weniger = Musik besser synchron zum Bild. Nur bei Problemen ändern"), 300, 2000, 100, " ms"),
            choice("CallQuality", "Calidad de llamada", "", listOf(0 to tr("Normal", "Normal", "Normal"), 1 to "Clara", 2 to "HD")),
            choice("NaviAudio", tr("Canal de navegación", "Navigation channel", "Navigationskanal"), tr("Por dónde suena la voz de navegación", "Where the navigation voice plays", "Worüber die Navigationsansage ausgegeben wird"), listOf(0 to tr("Navegación", "Navigation", "Navigation"), 1 to tr("Voz", "Voice", "Sprache"), 2 to tr("Multimedia", "Media", "Medien"))),
            slider("naviVolume", tr("Volumen de navegación en llamada", "Navigation volume during calls", "Navigationslautstärke bei Anrufen"), "", 0, 100, 5, "%"),
            sw("btCall", tr("Llamadas por Bluetooth", "Calls over Bluetooth", "Anrufe über Bluetooth"), ""),
            slider("echoDelay", tr("Retardo de eco", "Echo delay", "Echo-Verzögerung"), tr("Ajuste del micrófono en llamadas", "Microphone adjustment during calls", "Mikrofonanpassung bei Anrufen"), 20, 2000, 20, " ms"),
            sw("autoPlay", tr("Reproducir al conectar", "Play on connect", "Bei Verbindung abspielen"), tr("Según el dongle, solo aplica a HiCar (Huawei)", "According to the dongle, only applies to HiCar (Huawei)", "Laut Dongle nur für HiCar (Huawei)")),
        )
        if (audio.isNotEmpty()) { item { SectionTitle(tr("Audio y llamadas", "Audio and calls", "Audio und Anrufe")) }; item { Group(audio) } }

        // ---- Video -------------------------------------------------------------------------------
        if (has("resolutionWidth") && has("resolutionHeight")) {
            item { SectionTitle("Video") }
            item {
                SoftCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Resolución", "Resolution", "Auflösung"), fontWeight = FontWeight.SemiBold)
                        Text(tr("Resolución de la imagen del celular. Si se ve mal o estirada, iguálala a la de la pantalla del carro; la mayoría de carros no necesita cambiarla. Reinicia el dongle.", "Resolution of the phone image. If it looks wrong or stretched, match it to the car display; most cars don't need it changed. Restart the dongle.", "Auflösung des Handy-Bildes. Wirkt es falsch oder gestreckt, an das Auto-Display anpassen; die meisten Autos brauchen keine Änderung. Dongle neu starten."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val w = set["resolutionWidth"]; val h = set["resolutionHeight"]
                            RESOLUTIONS.forEach { (rw, rh) ->
                                FilterChip(selected = w == rw && h == rh,
                                    onClick = { c.act(tr("Resolución ${rw}x$rh · reinicia el dongle", "Resolution ${rw}x$rh · restart the dongle", "Auflösung ${rw}x$rh · Dongle neu starten")) { c.client.set("resolutionWidth", rw); c.client.set("resolutionHeight", rh) } },
                                    label = { Text("${rw}x$rh") })
                            }
                        }
                    }
                }
            }
        }
        val video = listOfNotNull(
            slider("bitRate", tr("Bitrate del video", "Video bitrate", "Video-Bitrate"), tr("Menos = más fluido: si hay trabas o retraso, por debajo de 8 Mbps. Más = calidad más estable: por encima de 8 Mbps", "Lower = smoother: if there is stutter or lag, go below 8 Mbps. Higher = more stable quality: above 8 Mbps", "Weniger = flüssiger: bei Ruckeln oder Verzögerung unter 8 Mbps. Mehr = stabilere Qualität: über 8 Mbps"), 0, 20, 1, " Mbps", tr("automático", "automatic", "automatisch")),
            slider("fps", tr("Cuadros por segundo", "Frames per second", "Bilder pro Sekunde"), tr("Si la pantalla se ve con mucho retraso, prueba con 20", "If the display lags a lot, try 20", "Wenn das Display stark verzögert, probiere 20"), 0, 60, 5, " fps", tr("automático", "automatic", "automatisch")),
            slider("ScreenDPI", tr("DPI de pantalla", "Screen DPI", "Bildschirm-DPI"), "", 0, 480, 10, "", tr("predeterminado", "default", "Standard")),
            choice("displaySize", tr("Estilo de pantalla (tamaño)", "Display style (size)", "Anzeigestil (Größe)"), "", listOf(0 to tr("Predeterminado", "Default", "Standard"), 1 to tr("Pequeño", "Small", "Klein"), 2 to tr("Mediano", "Medium", "Mittel"), 3 to tr("Grande", "Large", "Groß"))),
            choice("autoDisplay", tr("Pantalla automática", "Automatic display", "Automatische Anzeige"), "", listOf(0 to tr("Normal", "Normal", "Normal"), 1 to tr("Automática", "Automatic", "Automatisch"))),
            choice("transMode", "Modo de transferencia", "", listOf(0 to tr("Normal", "Normal", "Normal"), 1 to "Compatible")),
            sw("gps", "GPS", tr("El GPS del carro se sincroniza con el celular", "The car's GPS is synchronised with the phone", "Das Auto-GPS wird mit dem Handy synchronisiert")),
            sw("mouseMode", tr("Modo cursor", "Cursor mode", "Cursor-Modus"), tr("Muestra un cursor en carros con touchpad; tocar tres veces alterna deslizar y arrastrar", "Shows a cursor in cars with a touchpad; triple-tap toggles swipe and drag", "Zeigt einen Cursor in Autos mit Touchpad; dreifaches Tippen wechselt zwischen Wischen und Ziehen")),
            sw("KnobMode", tr("Modo perilla", "Knob mode", "Drehregler-Modus"), ""),
            sw("autoRefresh", tr("Refresco automático", "Automatic refresh", "Automatische Aktualisierung"), ""),
            sw("backRecording", tr("Grabación en segundo plano", "Background recording", "Hintergrundaufnahme"), ""),
        )
        if (video.isNotEmpty()) { if (!has("resolutionWidth")) item { SectionTitle("Video") }; item { Group(video) } }

        // ---- Undocumented ------------------------------------------------------------------------
        val undocumented = listOfNotNull(
            sw("mediaSound", tr("Sonido multimedia", "Media sound", "Mediensound"), tr("El firmware lo reporta, pero la interfaz oficial del dongle no lo describe", "The firmware reports it, but the dongle's official interface does not describe it", "Die Firmware meldet es, die offizielle Dongle-Oberfläche beschreibt es aber nicht")),
            sw("squareCorner", tr("Esquinas cuadradas", "Square corners", "Eckige Ecken"), tr("Apareció con el firmware 2025.12; sin descripción oficial ni efecto visible en Android Auto", "Appeared with firmware 2025.12; no official description and no visible effect in Android Auto", "Neu mit Firmware 2025.12; keine offizielle Beschreibung und kein sichtbarer Effekt in Android Auto")),
        )
        if (undocumented.isNotEmpty()) {
            item { SectionTitle(tr("Sin documentar", "Undocumented", "Nicht dokumentiert")) }
            item {
                Text(tr("El dongle los expone pero no los describe. Si no notas efecto, déjalos como estaban.", "The dongle exposes them but doesn't describe them. If you notice no effect, leave them as they were.", "Der Dongle zeigt sie an, beschreibt sie aber nicht. Wenn du keinen Effekt bemerkst, lass sie unverändert."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
            }
            item { Group(undocumented) }
        }

        // ---- WiFi --------------------------------------------------------------------------------
        if (has("wifiChannel")) {
            item { SectionTitle(tr("WiFi del dongle", "Dongle WiFi", "Dongle-WLAN")) }
            item {
                SoftCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Canal", "Channel", "Kanal"), fontWeight = FontWeight.SemiBold)
                        Text(tr("Reinicia el dongle para aplicarlo. 5 GHz da más velocidad; 2.4 GHz más alcance.", "Restart the dongle to apply. 5 GHz gives more speed; 2.4 GHz more range.", "Dongle neu starten zum Übernehmen. 5 GHz ist schneller; 2,4 GHz hat mehr Reichweite."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val cur = set["wifiChannel"]
                        val all = (s.channels.ifEmpty { CH_5G }).sorted()
                        Text("5 GHz", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            all.filter { it >= 36 }.forEach { ch ->
                                FilterChip(selected = cur == ch, onClick = { c.act(tr("Canal $ch · reinicia el dongle", "Channel $ch · restart the dongle", "Kanal $ch · Dongle neu starten")) { c.client.set("wifiChannel", ch) } }, label = { Text("$ch") })
                            }
                        }
                        val g24 = all.filter { it < 36 }
                        if (g24.isNotEmpty()) {
                            Text("2.4 GHz", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                g24.forEach { ch ->
                                    FilterChip(selected = cur == ch, onClick = { c.act(tr("Canal $ch · reinicia el dongle", "Channel $ch · restart the dongle", "Kanal $ch · Dongle neu starten")) { c.client.set("wifiChannel", ch) } }, label = { Text("$ch") })
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---- Language ----------------------------------------------------------------------------
        if (has("lang") && s.langs.isNotEmpty()) {
            item { SectionTitle(tr("Idioma del dongle", "Dongle language", "Dongle-Sprache")) }
            item {
                SoftCard {
                    Column(Modifier.padding(16.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            s.langs.forEach { l ->
                                FilterChip(selected = set["lang"] == l.id, onClick = { c.act(tr("Idioma: ${l.name}", "Language: ${l.name}", "Sprache: ${l.name}")) { c.client.set("lang", l.id) } }, label = { Text(l.name) })
                            }
                        }
                    }
                }
            }
        }

        // ---- Anything else the firmware reports --------------------------------------------------
        val other = set.filterKeys { it !in KNOWN }
        if (other.isNotEmpty()) {
            item { SectionTitle(tr("Otros valores del firmware (solo lectura)", "Other firmware values (read-only)", "Weitere Firmware-Werte (nur lesen)")) }
            item {
                SoftCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        other.toSortedMap().forEach { (k, v) ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(k, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("$v", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Group(rows: List<@Composable () -> Unit>) {
    SoftCard {
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .4f))
            row()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceSetting(c: Ctl, key: String, title: String, sub: String, options: List<Pair<Int, String>>, current: Int?) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (v, label) ->
                FilterChip(selected = current == v, onClick = { c.act("$title: $label") { c.client.set(key, v) } }, label = { Text(label) })
            }
        }
    }
}

@Composable
private fun SliderSetting(c: Ctl, key: String, title: String, sub: String, min: Int, max: Int, step: Int, unit: String, zero: String?, current: Int) {
    var v by remember(current) { mutableStateOf(current.coerceIn(min, max).toFloat()) }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val shown = v.roundToInt()
            Text(if (shown == 0 && zero != null) zero else "$shown$unit", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = v,
            onValueChange = { v = (((it - min) / step).roundToInt() * step + min).toFloat().coerceIn(min.toFloat(), max.toFloat()) },
            valueRange = min.toFloat()..max.toFloat(),
            onValueChangeFinished = { val n = v.roundToInt(); c.act("$title: $n$unit") { c.client.set(key, n) } },
        )
    }
}

/** Status of this phone in the car and the Quick Settings button. */
@Composable
private fun ThisPhoneCard(c: Ctl) {
    val ctx = c.ctx
    val active = Presence.selfProjecting
    SoftCard {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("En el carro", "In the car", "Im Auto"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (active) tr("Este celular está activo", "This phone is active", "Dieses Handy ist aktiv") else tr("Este celular no está conectado al carro", "This phone is not connected to the car", "Dieses Handy ist nicht mit dem Auto verbunden"),
                    fontWeight = FontWeight.Bold, color = if (active) Active else MaterialTheme.colorScheme.onSurface)
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .4f))
            val added = Prefs.tileAdded(ctx)
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr("Botón del panel rápido", "Quick settings button", "Schnelleinstellungs-Button"), fontWeight = FontWeight.SemiBold)
                Text(tr("Un toque desde el panel de Android para pedir el carro (o ver que ya lo tienes).", "One tap from Android's quick settings to request the car (or see that you already have it).", "Ein Tipp in den Android-Schnelleinstellungen, um das Auto anzufordern (oder zu sehen, dass du es schon hast)."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(enabled = !added, onClick = {
                    val sb = ctx.getSystemService(android.app.StatusBarManager::class.java)
                    sb.requestAddTileService(android.content.ComponentName(ctx, SwitchTileService::class.java), "AA Switcher",
                        android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_swap), ctx.mainExecutor) { result ->
                        // 1 = already added, 2 = added
                        if (result == 1 || result == 2) Prefs.setTileAdded(ctx, true)
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.Icon(if (added) androidx.compose.material.icons.Icons.Filled.Check else androidx.compose.material.icons.Icons.Filled.Add, null)
                    androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                    Text(if (added) tr("Botón ya añadido al panel rápido", "Button already added to quick settings", "Button bereits in den Schnelleinstellungen") else tr("Añadir botón al panel rápido", "Add button to quick settings", "Button zu den Schnelleinstellungen hinzufügen"))
                }
            }
        }
    }
}
