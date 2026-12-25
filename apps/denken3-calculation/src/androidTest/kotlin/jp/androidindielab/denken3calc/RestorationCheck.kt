package jp.androidindielab.denken3calc

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.TextView
import java.io.File
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RestorationCheck : Instrumentation() {
    private lateinit var screen: Activity
    private var capture = false
    private var landscape = false
    @Volatile private var resumed: Activity? = null
    @Volatile private var resumedSignal: CountDownLatch? = null

    override fun onCreate(arguments: Bundle) {
        super.onCreate(arguments)
        capture = arguments.getString("screenshots") == "true"
        landscape = arguments.getString("landscape") == "true"
        start()
    }

    override fun onStart() {
        super.onStart()
        val result = Bundle()
        try {
            checkRestoration()
            result.putString("stream", "\nRestorationCheck passed\n")
            finish(Activity.RESULT_OK, result)
        } catch (failure: Throwable) {
            result.putString("stream", "\n${failure.stackTraceToString()}\n")
            finish(Activity.RESULT_CANCELED, result)
        } finally {
            if (::screen.isInitialized) runOnMainSync { screen.finish() }
        }
    }

    private fun checkRestoration() {
        val prefs = targetContext.getSharedPreferences("study", Activity.MODE_PRIVATE)
        check(prefs.edit().clear().commit())
        screen = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        if (landscape) rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
        click("10問に挑戦")
        shot("question")
        click("電卓を開く")
        click("9")
        click("平方根", spoken = true)
        shot("calculator")
        val firstPrompt = prompt()
        recreate()
        check(prompt() == firstPrompt) { "Prompt after restore: ${prompt()}; before: $firstPrompt" }
        check(texts().any { it == "3" })
        if (landscape) {
            rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)
            check(prompt() == firstPrompt && texts().any { it == "3" })
            rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
        }
        click("電卓を閉じる")
        clickRadio(0)
        recreate()
        click("解答する")
        shot("answer")
        val first = prefs.all.entries.single { it.key.startsWith("progress.") }
        check((first.value as String).startsWith("1|"))
        recreate()
        check(prefs.all[first.key] == first.value)
        click("電卓を開く")
        check(texts().any { it == "3" })
        click("電卓を閉じる")
        click("次の問題")
        repeat(9) { index ->
            clickRadio(0)
            click("解答する")
            click(if (index == 8) "結果を見る" else "次の問題")
        }
        shot("result")
        check(prefs.all.keys.count { it.startsWith("progress.") } == 10)
        click("ホームへ")
        click("間違えた問題を復習", prefix = true)
        shot("review")
        click("戻る")
        click("公式一覧")
        click("法規")
        shot("formulas")
    }

    private fun prompt() = texts().firstOrNull { "に最も近いものを選べ" in it }

    private fun texts(): List<String> {
        var values = emptyList<String>()
        runOnMainSync {
            val found = views(screen.window.decorView).filterIsInstance<TextView>().filter { it.isShown }
            check(found.all { it.textLocale == Locale.JAPAN || it.text.isBlank() }) {
                found.filter { it.textLocale != Locale.JAPAN }.joinToString { it.text.toString() }
            }
            values = found.map { it.text.toString() }.toList()
        }
        return values
    }

    private fun click(text: String, prefix: Boolean = false, spoken: Boolean = false) {
        clickView {
            val value = if (spoken) it.contentDescription?.toString() else (it as? TextView)?.text?.toString()
            if (prefix) value?.startsWith(text) == true else value == text
        }
    }

    private fun clickRadio(index: Int) =
        clickView { it is RadioButton && it.text.startsWith("${index + 1}.") }

    private fun clickView(predicate: (View) -> Boolean) {
        runOnMainSync {
            val view = views(screen.window.decorView).firstOrNull { it.isShown && predicate(it) }
            checkNotNull(view) { "Button missing" }
            view.requestRectangleOnScreen(android.graphics.Rect(0, 0, view.width, view.height), true)
            check(view.isEnabled && view.performClick())
        }
        waitForIdleSync()
    }

    private fun rotate(request: Int, expected: Int) {
        if (screen.resources.configuration.orientation != expected) {
            replaceActivity { requestedOrientation = request }
            check(screen.resources.configuration.orientation == expected)
        }
    }

    private fun recreate() = replaceActivity { recreate() }

    override fun callActivityOnResume(activity: Activity) {
        super.callActivityOnResume(activity)
        if (activity is MainActivity) {
            resumed = activity
            resumedSignal?.countDown()
        }
    }

    private fun replaceActivity(change: Activity.() -> Unit) {
        val before = screen
        val signal = CountDownLatch(1)
        resumedSignal = signal
        runOnMainSync { before.change() }
        check(signal.await(8, TimeUnit.SECONDS))
        waitForIdleSync()
        screen = checkNotNull(resumed)
        resumedSignal = null
        check(screen !== before)
    }

    private fun views(root: View): Sequence<View> = sequence {
        yield(root)
        if (root is ViewGroup) for (index in 0 until root.childCount) yieldAll(views(root.getChildAt(index)))
    }

    private fun shot(name: String) {
        if (!capture) return
        val ready = CountDownLatch(1)
        runOnMainSync {
            val decor = screen.window.decorView
            decor.postOnAnimation { decor.postOnAnimation { ready.countDown() } }
        }
        check(ready.await(3, TimeUnit.SECONDS))
        val bitmap = checkNotNull(uiAutomation.takeScreenshot())
        File(targetContext.filesDir, "check-$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
}
