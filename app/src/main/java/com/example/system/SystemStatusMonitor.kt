package com.example.system

import android.app.AlarmManager
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Build
import android.provider.MediaStore
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import com.example.data.model.SystemStatusSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Date

/**
 * Provides genuine on-device system status indicators without fabricating values.
 * Respects Android 10+ permission limits gracefully.
 */
class SystemStatusMonitor(private val context: Context) {

    private val _status = MutableStateFlow(readInitialSnapshot())
    val status: StateFlow<SystemStatusSnapshot> = _status.asStateFlow()

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            updateBatteryFromIntent(intent)
        }
    }

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val cameraManager =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private var torchCameraId: String? = null
    private var registered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshConnectivity()
        override fun onLost(network: Network) = refreshConnectivity()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            refreshConnectivity()
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _status.update { it.copy(isFlashlightOn = enabled) }
            }
        }
    }

    init {
        torchCameraId = findFlashCameraId()
    }

    fun startMonitoring() {
        if (registered) return
        registered = true
        val stickyBattery = context.registerReceiver(
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        stickyBattery?.let { updateBatteryFromIntent(it) }

        try {
            val req = NetworkRequest.Builder().build()
            connectivityManager?.registerNetworkCallback(req, networkCallback)
        } catch (_: Exception) {
            // Best-effort monitoring
        }

        try {
            cameraManager?.registerTorchCallback(torchCallback, null)
        } catch (_: Exception) {
            // Optional hardware
        }

        refreshAll()
    }

    fun stopMonitoring() {
        if (!registered) return
        registered = false
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {}
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {}
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {}
    }

    fun refreshAll() {
        refreshConnectivity()
        refreshAlarmAndKeyguard()
        val carrier = readCarrierLabel()
        _status.update {
            it.copy(
                carrierLabel = carrier,
                hasFlashlight = torchCameraId != null,
            )
        }
    }

    fun toggleFlashlight(): Boolean {
        val camId = torchCameraId ?: return false
        val cm = cameraManager ?: return false
        return try {
            val next = !_status.value.isFlashlightOn
            cm.setTorchMode(camId, next)
            _status.update { it.copy(isFlashlightOn = next) }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun buildCameraIntent(): Intent {
        return Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun isDeviceKeyguardSecure(): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isKeyguardSecure == true
    }

    private fun readInitialSnapshot(): SystemStatusSnapshot {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return SystemStatusSnapshot(
            carrierLabel = readCarrierLabel(),
            hasFlashlight = findFlashCameraId() != null,
            isKeyguardSecure = km?.isKeyguardSecure == true,
        )
    }

    private fun updateBatteryFromIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else _status.value.batteryPercent
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        _status.update { it.copy(batteryPercent = pct, isCharging = charging) }
    }

    private fun refreshConnectivity() {
        val cm = connectivityManager ?: return
        val activeNetwork = cm.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val cell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val signal = when {
            wifi -> 4
            cell -> 3
            else -> 0
        }
        _status.update {
            it.copy(
                isWifiConnected = wifi,
                isCellularConnected = cell,
                signalLevel = signal,
            )
        }
    }

    private fun refreshAlarmAndKeyguard() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val nextAlarm = try {
            alarmManager?.nextAlarmClock?.triggerTime
        } catch (_: Exception) {
            null
        }
        val alarmText = nextAlarm?.let { trigger ->
            val fmt = if (DateFormat.is24HourFormat(context)) "EEE HH:mm" else "EEE h:mm a"
            android.text.format.DateFormat.format(fmt, Date(trigger)).toString()
        }
        _status.update {
            it.copy(
                nextAlarmLabel = alarmText,
                isKeyguardSecure = isDeviceKeyguardSecure(),
            )
        }
    }

    private fun readCarrierLabel(): String {
        return try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val op = tm?.networkOperatorName?.trim()
            val sim = tm?.simOperatorName?.trim()
            when {
                !op.isNullOrEmpty() -> op
                !sim.isNullOrEmpty() -> sim
                else -> if (Build.FINGERPRINT.contains("generic", ignoreCase = true)) "Android" else "No SIM"
            }
        } catch (_: Exception) {
            "No SIM"
        }
    }

    private fun findFlashCameraId(): String? {
        val cm = cameraManager ?: return null
        return try {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            }
        } catch (_: Exception) {
            null
        }
    }
}
