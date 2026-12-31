package app.swoop.keyboard

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import app.kestrel.core.input.editor.FieldKind

/**
 * The launcher screen and the keyboard's settings (method.xml settingsActivity). Top to bottom: where Swoop stands (switched on? chosen?), a live copy of the keyboard that follows every change made below it,
 * then the settings in groups: Typing, Learning, Layout and look, Feel, and Help. Programmatic Views only (no XML, no AndroidX); the building blocks are in [Ui]. Changes are saved the moment they are made and
 * reach the real keyboard the next time a text box is tapped.
 */
class SetupActivity : Activity() {
    private lateinit var st: Settings
    private lateinit var ui: Ui
    private lateinit var flow: KeyboardFlow
    private var scroll: ScrollView? = null
    private var preview: KeyboardRoot? = null
    private var hero: LinearLayout? = null
    private var learnedLine: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(settingsTheme(Settings(this).theme))
        super.onCreate(savedInstanceState)
        CrashLog.install(applicationContext)
        title = getString(R.string.setup_title)
        st = Settings(this)
        flow = KeyboardFlow(this, Engine.host(this), object : KeyboardFlow.Host {
            override fun say(message: String) { Toast.makeText(this@SetupActivity, message, Toast.LENGTH_LONG).show() }
            override fun ask(title: String, message: String, yes: String, no: String, result: (Boolean) -> Unit) {
                if (isFinishing || isDestroyed) { result(false); return }
                AlertDialog.Builder(this@SetupActivity).setTitle(title).setMessage(message)
                    .setPositiveButton(yes) { _, _ -> result(true) }.setNegativeButton(no) { _, _ -> result(false) }.show()
            }
        })
        if (SpeedUp.needed(this)) { val app = applicationContext; SpeedUp.later(app) { compiled -> if (compiled) FreshStart.want(app) } }     // a first install: nothing of ours runs before this screen does
        flow.onLearnedChanged = { refreshLearned() }                                                // R55: after a forget or an import has really landed (it used to refresh before the person even confirmed)
        build()
        // R24a: the emulator check (net-probe) starts THIS exported screen with probe=true and it hands on to the Diagnostics connection test; a debug build only
        // (adb cannot start the non-exported Diagnostics screen itself); an installed release ignores the extra
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0 && intent?.getBooleanExtra("probe", false) == true) {
            startActivity(Intent(this, DiagnosticsActivity::class.java).putExtra("probe", true).putExtra("probe_delay", intent.getIntExtra("probe_delay", 0)))
        }
    }

    /** (Re)builds the whole screen: the first time, and again when the colours change. */
    private fun build() {
        val keepAt = scroll?.scrollY ?: 0
        ui = Ui(this, st.accentColor, st.theme)
        val u = ui
        val col = CenteredColumn(this).apply { setPadding(u.dp(16f), u.dp(8f), u.dp(16f), u.dp(40f)) }

        // ---- where Swoop stands
        val h = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        hero = h
        col.addView(h, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = u.dp(8f) })

        // ---- the live keyboard
        col.addView(u.sectionTitle("Try it"))
        val tryCard = u.card()
        tryCard.addView(u.note("This is the real keyboard, drawn with your settings. Tap, slide over the letters to see the trail, and change anything below to watch it change here."))
        val root = KeyboardRoot(this).also { r -> r.previewOnly = true; r.keys.setGlideEnabled(true); r.keys.setField(FieldKind.TEXT, "⏎"); r.applySettings(st) }
        preview = root
        tryCard.addView(root, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = u.dp(6f); rightMargin = u.dp(6f); bottomMargin = u.dp(6f) })
        with(u) {
            tryCard.row(EditText(this@SetupActivity).apply {
                hint = "Tap here to type with your real keyboard"; setHintTextColor(u.muted); setTextColor(u.text); minLines = 2
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                background = null; setPadding(u.dp(16f), u.dp(14f), u.dp(16f), u.dp(14f))
            })
        }
        col.addView(tryCard)

        // ---- typing
        col.addView(u.sectionTitle("Typing"))
        val typing = u.card()
        with(u) {
            typing.row(switchRow("Glide typing", "Slide your finger over the letters to type a word.", st.glide) { change(Prefs.GLIDE, it) })
            typing.row(switchRow("Glide trail", "A glowing line follows your finger while you glide. Turn it off for no line at all: the word still types.", st.trail) { change(Prefs.TRAIL, it) })
            typing.row(switchRow("Next word after a glide", "After a glide the middle box above the keys is the word that probably comes next (tap it to add it); the boxes at its sides are other words your glide may have meant, and replace the glided word. Off: the three boxes are all guesses for the glide.", st.glideNextWord) { change(Prefs.GLIDE_NEXT, it) })
            typing.row(switchRow("Fix the word before", "After a glide, the next glided word can show that the word before it was another look-alike (\"form\" and \"from\"): then that word is swapped, as if you had tapped it in the strip. It only does this when the next word makes the other reading clearly likelier, and it never swaps an everyday word (to, and, the, make) for a much rarer one (yo, ave, Maggie), whatever the next word says. Tested on real swipes: about thirteen words fixed for each one spoiled. Off: a glided word is never changed by the next one.", st.reviseBefore) { change(Prefs.REVISE_PREV, it) })
            typing.row(switchRow("Smarter glide reading", "When the keyboard is not sure which word you glided, a small trained model takes a second look at your finger's path and timing. Tested on thousands of real swipes it put the right word first about 4 or 5 more times in 100 (for example 95 instead of 90). It runs on this device only; nothing is sent anywhere. It turns itself off if it is ever too slow. Off: glides are read as before.", st.shapeModel) { change(Prefs.SHAPE_MODEL, it) })
            typing.row(note("Swoop is powered by \"FUTO Swipe\" technology. The glide models come from FUTO's open release and are used under the FUTO Model Weights License 1.0; Swoop only converted the model files to its own file format (the numbers are unchanged). Swoop is not made by, endorsed by or connected to FUTO."))
            typing.row(switchRow("Word suggestions", "Words appear above the keys while you tap, even with glide typing off. Tap one to use it.", st.suggest) { change(Prefs.SUGGEST, it) })
            typing.row(switchRow("Fix typos automatically", "Swaps an obvious typo for the right word when you press space. Backspace right away puts your word back, and it is never changed again.", st.autoFix) { change(Prefs.AUTOFIX, it) })
            typing.row(switchRow("Capital I", "Types i, i'm and i'll as I, I'm and I'll.", st.capitalizeI) { change(Prefs.CAPI, it) })
            typing.row(switchRow("Capital letters", "The first letter after a full stop, ? or ! is a capital, and so is the first letter of a sentence where the app asks for it.", st.autoCaps) { change(Prefs.AUTOCAPS, it) })
            typing.row(switchRow("Emoji in the suggestions", "When you type a word that has an emoji, such as clown, the emoji shows among the suggested words. Tap it to swap the word for the emoji.", st.emojiSuggestions) { change(Prefs.EMOJI_SUGGEST, it) })
            typing.row(switchRow("Space after punctuation", "Adds the space for you when a letter follows a comma, full stop, ? or !, and takes back a space you typed just before a comma, full stop, ? or !. Not in addresses, numbers or abbreviations.", st.autoSpace) { change(Prefs.AUTOSPACE, it) })
            typing.row(switchRow("Double space for a full stop", "Press space twice to end a sentence with a full stop.", st.doubleSpace) { change(Prefs.DOUBLESPACE, it) })
            typing.row(switchRow("Easier erase after a glide", "Right after a glided word, a tap on the lower half of L or K counts as erase, for a thumb that reached for erase and landed a little high. A glide that starts on L or K is never changed.", st.eraseReach) { change(Prefs.ERASE_REACH, it) })
            typing.row(switchRow("Slide on the space bar", "Move the text cursor by sliding your finger along the space bar.", st.spaceSlide) { change(Prefs.SPACESLIDE, it) })
        }
        col.addView(typing)

        // ---- dictionary and clipboard
        col.addView(u.sectionTitle("Dictionary and clipboard"))
        val dict = u.card()
        with(u) {
            dict.row(actionRow("My dictionary", "Add words the keyboard should know, and take back words you removed. A word you add is offered when you glide its pattern; a word you remove is never offered again.") { startActivity(Intent(this@SetupActivity, DictionaryActivity::class.java)) })
            dict.row(switchRow("Suggest copied text", "What you just copied shows as the first box above the keyboard, with a small clipboard: tap it to paste. It goes away after five minutes, or when you type. In a password box, or for a copy a password manager marked secret, it shows dots and still pastes.", st.suggestCopied) { change(Prefs.CLIP_SUGGEST, it) })
            dict.row(switchRow("Clipboard history", "The clipboard icon at the top of the keyboard keeps what you copy for an hour. Pin an item to keep it. It stays on this device.", st.clipboardHistory) { change(Prefs.CLIPBOARD, it) })
            dict.row(switchRow("Translate icon", "Shows the translate icon at the top of the keyboard. This is the only thing in the keyboard that uses the internet, and only when you switch translating on there.", st.translateEnabled) { change(Prefs.TRANSLATE, it) })
        }
        col.addView(dict)

        // ---- learning
        col.addView(u.sectionTitle("Learning"))
        val learn = u.card()
        with(u) {
            learn.row(switchRow("Learn from my typing", "Remembers your words, the words you use together and the corrections you make, in every app. It stays on this device.", st.learn) { change(Prefs.LEARN, it) })
            val line = label("", 13f, accent, true).apply { setPadding(dp(16f), dp(12f), dp(16f), dp(12f)); text = "Reading what it knows…" }
            learnedLine = line
            learn.row(line)
            learn.row(note("Nothing is learned in password boxes, or in apps that ask for private typing."))
            learn.row(switchRow("Typing check", "Keeps a private list of the last 5000 words and numbers you type, glided or tapped, and whether the keyboard guessed each one right, so you can see which words it gets wrong. It also keeps them in private browser tabs, but never in password boxes. It stays on this device. Turn it off and the list is deleted and nothing more is saved.", st.typingCheck) { on -> changeTypingCheck(on) })
            if (st.typingCheck) learn.row(actionRow("See my typed words", "Tick or cross for each word. Press a word to see what happened; press and hold it to remove it from the keyboard.") { startActivity(Intent(this@SetupActivity, TypingCheckActivity::class.java)) })
            learn.row(actionRow("My e-mail addresses", "Type your addresses once: they show above the keys in every e-mail box, and the keyboard finishes an address after the @ (outlook.com, gmail.com, proton.me ...).") { startActivity(Intent(this@SetupActivity, EmailsActivity::class.java)) })
            learn.row(switchRow("E-mail addresses", "Remembers the e-mail addresses you type (never one you paste or fill in from a password manager) and offers them above the keys in e-mail boxes. They stay on this device and are not in the export.", st.emailSuggestions) { change(Prefs.EMAIL_SUGGEST, it) })
            learn.row(actionRow("Forget my e-mail addresses", "Deletes only the saved e-mail addresses. Your words and corrections stay.") { flow.forgetEmailsNow() })
            learn.row(actionRow("Export what it learned", "Saves one plain-text file in Downloads. It lists your words: keep it private.") { flow.exportNow() })
            learn.row(actionRow("Import what it learned", "Adds a file to what is learned, including the file the Kestrel browser exported.") { flow.importFromFile() })
            learn.row(actionRow("Forget where my thumb lands", "Clears only the learned thumb habit and touch plane (how the keyboard shifts your glides). Your words, pairs and corrections stay. Try it if the keyboard keeps reading clear glides wrongly.") { flow.forgetThumbNow() })
            learn.row(actionRow("Forget what it learned", "Deletes your words, pairs, corrections and e-mail addresses from this device.", danger = true) { flow.forgetNow() })   // (R55: the line refreshes when the forget has landed)
        }
        col.addView(learn)

        // ---- layout and look
        col.addView(u.sectionTitle("Layout and look"))
        val look = u.card()
        with(u) {
            look.row(switchRow("Number row", "Off: the digits are the small numbers on the top row (hold a key to type one). On: a row of digits above the letters.", st.numberRow) { change(Prefs.NUMBERROW, it) })
            look.row(switchRow("Hide the letters", "Draws nothing in the key area: one solid blank panel. The keys are still there and still type the letters they always did, so you can type by feel with nothing showing.", st.hideLetters) { change(Prefs.HIDE_LETTERS, it) })
            look.row(switchRow("Floating keyboard", "Shows a glowing bar on top of the keyboard. Press and hold it, then drag, to lift the keyboard off the bottom and move it anywhere. Drag a corner to resize it; double-tap the bar to dock it again.", st.floatEnabled) { change(Prefs.FLOAT_ON, it) })
            look.row(switchRow("Keyboard-switch key", "A globe key at the left of the space bar. Without it, press and hold the space bar to switch keyboards.", st.showGlobe) { change(Prefs.GLOBE, it) })
            look.row(note("Symbols: tap ?123 at the bottom left; after one symbol you are back on the letters. Or press and hold the full stop or the comma to open a grid of symbols, slide to one and let go."))
            look.row(note("Resize the keyboard when it sits at the bottom: pinch the glowing bar with two fingers to make it narrower, or drag an arrow at either end of the bar like a corner (sideways = narrower or wider, up = taller, down = shorter). Drag the bar sideways to move it. Tap Full size (or double-tap the bar) to get the normal size back."))
            look.row(actionRow("Make the keyboard full size again", null) { st.saveDock(1000, 500, 1000); preview?.applySettings(st) })
            look.row(choiceRow("Key height", null, Settings.KEY_HEIGHTS, st.keyHeight) { change(Prefs.KEYHEIGHT, it) })
            look.row(choiceRow("Colours", "Dark is the look of the photo this keyboard is modelled on. Automatic follows your phone's light or dark setting.", Settings.THEMES, st.theme) { change(Prefs.THEME, it, rebuild = true) })
            look.row(accentRow("Accent colour", "The glide trail, the lit keys and this screen.", Settings.ACCENTS, st.accent) { change(Prefs.ACCENT, it, rebuild = true) })
        }
        col.addView(look)

        // ---- feel
        col.addView(u.sectionTitle("Feel"))
        val feel = u.card()
        with(u) {
            feel.row(switchRow("Key pop-up", "Shows the letter above your finger while you press a key.", st.keyPreview) { change(Prefs.PREVIEW, it) })
            feel.row(switchRow("Vibrate on key press", null, st.haptics) { change(Prefs.HAPTIC, it) })
            feel.row(switchRow("Sound on key press", "Uses your phone's key click sound; it is silent when the phone's touch sounds are off.", st.sound) { change(Prefs.SOUND, it) })
        }
        col.addView(feel)

        // ---- help
        col.addView(u.sectionTitle("Help"))
        val help = u.card()
        with(u) {
            help.row(actionRow("Go back to my previous keyboard", "Opens Android's keyboard picker. Your old keyboard stays installed.") { chooseKeyboard() })
            help.row(actionRow("Glide practice", "Glide 40 words that are shown to you, then save one file and attach it to the chat. Real glides from your tablet are what the keyboard can be tuned on. Only those glides are kept.") { startActivity(Intent(this@SetupActivity, PracticeActivity::class.java)) })
            help.row(actionRow("Glide training", "A much longer practice: glide whole paragraphs and the words that get mixed up, several times each, and let the keyboard learn how you glide. Saves one file you can attach to the chat.") { startActivity(Intent(this@SetupActivity, TrainingActivity::class.java)) })
            help.row(actionRow("Diagnostics", "Numbers only, nothing you typed. Copy them into the chat when something is wrong.") { startActivity(Intent(this@SetupActivity, DiagnosticsActivity::class.java)) })
            help.row(actionRow("Reset settings", "Puts every switch on this screen back as it was at install. What the keyboard learned stays.", danger = true) {
                AlertDialog.Builder(this@SetupActivity).setTitle("Reset settings?").setMessage("Every switch goes back to its install setting. Learned words are kept.")
                    // R67: the typing check is off again after a reset, so its saved list is deleted, as the switch itself would
                    .setPositiveButton("Reset") { _, _ -> st.reset(); Engine.host(this@SetupActivity).typingLog(st.typingCheck); build() }.setNegativeButton("Cancel", null).show()
            })
            help.row(note("If the buttons at the top do not open the right screen: Settings > System > Languages and input > On-screen keyboard > Manage keyboards, switch Swoop on; then tap in any text box and use the keyboard icon at the bottom right to pick Swoop."))
            help.row(note("Swoop ${versionName()}. No accounts, no ads, no tracking. The only internet use is the translate icon, when you switch translating on: it sends the text you asked to translate, and nothing else. What you type never leaves this device otherwise unless you export it yourself."))
        }
        col.addView(help)

        val frame = FrameLayout(this).apply { centered(col) }
        val sv = ScrollView(this).apply { addView(frame); setBackgroundColor(u.bg); isFillViewport = true; clipToPadding = false }
        scroll = sv
        // Android 15+ draws apps edge to edge: keep the content out from under the system bars (API 29 never needs this).
        if (Build.VERSION.SDK_INT >= 30) sv.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom); insets
        }
        setContentView(sv)
        window.statusBarColor = u.bg; window.navigationBarColor = u.bg
        // the title bar in the colours of the screen (a colours choice made while this screen is open does not restart it; the theme set in onCreate covers the next start)
        actionBar?.let { ab ->
            ab.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(u.bg))
            ab.title = android.text.SpannableString(getString(R.string.setup_title)).apply { setSpan(android.text.style.ForegroundColorSpan(u.text), 0, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        }
        sv.systemUiVisibility = if (u.dark) 0 else (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or (if (Build.VERSION.SDK_INT >= 26) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0))
        sv.post { sv.scrollTo(0, keepAt) }
        refreshState(); refreshLearned()
    }

    /** R50: switching the typing check off deletes its list at once (and the row that opens it goes); switching it on shows the row. The screen is rebuilt either way. */
    private fun changeTypingCheck(on: Boolean) {
        st.set(Prefs.TYPING_CHECK, on)
        Engine.host(this).typingLog(on)
        build()
    }

    private fun change(key: String, v: Boolean) { st.set(key, v); preview?.applySettings(st); if (key == Prefs.GLIDE) preview?.keys?.setGlideEnabled(true) }
    private fun change(key: String, v: Int, rebuild: Boolean = false) { st.set(key, v); if (rebuild) build() else preview?.applySettings(st) }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!flow.onResult(requestCode, resultCode, data)) super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onResume() { super.onResume(); refreshState(); refreshLearned() }
    /** The system's "choose keyboard" list opens over this screen without pausing it: the card is refreshed when the list closes. */
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) refreshState() }

    /** The card at the top: the one next step, or "ready". */
    private fun refreshState() {
        val h = hero ?: return
        val u = ui
        h.removeAllViews()
        val enabled = isEnabled(this); val current = isCurrent(this)
        val dark = (u.accent and 0x00FFFFFF).let { c -> Color.rgb((Color.red(c) * 0.45f).toInt(), (Color.green(c) * 0.45f).toInt(), (Color.blue(c) * 0.45f).toInt()) }
        h.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(u.accent, dark)).apply { cornerRadius = u.dp(22f).toFloat() }
        h.setPadding(u.dp(22f), u.dp(22f), u.dp(22f), u.dp(22f))
        h.addView(u.label("Swoop", 30f, Color.WHITE, true))
        h.addView(u.label("Glide. Tap. It learns you.", 15f, 0xDDFFFFFF.toInt()).apply { setPadding(0, u.dp(4f), 0, u.dp(14f)) })
        fun action(text: String, run: () -> Unit) = TextView(this).apply {
            this.text = text; setTextColor(u.accent); textSize = 16f; typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            gravity = Gravity.CENTER; minHeight = u.dp(52f); background = u.shape(Color.WHITE, 14f)
            isClickable = true; isFocusable = true; setOnClickListener { run() }
        }
        when {
            !enabled -> {
                h.addView(u.label("Step 1 of 2: switch Swoop on", 16f, Color.WHITE, true))
                h.addView(u.label("Android only uses a keyboard after you switch it on. Your old keyboard stays installed.", 14f, 0xDDFFFFFF.toInt()).apply { setPadding(0, u.dp(4f), 0, u.dp(14f)) })
                h.addView(action("Open keyboard settings") { openKeyboardSettings() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            !current -> {
                h.addView(u.label("Step 2 of 2: choose Swoop", 16f, Color.WHITE, true))
                h.addView(u.label("Pick Swoop from the list. You can switch back the same way, any time.", 14f, 0xDDFFFFFF.toInt()).apply { setPadding(0, u.dp(4f), 0, u.dp(14f)) })
                h.addView(action("Choose keyboard") { chooseKeyboard() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            else -> {
                h.addView(u.label("✓  Swoop is your keyboard", 17f, Color.WHITE, true))
                h.addView(u.label("Tap any text box to use it. Everything below applies the next time the keyboard opens.", 14f, 0xDDFFFFFF.toInt()).apply { setPadding(0, u.dp(4f), 0, 0) })
            }
        }
    }

    /** "It knows N words ...", read from the saved memory off the UI thread. */
    private fun refreshLearned() {
        val line = learnedLine ?: return
        Io.exec {
            val s = try { Engine.host(this).learnedSummary() } catch (_: Exception) { "" }
            Io.ui { if (!isDestroyed) line.text = if (s.startsWith("Nothing")) s else "It knows $s" }
        }
    }

    private fun versionName(): String = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (_: Exception) { "" }

    private fun openKeyboardSettings() {
        try { startActivity(Intent(AndroidSettings.ACTION_INPUT_METHOD_SETTINGS)) } catch (_: Exception) { /* the written fallback steps are on this screen */ }
    }

    private fun chooseKeyboard() {
        try { (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() } catch (_: Exception) { }
    }

    companion object {
        /** True when Swoop's service is in the list of keyboards the owner switched on. */
        fun isEnabled(c: Context): Boolean = try {
            (c.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).enabledInputMethodList.any { it.packageName == c.packageName }
        } catch (_: Exception) { false }

        /** True when Swoop is the keyboard Android uses right now. */
        fun isCurrent(c: Context): Boolean = try {
            AndroidSettings.Secure.getString(c.contentResolver, AndroidSettings.Secure.DEFAULT_INPUT_METHOD)?.startsWith(c.packageName + "/") == true
        } catch (_: Exception) { false }
    }
}
