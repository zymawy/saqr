package app.mycar.platform.shell

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.IBinder
import android.os.RemoteException
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import app.mycar.core.InstrumentWidgets
import app.mycar.core.InstrumentWindowOrder
import app.mycar.core.LongBarBufferSize
import app.mycar.core.LongBarRegions
import app.mycar.core.LongBarZoom
import app.mycar.core.MiddleStripState

/** Access is serialized by CarShellService, including the client-death callback. */
internal class ShellMiddleDisplay(
    private val context: Context,
    private val userId: Int,
    private val onOwnerDied: (Int) -> Unit,
) {
    private var session: Session? = null
    private val debug = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    val id: Int? get() = session?.display?.display?.displayId
    fun matchesMapsInputConfiguration(): Boolean = session?.touch?.matchesMain("Maps move") == true
    private val widgets = MiddleStripState()
    private var windowOrder = InstrumentWindowOrder.UNKNOWN
    private var nextOrderCheckMs = 0L
    private var appVisible = true
    val usesWidgetFallback: Boolean get() = windowOrder == InstrumentWindowOrder.BELOW && appVisible

    // TRUSTED is a platform flag outside the public SDK's allowed-constants annotation.
    @SuppressLint("WrongConstant")
    fun open(surface: Surface, owner: IBinder, regionWidth: Int, zoomPercent: Int, hasLiveServer: () -> Boolean): Int {
        val size = bufferSize(regionWidth, zoomPercent) ?: return -1
        if (session != null || !surface.isValid) return -1
        val shell: Context
        val display = try {
            // DisplayManager checks that the attribution package belongs to the caller's UID.
            shell = context.createPackageContext("com.android.shell", 0)
            shell.getSystemService(DisplayManager::class.java).createVirtualDisplay(
                LongBarRegions.virtualDisplayName, size.width, size.height, LongBarRegions.densityDpi,
                surface, FLAGS,
            )
        } catch (error: Exception) {
            Log.w(TAG, "Could not create middle strip with flags 0x44b", error)
            return -1
        } ?: return -1
        val displayId = display.display.displayId
        val death = IBinder.DeathRecipient { onOwnerDied(displayId) }
        try {
            owner.linkToDeath(death, 0)
        } catch (_: RemoteException) {
            display.release()
            return -1
        }
        val touch = StripTouchDevice.open(shell, display.display, size, debug) { hasLiveServer() && owner.isBinderAlive }
        session = Session(shell, display, owner, death, size, touch)
        Log.i(TAG, "Created virtual display $displayId at ${size.width}x${size.height} px, " +
            "${LongBarRegions.densityDpi} dpi, flags 0x44b")
        return displayId
    }

    fun resize(displayId: Int, regionWidth: Int, zoomPercent: Int, hasLiveServer: () -> Boolean): Boolean {
        val current = session ?: return false
        val size = bufferSize(regionWidth, zoomPercent) ?: return false
        fun isActive() = hasLiveServer() && current.owner.isBinderAlive
        if (id != displayId || !isActive()) return false
        if (size == current.size) return true
        val display = current.display.display
        // The descriptor's axis bounds are immutable. Register the replacement first so the display always has touch.
        val replacement = if (current.touch != null) {
            StripTouchDevice.open(current.shell, display, size, debug, holdOnFailure = false, isActive = ::isActive)
                ?: return false
        } else null
        var resizeRequested = false
        return try {
            current.display.resize(size.width, size.height, LongBarRegions.densityDpi)
            resizeRequested = true
            val deadline = SystemClock.elapsedRealtime() + 2_000L
            while (isActive() && SystemClock.elapsedRealtime() < deadline) {
                val mode = display.mode
                if (mode.physicalWidth == size.width && mode.physicalHeight == size.height &&
                    (replacement == null || replacement.matchesMain("resize"))
                ) {
                    session = current.copy(size = size, touch = replacement)
                    current.touch?.close()
                    Log.i(TAG, "Resized virtual display $displayId to ${size.width}x${size.height} px " +
                        "at ${LongBarRegions.densityDpi} dpi, touchscreenId=${replacement?.inputDeviceId}")
                    return true
                }
                Thread.sleep(125)
            }
            Log.w(TAG, "Could not verify virtual display $displayId after resizing to ${size.width}x${size.height}")
            false
        } catch (error: Exception) {
            Log.w(TAG, "The virtual display could not resize", error)
            false
        } finally {
            if (session === current) {
                if (resizeRequested) {
                    runCatching { current.display.resize(current.size.width, current.size.height, LongBarRegions.densityDpi) }
                        .onFailure { Log.w(TAG, "Could not restore the previous virtual display size", it) }
                }
                replacement?.close()
            }
        }
    }

    private fun bufferSize(regionWidth: Int, zoomPercent: Int): LongBarBufferSize? {
        if (regionWidth !in LongBarRegions.minWidth..LongBarRegions.widgetWidth) return null
        return LongBarZoom.fromPercent(zoomPercent)?.bufferSize(regionWidth)
    }

    fun setVisible(visible: Boolean) {
        appVisible = visible
        observe(widgets.packageName)
    }

    fun observe(packageName: String?) {
        val now = SystemClock.elapsedRealtime()
        if (packageName != null && appVisible && windowOrder == InstrumentWindowOrder.UNKNOWN && now >= nextOrderCheckMs) {
            nextOrderCheckMs = now + 10_000L
            windowOrder = AmCommand.displayWindows()?.let(InstrumentWindowOrder::read) ?: InstrumentWindowOrder.UNKNOWN
            Log.i(TAG, "Display 2 app overlay relative to instrument: $windowOrder")
        }
        widgets.observe(packageName, usesWidgetFallback, now)?.let(::broadcast)
    }

    fun close() {
        val current = session ?: return
        session = null
        try {
            current.display.release()
        } finally {
            current.touch?.close()
            runCatching { current.owner.unlinkToDeath(current.death, 0) }
            observe(null)
            windowOrder = InstrumentWindowOrder.UNKNOWN
            nextOrderCheckMs = 0
            appVisible = true
        }
    }

    private fun broadcast(command: InstrumentWidgets) {
        val result = AmCommand.run(
            "broadcast", "--user", userId.toString(), "-a", "${InstrumentWindowOrder.instrumentPackage}.visible",
            "--ei", "status", command.status.toString(), "-p", InstrumentWindowOrder.instrumentPackage,
        )
        if (result == null) Log.w(TAG, "Instrument widget status ${command.status} broadcast failed")
    }

    private data class Session(
        val shell: Context,
        val display: VirtualDisplay,
        val owner: IBinder,
        val death: IBinder.DeathRecipient,
        val size: LongBarBufferSize,
        val touch: StripTouchDevice?,
    )

    private companion object {
        const val TAG = "SaqrMiddleStrip"
        // AOSP 14 grants ADD_TRUSTED_DISPLAY to com.android.shell. No mirror, touch, or system decor.
        const val FLAGS = DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC or DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or (1 shl 10) or // TRUSTED
            // SUPPORTS_TOUCH provides a virtual viewport. An associated device supplies touchscreen=finger.
            (1 shl 6)
    }
}
