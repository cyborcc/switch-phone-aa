package com.muvatec.switchphone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.car.app.CarAppService
import androidx.car.app.connection.CarConnection
import androidx.car.app.notification.CarAppExtender
import androidx.car.app.CarContext
import androidx.core.app.NotificationCompat

/**
 * Foreground service that keeps the BLE beacon alive and owns the notifications:
 *  - this phone is projecting  -> permanent notification with "Desconectar" / "Abrir app"
 *  - another phone projecting  -> heads-up offer "Cambiar a este celular"
 *  - another phone asks for the dongle -> this (active) phone performs the switch
 */
class PresenceService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var lastActive: Boolean? = null
    /** Priority only applies when the trip starts: once this phone handed the car over (manual switch), it does not take it back until the car has been quiet for a while. */
    private var yielded = false
    private var idleSince = 0L
    private var offeredFor: String? = null
    private var dismissedFor: String? = null
    private var lastMonitorAt = 0L
    private var lastHotAlertAt = 0L
    private var lastMemCheckAt = 0L
    private var lastMemAlertAt = 0L

    private val btReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.getIntExtra(android.bluetooth.BluetoothAdapter.EXTRA_STATE, -1)) {
                android.bluetooth.BluetoothAdapter.STATE_ON -> { CarLog.log(c, "bluetooth on: starting presence"); Presence.start(c) }
                android.bluetooth.BluetoothAdapter.STATE_TURNING_OFF -> { CarLog.log(c, "bluetooth off: stopping presence"); Presence.stop(c) }
            }
        }
    }

    private val tick = object : Runnable {
        override fun run() { evaluate(); main.postDelayed(this, if (SwitchProgress.active()) 1000 else 3000) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_IDLE, tr("AA Switcher en espera", "AA Switcher standby", "AA Switcher Bereitschaft"), NotificationManager.IMPORTANCE_MIN))
        nm.createNotificationChannel(NotificationChannel(CH_ACTIVE, tr("Conectado al carro", "Connected to the car", "Mit dem Auto verbunden"), NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CH_OFFER, tr("Cambiar de celular", "Switch phone", "Handy wechseln"), NotificationManager.IMPORTANCE_HIGH))
        val n = foregroundNotification(Presence.selfProjecting)
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID_FG, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        else startForeground(ID_FG, n)
        Presence.start(this)
        registerReceiver(btReceiver, android.content.IntentFilter(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED))
        Presence.onRequest = { h -> handleRequest(h) }
        Presence.onResult = { st -> showResult(st) }
        CarConnection(this).type.observeForever { t ->
            CarLog.log(this, "car connection type=${when (t) { CarConnection.CONNECTION_TYPE_PROJECTION -> "PROJECTION"; CarConnection.CONNECTION_TYPE_NATIVE -> "NATIVE"; else -> "NOT_CONNECTED" }}")
            Presence.setProjecting(this, t == CarConnection.CONNECTION_TYPE_PROJECTION)
            evaluate()
        }
        main.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Presence.start(this)
        when (intent?.action) {
            ACTION_DISCONNECT -> disconnectNow()
            ACTION_REQUEST -> {
                Presence.requestSwitch(this)
                notifyOffer(tr("Pidiendo el control…", "Requesting control…", "Fordere Steuerung an…"), tr("Esperando que el otro celular lo ceda (unos 30 s).", "Waiting for the other phone to hand it over (about 30 s).", "Warte, bis das andere Handy abgibt (etwa 30 s)."), withActions = false)
            }
            ACTION_TEST_REQUEST -> handleRequest("00000000")
            ACTION_ACCEPT -> acceptRequest()
            ACTION_REJECT -> rejectRequest()
            ACTION_CLEAR -> { Presence.clearRequest(this); getSystemService(NotificationManager::class.java).cancel(ID_OFFER) }
            ACTION_DISMISS -> {
                dismissedFor = offeredFor
                getSystemService(NotificationManager::class.java).cancel(ID_OFFER)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        main.removeCallbacks(tick)
        runCatching { unregisterReceiver(btReceiver) }
        Presence.onRequest = null
        Presence.onResult = null
        Presence.stop(this)
        super.onDestroy()
    }

    // ---- state ------------------------------------------------------------------------------

    private fun evaluate() {
        updateSwitchProgress()
        if (!Presence.isRunning && Presence.bluetoothOn(this) && Presence.hasPermissions(this)) Presence.start(this)
        val nm = getSystemService(NotificationManager::class.java)
        val active = Presence.selfProjecting
        if (active != lastActive) {
            if (!active && lastActive == true) yielded = true
            Log.d("SwitchPhone", "projecting changed: active=$active yielded=$yielded")
            lastActive = active
            nm.notify(ID_FG, foregroundNotification(active))
            if (active) { nm.cancel(ID_OFFER); offeredFor = null; if (Presence.reqState.phase != Presence.ReqPhase.IDLE) Presence.clearRequest(this) }
            SwitchTileService.refresh(this)
        }
        if (active) { checkDongleTemperature(); checkPhoneMemory() }
        if (!active) {
            val other = Presence.activeOthers().firstOrNull()
            if (other == null) {
                if (idleSince == 0L) idleSince = System.currentTimeMillis()
                else if (System.currentTimeMillis() - idleSince > 120_000) yielded = false
            } else idleSince = 0L
            if (other == null) {
                if (offeredFor != null) nm.cancel(ID_OFFER)
                offeredFor = null; dismissedFor = null
            } else if (offeredFor != other && dismissedFor != other) {
                offeredFor = other
                Log.d("SwitchPhone", "other phone holds the car: $other preferredSelf=${Prefs.isPreferredHash(this, Presence.selfHash)} yielded=$yielded")
                if (!yielded && Prefs.isPreferredHash(this, Presence.selfHash) && Presence.reqState.phase == Presence.ReqPhase.IDLE) {
                    // This phone is the preferred one and another phone holds the car: ask for it without waiting for a tap.
                    Presence.requestSwitch(this)
                    notifyOffer(tr("Pidiendo el control…", "Requesting control…", "Fordere Steuerung an…"), tr("Este celular tiene prioridad: esperando que el otro lo ceda (unos 30 s).", "This phone has priority: waiting for the other phone to hand it over (about 30 s).", "Dieses Handy hat Vorrang: Warte, bis das andere Handy abgibt (etwa 30 s)."), withActions = false)
                    return
                }
                val name = Prefs.nameForHash(this, other) ?: tr("Otro celular", "Another phone", "Anderes Handy")
                notifyOffer(tr("$name está usando el carro", "$name is using the car", "$name nutzt das Auto"), tr("¿Quieres que Android Auto pase a este celular?", "Do you want Android Auto to switch to this phone?", "Soll Android Auto zu diesem Handy wechseln?"), withActions = true)
            }
        }
    }

    /** Requester side: show how the request ended. */
    private fun showResult(st: Presence.ReqState) {
        val nm = getSystemService(NotificationManager::class.java)
        val who = Prefs.nameForHash(this, st.targetHash) ?: tr("El otro celular", "The other phone", "Das andere Handy")
        when (st.phase) {
            Presence.ReqPhase.REJECTED -> resultNotification(tr("$who rechazó la solicitud", "$who declined the request", "$who hat die Anfrage abgelehnt"), tr("Puedes volver a intentarlo.", "You can try again.", "Du kannst es erneut versuchen."), retry = true)
            Presence.ReqPhase.TIMEOUT -> resultNotification(tr("$who no respondió", "$who did not respond", "$who hat nicht geantwortet"), tr("Revisa que el carro esté encendido y vuelve a intentarlo.", "Make sure the car is on and try again.", "Prüfe, ob das Auto an ist, und versuche es erneut."), retry = true)
            Presence.ReqPhase.ACCEPTED -> resultNotification(tr("$who aceptó", "$who accepted", "$who hat angenommen"), tr("El dongle se reinicia; Android Auto pasa a este celular en unos 30 s.", "The dongle is restarting; Android Auto switches to this phone in about 30 s.", "Der Dongle startet neu; Android Auto wechselt in etwa 30 s zu diesem Handy."), retry = false)
            Presence.ReqPhase.IDLE -> if (offeredFor == null) nm.cancel(ID_OFFER)
            Presence.ReqPhase.WAITING -> {}
        }
    }

    private fun resultNotification(title: String, text: String, retry: Boolean) {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(this, CH_OFFER).setSmallIcon(R.drawable.ic_swap)
            .setContentTitle(title).setContentText(text).setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true)
        if (retry) {
            b.addAction(0, tr("Reintentar", "Retry", "Erneut versuchen"), servicePending(ACTION_REQUEST, 12))
            b.addAction(0, tr("Cerrar", "Close", "Schließen"), servicePending(ACTION_CLEAR, 17))
        } else b.setTimeoutAfter(30_000)
        getSystemService(NotificationManager::class.java).notify(ID_OFFER, b.build())
    }

    /** While projecting (so the dongle's WiFi is reachable) warn if the dongle overheats. */
    private fun checkDongleTemperature() {
        val now = System.currentTimeMillis()
        if (now - lastMonitorAt < 30_000) return
        lastMonitorAt = now
        Thread {
            runCatching { DongleClient(this).boxMonitor() }.onSuccess { m ->
                if (m.temp >= HOT_C && now - lastHotAlertAt > 10 * 60_000L) {
                    lastHotAlertAt = now
                    main.post { resultNotification(tr("El dongle está muy caliente", "The dongle is very hot", "Der Dongle ist sehr heiß"), tr("%.0f °C. Evita el sol directo o ponlo donde le dé el aire.", "%.0f °C. Avoid direct sun or put it where it gets some air.", "%.0f °C. Direkte Sonne vermeiden oder an einen belüfteten Ort legen.").format(m.temp), retry = false) }
                }
            }
        }.start()
    }

    private var progressShown = false

    /** Ongoing notification with a countdown while the dongle reboots to hand the car over. */
    private fun updateSwitchProgress() {
        val nm = getSystemService(NotificationManager::class.java)
        if (SwitchProgress.incoming && Presence.selfProjecting && SwitchProgress.active()) {
            // This phone took over: done.
            SwitchProgress.clear(); nm.cancel(ID_PROGRESS); progressShown = false
            resultNotification(tr("Conectado al carro", "Connected to the car", "Mit dem Auto verbunden"), tr("Android Auto ya está con este celular.", "Android Auto is now with this phone.", "Android Auto läuft jetzt mit diesem Handy."), retry = false)
            return
        }
        if (!SwitchProgress.active()) {
            if (progressShown) { nm.cancel(ID_PROGRESS); progressShown = false; SwitchProgress.clear() }
            return
        }
        val title = if (SwitchProgress.incoming) tr("Conectando este celular al carro", "Connecting this phone to the car", "Dieses Handy wird mit dem Auto verbunden") else tr("Cediendo el carro a ${SwitchProgress.target}", "Handing the car over to ${SwitchProgress.target}", "Auto wird an ${SwitchProgress.target} abgegeben")
        val text = if (SwitchProgress.late()) tr("Tarda más de lo normal: revisa que el Bluetooth esté encendido y Android Auto en automático.", "Taking longer than usual: check that Bluetooth is on and Android Auto is set to automatic.", "Dauert länger als üblich: Prüfe, ob Bluetooth an ist und Android Auto auf automatisch steht.")
        else "${SwitchProgress.phase()}  ·  ~${SwitchProgress.remainingSec()} s"
        val n = NotificationCompat.Builder(this, CH_ACTIVE).setSmallIcon(R.drawable.ic_swap)
            .setContentTitle(title).setContentText(text).setOngoing(true).setOnlyAlertOnce(true)
            .setProgress(100, (SwitchProgress.fraction() * 100).toInt(), SwitchProgress.late())
            .setPriority(NotificationCompat.PRIORITY_LOW).build()
        nm.notify(ID_PROGRESS, n)
        progressShown = true
    }

    /** While projecting, warn when this phone is out of memory: Android Auto lags and drops touches. */
    private fun checkPhoneMemory() {
        val now = System.currentTimeMillis()
        if (now - lastMemCheckAt < 60_000) return
        lastMemCheckAt = now
        val m = PhoneHealth.read() ?: return
        if (m.critical && now - lastMemAlertAt > 30 * 60_000L) {
            lastMemAlertAt = now
            resultNotification(
                tr("Este celular va justo de memoria", "This phone is low on memory", "Diesem Handy geht der Speicher aus"),
                tr("RAM libre ${m.ramFreePct} % y swap usado ${m.swapUsedPct} %. Android Auto puede ir lento o no aceptar toques: cierra apps pesadas o reinicia el celular.", "Free RAM ${m.ramFreePct} % and swap used ${m.swapUsedPct} %. Android Auto may be slow or ignore taps: close heavy apps or restart the phone.", "Freier RAM ${m.ramFreePct} %, Swap belegt ${m.swapUsedPct} %. Android Auto kann langsam sein oder Eingaben ignorieren: schwere Apps schließen oder das Handy neu starten."),
                retry = false,
            )
        }
    }

    private fun foregroundNotification(active: Boolean): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        if (!active) {
            return NotificationCompat.Builder(this, CH_IDLE).setSmallIcon(R.drawable.ic_swap)
                .setContentTitle("AA Switcher").setContentText(tr("Visible para cambiar de celular en el carro", "Visible for switching phones in the car", "Sichtbar zum Handy-Wechsel im Auto"))
                .setContentIntent(open).setOngoing(true).setPriority(NotificationCompat.PRIORITY_MIN).build()
        }
        return NotificationCompat.Builder(this, CH_ACTIVE).setSmallIcon(R.drawable.ic_swap)
            .setContentTitle(tr("Conectado al carro", "Connected to the car", "Mit dem Auto verbunden"))
            .setContentText(tr("Android Auto activo con este celular", "Android Auto active with this phone", "Android Auto aktiv mit diesem Handy"))
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setColor(0xFF2EB872.toInt())
            .addAction(0, tr("Desconectar", "Disconnect", "Trennen"), servicePending(ACTION_DISCONNECT, 11))
            .addAction(0, tr("Abrir app", "Open app", "App öffnen"), open)
            .setPriority(NotificationCompat.PRIORITY_LOW).build()
    }

    private fun notifyOffer(title: String, text: String, withActions: Boolean) {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(this, CH_OFFER).setSmallIcon(R.drawable.ic_swap)
            .setContentTitle(title).setContentText(text).setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(!withActions).setTimeoutAfter(if (withActions) 0 else 45_000)
        if (withActions) {
            carStyle(b, title, text,
                tr("Cambiar a este celular", "Switch to this phone", "Zu diesem Handy wechseln"), servicePending(ACTION_REQUEST, 12),
                tr("Ahora no", "Not now", "Jetzt nicht"), servicePendingMutable(ACTION_DISMISS, 13))
        }
        getSystemService(NotificationManager::class.java).notify(ID_OFFER, b.build())
    }

    private fun servicePendingMutable(action: String, code: Int): PendingIntent =
        PendingIntent.getService(this, code, Intent(this, PresenceService::class.java).setAction(action),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /**
     * Android Auto only shows messaging-style notifications (with a "mark as read" and a "reply" action) on the car screen.
     * "Mark as read" is the positive answer; the voice/typed reply counts as the negative one. Both run in the background.
     */
    private fun carStyle(b: NotificationCompat.Builder, title: String, text: String, yesLabel: String, yes: PendingIntent, noLabel: String, no: PendingIntent) {
        val me = androidx.core.app.Person.Builder().setName("AA Switcher").build()
        b.setStyle(NotificationCompat.MessagingStyle(me).setConversationTitle(title).addMessage(text, System.currentTimeMillis(), me))
        b.setCategory(NotificationCompat.CATEGORY_MESSAGE)
        b.addAction(NotificationCompat.Action.Builder(R.drawable.ic_swap, yesLabel, yes)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ).setShowsUserInterface(false).build())
        val ri = androidx.core.app.RemoteInput.Builder("answer").setLabel(noLabel).build()
        b.addAction(NotificationCompat.Action.Builder(R.drawable.ic_phone, noLabel, no)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY).setShowsUserInterface(false).addRemoteInput(ri).build())
    }

    private fun servicePending(action: String, code: Int): PendingIntent =
        PendingIntent.getService(this, code, Intent(this, PresenceService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    // ---- actions ----------------------------------------------------------------------------

    /** "Desconectar": reboots the dongle so it lets go of this phone (it may reconnect by itself). */
    private fun disconnectNow() {
        Thread {
            val res = runCatching { DongleClient(this).restart() }
            Log.d("SwitchPhone", "disconnect -> $res")
        }.start()
    }

    /** Active phone: another saved phone asked for the dongle. Shows it in the car and as a notification. */
    private fun handleRequest(hash: String) {
        val name = Prefs.nameForHash(this, hash) ?: tr("Otro celular", "Another phone", "Anderes Handy")
        RequestInbox.post(RequestInbox.Req(hash, name))
        if (Prefs.autoAccept(this) || Prefs.isPreferredHash(this, hash)) { acceptRequest(); return }
        main.post {
            val title = tr("$name quiere conectarse al carro", "$name wants to connect to the car", "$name möchte sich mit dem Auto verbinden")
            val text = tr("Si aceptas, Android Auto pasa a ese celular.", "If you accept, Android Auto switches to that phone.", "Wenn du annimmst, wechselt Android Auto zu diesem Handy.")
            val accept = servicePending(ACTION_ACCEPT, 14)
            val reject = servicePending(ACTION_REJECT, 15)
            // Opens Switch Phone on the car screen when the heads-up is tapped.
            val carOpen = androidx.car.app.notification.CarPendingIntent.getCarApp(
                this, 16,
                Intent(Intent.ACTION_VIEW).setComponent(android.content.ComponentName(this, DongleCarAppService::class.java)),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val b = NotificationCompat.Builder(this, CH_OFFER).setSmallIcon(R.drawable.ic_swap)
                .setContentTitle(title).setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_CALL)
                .setTimeoutAfter(60_000)
                // Shown by Android Auto as a heads-up on the car screen, whatever app is in front.
                .extend(
                    CarAppExtender.Builder()
                        .setContentTitle(title).setContentText(text)
                        .setSmallIcon(R.drawable.ic_swap)
                        .setImportance(NotificationManager.IMPORTANCE_HIGH)
                        .setContentIntent(carOpen)
                        .addAction(R.drawable.ic_swap, tr("Aceptar", "Accept", "Annehmen"), accept)
                        .addAction(R.drawable.ic_phone, tr("Rechazar", "Decline", "Ablehnen"), reject)
                        .build()
                )
            carStyle(b, title, text, tr("Aceptar", "Accept", "Annehmen"), accept, tr("Rechazar", "Decline", "Ablehnen"), servicePendingMutable(ACTION_REJECT, 18))
            getSystemService(NotificationManager::class.java).notify(ID_REQUEST, b.build())
        }
    }

    private fun acceptRequest() {
        Log.d("SwitchPhone", "acceptRequest")
        val req = RequestInbox.pending ?: return
        yielded = true
        RequestInbox.clear()
        Presence.reply(this, req.hash, true)
        getSystemService(NotificationManager::class.java).cancel(ID_REQUEST)
        Thread {
            runCatching {
                val client = DongleClient(this)
                val st = client.infos()
                val target = st.devices.firstOrNull { Presence.hash(it.label) == req.hash } ?: return@runCatching
                val me = st.devices.firstOrNull { st.isConnected(it) }
                Log.d("SwitchPhone", "accepted request from ${target.label}")
                client.switchTo(target, me, Prefs.aggressive(this))
                main.post { notifyOffer(tr("Cediendo el carro a ${target.label}", "Handing the car over to ${target.label}", "Auto wird an ${target.label} abgegeben"), tr("El dongle se reinicia; vuelve en unos 30 s.", "The dongle is restarting; it is back in about 30 s.", "Der Dongle startet neu; in etwa 30 s ist er zurück."), withActions = false) }
            }.onFailure { Log.d("SwitchPhone", "accept failed: $it") }
        }.start()
    }

    private fun rejectRequest() {
        RequestInbox.pending?.let { Presence.reply(this, it.hash, false) }
        RequestInbox.clear()
        getSystemService(NotificationManager::class.java).cancel(ID_REQUEST)
    }

    companion object {
        private const val CH_IDLE = "presence"
        private const val CH_ACTIVE = "active"
        private const val CH_OFFER = "offer"
        private const val ID_FG = 1
        private const val HOT_C = 75.0
        private const val ID_OFFER = 2
        private const val ID_REQUEST = 3
        private const val ID_PROGRESS = 4
        const val ACTION_DISCONNECT = "com.muvatec.switchphone.DISCONNECT"
        const val ACTION_REQUEST = "com.muvatec.switchphone.REQUEST_SWITCH"
        const val ACTION_DISMISS = "com.muvatec.switchphone.DISMISS_OFFER"
        const val ACTION_TEST_REQUEST = "com.muvatec.switchphone.TEST_REQUEST"
        const val ACTION_CLEAR = "com.muvatec.switchphone.CLEAR_REQUEST"
        const val ACTION_ACCEPT = "com.muvatec.switchphone.ACCEPT_REQUEST"
        const val ACTION_REJECT = "com.muvatec.switchphone.REJECT_REQUEST"

        /** Called from the car screen. */
        fun accept(ctx: Context) = ctx.startForegroundService(Intent(ctx, PresenceService::class.java).setAction(ACTION_ACCEPT))
        fun reject(ctx: Context) = ctx.startForegroundService(Intent(ctx, PresenceService::class.java).setAction(ACTION_REJECT))

        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, PresenceService::class.java)) }

        fun start(ctx: Context) {
            if (!Presence.hasPermissions(ctx)) return
            ctx.startForegroundService(Intent(ctx, PresenceService::class.java))
        }

        /** Simulates another phone asking for the car so the heads-up in Android Auto can be seen without a second phone. */
        fun testRequest(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, PresenceService::class.java).setAction(ACTION_TEST_REQUEST))
        }

        /** Used by the tile and the icon shortcut. */
        fun requestHere(ctx: Context) {
            if (!Presence.hasPermissions(ctx)) return
            ctx.startForegroundService(Intent(ctx, PresenceService::class.java).setAction(ACTION_REQUEST))
        }
    }
}
