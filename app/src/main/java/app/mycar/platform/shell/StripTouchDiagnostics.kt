package app.mycar.platform.shell

import android.annotation.SuppressLint
import android.hardware.input.InputManager
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import app.mycar.core.StripTouchConfiguration
import app.mycar.core.StripTouchPresence

internal class StripTouchDiagnostics(
    private val input: InputManager,
    private val displayId: Int,
    private val debug: Boolean,
) {
    private val startedAt = SystemClock.elapsedRealtime()
    private val existingDeviceIds = input.inputDeviceIds.toSet()

    @SuppressLint("DiscouragedPrivateApi")
    private val associatedDisplay = runCatching {
        InputDevice::class.java.getMethod("getAssociatedDisplayId")
    }.getOrNull()
    private var lastDevices: List<String>? = null
    private var lastConfig: String? = null

    fun registration(packet: ByteArray, port: String, uniqueId: String) {
        pollInputDevices("before CREATE2")
        Log.d(TAG, "UHID_CREATE2 displayId=$displayId uniqueId=$uniqueId associationPort=$port " +
            StripTouchPresence.describeRegistration(packet))
    }

    fun pollInputDevices(phase: String, force: Boolean = false, expectedId: Int? = null): Int? {
        var associatedTouchscreen: Int? = null
        val devices = runCatching {
            input.inputDeviceIds.sorted().mapNotNull { id ->
                val device = input.getInputDevice(id) ?: return@mapNotNull null
                if (!debug && device.name != StripTouchPresence.deviceName) return@mapNotNull null
                val display = runCatching { associatedDisplay?.invoke(device) as? Int }.getOrNull()
                val touchscreen = device.supportsSource(InputDevice.SOURCE_TOUCHSCREEN)
                if (device.name == StripTouchPresence.deviceName && touchscreen && display == displayId &&
                    (if (expectedId == null) id !in existingDeviceIds else id == expectedId)
                ) {
                    associatedTouchscreen = id
                }
                if (!debug) return@mapNotNull null
                val name = device.name.replace('\n', ' ').replace('\r', ' ').take(120)
                "id=$id name=\"$name\" sources=0x${device.sources.toUInt().toString(16)} " +
                    "touchscreen=$touchscreen " +
                    "associatedDisplayId=${display ?: "unavailable"}"
            }
        }.getOrElse { listOf("unavailable (${it.javaClass.simpleName})") }
        if (debug && (force || devices != lastDevices)) {
            Log.d(TAG, "$phase +${elapsed()} ms InputManager displayId=$displayId devices=$devices")
            lastDevices = devices
        }
        return associatedTouchscreen
    }

    fun pollConfig(phase: String, dumpAvailable: Boolean, matchesMain: Boolean) {
        if (!debug) return
        val result = if (dumpAvailable) "matchesMain=$matchesMain" else "configuration dump unavailable"
        if (result == lastConfig) return
        Log.d(TAG, "$phase +${elapsed()} ms displayId=$displayId $result")
        lastConfig = result
    }

    fun holdAfterFailure(isActive: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000L
        Log.d(TAG, "Keeping failed UHID device open for 10000 ms for inspection, displayId=$displayId")
        var nextConfigCheck = 0L
        pollInputDevices("failure hold", force = true)
        while (isActive() && SystemClock.elapsedRealtime() < deadline) {
            pollInputDevices("failure hold")
            if (SystemClock.elapsedRealtime() >= nextConfigCheck) {
                val dump = AmCommand.displayConfigurations()
                pollConfig("failure hold", dump != null, dump?.let { StripTouchConfiguration.matchesMain(it, displayId) } == true)
                nextConfigCheck = SystemClock.elapsedRealtime() + 1_000L
            }
            val remaining = deadline - SystemClock.elapsedRealtime()
            if (remaining > 0) Thread.sleep(minOf(250L, remaining))
        }
        pollInputDevices("before closing failed UHID", force = true)
    }

    private fun elapsed(): Long = SystemClock.elapsedRealtime() - startedAt

    private companion object {
        const val TAG = "SaqrStripTouch"
    }
}
