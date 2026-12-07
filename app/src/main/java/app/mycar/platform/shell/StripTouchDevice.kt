package app.mycar.platform.shell

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.os.Process
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.util.Log
import android.view.Display
import app.mycar.core.LongBarBufferSize
import app.mycar.core.StripTouchConfiguration
import app.mycar.core.StripTouchPresence
import java.lang.reflect.Method
import java.util.UUID

/** Registers the presence of a touchscreen on the strip. It never writes a touch report. */
internal class StripTouchDevice private constructor(
    private val featureReplies: StripTouchFeatureReplies,
    private val input: InputManager,
    private val removeAssociation: Method,
    private val port: String,
    private val displayId: Int,
    private val diagnostics: StripTouchDiagnostics,
) : AutoCloseable {
    var inputDeviceId: Int? = null
        private set

    fun matchesMain(phase: String): Boolean {
        val associated = diagnostics.pollInputDevices(phase, expectedId = inputDeviceId) ?: return false
        val dump = AmCommand.displayConfigurations()
        val matches = dump?.let { StripTouchConfiguration.matchesMain(it, displayId) } == true
        diagnostics.pollConfig(phase, dump != null, matches)
        if (matches) inputDeviceId = associated
        return matches
    }

    override fun close() {
        featureReplies.close()
        runCatching { removeAssociation.invoke(input, port) }
            .onFailure { Log.w(TAG, "Could not remove the strip input association", it) }
    }

    companion object {
        private const val TAG = "SaqrStripTouch"
        private const val PERMISSION = "android.permission.ASSOCIATE_INPUT_DEVICE_TO_DISPLAY"

        @SuppressLint("DiscouragedPrivateApi")
        fun open(
            shell: Context,
            display: Display,
            size: LongBarBufferSize,
            debug: Boolean,
            holdOnFailure: Boolean = debug,
            isActive: () -> Boolean,
        ): StripTouchDevice? {
            if (shell.checkPermission(PERMISSION, Process.myPid(), Process.myUid()) != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "Shell lacks ASSOCIATE_INPUT_DEVICE_TO_DISPLAY")
                return null
            }

            return try {
                val input = checkNotNull(shell.getSystemService(InputManager::class.java))
                val uniqueId = Display::class.java.getMethod("getUniqueId").invoke(display) as String
                check(uniqueId.startsWith("virtual:com.android.shell,"))
                val add = InputManager::class.java.getMethod("addUniqueIdAssociation", String::class.java, String::class.java)
                val remove = InputManager::class.java.getMethod("removeUniqueIdAssociation", String::class.java)
                val port = "saqr-strip-${UUID.randomUUID()}"
                val registration = StripTouchPresence.registration(port, size.width, size.height)
                val diagnostics = StripTouchDiagnostics(input, display.displayId, debug)
                if (debug) diagnostics.registration(registration, port, uniqueId)
                val flags = OsConstants.O_RDWR or OsConstants.O_NONBLOCK or OsConstants.O_CLOEXEC or OsConstants.O_NOFOLLOW
                val fd = Os.open("/dev/uhid", flags, 0)
                val featureReplies = StripTouchFeatureReplies(fd, debug)
                val device = StripTouchDevice(featureReplies, input, remove, port, display.displayId, diagnostics)
                try {
                    // Associate our unique port before Android discovers the UHID device.
                    add.invoke(input, port, uniqueId)
                    featureReplies.start()
                    val written = Os.write(fd, registration, 0, registration.size)
                    if (debug) Log.d(TAG, "UHID_CREATE2 wrote $written/${registration.size} bytes for $uniqueId")
                    check(written == registration.size)
                    if (!awaitConfiguration(device, isActive)) {
                        if (holdOnFailure && isActive()) diagnostics.holdAfterFailure(isActive)
                        error("Strip touchscreen association or Main input configuration could not be verified")
                    }
                    Log.i(TAG, "${StripTouchPresence.deviceName} id=${device.inputDeviceId} touchscreen=true " +
                        "associatedDisplayId=${display.displayId} axes=${size.width}x${size.height}; " +
                        "display matches Main's touch, density, keyboard and navigation")
                    device
                } catch (error: Exception) {
                    device.close()
                    throw error
                }
            } catch (error: Exception) {
                Log.w(TAG, "Could not register a touchscreen for the strip", error.cause ?: error)
                null
            }
        }

        private fun awaitConfiguration(device: StripTouchDevice, isActive: () -> Boolean): Boolean {
            val deadline = SystemClock.elapsedRealtime() + 2_000L
            while (isActive() && SystemClock.elapsedRealtime() < deadline) {
                if (device.matchesMain("readiness") && isActive()) return true
                Thread.sleep(125)
            }
            return false
        }
    }
}
