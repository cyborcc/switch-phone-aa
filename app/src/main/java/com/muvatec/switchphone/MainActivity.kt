package com.muvatec.switchphone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Active = Color(0xFF2EB872)
val Available = Color(0xFF2B8CFF)
val Saved = Color(0xFF8A93A0)

private fun scheme(dark: Boolean): ColorScheme = if (dark) darkColorScheme(
    primary = Available, onPrimary = Color.White,
    background = Color(0xFF0E1116), onBackground = Color(0xFFEDEFF3),
    surface = Color(0xFF171B22), onSurface = Color(0xFFEDEFF3),
    surfaceVariant = Color(0xFF222832), onSurfaceVariant = Color(0xFF9AA3AF),
    outline = Color(0xFF3A4350), secondaryContainer = Color(0xFF22344D), onSecondaryContainer = Color(0xFFD7E6FF),
) else lightColorScheme(
    primary = Color(0xFF1F73E0), onPrimary = Color.White,
    background = Color(0xFFF2F4F8), onBackground = Color(0xFF14181F),
    surface = Color.White, onSurface = Color(0xFF14181F),
    surfaceVariant = Color(0xFFE8ECF2), onSurfaceVariant = Color(0xFF5B6574),
    outline = Color(0xFFCBD2DC), secondaryContainer = Color(0xFFDCE9FF), onSecondaryContainer = Color(0xFF0B2B5C),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        var ready = false
        splash.setKeepOnScreenCondition { !ready }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ ready = true }, 700)
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = scheme(isSystemInDarkTheme()), shapes = androidx.compose.material3.Shapes()) { DongleApp() }
        }
    }
}

private fun PhoneStatus.color() = when (this) {
    PhoneStatus.CONNECTED -> Active
    PhoneStatus.NEARBY -> Available
    PhoneStatus.SAVED -> Saved
}

private fun PhoneStatus.title() = when (this) {
    PhoneStatus.CONNECTED -> tr("ACTIVO", "ACTIVE", "AKTIV")
    PhoneStatus.NEARBY -> tr("DISPONIBLE", "AVAILABLE", "VERFÜGBAR")
    PhoneStatus.SAVED -> tr("GUARDADO", "SAVED", "GESPEICHERT")
}

private fun PhoneStatus.detail() = when (this) {
    PhoneStatus.CONNECTED -> tr("Conexión actual", "Current connection", "Aktuelle Verbindung")
    PhoneStatus.NEARBY -> tr("Visible por Bluetooth", "Visible via Bluetooth", "Per Bluetooth sichtbar")
    PhoneStatus.SAVED -> tr("No visible ahora", "Not visible now", "Gerade nicht sichtbar")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DongleApp() {
    val ctx = LocalContext.current
    val client = remember { DongleClient(ctx) }
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }

    var state by remember { mutableStateOf<DongleState?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var confirmForget by remember { mutableStateOf<Device?>(null) }
    var confirmRestart by remember { mutableStateOf(false) }
    var confirmSwitch by remember { mutableStateOf<Device?>(null) }
    var renaming by remember { mutableStateOf<Device?>(null) }
    var renameText by remember { mutableStateOf("") }
    var aggressive by remember { mutableStateOf(Prefs.aggressive(ctx)) }
    var advanced by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf<NameField?>(null) }
    var addOpen by remember { mutableStateOf(false) }
    var baseline by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun refresh() {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { client.infos() } }
                .onSuccess { state = it; error = null }
                .onFailure { error = it.message ?: it.toString() }
            loading = false
        }
    }

    fun act(msg: String, block: () -> Unit) {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { block() } }
                .onSuccess { snack.showSnackbar(msg) }
                .onFailure { snack.showSnackbar(tr("Error: ${it.message}", "Error: ${it.message}", "Fehler: ${it.message}")) }
            refresh()
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        PresenceService.start(ctx)
    }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    LaunchedEffect(Unit) {
        refresh()
        val perms = Presence.requiredPermissions().toMutableList()
        if (android.os.Build.VERSION.SDK_INT >= 33) perms += android.Manifest.permission.POST_NOTIFICATIONS
        if (Presence.hasPermissions(ctx)) PresenceService.start(ctx) else permLauncher.launch(perms.toTypedArray())
        while (true) { delay(6000); refresh() }
    }

    val ctl = Ctl(ctx, client, state, { msg, block -> act(msg, block) }, { refresh() },
        { msg -> scope.launch { snack.showSnackbar(msg) } }, { editName = it }, { confirmRestart = true })
    var tab by remember { mutableStateOf(Tab.HOME) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                Tab.HOME -> {
                    val s = state
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().statusBarsPadding(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
            item { ScreenTitle("Carlinkit Switch", tr("Elige qué celular usa Android Auto", "Choose which phone uses Android Auto", "Wähle, welches Handy Android Auto nutzt")) { refresh() } }

                @Suppress("UNUSED_EXPRESSION") tick
                if (SwitchProgress.active()) item { SwitchProgressCard() }
                if (!Presence.selfProjecting) item {
                    SoftCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            run {
                                val other = Presence.activeOthers().firstOrNull()?.let { Prefs.nameForHash(ctx, it) ?: tr("Otro celular", "Another phone", "Anderes Handy") }
                                val btOn = Presence.bluetoothOn(ctx)
                                val perms = Presence.hasPermissions(ctx)
                                if (!perms) {
                                    Text(tr("Faltan permisos de Bluetooth: sin ellos no puedo ver quién usa el carro ni pedirlo.", "Bluetooth permissions are missing: without them I can't see who is using the car or request it.", "Bluetooth-Berechtigungen fehlen: Ohne sie sehe ich nicht, wer das Auto nutzt, und kann es nicht anfordern."), color = Color(0xFFE5A100), fontWeight = FontWeight.SemiBold)
                                    OutlinedButton(onClick = {
                                        val req = Presence.requiredPermissions().toMutableList()
                                        if (android.os.Build.VERSION.SDK_INT >= 33) req += android.Manifest.permission.POST_NOTIFICATIONS
                                        permLauncher.launch(req.toTypedArray())
                                    }, modifier = Modifier.fillMaxWidth()) { Text(tr("Dar permisos", "Grant permissions", "Berechtigungen erteilen")) }
                                } else if (!btOn) {
                                    Text(tr("El Bluetooth está apagado: así no puedo ver quién usa el carro ni pedirlo.", "Bluetooth is off: I can't see who is using the car or request it.", "Bluetooth ist aus: So sehe ich nicht, wer das Auto nutzt, und kann es nicht anfordern."), color = Color(0xFFE5A100), fontWeight = FontWeight.SemiBold)
                                    OutlinedButton(onClick = {
                                        runCatching { ctx.startActivity(android.content.Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                                    }, modifier = Modifier.fillMaxWidth()) { Text(tr("Activar Bluetooth", "Turn on Bluetooth", "Bluetooth einschalten")) }
                                } else if (other == null && Presence.reqState.phase == Presence.ReqPhase.IDLE) {
                                    Text(
                                        if (Presence.heardCount() == 0) tr("Buscando por Bluetooth… no veo ningún otro celular con Carlinkit Switch. Si el carro está encendido, ábrela también en el otro celular.", "Searching via Bluetooth… I don't see any other phone with Carlinkit Switch. If the car is on, open the app on the other phone too.", "Suche per Bluetooth… ich sehe kein anderes Handy mit Carlinkit Switch. Wenn das Auto an ist, öffne die App auch auf dem anderen Handy.")
                                        else tr("Hay ${Presence.heardCount()} celular(es) cerca, pero ninguno está usando el carro ahora.", "${Presence.heardCount()} phone(s) nearby, but none is using the car right now.", "${Presence.heardCount()} Handy(s) in der Nähe, aber keines nutzt gerade das Auto."),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val rs = Presence.reqState
                                val who = Prefs.nameForHash(ctx, rs.targetHash) ?: other ?: tr("El otro celular", "The other phone", "Das andere Handy")
                                when (rs.phase) {
                                    Presence.ReqPhase.WAITING -> {
                                        Text(tr("Esperando respuesta de $who…", "Waiting for a reply from $who…", "Warte auf Antwort von $who…"), fontWeight = FontWeight.SemiBold)
                                        androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                                        Text(tr("Aparece en la pantalla del carro y en su celular.", "It shows on the car screen and on their phone.", "Erscheint auf dem Auto-Display und auf dem Handy."), style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        OutlinedButton(onClick = { Presence.clearRequest(ctx) }, Modifier.fillMaxWidth()) { Text(tr("Cancelar", "Cancel", "Abbrechen")) }
                                    }
                                    Presence.ReqPhase.ACCEPTED -> Text(tr("$who aceptó. Conectando este celular…", "$who accepted. Connecting this phone…", "$who hat angenommen. Dieses Handy verbindet sich…"), fontWeight = FontWeight.Bold, color = Active)
                                    else -> {
                                        if (rs.phase == Presence.ReqPhase.REJECTED)
                                            Text(tr("$who rechazó la solicitud", "$who declined the request", "$who hat die Anfrage abgelehnt"), fontWeight = FontWeight.Bold, color = Color(0xFFE5484D))
                                        else if (rs.phase == Presence.ReqPhase.TIMEOUT)
                                            Text(tr("$who no respondió", "$who did not respond", "$who hat nicht geantwortet"), fontWeight = FontWeight.Bold, color = Color(0xFFE5A100))
                                        else if (other != null)
                                            Text(tr("$other está usando el carro", "$other is using the car", "$other nutzt das Auto"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Button(enabled = other != null || rs.phase != Presence.ReqPhase.IDLE, onClick = { PresenceService.requestHere(ctx) }, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Filled.SwapHoriz, null); Spacer(Modifier.size(8.dp))
                                            Text(if (rs.phase == Presence.ReqPhase.IDLE) tr("Solicitar conexión", "Request connection", "Verbindung anfordern") else tr("Reintentar", "Retry", "Erneut versuchen"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }


            if (s == null) {
                item { OfflineCard(loading = loading, error = error) }
                // Not on the dongle's WiFi: still show who is using the car and who is around, using Bluetooth presence only.
                val known = Prefs.knownNames(ctx).sorted()
                if (known.isNotEmpty()) {
                    item { SectionTitle(tr("Celulares conocidos", "Known phones", "Bekannte Handys")) }
                    items(known, key = { it }) { n ->
                        val me = n.trim().equals(Presence.myName.trim(), ignoreCase = true)
                        val st = when {
                            Presence.isActive(n) -> PhoneStatus.CONNECTED
                            Presence.isNearby(n) || me -> PhoneStatus.NEARBY
                            else -> PhoneStatus.SAVED
                        }
                        val tickRead = tick
                        SimplePhoneRow(if (me) "$n (este celular)" else n, st)
                    }
                }
            } else {
                item { DongleCard(s) }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionTitle(tr("Celulares", "Phones", "Handys")) }
                        TextButton(onClick = { baseline = s.devices.map { it.id }.toSet(); addOpen = true }) {
                            Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.size(4.dp)); Text(tr("Agregar celular", "Add phone", "Handy hinzufügen"))
                        }
                    }
                }
                if (s.devices.isEmpty()) item { Hint(tr("El dongle no tiene celulares guardados todavía.", "The dongle has no saved phones yet.", "Der Dongle hat noch keine gespeicherten Handys.")) }
                items(s.devices.sortedBy { s.statusOf(it).ordinal }, key = { it.id }) { d ->
                    PhoneCard(
                        d = d, status = s.statusOf(d),
                        onSwitch = { confirmSwitch = d },
                        onRename = { renaming = d; renameText = d.alias.ifBlank { d.name } },
                        onForget = { confirmForget = d },
                    )
                }

                    }
                    }
                }
                Tab.SETTINGS -> SettingsTab(ctl, aggressive) { aggressive = it; Prefs.setAggressive(ctx, it) }
                Tab.MONITOR -> MonitorTab(ctl)
                Tab.TOOLS -> ToolsTab(ctl)
            }
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(16.dp))
        }
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            Tab.values().forEach { t ->
                NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = { Icon(t.icon, t.label) }, label = { Text(t.label, maxLines = 1) })
            }
        }
    }

    if (addOpen) {
        val btName = state?.btName?.ifBlank { null } ?: Prefs.lastBtName(ctx).ifBlank { tr("el nombre del dongle (AutoKit_xxx)", "the dongle name (AutoKit_xxx)", "den Dongle-Namen (AutoKit_xxx)") }
        val added = state?.devices?.filter { it.id !in baseline }.orEmpty()
        AlertDialog(
            onDismissRequest = { addOpen = false },
            title = { Text(if (added.isEmpty()) tr("Agregar un celular", "Add a phone", "Handy hinzufügen") else tr("¡Celular agregado!", "Phone added!", "Handy hinzugefügt!")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (added.isNotEmpty()) {
                        added.forEach { Text(tr("✓ ${it.label} ya está guardado en el dongle.", "✓ ${it.label} is now saved on the dongle.", "✓ ${it.label} ist jetzt im Dongle gespeichert."), fontWeight = FontWeight.Bold, color = Active) }
                        Text(tr("Ya puedes cambiar a él desde la lista o desde la pantalla del carro.", "You can now switch to it from the list or from the car screen.", "Du kannst jetzt über die Liste oder das Auto-Display dorthin wechseln."))
                    } else {
                        Text(tr("El dongle solo conecta a un celular a la vez, así que primero hay que dejarlo libre.", "The dongle connects to only one phone at a time, so it has to be freed first.", "Der Dongle verbindet sich nur mit einem Handy gleichzeitig, deshalb muss er zuerst freigegeben werden."))
                        Text(tr("1. En el celular que ya está conectado, pulsa «Liberar dongle».", "1. On the phone that is already connected, tap “Release dongle”.", "1. Tippe auf dem bereits verbundenen Handy auf „Dongle freigeben“."), style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { act(tr("Dongle liberado · reiniciando", "Dongle released · restarting", "Dongle freigegeben · startet neu")) { client.restart() } }, Modifier.fillMaxWidth()) { Text(tr("Liberar dongle (reinicia)", "Release dongle (restarts)", "Dongle freigeben (Neustart)")) }
                        Text(tr("2. En el celular nuevo: instala Carlinkit Switch y empareja el Bluetooth con \"$btName\".", "2. On the new phone: install Carlinkit Switch and pair Bluetooth with \"$btName\".", "2. Auf dem neuen Handy: Carlinkit Switch installieren und Bluetooth mit \"$btName\" koppeln."), style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = {
                            ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }, Modifier.fillMaxWidth()) { Text(tr("Abrir Bluetooth (en el celular nuevo)", "Open Bluetooth (on the new phone)", "Bluetooth öffnen (auf dem neuen Handy)")) }
                        Text(tr("3. En el celular nuevo abre Android Auto y elige conectar un carro nuevo. Se conectará por WiFi al dongle.", "3. On the new phone open Android Auto and choose to connect a new car. It will connect to the dongle via WiFi.", "3. Öffne auf dem neuen Handy Android Auto und wähle, ein neues Auto zu verbinden. Es verbindet sich per WLAN mit dem Dongle."), style = MaterialTheme.typography.bodyMedium)
                        Text(tr("Esta pantalla detecta cuando el celular nuevo aparece en el dongle (se actualiza sola).", "This screen detects when the new phone shows up on the dongle (it updates itself).", "Dieser Bildschirm erkennt, wann das neue Handy im Dongle erscheint (aktualisiert sich selbst)."), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addOpen = false }) { Text(if (added.isEmpty()) tr("Cerrar", "Close", "Schließen") else tr("Listo", "Done", "Fertig")) } },
        )
    }
    editName?.let { f ->
        var text by remember(f) { mutableStateOf(f.current) }
        val valid = NAME_RULE.matches(text) && text != f.current
        AlertDialog(
            onDismissRequest = { editName = null },
            title = { Text(f.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = text, onValueChange = { text = it }, singleLine = true,
                        isError = text.isNotEmpty() && !NAME_RULE.matches(text),
                        supportingText = { Text(tr("Letras, números, _ y - · hasta 31 caracteres · sin espacios", "Letters, numbers, _ and - · up to 31 characters · no spaces", "Buchstaben, Zahlen, _ und - · bis 31 Zeichen · keine Leerzeichen")) },
                    )
                    Text(tr("Reinicia el dongle para aplicarlo. Si cambias el Bluetooth o el WiFi, los celulares pueden pedir volver a emparejar.", "Restart the dongle to apply. If you change Bluetooth or WiFi, phones may ask to pair again.", "Dongle neu starten zum Übernehmen. Wenn du Bluetooth oder WLAN änderst, müssen Handys eventuell neu koppeln."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(enabled = valid, onClick = { val v = text; editName = null; act(tr("${f.title}: $v · reinicia el dongle", "${f.title}: $v · restart the dongle", "${f.title}: $v · Dongle neu starten")) { client.set(f.item, v) } }) { Text(tr("Guardar", "Save", "Speichern")) } },
            dismissButton = { TextButton(onClick = { editName = null }) { Text(tr("Cancelar", "Cancel", "Abbrechen")) } },
        )
    }
    renaming?.let { d ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("Nombre del celular", "Phone name", "Handyname")) },
            text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { Prefs.setAlias(ctx, d.id, renameText); renaming = null; refresh() }) { Text(tr("Guardar", "Save", "Speichern")) } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(tr("Cancelar", "Cancel", "Abbrechen")) } },
        )
    }
    confirmSwitch?.let { d ->
        val cur = state?.devices?.firstOrNull { state?.isConnected(it) == true }
        AlertDialog(
            onDismissRequest = { confirmSwitch = null },
            title = { Text(tr("Cambiar a ${d.label}", "Switch to ${d.label}", "Zu ${d.label} wechseln")) },
            text = { Text(if (cur != null) tr("Se desconecta ${cur.label} y Android Auto pasa a ${d.label}. Tarda unos 30 segundos.", "${cur.label} is disconnected and Android Auto switches to ${d.label}. Takes about 30 seconds.", "${cur.label} wird getrennt und Android Auto wechselt zu ${d.label}. Dauert etwa 30 Sekunden.") else "Android Auto pasa a ${d.label}.") },
            confirmButton = { TextButton(onClick = { confirmSwitch = null; act(tr("Cambiando a ${d.label}…", "Switching to ${d.label}…", "Wechsle zu ${d.label}…")) { client.switchTo(d, cur, aggressive) } }) { Text(tr("Cambiar", "Switch", "Wechseln")) } },
            dismissButton = { TextButton(onClick = { confirmSwitch = null }) { Text(tr("Cancelar", "Cancel", "Abbrechen")) } },
        )
    }
    confirmForget?.let { d ->
        AlertDialog(
            onDismissRequest = { confirmForget = null },
            title = { Text(tr("Olvidar ${d.label}", "Forget ${d.label}", "${d.label} vergessen")) },
            text = { Text(tr("El dongle borra este celular. Habrá que volver a emparejarlo.", "The dongle deletes this phone. It will have to be paired again.", "Der Dongle löscht dieses Handy. Es muss erneut gekoppelt werden.")) },
            confirmButton = { TextButton(onClick = { confirmForget = null; act(tr("${d.label} olvidado", "${d.label} forgotten", "${d.label} vergessen")) { client.forget(d.id) } }) { Text(tr("Olvidar", "Forget", "Vergessen"), color = Color(0xFFE5484D)) } },
            dismissButton = { TextButton(onClick = { confirmForget = null }) { Text(tr("Cancelar", "Cancel", "Abbrechen")) } },
        )
    }
    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text(tr("Reiniciar dongle", "Restart dongle", "Dongle neu starten")) },
            text = { Text(tr("Se corta Android Auto unos segundos y vuelve a buscar un celular.", "Android Auto drops for a few seconds and looks for a phone again.", "Android Auto bricht kurz ab und sucht erneut ein Handy.")) },
            confirmButton = { TextButton(onClick = { confirmRestart = false; act(tr("Reiniciando…", "Restarting…", "Starte neu…")) { client.restart() } }) { Text(tr("Reiniciar", "Restart", "Neu starten")) } },
            dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text(tr("Cancelar", "Cancel", "Abbrechen")) } },
        )
    }
}

@Composable
private fun DongleCard(s: DongleState) {
    val brush = Brush.linearGradient(listOf(Color(0xFF1F6FEB), Color(0xFF14A3C7)))
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(brush).padding(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF8CFFB9)))
                Spacer(Modifier.size(8.dp))
                Text(tr("Dongle conectado", "Dongle connected", "Dongle verbunden"), color = Color.White.copy(alpha = .9f), style = MaterialTheme.typography.labelLarge)
            }
            // Title: the name the owner gave the dongle; then the car it reports; then what the hardware is.
            Text(s.boxName.ifBlank { tr("Mi dongle", "My dongle", "Mein Dongle") }, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            val car = listOf(s.carInfo.brand, s.carInfo.model, s.carInfo.year.takeIf { it > 0 }?.toString()).filterNotNull().filter { it.isNotBlank() }.joinToString(" ")
            Text(if (car.isBlank()) tr("Carro sin configurar (Herramientas → Datos del carro)", "Car not set up (Tools → Car data)", "Auto nicht eingerichtet (Werkzeuge → Fahrzeugdaten)") else car,
                color = Color.White.copy(alpha = .95f), style = MaterialTheme.typography.titleSmall)
            Text("Carlinkit 5.0 · ${s.product.removeSuffix("_AUTOKIT")}", color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Meta(Icons.Filled.Bluetooth, s.btName)
                Meta(Icons.Filled.Wifi, s.wifiName)
            }
            Text("Firmware ${s.version}", color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Meta(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(6.dp))
        Text(text, color = Color.White.copy(alpha = .9f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun OfflineCard(loading: Boolean, error: String?) {
    SoftCard {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.WifiOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(10.dp))
                Text(if (loading) tr("Buscando el dongle…", "Looking for the dongle…", "Suche den Dongle…") else tr("Sin conexión con el dongle", "No connection to the dongle", "Keine Verbindung zum Dongle"), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            if (!loading) {
                Text(tr("Conecta este celular al WiFi del dongle (AutoKit_xx) para ver y cambiar los ajustes. En el carro funciona sin hacer nada.", "Connect this phone to the dongle's WiFi (AutoKit_xx) to view and change settings. In the car it works without doing anything.", "Verbinde dieses Handy mit dem WLAN des Dongles (AutoKit_xx), um Einstellungen zu sehen und zu ändern. Im Auto funktioniert es von selbst."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!error.isNullOrBlank()) Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PhoneCard(d: Device, status: PhoneStatus, onSwitch: () -> Unit, onRename: () -> Unit, onForget: () -> Unit) {
    val accent = status.color()
    var menu by remember { mutableStateOf(false) }
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (status == PhoneStatus.CONNECTED) 3.dp else 1.dp),
        border = if (status == PhoneStatus.CONNECTED) BorderStroke(2.dp, accent) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(accent.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Smartphone, null, tint = accent, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(d.label, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = .16f)) {
                        Text(status.title(), color = accent, fontWeight = FontWeight.Bold, fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                    }
                    Spacer(Modifier.size(8.dp))
                    Text(status.detail(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (status != PhoneStatus.CONNECTED) {
                FilledTonalButton(onClick = onSwitch, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)) {
                    Icon(Icons.Filled.SwapHoriz, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(tr("Cambiar", "Switch", "Wechseln"))
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("Más", "More", "Mehr"), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(tr("Renombrar", "Rename", "Umbenennen")) }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menu = false; onRename() })
                    DropdownMenuItem(text = { Text(tr("Olvidar", "Forget", "Vergessen"), color = Color(0xFFE5484D)) }, leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Color(0xFFE5484D)) }, onClick = { menu = false; onForget() })
                }
            }
        }
    }
}

@Composable
fun SoftCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) { Column { content() } }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
}

@Composable
fun Hint(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
fun SettingRow(title: String, subtitle: String, checked: Boolean, padded: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(if (padded) PaddingValues16 else androidx.compose.foundation.layout.PaddingValues(0.dp)),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private val PaddingValues16 = androidx.compose.foundation.layout.PaddingValues(16.dp)

val NAME_RULE = Regex("^[0-9a-zA-Z_-]{1,31}$")

@Composable
fun NameRow(icon: ImageVector, label: String, value: String, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value.ifBlank { "—" }, fontWeight = FontWeight.SemiBold)
        }
        Icon(Icons.Filled.Edit, tr("Editar", "Edit", "Bearbeiten"), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SimplePhoneRow(name: String, status: PhoneStatus) {
    val accent = status.color()
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (status == PhoneStatus.CONNECTED) BorderStroke(2.dp, accent) else null, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(accent.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Smartphone, null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(status.detail(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = .16f)) {
                Text(status.title(), color = accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
            }
        }
    }
}

@Composable
private fun SwitchProgressCard() {
    SoftCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (SwitchProgress.incoming) tr("Conectando este celular al carro", "Connecting this phone to the car", "Dieses Handy wird mit dem Auto verbunden") else tr("Cediendo el carro a ${SwitchProgress.target}", "Handing the car over to ${SwitchProgress.target}", "Auto wird an ${SwitchProgress.target} abgegeben"),
                fontWeight = FontWeight.Bold, fontSize = 17.sp)
            androidx.compose.material3.LinearProgressIndicator(progress = { SwitchProgress.fraction() }, modifier = Modifier.fillMaxWidth())
            Text(
                if (SwitchProgress.late()) tr("Tarda más de lo normal: revisa que el Bluetooth esté encendido y Android Auto en automático.", "Taking longer than usual: check that Bluetooth is on and Android Auto is set to automatic.", "Dauert länger als üblich: Prüfe, ob Bluetooth an ist und Android Auto auf automatisch steht.")
                else "${SwitchProgress.phase()}  ·  ~${SwitchProgress.remainingSec()} s",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(tr("El dongle se reinicia para soltar al celular actual; tarda unos 30 segundos.", "The dongle restarts to release the current phone; takes about 30 seconds.", "Der Dongle startet neu, um das aktuelle Handy freizugeben; dauert etwa 30 Sekunden."), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
