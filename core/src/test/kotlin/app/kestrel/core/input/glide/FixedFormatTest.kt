package app.kestrel.core.input.glide

import java.util.Locale
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/** R54: the fast number writer of the learned-words file must give exactly the text String.format gave, for every kind of value it meets. */
class FixedFormatTest {
    private fun check(v: Float) {
        assertEquals("f2 of ${java.lang.Float.floatToRawIntBits(v)}", String.format(Locale.ROOT, "%.2f", v), PersonalModel.f2(v))
        assertEquals("f3 of ${java.lang.Float.floatToRawIntBits(v)}", String.format(Locale.ROOT, "%.3f", v), PersonalModel.f3(v))
    }

    @Test fun oneDecimalMatchesStringFormat() {
        fun one(v: Float) = assertEquals("f1 of ${java.lang.Float.floatToRawIntBits(v)}", String.format(Locale.ROOT, "%.1f", v), PersonalModel.f1(v))
        for (v in floatArrayOf(0f, -0f, 0.05f, 0.15f, 0.25f, 0.35f, 0.75f, 0.95f, 9.95f, 99.95f, -0.04f, -0.05f, -1.25f, 599.95f, 1e9f, Float.NaN, Float.NEGATIVE_INFINITY, Float.MIN_VALUE)) one(v)
        val rnd = Random(69)
        repeat(100_000) {
            one(when (it % 4) {
                0 -> rnd.nextFloat() * 1100f                                 // touch points on the screen
                1 -> rnd.nextInt(20_000) / 20f                               // x.x5 and its neighbours
                2 -> -rnd.nextFloat() * 1100f
                else -> java.lang.Float.intBitsToFloat(rnd.nextInt())
            })
        }
    }

    @Test fun matchesStringFormat() {
        val fixed = floatArrayOf(0f, -0f, 0.005f, 0.0049999f, 0.125f, 0.375f, 2.5f, 0.0625f, 0.0005f, 1.005f, 9.995f, 99.995f, 0.995f, 1f, 100_000f, 999_999.94f, 1e9f, 3.4e38f,
            -1.5f, -0.001f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.MIN_VALUE, 1e-30f, 123456.789f)
        for (v in fixed) check(v)
        with(PersonalModel) { for (v in fixed) { assertEquals(f2(v), StringBuilder().num(v, 100L).toString()); assertEquals(f3(v), StringBuilder().num(v, 1000L).toString()) } }
        val rnd = Random(54)
        repeat(200_000) {
            val v = when (it % 4) {
                0 -> rnd.nextFloat() * 10f
                1 -> rnd.nextFloat() * 100_000f
                2 -> java.lang.Float.intBitsToFloat(rnd.nextInt())          // any bit pattern at all
                else -> (rnd.nextInt(2_000_000) / 16f)                      // exact halves, quarters, eighths and sixteenths: the ties
            }
            check(v)
            with(PersonalModel) { assertEquals(f2(v), StringBuilder().num(v, 100L).toString()); assertEquals(f3(v), StringBuilder().num(v, 1000L).toString()) }
        }
    }
}
