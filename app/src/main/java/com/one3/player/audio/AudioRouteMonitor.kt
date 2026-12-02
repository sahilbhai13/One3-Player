package com.one3.player.audio

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings

data class OutputRouteInfo(
    val deviceName: String = "Device Speaker",
    val routeType: String = "Internal Speaker",
    val isBluetooth: Boolean = false,
    val isUsbDac: Boolean = false,
    val supportedSampleRates: List<Int> = listOf(48000),
    val spatializerAvailable: Boolean = false,
    val spatializerEnabled: Boolean = false
)

object AudioRouteMonitor {
    fun getActiveOutputRoute(context: Context): OutputRouteInfo {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return OutputRouteInfo()

        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val priorityOrder = listOf(
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        )

        val activeDevice = priorityOrder.firstNotNullOfOrNull { type ->
            devices.firstOrNull { it.type == type }
        } ?: devices.firstOrNull()

        val name = activeDevice?.productName?.toString()?.takeIf { it.isNotBlank() }
            ?: "Built-in Speaker"

        val isBt = activeDevice?.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            activeDevice?.type == AudioDeviceInfo.TYPE_BLE_HEADSET
        val isUsb = activeDevice?.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            activeDevice?.type == AudioDeviceInfo.TYPE_USB_HEADSET

        val routeLabel = when (activeDevice?.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET ->
                "Bluetooth Audio (LHDC 5.0 / LDAC / AAC)"
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET ->
                "USB-C Hi-Res DAC"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET ->
                "Wired Hi-Res Headphones"
            else -> "Internal Stereo Speaker"
        }

        val rates = activeDevice?.sampleRates?.toList()?.filter { it > 0 }?.sorted()
            ?.takeIf { it.isNotEmpty() } ?: listOf(44100, 48000, 96000, 192000)

        var spatialAvailable = false
        var spatialEnabled = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            try {
                spatialAvailable = am.spatializer.isAvailable
                spatialEnabled = am.spatializer.isEnabled
            } catch (_: Exception) {
            }
        }

        return OutputRouteInfo(
            deviceName = name,
            routeType = routeLabel,
            isBluetooth = isBt,
            isUsbDac = isUsb,
            supportedSampleRates = rates,
            spatializerAvailable = spatialAvailable,
            spatializerEnabled = spatialEnabled
        )
    }

    fun openDeveloperCodecSettings(context: Context) {
        val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(devIntent)
        } catch (_: Exception) {
            val btIntent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(btIntent)
            } catch (_: Exception) {
            }
        }
    }
}
