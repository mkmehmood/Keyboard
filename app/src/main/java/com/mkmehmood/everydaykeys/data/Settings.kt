package com.mkmehmood.everydaykeys.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mkmehmood.everydaykeys.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.store: DataStore<Preferences> by preferencesDataStore("everyday_keys")

/** Every setting is stored as a string; defaults come from [Defs]. */
class Prefs(private val p: Preferences) {
    fun str(k: String): String {
        val raw = p[stringPreferencesKey(k)] ?: Defs.default(k)
        return if (Secrets.isSecretKey(k)) Secrets.decrypt(raw) else raw
    }
    fun bool(k: String): Boolean = str(k) == "true"
    fun int(k: String): Int = str(k).toIntOrNull() ?: Defs.default(k).toIntOrNull() ?: 0
}

object SettingsRepo {
    fun flow(ctx: Context): Flow<Prefs> = ctx.store.data.map { Prefs(it) }
    suspend fun set(ctx: Context, key: String, value: String) {
        val stored = if (Secrets.isSecretKey(key)) Secrets.encrypt(value) else value
        ctx.store.edit { it[stringPreferencesKey(key)] = stored }
        if (key == "hideLauncher") Launcher.request(ctx, value == "true")
    }
    suspend fun reset(ctx: Context, keys: List<String>) {
        ctx.store.edit { e -> keys.forEach { e.remove(stringPreferencesKey(it)) } }
        if ("hideLauncher" in keys) Launcher.request(ctx, false)
    }
}

sealed class Item(val key: String, val title: String, val default: String, val sub: String? = null)
class Toggle(key: String, title: String, d: Boolean, sub: String? = null) : Item(key, title, d.toString(), sub)
class Choice(key: String, title: String, val options: List<Pair<String, String>>, d: String, sub: String? = null) : Item(key, title, d, sub)
class Multi(key: String, title: String, val options: List<Pair<String, String>>, d: String, sub: String? = null) : Item(key, title, d, sub)
class Slide(key: String, title: String, val min: Int, val max: Int, d: Int, sub: String? = null) : Item(key, title, d.toString(), sub)
class Input(key: String, title: String, val secret: Boolean = false, val hint: String = "", sub: String? = null) : Item(key, title, "", sub)
class Action(val id: String, title: String, val desc: String = "", val url: String? = null) : Item("action_$id", title, "", desc.ifBlank { null })
class Section(val id: String, val title: String, val desc: String, val icon: Int, val items: List<Item>)

object Defs {
    private val tools = listOf(
        "clip" to "Clipboard", "snip" to "Snippets", "furnish" to "AI Furnish (DeepSeek)", "voice" to "Voice typing", "translate" to "Translate",
        "style" to "Switch layout style", "undo" to "Undo", "redo" to "Redo", "cursor" to "Cursor and edit keys", "convert" to "Unit converter", "quick" to "Quick settings", "settings" to "Settings"
    )

    val sections: List<Section> = listOf(
        Section("lang", "Languages and layouts", "English, Urdu, Arabic, Hindi, Pashto", R.drawable.ic_globe, listOf(
            Multi("languages", "Languages (arrows reorder; globe key cycles)", listOf("en" to "English", "ur" to "Urdu", "ar" to "Arabic", "hi" to "Hindi", "ps" to "Pashto"), "en"),
            Toggle("numberRow", "Number row on letters", true, "Always display digits 1–0 above the top letter row"),
            Toggle("accentPopup", "Long-press accents and alternates", true, "Hold keys for accented letters and alternate symbols"),
            Toggle("langKey", "Language switch key", true, "Show globe key next to spacebar to cycle languages")
        )),
        Section("numpad", "Number pad", "Layout and auto-switch", R.drawable.ic_numpad, listOf(
            Toggle("autoNumPad", "Switch to number pad in number and phone fields", true, "Automatically opens numeric keypad for numbers, PINs, and phone inputs")
        )),
        Section("clip", "Clipboard", "Unlimited size, history on", R.drawable.ic_clipboard, listOf(
            Toggle("clipEnabled", "Save clipboard history", true, "Keep copied text locally for instant one-tap pasting"),
            Toggle("clipPreview", "Tap a clip to preview it before pasting", true, "Inspect full text or multi-line clips before inserting"),
            Choice("retention", "Keep history", listOf("forever" to "Forever", "1" to "1 day", "7" to "1 week", "30" to "1 month"), "forever"),
            Toggle("skipSensitive", "Skip passwords and sensitive fields", true, "Never save text copied inside password or hidden fields"),
            Toggle("clipLock", "Lock history with fingerprint or screen lock", false, "Require device authentication before viewing clipboard"),
            Choice("pasteSpeed", "Large paste speed", listOf("fast" to "Fast", "balanced" to "Balanced", "safe" to "Safe"), "balanced"),
            Toggle("showProgress", "Show paste progress", true, "Show live progress bar while streaming huge documents"),
            Action("clearClips", "Clear clipboard history", "Pinned items are kept")
        )),
        Section("snippets", "Text snippets", "Shortcuts such as ;addr", R.drawable.ic_snippet, listOf(
            Action("snippets", "Manage snippets", "Add, edit, delete, set shortcuts")
        )),
        Section("smart", "Smart typing", "Autocorrect, word suggestions, autofill", R.drawable.ic_sparkle, listOf(
            Choice("autocorrect", "Autocorrect", listOf("off" to "Off", "mild" to "Mild", "strong" to "Strong"), "mild"),
            Toggle("suggestions", "Word suggestions", true, "Show live completions and corrections above the keys"),
            Choice("suggestCount", "Suggestions shown", listOf("2" to "2", "3" to "3", "4" to "4"), "3"),
            Toggle("contextRank", "Rank by the previous word", true, "Prioritize words that fit naturally after what you just typed"),
            Toggle("typoSuggest", "Suggest fixes for typos", true, "Offer fuzzy spelling fixes in the suggestion strip"),
            Toggle("learnWords", "Learn words I use often", true, "Remember words you type frequently on this phone"),
            Toggle("nextWord", "Next-word suggestions (learned on this phone)", true, "Predict the next word from your personal phrase history"),
            Toggle("onlineSuggestions", "Live online suggestions", false, "Optional Datamuse lookup for extra vocabulary"),
            Toggle("autoCap", "Auto-capitalization", true, "Capitalize the first letter of new sentences"),
            Toggle("doubleSpace", "Double-space for a period", true, "Tap space twice quickly to insert a period and space"),
            Toggle("inlineAutofill", "Inline autofill suggestions (Android 11+)", true, "Show password manager and system autofill chips in the strip"),
            Action("dictionary", "Personal dictionary", "Add or remove your own words"),
            Action("localNote", "Free, local typing by default", "Autocorrect, word completion, and next-word predictions run on-device with no API key. Optional live online suggestions use free Datamuse lookups and are off by default.")
        )),
        Section("furnish", "DeepSeek AI Furnish", "Polish text & craft AI prompts", R.drawable.ic_sparkle, listOf(
            Choice("deepseekModel", "DeepSeek model", listOf("deepseek-chat" to "Chat (V3)", "deepseek-reasoner" to "Reasoner (R1)"), "deepseek-chat", "Chat is fast for daily writing; Reasoner handles complex prompts"),
            Choice("deepseekDefaultMode", "Default furnish mode", listOf("prompt" to "AI Prompt", "text" to "Text Polish"), "prompt", "Opens in AI Prompt engineering or Text polishing mode"),
            Input("deepseekApiKey", "DeepSeek API key", secret = true, hint = "sk-...", sub = "Encrypted on this phone with Android Keystore; never included in backups"),
            Input("deepseekPromptTemplate", "Custom AI prompt instruction", hint = "e.g. Expand with role, constraints, edge cases, and output format", sub = "Applied when using the Custom preset in AI Prompt mode"),
            Input("deepseekTextPrompt", "Custom text furnishing rule", hint = "e.g. Keep natural voice, fix grammar, tighten phrasing", sub = "Applied when using the Custom preset in Text Polish mode"),
            Action("furnishNote", "Sent only when you tap Furnish", "Only the text or rough prompt you pick is sent to DeepSeek AI. Disabled in password fields. Add AI Furnish (DeepSeek) to your toolbar or open it from Quick Settings.")
        )),
        Section("translate", "Translation", "Translate selected or typed text", R.drawable.ic_translate, listOf(
            Choice("translateProvider", "Provider", listOf("mymemory" to "MyMemory (free, no key)", "google" to "Google Cloud (your key)", "deepl" to "DeepL Free (your key)"), "mymemory"),
            Choice("translateTarget", "Translate into", listOf("en" to "English", "ur" to "Urdu", "ar" to "Arabic", "hi" to "Hindi", "ps" to "Pashto", "es" to "Spanish", "fr" to "French", "de" to "German", "pt" to "Portuguese", "ru" to "Russian", "tr" to "Turkish", "it" to "Italian", "zh" to "Chinese", "ja" to "Japanese", "ko" to "Korean", "id" to "Indonesian", "fa" to "Persian", "bn" to "Bengali"), "en"),
            Input("googleApiKey", "Google Cloud Translation API key", secret = true),
            Input("deeplApiKey", "DeepL API Free key", secret = true),
            Input("translateEmail", "Email for a higher free MyMemory limit (optional)"),
            Action("translateNote", "Sent only when you tap Translate", "The text you translate goes to the provider you chose. Nothing is sent automatically.")
        )),
        Section("keystyle", "Key size, shape and style", "Resize by dragging, shape, style", R.drawable.ic_text, listOf(
            Action("resizeKb", "Resize keyboard", "Drag the edges on the keyboard itself, then tap OK. Reset there goes back to the default size"),
            Choice("keyShape", "Key shape", listOf("square" to "Square corners", "slight" to "Slightly rounded", "rounded" to "Rounded", "soft" to "Very rounded", "round" to "Round"), "rounded"),
            Choice("keyStyle", "Key style", listOf("flat" to "Tonal", "raised" to "Elevated", "outline" to "Outlined"), "flat")
        )),
        Section("appearance", "Appearance", "Theme, Material You colors, background", R.drawable.ic_sun, listOf(
            Choice("layoutStyle", "Layout style", listOf("current" to "Standard (uses your own settings)", "raised" to "Compact: rounded keys, operators on top", "flat" to "Pill: pill keys, operators on the left", "pro" to "Round: round keys, symbol hints"), "current"),
            Choice("numpadLayout", "Number pad layout", listOf("auto" to "Follow layout style", "classic" to "Classic", "top" to "Operators on top", "left" to "Operators on the left", "circles" to "Round keys"), "auto"),
            Toggle("keyHints", "Symbol hints on letter keys (long-press types them)", false, "Show secondary symbols on top of English letter keys"),
            Action("layoutNote", "Layout styles override key shape and key style", "Colors always follow Material 3. Choose Standard to use your own settings. Add the Switch layout style tool in Toolbar to change style while typing."),
            Choice("theme", "Theme", listOf("system" to "Follow system", "light" to "Light", "dark" to "Dark"), "system"),
            Toggle("dynamicColor", "Material You dynamic color (Android 12+, follows your wallpaper)", true, "Adapt keyboard and Settings accents to your system wallpaper"),
            Choice("accent", "Accent color (when Material You is off)", listOf("teal" to "Teal", "blue" to "Blue", "purple" to "Purple", "orange" to "Orange"), "teal"),
            Action("bgEdit", "Background image", "Choose a photo, crop, zoom, dim, blur"),
            Toggle("bgOn", "Show background image", false, "Display your cropped photo behind the keyboard keys"),
            Slide("bgDim", "Image dimming (%)", 0, 90, 35),
            Slide("bgBlur", "Image blur (Android 12+)", 0, 25, 0),
            Slide("bgKeyAlpha", "Key opacity over image (%)", 30, 100, 85),
            Choice("oneHanded", "One-handed mode", listOf("off" to "Off", "left" to "Left", "right" to "Right"), "off")
        )),
        Section("keys", "Keys and feedback", "Haptic vibration, sound, long-press", R.drawable.ic_vibration, listOf(
            Toggle("vibrate", "Haptic feedback on keypress", true, "Feel tactile vibration whenever a key is pressed"),
            Choice("vibMode", "Haptic feedback style", listOf("system" to "System tick", "custom" to "Custom ms"), "system", "System tick uses Android's crisp haptic click; Custom ms uses the slider below"),
            Slide("vibMs", "Custom vibration duration (ms)", 5, 50, 15, "Strength/length when Haptic style is set to Custom ms"),
            Toggle("vibrateTools", "Haptic feedback on toolbar & suggestions", true, "Also vibrate lightly when tapping suggestion chips or panel icons"),
            Toggle("keyPreview", "Key preview popup", true, "Show enlarged floating bubble above pressed letter keys"),
            Toggle("sound", "Key press sound", false, "Play gentle keyboard click sound on tap"),
            Slide("soundVol", "Sound volume", 0, 100, 50),
            Slide("longPressMs", "Long-press delay (ms)", 200, 600, 350),
            Slide("dragSens", "Spacebar cursor drag sensitivity", 1, 10, 5)
        )),
        Section("toolbar", "Toolbar", "Choose and order tools", R.drawable.ic_keyboard, listOf(
            Toggle("showToolbar", "Toolbox button and toolbar", true, "Keep quick actions in the top strip"),
            Multi("toolbarItems", "Tools (use the arrows to reorder)", tools, "clip,snip,furnish,voice,translate,undo,redo,cursor,settings")
        )),
        Section("privacy", "Privacy and data", "On this phone unless you use online tools", R.drawable.ic_lock, listOf(
            Toggle("hideLauncher", "Hide app icon from the launcher", false, "Hide Settings icon from home drawer (still accessible from keyboard)"),
            Action("privacyNote", "Typing stays on your phone", "No account, no analytics. The app goes online only for Translate, DeepSeek AI Furnish (when you tap it), and live suggestions (off by default). API keys are encrypted on this phone."),
            Action("resetDict", "Reset learned dictionary", "Removes your personal words and learned word pairs"),
            Action("wipeAll", "Delete all app data", "Clipboard, snippets, dictionary, settings")
        )),
        Section("backup", "Backup and restore", "One file for everything", R.drawable.ic_download, listOf(
            Action("export", "Back up to a file", "Settings, snippets, dictionary, clipboard"),
            Action("import", "Restore from a file", "Merges with what is on this phone")
        )),
        Section("about", "About & Developer", "Developer profile, version, licenses", R.drawable.ic_info, listOf(
            Action("version", "Version"),
            Action("link", "Developer GitHub (@mkmehmood)", url = "https://github.com/mkmehmood"),
            Action("link", "Source code & releases", url = "https://github.com/mkmehmood/keyboard"),
            Action("link", "Privacy policy", url = "https://github.com/mkmehmood/keyboard/blob/main/PRIVACY.md"),
            Action("link", "Feedback and bug report", url = "https://github.com/mkmehmood/keyboard/issues"),
            Action("link", "Open-source licenses", url = "https://github.com/mkmehmood/keyboard/blob/main/README.md#licenses")
        ))
    )

    private val all: Map<String, Item> = sections.flatMap { it.items }.associateBy { it.key }
    /** Size values and developer card profile defaults stored without fixed list rows. */
    private val hidden = mapOf(
        "keyScale" to "100",
        "keyHeight" to "100",
        "kbShift" to "0",
        "devName" to "Mahmood Khan",
        "devHandle" to "@mkmehmood",
        "devRole" to "Creator & Android Developer",
        "devBio" to "Building Everyday Keys — a privacy-first Material 3 keyboard with unlimited clipboard, multilingual layouts, and DeepSeek AI text & prompt furnishing.",
        "devEmail" to "3Mahmoodkhan@gmail.com",
        "devGithub" to "https://github.com/mkmehmood"
    )
    fun default(k: String): String = all[k]?.default ?: hidden[k] ?: ""
}
