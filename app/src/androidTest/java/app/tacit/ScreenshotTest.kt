package app.tacit

import org.junit.Rule
import android.app.Activity
import android.app.LocaleManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.LocaleList
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import app.tacit.core.ItemKind
import app.tacit.core.QuicklinkType
import app.tacit.core.SearchItem
import app.tacit.data.Quicklink
import app.tacit.data.Snippet
import app.tacit.sources.ContactInfo
import app.tacit.ui.ContactAction
import app.tacit.ui.ResultAdapter
import app.tacit.ui.RowCallbacks
import app.tacit.ui.AliasesActivity
import app.tacit.ui.QuicklinksActivity
import app.tacit.ui.SearchActivity
import app.tacit.ui.SettingsActivity
import app.tacit.ui.SnippetsActivity
import app.tacit.ui.Ui
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenshotTest {

    @get:Rule
    val focusRetry = FocusRetry()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)
    private val folder = "/sdcard/tacit-shots"

    private val noop = object : RowCallbacks {
        override fun onPrimary(item: SearchItem, view: View) = Unit
        override fun onSecondary(item: SearchItem, view: View) = Unit
        override fun onContactAction(item: SearchItem, action: ContactAction, view: View) = Unit
    }

    private fun shell(command: String): String {
        val descriptor = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { String(it.readBytes()) }
    }

    private fun contact(name: String, number: String, business: Long? = null) =
        SearchItem("contact:$name", ItemKind.CONTACT, name, number,
            extra = ContactInfo(name, 1L, name, listOf(number), number, 7L, business, false))

    private fun items(): List<SearchItem> {
        val rows = ArrayList<SearchItem>()
        rows.add(contact("Asmaa Gouda", "+20 100 123 4567"))
        rows.add(contact("أسماء جودة", "+20 111 765 4321"))
        rows.add(contact("Ahmed Galal", "+20 122 000 1122", business = 9L))
        rows.add(SearchItem("set:wifi", ItemKind.SETTING, "Wi-Fi settings", "Settings", payload = "x"))
        rows.add(SearchItem("file:/r", ItemKind.FILE, "Q3 report.pdf", "~/Documents"))
        rows.add(SearchItem("file:/d", ItemKind.FILE, "Documents", "~/"))
        rows.add(SearchItem("snip:1", ItemKind.SNIPPET, "Email signature", "Snippet"))
        rows.add(SearchItem("clip:1", ItemKind.CLIPBOARD, "Meeting link", "2 min ago"))
        rows.add(SearchItem("calc", ItemKind.CALCULATOR, "1,250", "15% of 8,333", payload = "1250"))
        rows.add(SearchItem("web:d", ItemKind.WEB, "wick launcher", "DuckDuckGo", payload = "x"))
        rows.add(SearchItem("ql:1", ItemKind.ACTION, "GitHub", "github.com", payload = "ql|1"))
        rows.add(SearchItem("num:call", ItemKind.ACTION, "Call +20 100 123 4567", "Phone", payload = "dial|1"))
        rows.addAll(Graph.apps.items().take(2))
        rows.forEach { it.pinned = true }
        return rows
    }

    @Before
    fun setUp() {
        Graph.prefs.store.edit().clear().commit()
        Graph.prefs.contactsEnabled = false
        Graph.prefs.clipboardEnabled = false
        Graph.prefs.showClock = true
        Graph.prefs.showDate = true
        Graph.prefs.closeAfterAction = false
        Graph.prefs.resultCount = 14
        Graph.applyPrefs()
        Idle.await()
        Graph.useItemsForTesting(items())
        shell("mkdir -p $folder")
    }

    @After
    fun tearDown() {
        shell("settings put system font_scale 1.0")
        shell("wm size reset")
        shell("wm density reset")
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.getEmptyLocaleList()
        }
        Graph.prefs.store.edit().clear().commit()
        Graph.applyPrefs()
        Graph.useItemsForTesting(null)
        Idle.await()
    }

    private fun settle() {
        instrumentation.waitForIdleSync()
        device.waitForIdle()
        Thread.sleep(900)
    }

    private fun shoot(name: String) {
        shell("screencap -p $folder/$name.png")
        val size = shell("stat -c %s $folder/$name.png").trim().toLongOrNull() ?: 0L
        assertTrue("screenshot $name is empty", size > 2000)
    }

    private fun gallery(activity: Activity): View {
        val palette = Ui.palette(activity)
        val adapter = ResultAdapter(activity, noop, palette)
        adapter.installedMessengers = setOf(ContactAction.WHATSAPP, ContactAction.WHATSAPP_BUSINESS)
        adapter.submit(items())
        adapter.selected = 1
        val list = ListView(activity).apply {
            this.adapter = adapter
            divider = null
            dividerHeight = 0
            selector = ColorDrawable(Color.TRANSPARENT)
            val side = Ui.dp(activity, 8)
            setPadding(side, 0, side, 0)
            clipToPadding = false
        }
        return Ui.column(activity).apply {
            setBackgroundColor(palette.background)
            fitsSystemWindows = true
            addView(list, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }

    private fun scrollToEnd(activity: Activity) {
        val root = activity.window.decorView
        val queue = ArrayDeque<View>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val view = queue.removeFirst()
            if (view is ScrollView) {
                view.fullScroll(View.FOCUS_DOWN)
                return
            }
            if (view is ViewGroup) for (i in 0 until view.childCount) queue.add(view.getChildAt(i))
        }
    }

    private fun seed() {
        Graph.snippets.replaceAll(listOf(
            Snippet("1", ";sig", "Email signature", "Best regards,\nAsmaa"),
            Snippet("2", ";addr", "Home address", "12 Nile Street, Cairo"),
            Snippet("3", ";date", "Today", "{date}")
        ))
        Graph.quicklinks.replaceAll(listOf(
            Quicklink("a1", "GitHub", QuicklinkType.URL, "https://github.com/{query}", "github.com"),
            Quicklink("a2", "Maps", QuicklinkType.URL, "https://maps.example.com/?q={query}", "maps.example.com"),
            Quicklink("a3", "Wi-Fi", QuicklinkType.SETTING, "android.settings.WIFI_SETTINGS", "Wi-Fi settings")
        ))
        Graph.aliases.setMany(mapOf("contact:Asmaa Gouda" to listOf("ag", "asma"), "set:wifi" to listOf("wf")))
    }

    private fun screens(label: String) {
        seed()
        for ((name, type) in listOf(
            "settings" to SettingsActivity::class.java,
            "quicklinks" to QuicklinksActivity::class.java,
            "snippets" to SnippetsActivity::class.java,
            "aliases" to AliasesActivity::class.java
        )) {
            ActivityScenario.launch(type).use { scenario ->
                settle()
                shoot("$name-$label")
                if (name == "settings") {
                    scenario.onActivity { scrollToEnd(it) }
                    settle()
                    shoot("$name-end-$label")
                }
            }
        }
    }

    private fun capture(label: String, theme: String, arabic: Boolean, typed: Boolean, wide: Boolean = true) {
        Graph.prefs.theme = theme
        if (wide) {
            shell("wm size 1080x2400")
            shell("wm density 420")
            Thread.sleep(1500)
        }
        if (arabic) {
            assumeTrue(Build.VERSION.SDK_INT >= 33)
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags("ar")
        }
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            settle()
            shoot("search-$label")
            if (typed) {
                onView(withId(R.id.search_input)).perform(replaceText("as"))
                settle()
                shoot("typing-$label")
            }
            scenario.onActivity { activity ->
                activity.window.insetsController?.hide(WindowInsets.Type.ime())
                activity.setContentView(gallery(activity))
            }
            settle()
            shoot("rows-$label")
        }
        if (wide) screens(label)
    }

    @Test
    fun light() = capture("light", "light", arabic = false, typed = true)

    @Test
    fun dark() = capture("dark", "dark", arabic = false, typed = false)

    @Test
    fun arabicLight() = capture("rtl-light", "light", arabic = true, typed = true)

    @Test
    fun arabicDark() = capture("rtl-dark", "dark", arabic = true, typed = false)

    @Test
    fun narrow() = capture("narrow", "light", arabic = false, typed = true, wide = false)

    private fun demoStatusBar(on: Boolean) {
        val send = "am broadcast -a com.android.systemui.demo -e command"
        if (!on) {
            shell("$send exit")
            return
        }
        shell("settings put global sysui_demo_allowed 1")
        shell("$send enter")
        shell("$send clock -e hhmm 0941")
        shell("$send battery -e level 100 -e plugged false")
        shell("$send notifications -e visible false")
    }

    private fun showcase(theme: String) {
        Graph.prefs.theme = theme
        shell("wm size 1080x2400")
        shell("wm density 420")
        Thread.sleep(1500)
        demoStatusBar(true)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            settle()
            val queries = listOf("home" to "", "results" to "as", "calculator" to "= split 84 + 15% by 3")
            for ((name, query) in queries) {
                onView(withId(R.id.search_input)).perform(replaceText("a"), replaceText(query))
                scenario.onActivity { it.window.insetsController?.hide(WindowInsets.Type.ime()) }
                settle()
                shoot("showcase-$name-$theme")
            }
        }
        demoStatusBar(false)
    }

    @Test
    fun showcaseDark() = showcase("dark")

    @Test
    fun showcaseLight() = showcase("light")

    private fun waitFor(message: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 15_000
        while (!condition() && System.currentTimeMillis() < deadline) Thread.sleep(100)
        assertTrue(message, condition())
    }

    private fun fontScaleIs(scale: Float): Boolean =
        Math.abs(context.resources.configuration.fontScale - scale) < 0.01f

    private fun findList(activity: Activity): ListView {
        val queue = ArrayDeque<View>()
        queue.add(activity.window.decorView)
        while (queue.isNotEmpty()) {
            val view = queue.removeFirst()
            if (view is ListView) return view
            if (view is ViewGroup) for (i in 0 until view.childCount) queue.add(view.getChildAt(i))
        }
        throw AssertionError("no list on the search screen")
    }

    private fun textViews(root: View, into: MutableList<TextView>) {
        if (root is TextView) into.add(root)
        if (root is ViewGroup) for (i in 0 until root.childCount) textViews(root.getChildAt(i), into)
    }

    private fun assertRowsStayUsable(activity: Activity, label: String) {
        val list = findList(activity)
        val minimum = Ui.dp(activity, 48)
        assertTrue("$label: no rows on screen", list.childCount > 0)
        for (i in 0 until list.childCount) {
            val row = list.getChildAt(i)
            val item = list.adapter.getItem(list.firstVisiblePosition + i) as SearchItem
            assertTrue("$label: row '${item.label}' is ${row.height} px, needs $minimum", row.height >= minimum)
            val texts = ArrayList<TextView>()
            textViews(row, texts)
            val title = texts.first { it.text.toString() == item.label }
            val layout = title.layout
            assertTrue("$label: '${item.label}' has no layout", layout != null)
            assertTrue("$label: '${item.label}' is only an ellipsis", layout.getEllipsisCount(0) < title.text.length)
        }
    }

    private fun matrix(density: String, arabic: Boolean) {
        Graph.prefs.theme = "light"
        Graph.prefs.density = density
        shell("wm size 1080x2400")
        shell("wm density 420")
        waitFor("the display did not change size") { device.displayWidth == 1080 }
        if (arabic) {
            assertTrue("Arabic captures need Android 13 or newer", Build.VERSION.SDK_INT >= 33)
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags("ar")
        }
        for (scale in listOf(1.0f, 1.3f)) {
            shell("settings put system font_scale $scale")
            waitFor("font scale $scale was not applied") { fontScaleIs(scale) }
            for (bottom in listOf(false, true)) {
                Graph.prefs.barAtBottom = bottom
                val label = "matrix-$density-${if (bottom) "bottom" else "top"}-${if (arabic) "rtl" else "ltr"}-font$scale"
                ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
                    settle()
                    shoot(label)
                    scenario.onActivity { activity ->
                        assertTrue("$label: the screen did not take the font scale", Math.abs(activity.resources.configuration.fontScale - scale) < 0.01f)
                        if (density == "compact" && scale == 1.3f) assertRowsStayUsable(activity, label)
                    }
                }
            }
        }
    }

    @Test
    fun matrixComfortableLtr() = matrix("comfortable", arabic = false)

    @Test
    fun matrixComfortableRtl() = matrix("comfortable", arabic = true)

    @Test
    fun matrixCompactLtr() = matrix("compact", arabic = false)

    @Test
    fun matrixCompactRtl() = matrix("compact", arabic = true)
}
