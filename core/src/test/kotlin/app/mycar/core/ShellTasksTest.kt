package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShellTasksTest {
    @Test
    fun parsesCapturedG700StackListAndFindsRootTaskIds() {
        val output = checkNotNull(javaClass.getResourceAsStream("/am_stack_list_g700.txt"))
            .bufferedReader().use { it.readText() }
        val roots = ShellTasks.parse(output)
        assertEquals(listOf(1, 913, 938, 940, 923), roots.map { it.id })
        assertEquals(938 to 0, ShellTasks.taskOn(roots, "org.smarttube.stable", 0))
        assertEquals(1 to 0, ShellTasks.taskOn(roots, "com.autolink.app.u3d.launcher", 0))
        assertEquals(923 to 0, ShellTasks.taskOn(roots, "app.organicmaps", 0))
        assertEquals("app.organicmaps", roots.last().tasks.single().topPackage)
        assertTrue(roots.first().tasks.single().visible)
        assertFalse(roots[2].tasks.single().visible)
        assertEquals(1, ShellTasks.foregroundRootOn(roots, 0)?.id)
        assertNull(ShellTasks.foregroundRootOn(roots, 5))
        assertNull(ShellTasks.taskOn(roots, "org.smarttube", 0))
        assertNull(ShellTasks.taskOn(roots, "org.smarttube.stable", 10))
    }

    @Test
    fun avoidsAutomaticMovesWhenMultipleRootsAreVisibleOnMain() {
        val one = ShellRootTask(100, 0, 0, listOf(ShellTask("example.one", null, 0, true)))
        val two = ShellRootTask(102, 0, 0, listOf(ShellTask("example.two", null, 0, true)))
        assertNull(ShellTasks.foregroundRootOn(listOf(one, two), 0))
        assertEquals(one, ShellTasks.foregroundRootOn(listOf(one, two.copy(displayId = 4)), 0))
    }

    @Test
    fun prefersVisibleExactPackageForTheRequestedUser() {
        val roots = ShellTasks.parse(
            """
            RootTask id=100 bounds=[0,0][1,1] displayId=0 userId=0
              taskId=200: org.smarttube.stable/.Main userId=0 visible=false topActivity=null
            RootTask id=101 bounds=[0,0][1,1] displayId=5 userId=10
              taskId=201: org.smarttube.stable/.Main userId=10 visible=true topActivity=null
            RootTask id=102 bounds=[0,0][1,1] displayId=4 userId=0
              taskId=202: example.other/.Main userId=0 visible=true topActivity=ComponentInfo{org.smarttube.stable/.Main}
            """.trimIndent(),
        )
        assertEquals(102 to 4, ShellTasks.taskOn(roots, "org.smarttube.stable", 0))
        assertEquals(101 to 5, ShellTasks.taskOn(roots, "org.smarttube.stable", 10))
    }

    @Test
    fun malformedChildDisqualifiesItsWholeRoot() {
        val roots = ShellTasks.parse(
            """
            RootTask id=100 bounds=[0,0][1,1] displayId=0 userId=0
              taskId=200: org.smarttube.stable/.Main userId=0 visible=true topActivity=null
              taskId=201: <unknown>
            RootTask id=102 bounds=[0,0][1,1] displayId=4 userId=0
              taskId=202: example.other/.Main userId=0 visible=true topActivity=null
            """.trimIndent(),
        )
        assertEquals(listOf(102), roots.map { it.id })
    }

    @Test
    fun refusesRootsThatWouldMoveProtectedPackagesOrAnotherUser() {
        val allowed = ShellTask("org.smarttube.stable", "org.smarttube.stable", 0, true)
        val root = ShellRootTask(938, 0, 0, listOf(allowed))
        val policy = { pkg: String -> ShellPackagePolicy.mayControl(pkg, "app.mycar", systemApp = false, homeApp = false) }
        assertTrue(root.canMove(0, policy))
        assertFalse(root.canMove(10, policy))
        assertFalse(root.copy(tasks = listOf(allowed, allowed.copy(userId = 10))).canMove(0, policy))
        assertFalse(root.copy(tasks = listOf(allowed, allowed.copy(packageName = "app.mycar"))).canMove(0, policy))
        assertFalse(root.copy(tasks = listOf(allowed.copy(topPackage = "com.android.systemui"))).canMove(0, policy))
        assertFalse(root.copy(tasks = emptyList()).canMove(0, policy))
    }

    @Test
    fun refusesOwnSystemLauncherUnknownAndMalformedPackages() {
        val packageName = "org.smarttube.stable"
        fun allows(pkg: String, system: Boolean? = false, home: Boolean = false) =
            ShellPackagePolicy.mayControl(pkg, "app.mycar", system, home)

        assertTrue(allows(packageName))
        assertFalse(allows(packageName, system = true))
        assertFalse(allows(packageName, system = null))
        assertFalse(allows(packageName, home = true))
        for (refused in listOf("android", "app.mycar", "com.android.systemui", "com.autolink", "com.autolink.launcher",
            "-a", "org.smarttube;id", "org.smarttube\n", "org//smarttube", "org.smarttube/.Main")) {
            assertFalse(allows(refused), refused)
        }
    }
}
