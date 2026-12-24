package app.tacit.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileFilterTest {

    @Test
    fun readsSizeAndAgeFiltersBesideTerms() {
        val query = FileMatcher.parse("report ext:pdf min:100k max:1.5m newer:7d")
        assertEquals(listOf("report"), query.terms)
        assertEquals("pdf", query.extension)
        assertEquals(102_400L, query.minSize)
        assertEquals(1_572_864L, query.maxSize)
        assertEquals(604_800_000L, query.newerThanMs)
    }

    @Test
    fun ignoresAFilterThatIsStillBeingTyped() {
        val query = FileMatcher.parse("min: newer:soon")
        assertEquals(emptyList<String>(), query.terms)
        assertNull(query.minSize)
        assertNull(query.newerThanMs)
    }

    private val day = 86_400_000L
    private val now = 100 * day

    private fun names(query: String): List<String> {
        val builder = TableBuilder()
        val root = builder.directory("/storage/emulated/0/Download")
        builder.add("Old big.pdf", root, 5_000_000L, now - 30 * day)
        builder.add("New small.pdf", root, 1_000L, now - day)
        builder.add("New big.pdf", root, 5_000_000L, now - 2 * day)
        builder.add("Folder/", root, 0L, now)
        return FileMatcher.search(builder.snapshot(), query, 10, now) { false }.map { it.name }
    }

    @Test
    fun filtersBySizeAndAgeWithNewestFirst() {
        assertEquals(listOf("New big.pdf", "Old big.pdf"), names("min:1m"))
        assertEquals(listOf("New small.pdf", "New big.pdf"), names("ext:pdf newer:7d"))
        assertEquals(listOf("New small.pdf"), names("max:2k"))
        assertEquals(listOf("New big.pdf"), names("new min:1m newer:7d"))
    }
}
