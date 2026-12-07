package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClosePolicyTest {
    @Test
    fun `saqr, shizuku, microg and system apps are never closed, an ordinary app is`() {
        assertEquals(CloseBlock.SAQR, ClosePolicy.block("app.mycar", system = false))
        assertEquals(CloseBlock.SHIZUKU, ClosePolicy.block("moe.shizuku.privileged.api", system = false))
        assertEquals(CloseBlock.SIGN_IN, ClosePolicy.block("app.revanced.android.gms", system = false))
        assertEquals(CloseBlock.SYSTEM, ClosePolicy.block("com.autolink.launcher", system = true))
        assertNull(ClosePolicy.block("org.videolan.vlc", system = false))
        // A protected app stays protected even if it is also reported as a system app.
        assertEquals(CloseBlock.SIGN_IN, ClosePolicy.block("app.revanced.android.gms", system = true))
    }

    @Test
    fun `the running list has one entry per app and display, with the strip shown as the long bar`() {
        fun task(name: String, visible: Boolean = true, user: Int = 0) = ShellTask(name, null, user, visible)
        val roots = listOf(
            ShellRootTask(1, 0, 0, listOf(task("com.autolink.launcher"))),
            ShellRootTask(2, 0, 0, listOf(task("org.videolan.vlc", visible = false), task("org.videolan.vlc"))),
            ShellRootTask(3, 37, 0, listOf(task("com.google.android.apps.maps"))),
            ShellRootTask(4, 5, 0, listOf(task("com.plexapp.android", visible = false))),
            ShellRootTask(5, 4, 10, listOf(task("other.user.app", user = 10))),
        )
        val running = ClosePolicy.running(roots, userId = 0, stripDisplayId = 37, longBarDisplayId = 2) { it.startsWith("com.autolink") }
        assertEquals(
            setOf(
                RunningApp("com.autolink.launcher", 0, visible = true, system = true),
                RunningApp("org.videolan.vlc", 0, visible = true, system = false),
                RunningApp("com.google.android.apps.maps", 2, visible = true, system = false),
                RunningApp("com.plexapp.android", 5, visible = false, system = false),
            ),
            running.toSet(),
        )
        assertEquals(4, running.size)
    }

    @Test
    fun `entries survive the trip over the binder and broken lines are dropped`() {
        val app = RunningApp("org.videolan.vlc", 5, visible = true, system = false)
        assertEquals(app, ClosePolicy.decode(ClosePolicy.encode(app)))
        assertEquals("5:1:0:org.videolan.vlc", ClosePolicy.encode(app))
        for (bad in listOf("", "5:1:0", "x:1:0:a.b", "-1:1:0:a.b", "5:1:0:")) assertNull(ClosePolicy.decode(bad), bad)
    }
}
