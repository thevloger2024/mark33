package com.mark33.coconut.connection

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutRuntime
import com.mark33.coconut.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CoconutSessionService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var notificationObserverJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val coordinator: PersistentSessionCoordinator
        get() = CoconutRuntime.get(applicationContext).sessionCoordinator

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                val reason = intent.getStringExtra(EXTRA_REASON) ?: "Disconnected from notification"
                coordinator.disconnect(reason)
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_RECONNECT -> {
                if (coordinator.state.value.isServiceRunning) {
                    coordinator.reconnectNow()
                } else {
                    startForegroundMonitoring()
                }
                return START_STICKY
            }
            else -> {
                startForegroundMonitoring()
                return START_STICKY
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        coordinator.onOsTimeout()
        stopForegroundAndSelf()
    }

    override fun onDestroy() {
        unregisterNetworkObserver()
        notificationObserverJob?.cancel()
        notificationObserverJob = null
        if (coordinator.state.value.isServiceRunning) {
            coordinator.disconnect("Service stopped by Android OS")
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundMonitoring() {
        val initialNetwork = queryCurrentNetworkState()
        try {
            val initialNotification = buildNotification(
                coordinator.state.value.copy(
                    isServiceRunning = true,
                    networkState = initialNetwork
                )
            )
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                initialNotification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else {
                    0
                }
            )
        } catch (e: Exception) {
            coordinator.onStartBlocked(e.javaClass.simpleName)
            stopSelf()
            return
        }

        registerNetworkObserver()
        coordinator.startSession(initialNetwork = initialNetwork)

        notificationObserverJob?.cancel()
        notificationObserverJob = serviceScope.launch {
            coordinator.state.collect { sessionState ->
                if (!sessionState.isServiceRunning) {
                    stopForegroundAndSelf()
                } else {
                    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    manager?.notify(NOTIFICATION_ID, buildNotification(sessionState))
                }
            }
        }
    }

    private fun stopForegroundAndSelf() {
        unregisterNetworkObserver()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun registerNetworkObserver() {
        if (networkCallback != null) return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                coordinator.onNetworkStateChanged(queryCurrentNetworkState())
            }

            override fun onLost(network: Network) {
                coordinator.onNetworkStateChanged(queryCurrentNetworkState())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                coordinator.onNetworkStateChanged(queryCurrentNetworkState())
            }
        }
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        } catch (_: Exception) {
            // Fall back safely without crashing if OS denies callback registration
        }
    }

    private fun unregisterNetworkObserver() {
        val callback = networkCallback ?: return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        try {
            cm?.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
            // Callback was already unregistered
        } finally {
            networkCallback = null
        }
    }

    private fun queryCurrentNetworkState(): SessionNetworkState {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return SessionNetworkState.UNKNOWN
            val active = cm.activeNetwork ?: return SessionNetworkState.OFFLINE
            val caps = cm.getNetworkCapabilities(active) ?: return SessionNetworkState.OFFLINE
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> SessionNetworkState.WIFI_CONNECTED
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> SessionNetworkState.CELLULAR_ONLY
                else -> SessionNetworkState.OFFLINE
            }
        } catch (_: Exception) {
            SessionNetworkState.UNKNOWN
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_session_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_session_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(state: PersistentSessionState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_OPEN,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = Intent(this, CoconutSessionService::class.java).apply {
            action = ACTION_DISCONNECT
            putExtra(EXTRA_REASON, "Disconnected from notification")
        }
        val disconnectPending = PendingIntent.getService(
            this,
            REQ_DISCONNECT,
            disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "Coconut · ${state.phase.label}"
        val content = "${state.networkState.label} · ${state.statusMessage}"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(
                0,
                getString(R.string.notification_action_disconnect),
                disconnectPending
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "coconut_persistent_session"
        const val NOTIFICATION_ID = 3301
        const val ACTION_START = "com.mark33.coconut.action.START_SESSION"
        const val ACTION_RECONNECT = "com.mark33.coconut.action.RECONNECT_SESSION"
        const val ACTION_DISCONNECT = "com.mark33.coconut.action.DISCONNECT_SESSION"
        const val EXTRA_REASON = "extra_reason"
        private const val REQ_OPEN = 3302
        private const val REQ_DISCONNECT = 3303
    }
}

class AndroidSessionServiceController(
    private val context: Context,
    private val coordinator: PersistentSessionCoordinator
) : SessionServiceController {

    override val sessionState: StateFlow<PersistentSessionState> = coordinator.state

    override fun startSession() {
        val intent = Intent(context, CoconutSessionService::class.java).apply {
            action = CoconutSessionService.ACTION_START
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (e: Exception) {
            coordinator.onStartBlocked(e.javaClass.simpleName)
        }
    }

    override fun reconnectNow() {
        if (coordinator.state.value.isServiceRunning) {
            coordinator.reconnectNow()
        } else {
            startSession()
        }
    }

    override fun disconnect(reason: String) {
        coordinator.disconnect(reason)
        val stopIntent = Intent(context, CoconutSessionService::class.java).apply {
            action = CoconutSessionService.ACTION_DISCONNECT
            putExtra(CoconutSessionService.EXTRA_REASON, reason)
        }
        try {
            context.stopService(stopIntent)
        } catch (_: Exception) {
            // Already stopped
        }
    }

    override fun stopOnIdentityRevoked() {
        coordinator.onIdentityRevoked()
        try {
            context.stopService(Intent(context, CoconutSessionService::class.java))
        } catch (_: Exception) {
            // Already stopped
        }
    }
}
