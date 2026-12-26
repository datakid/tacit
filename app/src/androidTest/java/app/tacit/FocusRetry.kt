package app.tacit

import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

class FocusRetry(private val attempts: Int = 3) : TestRule {

    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            var attempt = 1
            while (true) {
                try {
                    base.evaluate()
                    return
                } catch (error: Throwable) {
                    if (attempt >= attempts || !lostFocus(error)) throw error
                    Log.w("TacitFlake", "retrying ${description.displayName} after a lost window focus, attempt $attempt")
                    recover()
                    attempt++
                }
            }
        }
    }

    private fun recover() {
        val focus = shell("dumpsys window").lineSequence().firstOrNull { "mCurrentFocus" in it }?.trim().orEmpty()
        Log.w("TacitFlake", "focus was held: $focus")
        val holder = (notResponding.find(focus) ?: component.find(focus))?.groupValues?.get(1)
        val own = InstrumentationRegistry.getInstrumentation().targetContext.packageName
        if (holder != null && holder != own && holder != "com.android.systemui") shell("am force-stop $holder")
        shell("wm dismiss-keyguard")
        shell("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
        shell("cmd statusbar collapse")
        shell("input keyevent KEYCODE_HOME")
        Thread.sleep(2000)
    }

    private fun shell(command: String): String {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { it.readText() }
    }

    private val notResponding = Regex("Not Responding: ([A-Za-z0-9_.]+)")
    private val component = Regex(" ([A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z0-9_]+)+)/")

    private fun lostFocus(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.any { it.javaClass.simpleName == "RootViewWithoutFocusException" }
}
