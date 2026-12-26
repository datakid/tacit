package app.tacit

import android.util.Log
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
                    attempt++
                }
            }
        }
    }

    private fun lostFocus(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.any { it.javaClass.simpleName == "RootViewWithoutFocusException" }
}
