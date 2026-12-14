package app.swoop.keyboard

import android.app.Application
import android.view.View
import app.kestrel.core.input.editor.FieldKind
import app.kestrel.core.input.glide.FutoStack
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The real keys view's letter keys, as the glide network sees them (normalised exactly like ShapeRescorer), must stay the model's QWERTY table: otherwise the FUTO decoder silently stops refining. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class GlideKeysLayoutTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()

    private fun check(widthDp: Int, numberRow: Boolean) {
        val v = KeysView(app)
        v.setField(FieldKind.TEXT, "⏎")
        v.numberRow = numberRow
        val px = (widthDp * app.resources.displayMetrics.density).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val k = v.glideKeys()
        assertNotNull("no glide keys at ${widthDp}dp", k)
        k!!
        val l = k.cx.min() - k.keyW / 2f; val t = k.cy.min() - k.keyH / 2f
        val w = k.cx.max() + k.keyW / 2f - l; val h = k.cy.max() + k.keyH / 2f - t
        val xy = FloatArray(52)
        for (i in 0 until 26) { xy[2 * i] = (k.cx[i] - l) / w; xy[2 * i + 1] = (k.cy[i] - t) / h }
        assertTrue("letter keys are not the QWERTY table at ${widthDp}dp numberRow=$numberRow: " + xy.joinToString(",") { "%.3f".format(it) }, FutoStack.isQwerty(xy))
    }

    @Test fun portraitTabletWidth() { check(565, false); check(565, true) }
    @Test fun landscapeTabletWidth() { check(916, false); check(916, true) }
    @Test fun narrowFloatingWidth() { check(320, false); check(320, true) }
}
