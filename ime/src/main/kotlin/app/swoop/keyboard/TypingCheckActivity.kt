package app.swoop.keyboard

import android.app.Activity
import android.app.AlertDialog
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import app.kestrel.core.input.glide.TypingLog
import app.kestrel.core.input.glide.TypingLog.Kind
import app.kestrel.core.input.glide.UserDictionary

/**
 * R50 (owner 2026-12-10): the typing check. The words typed with Swoop (glided or tapped), each with a tick or a cross for the keyboard's guess, so the problem words show. Press a word: what happened.
 * Press and hold a word: remove it from the keyboard's dictionary (the same block list as My dictionary, so it can be put back there). Opened from Settings only while the switch is on; with the switch off this
 * screen closes at once and the list does not exist (see [GlideHost.typingLog]).
 */
class TypingCheckActivity : Activity() {
    private lateinit var st: Settings
    private lateinit var u: Ui
    private lateinit var body: LinearLayout
    private var view = 0                      // 0 in order (as typed), 1 wrong ones (newest first), 2 by word
    private var scroll: ScrollView? = null
    private var toBottom = true               // the in-order view opens at the newest words
    private var limit = PAGE
    private var blocked: Set<String> = emptySet()

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(settingsTheme(Settings(this).theme))
        super.onCreate(savedInstanceState)
        title = getString(R.string.tc_title)
        st = Settings(this)
        u = Ui(this, st.accentColor, st.theme)
        body = CenteredColumn(this).apply { setPadding(u.dp(16f), u.dp(8f), u.dp(16f), u.dp(40f)) }
        val frame = FrameLayout(this).apply { centered(body) }
        val sv = ScrollView(this).apply { addView(frame); setBackgroundColor(u.bg); isFillViewport = true; clipToPadding = false }
        if (Build.VERSION.SDK_INT >= 30) sv.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom); insets
        }
        scroll = sv
        setContentView(sv)
        window.statusBarColor = u.bg; window.navigationBarColor = u.bg
        sv.systemUiVisibility = if (u.dark) 0 else (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or (if (Build.VERSION.SDK_INT >= 26) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0))
    }

    /** The one list of this process, or null when the switch is off (then this screen has nothing to show and closes). */
    private fun log(): TypingLog? = Engine.host(this).typingLog(Settings(this).typingCheck)

    override fun onResume() {
        super.onResume()
        val l = log() ?: run { finish(); return }
        // R67: with no keyboard running yet the saved list is still being read: the screen is drawn when it is in (it said "0 words" and used up its one jump to the newest words). The disk thread does one thing after another, so this comes after that read.
        if (l.isLoaded) draw() else Io.exec { Io.ui { if (!isDestroyed) draw() } }
    }

    /** The list now, and once more with the removed words crossed out (their own small file: the word list and the language model are not needed for that). */
    private fun draw() {
        render()
        Engine.host(this).engine.dictionarySnapshot { _, b -> Io.ui { if (!isDestroyed) { blocked = b.toSet(); render() } } }
    }

    private fun render() {
        val l = log() ?: run { finish(); return }
        body.removeAllViews()
        body.addView(u.label(getString(R.string.tc_title), 26f, u.text, true).apply { setPadding(u.dp(4f), u.dp(16f), u.dp(4f), u.dp(4f)) })
        body.addView(u.label(getString(R.string.tc_intro), 14f, u.muted).apply { setPadding(u.dp(4f), 0, u.dp(4f), u.dp(12f)) })
        val sum = l.summary()
        body.addView(u.label(getString(R.string.tc_summary, sum.total, sum.right, sum.wrong), 15f, u.accent, true).apply { setPadding(u.dp(4f), 0, u.dp(4f), u.dp(2f)) })
        body.addView(u.label(getString(R.string.tc_summary2, sum.glidesRight, sum.glides, sum.tapsRight, sum.taps), 13f, u.muted).apply { setPadding(u.dp(4f), 0, u.dp(4f), u.dp(10f)) })
        val tabs = u.card()
        tabs.addView(u.choiceRow("Show", null, listOf(getString(R.string.tc_view_order), getString(R.string.tc_view_wrong), getString(R.string.tc_view_words)), view) { view = it; limit = PAGE; toBottom = it == 0; render() })
        body.addView(tabs)

        val card = u.card()
        var shown = 0; var total = 0
        if (view == 0) {
            val all = l.snapshot(); total = all.size
            val from = maxOf(0, total - limit); shown = total - from
            if (from > 0) card.rowOf(u.actionRow(getString(R.string.tc_earlier), null) { limit += PAGE; render() })
            if (total > 0) card.rowOf(u.note(getString(R.string.tc_legend)))
            for (block in TypingLog.blocks(all.subList(from, total))) {
                card.rowOf(u.label(getString(R.string.tc_time_marker, approxTime(block[0].time), block.size), 13f, u.accent, true).apply { setPadding(u.dp(16f), u.dp(14f), u.dp(16f), u.dp(2f)) })
                val flow = FlowLayout(this, u.dp(6f)).apply { setPadding(u.dp(12f), u.dp(4f), u.dp(12f), u.dp(8f)) }
                for (e in block) { flow.addView(chip(e, all)) }
                card.rowOf(flow)
            }
            if (total == 0) card.rowOf(u.note(getString(R.string.tc_empty)))
            body.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = u.dp(12f) })
            renderTools(l)
            if (toBottom) { toBottom = false; scroll?.post { scroll?.fullScroll(View.FOCUS_DOWN) } }
            return
        }
        if (view == 2) {
            val words = l.perWord(); total = words.size
            for (w in words.take(limit)) { card.rowOf(wordRow(l, w)); shown++ }
        } else {
            val all = l.snapshot().asReversed().let { if (view == 1) it.filter { e -> e.wrong } else it }; total = all.size
            for (e in all.take(limit)) { card.rowOf(entryRow(e)); shown++ }
        }
        if (total == 0) card.rowOf(u.note(getString(if (sum.total == 0) R.string.tc_empty else R.string.tc_empty_wrong)))
        if (total > shown) card.rowOf(u.actionRow(getString(R.string.tc_more), null) { limit += PAGE; render() })
        body.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = u.dp(12f) })

        renderTools(l)
    }

    private fun renderTools(l: TypingLog) {
        val tools = u.card()
        tools.rowOf(u.actionRow(getString(R.string.tc_clear), getString(R.string.tc_clear_sum), danger = true) {
            AlertDialog.Builder(this).setTitle(R.string.tc_clear_ask).setMessage(R.string.tc_clear_ask_note)
                .setPositiveButton(R.string.tc_clear_yes) { _, _ -> l.clear(); l.flush(); Toast.makeText(this, R.string.tc_cleared, Toast.LENGTH_SHORT).show(); render() }
                .setNegativeButton(android.R.string.cancel, null).show()
        })
        body.addView(tools, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = u.dp(12f) })
        body.addView(u.label(getString(R.string.tc_private), 13f, u.muted).apply { setPadding(u.dp(8f), u.dp(12f), u.dp(8f), 0) })
    }

    /** "3:40 PM", or with the day when it was not today: rounded to five minutes, because the time of a stretch of typing is only approximate. */
    private fun approxTime(t: Long): String {
        val r = (t + 150_000L) / 300_000L * 300_000L
        val flags = DateUtils.FORMAT_SHOW_TIME or (if (DateUtils.isToday(r)) 0 else (DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH))
        return DateUtils.formatDateTime(this, r, flags)
    }

    /** One typed word in the running text: tinted green when the guess was right, red with a cross when wrong, grey when not judged. */
    private fun chip(e: TypingLog.Entry, all: List<TypingLog.Entry>): View {
        val tint = when (e.verdict) { TypingLog.VERDICT_RIGHT -> (RIGHT and 0x00FFFFFF) or 0x40000000; TypingLog.VERDICT_WRONG -> (u.danger and 0x00FFFFFF) or 0x55000000; else -> u.chipBg }
        val shownWord = if (e.wrong) "\u2717 " + e.word else e.word
        return u.label(shownWord, 16f, if (e.word in blocked) u.muted else u.text).apply {
            if (e.word in blocked) paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
            setPadding(u.dp(10f), u.dp(6f), u.dp(10f), u.dp(6f)); minHeight = u.dp(36f); gravity = Gravity.CENTER_VERTICAL
            background = u.ripple(u.shape(tint, 10f), 10f)
            isClickable = true; isFocusable = true; isLongClickable = true
            contentDescription = "${e.word}, ${verdictName(e.verdict)}"
            setOnClickListener { say(e, all.indexOf(e).let { i -> if (i < 0) null else TypingLog.context(all, i) }) }
            setOnLongClickListener { removeDialog(e.word, e.guess); true }
        }
    }

    private fun LinearLayout.rowOf(v: View) { with(u) { row(v) } }

    private fun badge(verdict: Int): TextView = u.label(when (verdict) { TypingLog.VERDICT_RIGHT -> "✓"; TypingLog.VERDICT_WRONG -> "✗"; else -> "–" }, 22f,
        when (verdict) { TypingLog.VERDICT_RIGHT -> RIGHT; TypingLog.VERDICT_WRONG -> u.danger; else -> u.muted }, true).apply { gravity = Gravity.CENTER; minWidth = u.dp(32f) }

    private fun wordLabel(word: String): TextView = u.label(word, 17f, if (word in blocked) u.muted else u.text).apply {
        if (word in blocked) paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
    }

    private fun shell(verdict: Int, word: String, meta: String, desc: String, click: () -> Unit, long: () -> Unit): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = u.dp(56f); setPadding(u.dp(12f), u.dp(8f), u.dp(12f), u.dp(8f))
        background = u.ripple(null); isClickable = true; isFocusable = true; isLongClickable = true
        addView(badge(verdict), LinearLayout.LayoutParams(u.dp(36f), ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(wordLabel(word))
            addView(u.label(meta, 13f, u.muted).apply { setPadding(0, u.dp(2f), 0, 0) })
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        setOnClickListener { click() }
        setOnLongClickListener { long(); true }
        contentDescription = desc
    }

    private fun verdictName(v: Int) = getString(when (v) { TypingLog.VERDICT_RIGHT -> R.string.tc_right; TypingLog.VERDICT_WRONG -> R.string.tc_wrong; else -> R.string.tc_nojudge })

    private fun entryRow(e: TypingLog.Entry): View {
        val ago = DateUtils.getRelativeTimeSpanString(e.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
        return shell(e.verdict, e.word, meta(e) + " · " + ago, "${e.word}, ${verdictName(e.verdict)}. ${meta(e)}", { say(e) }, { removeDialog(e.word, e.guess) })
    }

    private fun wordRow(l: TypingLog, w: TypingLog.WordStat): View {
        val meta = getString(R.string.tc_word_row, w.wrong, w.total)
        val v = if (w.wrong > 0) TypingLog.VERDICT_WRONG else TypingLog.VERDICT_RIGHT
        return shell(v, w.word, meta, "${w.word}. $meta", {
            val lines = l.of(w.word).take(6).joinToString("\n\n") { sentence(it) }
            AlertDialog.Builder(this).setTitle(getString(R.string.tc_word_title, w.word, w.total, w.wrong)).setMessage(lines).setPositiveButton(R.string.tc_close, null).show()
        }, { removeDialog(w.word, w.lastGuess) })
    }

    private fun meta(e: TypingLog.Entry): String = when (e.kind) {
        Kind.GLIDE_KEPT -> getString(R.string.tc_meta_glide_kept)
        Kind.GLIDE_PICKED -> getString(R.string.tc_meta_glide_picked, e.guess ?: "")
        Kind.GLIDE_DELETED -> if (e.guess != null) getString(R.string.tc_meta_glide_deleted_guess, e.guess) else getString(R.string.tc_meta_glide_deleted)
        Kind.GLIDE_REVISED -> getString(R.string.tc_meta_glide_revised, e.guess ?: "")
        Kind.TAP_KNOWN -> getString(R.string.tc_meta_tap_known)
        Kind.TAP_UNKNOWN -> getString(R.string.tc_meta_tap_unknown)
        Kind.TAP_FIX_KEPT -> getString(R.string.tc_meta_tap_fix_kept, e.guess ?: "")
        Kind.TAP_FIX_UNDONE -> getString(R.string.tc_meta_tap_fix_undone, e.guess ?: "")
        Kind.TAP_PICKED -> if (e.guess != null) getString(R.string.tc_meta_tap_picked_fix, e.guess) else getString(R.string.tc_meta_tap_picked)
        else -> getString(R.string.tc_meta_tap_unjudged)
    }

    /** One sentence for what happened to this word (plain words). */
    private fun sentence(e: TypingLog.Entry): String {
        val g = e.guess ?: ""
        val id = when (e.kind) {
            Kind.GLIDE_KEPT -> R.string.tc_say_glide_kept
            Kind.GLIDE_PICKED -> R.string.tc_say_glide_picked
            Kind.GLIDE_DELETED -> if (e.guess != null) R.string.tc_say_glide_deleted_guess else R.string.tc_say_glide_deleted
            Kind.GLIDE_REVISED -> R.string.tc_say_glide_revised
            Kind.TAP_KNOWN -> R.string.tc_say_tap_known
            Kind.TAP_UNKNOWN -> R.string.tc_say_tap_unknown
            Kind.TAP_FIX_KEPT -> R.string.tc_say_tap_fix_kept
            Kind.TAP_FIX_UNDONE -> R.string.tc_say_tap_fix_undone
            Kind.TAP_PICKED -> if (e.guess != null) R.string.tc_say_tap_picked_fix else R.string.tc_say_tap_picked
            else -> R.string.tc_say_tap_unjudged
        }
        return getString(id, e.word, g)
    }

    private fun say(e: TypingLog.Entry, ctx: Triple<List<String>, String, List<String>>? = null) {
        val verdict = verdictName(e.verdict)
        val around = if (ctx == null || (ctx.first.isEmpty() && ctx.third.isEmpty())) "" else "\n\n" + getString(R.string.tc_context, (ctx.first + listOf("[" + ctx.second + "]") + ctx.third).joinToString(" "))
        AlertDialog.Builder(this).setTitle("“${e.word}” · $verdict").setMessage(sentence(e) + around).setPositiveButton(R.string.tc_close, null)
            .setNeutralButton(getString(R.string.tc_remove_word, e.word)) { _, _ -> remove(e.word) }.show()
    }

    /** Press and hold: pick which word leaves the keyboard (the word itself, and the wrong guess when there was one). */
    private fun removeDialog(word: String, guess: String?) {
        val options = listOfNotNull(word, guess).distinct()
        val b = AlertDialog.Builder(this).setTitle(R.string.tc_remove_title)
        if (options.size == 1) b.setMessage(getString(R.string.tc_remove_msg)).setPositiveButton(getString(R.string.tc_remove_word, options[0])) { _, _ -> remove(options[0]) }
        else b.setItems(options.map { getString(R.string.tc_remove_word, it) }.toTypedArray()) { _, i -> remove(options[i]) }
        b.setNegativeButton(R.string.tc_close, null).show()
    }

    private fun remove(word: String) {
        val w = UserDictionary.blockKey(word)                  // (R67: with its apostrophe: "don't" is taken out, not "dont")
        if (w == null) { Toast.makeText(this, R.string.dict_letters_only, Toast.LENGTH_SHORT).show(); return }
        if (w in blocked) { Toast.makeText(this, getString(R.string.tc_already_removed, w), Toast.LENGTH_SHORT).show(); return }
        Engine.host(this).engine.blockWord(w) {
            Engine.host(this).engine.dictionarySnapshot { _, b -> Io.ui { blocked = b.toSet(); Toast.makeText(this, getString(R.string.dict_removed, w), Toast.LENGTH_SHORT).show(); render() } }
        }
    }

    /** Lays its children out like words in a paragraph: left to right, a new line when one does not fit. */
    private class FlowLayout(context: android.content.Context, private val gap: Int) : ViewGroup(context) {
        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            val avail = MeasureSpec.getSize(widthSpec) - paddingLeft - paddingRight
            var x = 0; var y = 0; var rowH = 0
            for (i in 0 until childCount) {
                val c = getChildAt(i); if (c.visibility == GONE) continue
                c.measure(MeasureSpec.makeMeasureSpec(avail, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
                if (x > 0 && x + c.measuredWidth > avail) { x = 0; y += rowH + gap; rowH = 0 }
                x += c.measuredWidth + gap; rowH = maxOf(rowH, c.measuredHeight)
            }
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), y + rowH + paddingTop + paddingBottom)
        }
        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val avail = r - l - paddingLeft - paddingRight
            var x = 0; var y = 0; var rowH = 0
            for (i in 0 until childCount) {
                val c = getChildAt(i); if (c.visibility == GONE) continue
                if (x > 0 && x + c.measuredWidth > avail) { x = 0; y += rowH + gap; rowH = 0 }
                c.layout(paddingLeft + x, paddingTop + y, paddingLeft + x + c.measuredWidth, paddingTop + y + c.measuredHeight)
                x += c.measuredWidth + gap; rowH = maxOf(rowH, c.measuredHeight)
            }
        }
    }

    private companion object {
        const val PAGE = 200
        const val RIGHT = 0xFF2BE37A.toInt()
    }
}
