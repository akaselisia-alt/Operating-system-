package com.iosl.launcher.system

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings

/**
 * Real system hooks. Android forbids third-party apps from toggling Wi-Fi, Bluetooth and
 * airplane mode directly, so those tiles show the live state and open the system panel.
 */
class SystemControls(private val ctx: Context) {
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val camera = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private var torchId: String? = try {
        camera.cameraIdList.firstOrNull { id ->
            camera.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (e: Exception) { null }

    val hasTorch: Boolean get() = torchId != null

    fun setTorch(on: Boolean): Boolean {
        val id = torchId ?: return false
        return try { camera.setTorchMode(id, on); true } catch (e: Exception) { false }
    }

    fun registerTorch(cb: (Boolean) -> Unit): CameraManager.TorchCallback {
        val c = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == torchId) cb(enabled) }
        }
        camera.registerTorchCallback(c, null)
        return c
    }
    fun unregisterTorch(c: CameraManager.TorchCallback) = camera.unregisterTorchCallback(c)

    fun wifiOn(): Boolean = try { (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled } catch (e: Exception) { false }
    fun bluetoothOn(): Boolean = try { (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter?.isEnabled == true } catch (e: Exception) { false }
    fun airplaneOn(): Boolean = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1

    fun maxVolume(): Int = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    fun volume(): Int = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    fun setVolume(v: Int) { audio.setStreamVolume(AudioManager.STREAM_MUSIC, v.coerceIn(0, maxVolume()), 0) }

    /** System brightness 0..1 (read only; changing it for the window needs no permission, see MainActivity). */
    fun systemBrightness(): Float = try { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f } catch (e: Exception) { 0.5f }

    private fun start(i: Intent): Boolean = try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: Exception) { false }

    fun openInternetPanel() = start(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
    fun openBluetooth() = start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    fun openAirplane() = start(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
    fun openVolumePanel() = start(Intent(Settings.Panel.ACTION_VOLUME))
    fun openCamera() = start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
    fun openAlarms() = start(Intent(AlarmClock.ACTION_SHOW_ALARMS))
    fun openCalculator() = start(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR))
    fun openNotificationAccess() = start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    fun openAccessibility() = start(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    fun openDefaultHome() = start(Intent(Settings.ACTION_HOME_SETTINGS))
}
