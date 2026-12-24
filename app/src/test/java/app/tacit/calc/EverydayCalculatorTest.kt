package app.tacit.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EverydayCalculatorTest {

    private val calculator = Calculator()

    private fun value(input: String) = calculator.evaluate(input)?.display

    @Test
    fun splitsABillWithATip() {
        assertEquals("32.2", value("split 84 + 15% by 3"))
        assertEquals("25", value("split 100 between 4 people"))
        assertNull(value("split 100 by 0"))
    }

    @Test
    fun takesAPercentageOffAndMeasuresChange() {
        assertEquals("24", value("20% off 30"))
        assertEquals("-25%", value("change 80 to 60"))
        assertEquals("50%", value("change from -10 to -5"))
        assertNull(value("change 0 to 5"))
    }

    @Test
    fun summarisesAList() {
        assertEquals("20", value("avg 10 20 30"))
        assertEquals("7.5", value("median 12 9 1 6"))
        assertEquals("100", value("sum 15 25 60"))
        assertEquals("3", value("min 8 12 3"))
        assertEquals("12", value("max 8, 12, 3"))
        assertNull(value("max 8"))
    }
}
