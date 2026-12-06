package com.muvatec.switchphone

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private val RED = Color(0xFFE5484D)

@Composable
fun ToolsTab(c: Ctl) {
    val s = c.state
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle(tr("Herramientas", "Tools", "Werkzeuge"), tr("Logo, datos del carro, logs y mantenimiento", "Logo, car data, logs and maintenance", "Logo, Fahrzeugdaten, Logs und Wartung"), c.refresh) }
        if (s == null) {
            item { OfflineCard(loading = false, error = tr("Conecta el celular al WiFi del dongle (AutoKit_xx).", "Connect the phone to the dongle's WiFi (AutoKit_xx).", "Verbinde das Handy mit dem WLAN des Dongles (AutoKit_xx).")) }
            return@LazyColumn
        }

        item { SectionTitle(tr("Logo del carro", "Car logo", "Auto-Logo")) }
        item { LogoCard(c) }

        item { SectionTitle(tr("Datos del carro", "Car data", "Fahrzeugdaten")) }
        item { CarInfoCard(c, s.carInfo) }

        item { SectionTitle(tr("Registro de depuración", "Debug log", "Debug-Log")) }
        item {
            SoftCard {
                var dbg by remember { mutableStateOf(DebugLog.enabled(c.ctx)) }
                SettingRow(tr("Registrar eventos de esta app", "Record events of this app", "Ereignisse dieser App aufzeichnen"), tr("Guarda lo que hace la app (BLE, solicitudes de cambio, arranque). Actívalo antes de probar y compártelo después.", "Records what the app does (BLE, switch requests, autostart). Switch it on before testing and share it afterwards.", "Zeichnet auf, was die App tut (BLE, Wechselanfragen, Autostart). Vor dem Test einschalten und danach teilen."), dbg) { dbg = it; DebugLog.setEnabled(c.ctx, it) }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.Button(onClick = { DebugLog.share(c.ctx) }) { Text(tr("Compartir registro", "Share log", "Log teilen")) }
                    androidx.compose.material3.OutlinedButton(onClick = { DebugLog.clear(c.ctx) }) { Text(tr("Borrar registro", "Clear log", "Log löschen")) }
                }
            }
        }

        item { SectionTitle(tr("Logs para soporte", "Logs for support", "Logs für den Support")) }
        item {
            SoftCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Descarga el registro del dongle y compártelo (correo, WhatsApp, GitHub).", "Download the dongle log and share it (email, WhatsApp, GitHub).", "Lade das Dongle-Log herunter und teile es (E-Mail, WhatsApp, GitHub)."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LogButton(c, scope, tr("Log del dongle", "Dongle log", "Dongle-Log"), "logFile")
                    LogButton(c, scope, tr("Log de la aplicación del dongle", "Dongle app log", "Log der Dongle-App"), "appLogFile")
                    LogButton(c, scope, tr("Log del SDK", "SDK log", "SDK-Log"), "sdkLogFile")
                }
            }
        }

        item { SectionTitle(tr("Registro del carro", "Car log", "Auto-Log")) }
        item {
            SoftCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Guarda lo que hace Android Auto con esta app (si el carro la enlazó, tamaño de pantalla, toques). Úsalo después de conectar al carro si AA Switcher no aparece.", "Saves what Android Auto does with this app (whether the car bound it, screen size, taps). Use it after connecting to the car if AA Switcher doesn't show up.", "Speichert, was Android Auto mit dieser App macht (ob das Auto sie eingebunden hat, Bildschirmgröße, Eingaben). Nutze es nach dem Verbinden mit dem Auto, falls AA Switcher nicht erscheint."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        val txt = CarLog.read(c.ctx).ifBlank { "Sin eventos: Android Auto todavía no ha usado esta app." }
                        val f = File(File(c.ctx.cacheDir, "logs").apply { mkdirs() }, "switchphone_carro_${System.currentTimeMillis()}.log").also { it.writeText(txt) }
                        val uri = FileProvider.getUriForFile(c.ctx, "${c.ctx.packageName}.files", f)
                        c.ctx.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            tr("Registro del carro", "Car log", "Auto-Log")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }, Modifier.fillMaxWidth()) { Text(tr("Compartir registro del carro", "Share car log", "Auto-Log teilen")) }
                    TextButton(onClick = { CarLog.clear(c.ctx); c.toast(tr("Registro borrado", "Log cleared", "Log gelöscht")) }) { Text(tr("Borrar registro", "Clear log", "Log löschen")) }
                    Text(tr("Con el celular conectado a Android Auto, simula que otro celular pide el carro para ver el aviso con Aceptar / Rechazar sobre el mapa y la música. No cambia nada en el dongle.", "With the phone connected to Android Auto, simulates another phone requesting the car so you can see the Accept / Decline prompt over the map and music. Changes nothing on the dongle.", "Simuliert bei mit Android Auto verbundenem Handy, dass ein anderes Handy das Auto anfordert, damit du die Abfrage Annehmen / Ablehnen über Karte und Musik siehst. Am Dongle ändert sich nichts."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { PresenceService.testRequest(c.ctx); c.toast(tr("Aviso de prueba enviado", "Test prompt sent", "Testabfrage gesendet")) }, Modifier.fillMaxWidth()) { Text(tr("Probar aviso de solicitud en el carro", "Test the request prompt in the car", "Anfrage-Abfrage im Auto testen")) }
                }
            }
        }

        item { SectionTitle(tr("Firmware", "Firmware", "Firmware")) }
        item {
            SoftCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.product, fontWeight = FontWeight.Bold)
                    Text(tr("Versión ${s.version}", "Version ${s.version}", "Version ${s.version}"), style = MaterialTheme.typography.bodyMedium)
                    if (s.hardware.isNotBlank()) Text("Hardware ${s.hardware}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    s.modules.forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(v, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        tr("Actualizar el firmware no está en esta app: una imagen incorrecta puede dejar el dongle inservible. Hazlo con la app oficial del dongle.", "Firmware updates are not part of this app: a wrong image can brick the dongle. Use the dongle's official app.", "Firmware-Updates sind nicht Teil dieser App: Ein falsches Image kann den Dongle unbrauchbar machen. Nutze dafür die offizielle Dongle-App."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        item { SectionTitle(tr("Zona de peligro", "Danger zone", "Gefahrenbereich")) }
        item {
            SoftCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Reiniciar el dongle suelta al celular actual; restaurar borra los ajustes.", "Restarting the dongle releases the current phone; restoring erases the settings.", "Ein Neustart gibt das aktuelle Handy frei; Wiederherstellen löscht die Einstellungen."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { c.requestRestart() }, Modifier.fillMaxWidth()) { Text(tr("Reiniciar dongle", "Restart dongle", "Dongle neu starten")) }
                    OutlinedButton(onClick = { confirmReset = "resetApp" }, Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RED)) { Text(tr("Restablecer la app del dongle", "Reset the dongle app", "Dongle-App zurücksetzen")) }
                    OutlinedButton(onClick = { confirmReset = "reset" }, Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RED)) { Text(tr("Restaurar ajustes de fábrica", "Restore factory settings", "Werkseinstellungen wiederherstellen")) }
                }
            }
        }
    }

    confirmReset?.let { kind ->
        var typed by remember(kind) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { confirmReset = null },
            title = { Text(if (kind == "reset") tr("Restaurar de fábrica", "Factory reset", "Werkseinstellungen") else tr("Restablecer la app", "Reset the app", "App zurücksetzen")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Se pierden los ajustes y los celulares guardados en el dongle; habrá que volver a emparejar. Escribe RESTAURAR para confirmar.", "Settings and the phones saved on the dongle are lost; you will have to pair again. Type RESTORE to confirm.", "Einstellungen und im Dongle gespeicherte Handys gehen verloren; du musst neu koppeln. Tippe WIEDERHERSTELLEN zur Bestätigung."))
                    OutlinedTextField(value = typed, onValueChange = { typed = it }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = typed.trim().uppercase() in listOf("RESTAURAR", "RESTORE", "WIEDERHERSTELLEN"), onClick = {
                    confirmReset = null
                    c.act(tr("Dongle restaurado", "Dongle restored", "Dongle wiederhergestellt")) { if (kind == "reset") c.client.factoryReset() else c.client.resetApp() }
                }) { Text(tr("Restaurar", "Restore", "Wiederherstellen"), color = RED) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = null }) { Text(tr("Cancelar", "Cancel", "Abbrechen")) } },
        )
    }
}

@Composable
private fun LogoCard(c: Ctl) {
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var png by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val bmp = c.ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) }!!
            val side = minOf(bmp.width, bmp.height)
            val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            // The dongle's own UI sends 180x180 PNG files of at most 100 KB.
            var px = 180
            var bytes: ByteArray
            do {
                val scaled = Bitmap.createScaledBitmap(square, px, px, true)
                bytes = ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
                preview = scaled
                px -= 20
            } while (bytes.size > 100 * 1024 && px >= 80)
            if (bytes.size > 100 * 1024) error(tr("La imagen pesa más de 100 KB incluso reducida", "The image is larger than 100 KB even after shrinking", "Das Bild ist selbst verkleinert größer als 100 KB"))
            png = bytes
            error = null
        }.onFailure { preview = null; png = null; error = it.message ?: tr("No pude leer la imagen", "Could not read the image", "Bild konnte nicht gelesen werden") }
    }
    SoftCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Imagen que el dongle muestra al conectar. Cuadrada, se ajusta a 180×180 PNG (máx. 100 KB). Reinicia el dongle para verla.", "Image the dongle shows when connecting. Square, scaled to 180×180 PNG (max. 100 KB). Restart the dongle to see it.", "Bild, das der Dongle beim Verbinden zeigt. Quadratisch, skaliert auf 180×180 PNG (max. 100 KB). Dongle neu starten, um es zu sehen."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            preview?.let {
                Image(it.asImageBitmap(), tr("Vista previa", "Preview", "Vorschau"), Modifier.size(96.dp).clip(RoundedCornerShape(16.dp)))
            }
            if (error != null) Text(error!!, color = RED, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pick.launch("image/*") }) { Text(tr("Elegir imagen", "Choose image", "Bild wählen")) }
                Button(enabled = png != null, onClick = {
                    val data = png ?: return@Button
                    c.act(tr("Logo subido · reinicia el dongle", "Logo uploaded · restart the dongle", "Logo hochgeladen · Dongle neu starten")) { c.client.uploadLogo(data) }
                }) { Text(tr("Subir", "Upload", "Hochladen")) }
            }
            TextButton(onClick = { c.act(tr("Logo restaurado", "Logo restored", "Logo zurückgesetzt")) { c.client.resetLogo() } }) { Text(tr("Volver al logo original", "Back to the original logo", "Zurück zum Original-Logo")) }
        }
    }
}

@Composable
private fun CarInfoCard(c: Ctl, info: CarInfoData) {
    var brand by remember(info) { mutableStateOf(info.brand) }
    var model by remember(info) { mutableStateOf(info.model) }
    var year by remember(info) { mutableStateOf(if (info.year > 0) info.year.toString() else "") }
    val ok = brand.isNotBlank() && model.isNotBlank() && year.toIntOrNull()?.let { it in 1980..2100 } == true &&
        brand.toByteArray().size <= 31 && model.toByteArray().size <= 31
    SoftCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Marca, modelo y año que el dongle informa. Hasta 31 caracteres.", "Brand, model and year the dongle reports. Up to 31 characters.", "Marke, Modell und Baujahr, die der Dongle meldet. Bis 31 Zeichen."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(brand, { brand = it }, label = { Text(tr("Marca", "Brand", "Marke")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(model, { model = it }, label = { Text(tr("Modelo", "Model", "Modell")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, label = { Text(tr("Año", "Year", "Baujahr")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(enabled = ok, onClick = { c.act(tr("Datos del carro guardados", "Car data saved", "Fahrzeugdaten gespeichert")) { c.client.setCarInfo(brand.trim(), model.trim(), year.toInt()) } }) { Text(tr("Guardar", "Save", "Speichern")) }
        }
    }
}

@Composable
private fun LogButton(c: Ctl, scope: kotlinx.coroutines.CoroutineScope, label: String, kind: String) {
    OutlinedButton(onClick = {
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val text = c.client.readLog(kind)
                    val dir = File(c.ctx.cacheDir, "logs").apply { mkdirs() }
                    File(dir, "dongle_${kind}_${System.currentTimeMillis()}.log").also { it.writeText(text) }
                }
            }.onSuccess { f ->
                val uri = FileProvider.getUriForFile(c.ctx, "${c.ctx.packageName}.files", f)
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                c.ctx.startActivity(Intent.createChooser(send, label).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { c.toast(tr("Error: ${it.message}", "Error: ${it.message}", "Fehler: ${it.message}")) }
        }
    }, Modifier.fillMaxWidth()) { Text(label) }
}
