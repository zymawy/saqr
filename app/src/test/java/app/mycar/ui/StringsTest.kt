package app.mycar.ui

import app.mycar.ui.i18n.ARABIC
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.tr
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StringsTest {
    private val literal = Regex("""(?<![.\w])(?:t|tr|k|w)\(\s*"((?:[^"\\$]|\\.)*)"""")

    /** Every literal passed to t(), tr(), k() or the formatter's w() in the UI sources. A method call such as Log.w("TAG") is not one. */
    private fun keysInSources(): Set<String> {
        val root = File("src/main/java/app/mycar")
        assertTrue(root.isDirectory, "Run from the :app module so the sources are found")
        return root.walkTopDown().filter { it.extension == "kt" && "i18n" !in it.path }
            .flatMap { file -> literal.findAll(file.readText()).map { it.groupValues[1].replace("\\u00b0", "°") } }
            .toSet()
    }

    @Test
    fun `every string the UI shows has Arabic`() {
        val keys = keysInSources()
        assertTrue(keys.size > 200, "Found only ${keys.size} keys, the scan is broken")
        assertEquals(emptyList(), keys.filter { it !in ARABIC }.sorted())
    }

    @Test
    fun `no Arabic entry is blank or unused`() {
        val keys = keysInSources()
        assertEquals(emptyList(), ARABIC.filterValues { it.isBlank() }.keys.toList())
        assertEquals(emptyList(), ARABIC.keys.filter { it !in keys }.sorted())
    }

    @Test
    fun `English is returned as is and unknown keys fall back to English`() {
        assertEquals("Home", tr("Home", Lang.EN))
        assertEquals("الرئيسية", tr("Home", Lang.AR))
        assertEquals("zzz not a key", tr("zzz not a key", Lang.AR))
    }
}
