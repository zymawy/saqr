package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VersionCompareTest {
    @Test
    fun `major minor and patch components compare numerically without overflow`() {
        assertBefore("1.2.9", "1.2.10")
        assertBefore("1.9.99", "1.10.0")
        assertBefore("1.999.999", "2.0.0")
        assertBefore("9223372036854775808.0.0", "9223372036854775809.0.0")
    }

    @Test
    fun `prerelease identifiers follow semantic precedence`() {
        val sorted = listOf(
            "1.2.3-0", "1.2.3-alpha", "1.2.3-alpha.1", "1.2.3-alpha.beta",
            "1.2.3-beta", "1.2.3-beta.2", "1.2.3-beta.11", "1.2.3-rc.1", "1.2.3",
        )

        for ((earlier, later) in sorted.zipWithNext()) assertBefore(earlier, later)
    }

    @Test
    fun `GitHub tag prefix missing components and build metadata do not affect precedence`() {
        assertEquals(0, VersionCompare.compareNames(" v1.2+build.37 ", "1.2.0+other.sha"))
        assertEquals(0, VersionCompare.compareNames("V1.2.3-beta+ci.1", "1.2.3-beta+ci.2"))
    }

    @Test
    fun `malformed tags are not comparable`() {
        for (invalid in listOf("", "latest", "1..2", "1.2.3-", "v1.2.3-rc..1", "1.2.3+", "1".repeat(513))) {
            assertNull(VersionCompare.compareNames("1.2.3", invalid), "Unexpectedly compared an invalid tag")
            assertNull(VersionCompare.compareNames(invalid, "1.2.3"), "Unexpectedly compared an invalid tag")
        }
    }

    @Test
    fun `F Droid version codes compare as integers`() {
        assertTrue(VersionCompare.compareVersionCodes(9, 10) < 0)
        assertEquals(0, VersionCompare.compareVersionCodes(10, 10))
        assertTrue(VersionCompare.compareVersionCodes(Int.MAX_VALUE, 10) > 0)
    }

    private fun assertBefore(earlier: String, later: String) {
        assertTrue(assertNotNull(VersionCompare.compareNames(earlier, later)) < 0, "$earlier should precede $later")
        assertTrue(assertNotNull(VersionCompare.compareNames(later, earlier)) > 0, "$later should follow $earlier")
    }
}
