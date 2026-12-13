package com.mark33.coconut.multidevice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

interface TargetHostServiceController {
    val hostState: StateFlow<TargetHostRuntimeState>
    fun startTargetHost(targetId: String)
    fun stopTargetHost(reason: String = "Stopped by owner")
    fun stopOnRoleDowngrade()
    fun stopOnRevocation(reason: String = "Target host trust & grants revoked")
    fun stopOnNotificationPermissionLost()
}

class NoOpTargetHostServiceController(
    private val coordinator: TargetHostCoordinator? = null
) : TargetHostServiceController {
    private val fallbackState = MutableStateFlow(TargetHostRuntimeState())

    override val hostState: StateFlow<TargetHostRuntimeState>
        get() = coordinator?.state ?: fallbackState

    override fun startTargetHost(targetId: String) {
        coordinator?.markStarting(targetId)
        coordinator?.onServiceStarted(targetId)
    }

    override fun stopTargetHost(reason: String) {
        coordinator?.stopHost(reason)
    }

    override fun stopOnRoleDowngrade() {
        coordinator?.onRoleDowngradedToController()
    }

    override fun stopOnRevocation(reason: String) {
        coordinator?.onRevoked(reason)
    }

    override fun stopOnNotificationPermissionLost() {
        coordinator?.onNotificationPermissionLost()
    }
}

class CoconutTargetHostService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateObserverJob: Job? = null

    private val coordinator: TargetHostCoordinator
        get() = CoconutRuntime.get(applicationContext).targetHostCoordinator

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val reason = intent.getStringExtra(EXTRA_REASON) ?: "Stopped from notification"
                coordinator.stopHost(reason)
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_REVOKE -> {
                coordinator.onRevoked("Revoked from ongoing Target Host notification")
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val targetId = intent.getStringExtra(EXTRA_TARGET_ID).orEmpty().ifBlank { "android-m33-local" }
                startForegroundStandby(targetId)
                return START_NOT_STICKY
            }
            else -> {
                // Process recreation / null intent: recover honestly in Stopped state (never phantom active)
                coordinator.onProcessRecreatedCleanly()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        coordinator.onOsTimeout()
        stopForegroundAndSelf()
    }

    override fun onDestroy() {
        stateObserverJob?.cancel()
        stateObserverJob = null
        if (coordinator.state.value.isServiceRunning) {
            coordinator.stopHost("Stopped by Android OS")
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundStandby(targetId: String) {
        try {
            val notification = buildNotification(
                coordinator.state.value.copy(
                    phase = TargetHostPhase.STANDBY_ACTIVE,
                    isServiceRunning = true,
                    activeTargetId = targetId
                )
            )
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else {
                    0
                }
            )
        } catch (e: Exception) {
            coordinator.onStartBlocked(
                reason = "Android blocked Target Host foreground service start (${e.javaClass.simpleName}).",
                repairHint = "Open Coconut in the foreground and verify notification permissions."
            )
            stopSelf()
            return
        }

        coordinator.onServiceStarted(targetId)

        stateObserverJob?.cancel()
        stateObserverJob = serviceScope.launch {
            coordinator.state.collect { hostState ->
                if (!hostState.isServiceRunning) {
                    stopForegroundAndSelf()
                } else {
                    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    manager?.notify(NOTIFICATION_ID, buildNotification(hostState))
                }
            }
        }
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_target_host_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_target_host_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(state: TargetHostRuntimeState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_OPEN,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, CoconutTargetHostService::class.java).apply {
            action = ACTION_STOP
            putExtra(EXTRA_REASON, "Stopped from notification")
        }
        val stopPending = PendingIntent.getService(
            this,
            REQ_STOP,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val revokeIntent = Intent(this, CoconutTargetHostService::class.java).apply {
            action = ACTION_REVOKE
        }
        val revokePending = PendingIntent.getService(
            this,
            REQ_REVOKE,
            revokeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val targetIdLabel = state.activeTargetId ?: "Local Android Target"
        val title = "Coconut Target Host · ${state.phase.label}"
        val content = "ID $targetIdLabel · Visible MD2 standby (LAN pairing staged in MD3)."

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
                getString(R.string.notification_action_stop_target_host),
                stopPending
            )
            .addAction(
                0,
                getString(R.string.notification_action_revoke_target_host),
                revokePending
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "coconut_target_host_standby"
        const val NOTIFICATION_ID = 3320
        const val ACTION_START = "com.mark33.coconut.action.START_TARGET_HOST"
        const val ACTION_STOP = "com.mark33.coconut.action.STOP_TARGET_HOST"
        const val ACTION_REVOKE = "com.mark33.coconut.action.REVOKE_TARGET_HOST"
        const val EXTRA_TARGET_ID = "extra_target_id"
        const val EXTRA_REASON = "extra_reason"
        private const val REQ_OPEN = 3321
        private const val REQ_STOP = 3322
        private const val REQ_REVOKE = 3323
    }
}

class AndroidTargetHostServiceController(
    private val context: Context,
    private val coordinator: TargetHostCoordinator
) : TargetHostServiceController {

    override val hostState: StateFlow<TargetHostRuntimeState> = coordinator.state

    override fun startTargetHost(targetId: String) {
        coordinator.markStarting(targetId)
        val intent = Intent(context, CoconutTargetHostService::class.java).apply {
            action = CoconutTargetHostService.ACTION_START
            putExtra(CoconutTargetHostService.EXTRA_TARGET_ID, targetId)
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (e: Exception) {
            coordinator.onStartBlocked(
                reason = "Could not start Target Host foreground service (${e.javaClass.simpleName}).",
                repairHint = "Keep Coconut open in foreground and verify notification permission."
            )
        }
    }

    override fun stopTargetHost(reason: String) {
        coordinator.stopHost(reason)
        stopAndroidService()
    }

    override fun stopOnRoleDowngrade() {
        coordinator.onRoleDowngradedToController()
        stopAndroidService()
    }

    override fun stopOnRevocation(reason: String) {
        coordinator.onRevoked(reason)
        stopAndroidService()
    }

    override fun stopOnNotificationPermissionLost() {
        coordinator.onNotificationPermissionLost()
        stopAndroidService()
    }

    private fun stopAndroidService() {
        try {
            context.stopService(Intent(context, CoconutTargetHostService::class.java))
        } catch (_: Exception) {
            // Service already stopped
        }
    }
}
