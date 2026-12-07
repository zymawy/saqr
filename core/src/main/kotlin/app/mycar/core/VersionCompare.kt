package app.mycar.core

object VersionCompare {
    private const val MAX_VERSION_NAME_LENGTH = 512
    private const val IDENTIFIERS = "[0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*"
    private val versionNamePattern = Regex("[vV]?([0-9]+(?:\\.[0-9]+)*)(?:-($IDENTIFIERS))?(?:\\+$IDENTIFIERS)?")

    private data class VersionName(val numbers: List<String>, val prerelease: List<String>)

    /**
     * Returns a negative value, zero, or a positive value as [left] sorts before, equal to, or after [right].
     * Missing numeric components are zero. Returns null for an invalid name or one longer than 512 characters.
     */
    fun compareNames(left: String, right: String): Int? {
        val first = parseName(left) ?: return null
        val second = parseName(right) ?: return null
        val componentCount = maxOf(first.numbers.size, second.numbers.size)
        for (index in 0 until componentCount) {
            val comparison = compareNumbers(first.numbers.getOrElse(index) { "0" }, second.numbers.getOrElse(index) { "0" })
            if (comparison != 0) return comparison
        }
        return comparePrereleases(first.prerelease, second.prerelease)
    }

    fun compareVersionCodes(left: Int, right: Int): Int = left.compareTo(right)

    private fun parseName(value: String): VersionName? {
        if (value.length > MAX_VERSION_NAME_LENGTH) return null
        val match = versionNamePattern.matchEntire(value.trim()) ?: return null
        return VersionName(
            numbers = match.groupValues[1].split('.'),
            prerelease = match.groups[2]?.value?.split('.') ?: emptyList(),
        )
    }

    private fun comparePrereleases(left: List<String>, right: List<String>): Int {
        if (left.isEmpty() || right.isEmpty()) return left.isEmpty().compareTo(right.isEmpty())

        for (index in 0 until minOf(left.size, right.size)) {
            val first = left[index]
            val second = right[index]
            val firstIsNumeric = first.all { it in '0'..'9' }
            val secondIsNumeric = second.all { it in '0'..'9' }
            val comparison = when {
                firstIsNumeric && secondIsNumeric -> compareNumbers(first, second)
                firstIsNumeric -> -1
                secondIsNumeric -> 1
                else -> first.compareTo(second)
            }
            if (comparison != 0) return comparison
        }
        return left.size.compareTo(right.size)
    }

    private fun compareNumbers(left: String, right: String): Int {
        val first = left.trimStart('0')
        val second = right.trimStart('0')
        val lengthComparison = first.length.compareTo(second.length)
        return if (lengthComparison == 0) first.compareTo(second) else lengthComparison
    }
}
