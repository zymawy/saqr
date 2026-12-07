package app.mycar.core

data class ShellTask(val packageName: String, val topPackage: String?, val userId: Int, val visible: Boolean)

data class ShellRootTask(val id: Int, val displayId: Int, val userId: Int, val tasks: List<ShellTask>) {
    fun canMove(user: Int, allowsPackage: (String) -> Boolean): Boolean =
        userId == user && tasks.isNotEmpty() && tasks.all {
            it.userId == user && allowsPackage(it.packageName) && (it.topPackage == null || allowsPackage(it.topPackage))
        }
}

object ShellTasks {
    private val root = Regex("""RootTask id=(\d+)\b.*\bdisplayId=(\d+)\b.*\buserId=(\d+)\b.*""")
    private val child = Regex("""taskId=\d+: ([^/\s]+)/\S+.*\buserId=(\d+)\b.*\bvisible=(true|false)\b.*""")
    private val top = Regex("""\btopActivity=ComponentInfo\{([^/\s]+)/[^}]+\}""")

    fun parse(output: String): List<ShellRootTask> = buildList {
        var header: MatchResult? = null
        val tasks = mutableListOf<ShellTask>()
        fun finish() {
            val (id, displayId, userId) = header?.groupValues?.drop(1)?.map { it.toIntOrNull() } ?: return
            if (id != null && displayId != null && userId != null && tasks.isNotEmpty()) {
                add(ShellRootTask(id, displayId, userId, tasks.toList()))
            }
        }
        for (line in output.lineSequence().map(String::trim)) {
            when {
                line.startsWith("RootTask ") -> {
                    finish()
                    tasks.clear()
                    header = root.matchEntire(line)
                }
                header != null && line.startsWith("taskId=") -> {
                    val parsed = parseChild(line)
                    if (parsed == null) header = null else tasks.add(parsed)
                }
            }
        }
        finish()
    }

    fun taskOn(roots: List<ShellRootTask>, packageName: String, userId: Int): Pair<Int, Int>? {
        fun ShellRootTask.matches(visibleOnly: Boolean) = this.userId == userId && tasks.any {
            it.userId == userId && (!visibleOnly || it.visible) &&
                (it.packageName == packageName || it.topPackage == packageName)
        }
        val root = roots.firstOrNull { it.matches(visibleOnly = true) }
            ?: roots.firstOrNull { it.matches(visibleOnly = false) }
        return root?.let { it.id to it.displayId }
    }

    fun foregroundRootOn(roots: List<ShellRootTask>, displayId: Int): ShellRootTask? =
        roots.singleOrNull { it.displayId == displayId && it.tasks.any { task -> task.visible } }

    private fun parseChild(line: String): ShellTask? {
        val (packageName, user, visible) = child.matchEntire(line)?.destructured ?: return null
        val topPackage = top.find(line)?.groupValues?.get(1)
        if ("topActivity=" in line && topPackage == null && "topActivity=null" !in line) return null
        return ShellTask(packageName, topPackage, user.toIntOrNull() ?: return null, visible == "true")
    }
}

object ShellPackagePolicy {
    private val packagePattern = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")

    fun isCandidate(packageName: String, ownPackage: String): Boolean =
        packageName.length <= 255 && packagePattern.matches(packageName) && packageName != ownPackage &&
            packageName != "com.android.systemui" &&
            packageName != "com.autolink" && !packageName.startsWith("com.autolink.")

    fun mayControl(packageName: String, ownPackage: String, systemApp: Boolean?, homeApp: Boolean): Boolean =
        isCandidate(packageName, ownPackage) && systemApp == false && !homeApp
}
