package jp.androidindielab.denken3calc

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.os.PatternMatcher
import android.text.Spanned
import android.text.TextPaint
import android.view.View
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.TextView
import jp.androidindielab.denken3calc.drill.Catalog
import jp.androidindielab.gameui.dp
import java.io.File
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RestorationCheck : Instrumentation() {
    private lateinit var screen: Activity
    private var capture = false
    private var landscape = false
    private var mathOnly = false
    @Volatile private var resumed: Activity? = null
    @Volatile private var resumedSignal: CountDownLatch? = null

    override fun onCreate(arguments: Bundle) {
        super.onCreate(arguments)
        capture = arguments.getString("screenshots") == "true"
        landscape = arguments.getString("landscape") == "true"
        mathOnly = arguments.getString("mathOnly") == "true"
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
        checkMathText()
        if (mathOnly) return
        shot("home")
        checkHomeControls()
        click("10問に挑戦")
        shot("question")
        click("電卓を開く")
        checkLastKeyVisible()
        click("9")
        click("平方根", spoken = true)
        click("メモリに加える", spoken = true)
        shot("calculator")
        val firstPrompt = prompt()
        recreate()
        check(prompt() == firstPrompt) { "Prompt after restore: ${prompt()}; before: $firstPrompt" }
        check(texts().containsAll(listOf("3", "M")))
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
        pressDeviceBack()
        checkDialogButton("続ける")
        check(texts().any { it.startsWith("正答") })
        click("戻る")
        checkDialogButton("続ける")
        check(texts().any { it.startsWith("正答") })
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
        click("まとめて復習")
        clickRadio(0)
        click("解答する")
        val recordsAfterReview = prefs.all.toMap()
        click("戻る")
        shot("leave-dialog")
        checkDialogButton("終了する")
        check(texts().any { it == "間違えた問題を復習" })
        check(prefs.all == recordsAfterReview)
        click("戻る")
        click("公式一覧")
        click("法規")
        shot("formulas")
    }

    private fun checkLastKeyVisible() {
        val config = screen.resources.configuration
        if (config.orientation != Configuration.ORIENTATION_PORTRAIT || config.fontScale > 1.01f) return
        var fullyVisible = false
        runOnMainSync {
            val equals = views(screen.window.decorView).filterIsInstance<TextView>()
                .firstOrNull { it.text == "=" && it.contentDescription == "イコール" }
            val visible = Rect()
            fullyVisible = equals != null && equals.getGlobalVisibleRect(visible) &&
                visible.width() == equals.width && visible.height() == equals.height
        }
        check(fullyVisible) { "標準文字サイズの縦画面で、電卓の = キー全体が表示されていません。" }
    }

    private fun checkMathText() {
        val items = Catalog.all.flatMap { template ->
            val question = template.generate(60)
            (listOf(template.formula, template.symbols, question.prompt, template.note) +
                question.solution + template.wrongRules.map { it.explanation }).map { template.id to it }
        }
        val failures = mutableListOf<String>()
        var testedSpans = 0
        runOnMainSync {
            val width = screen.resources.displayMetrics.widthPixels - screen.dp(40)
            // Measure the same TextView used by formulas, symbols, prompts and explanations.
            for ((id, text) in items) {
                val styled = mathText(text) as Spanned
                if ('_' in styled) failures += "$id contains an unrendered subscript: $text"
                val spans = styled.getSpans(0, styled.length, FormulaSubscriptSpan::class.java)
                if (spans.isEmpty()) continue
                val sizes = listOf(14f, 16f, 17f)
                for (size in sizes) {
                    val view = screen.label(styled, size).apply { textLocale = Locale.JAPAN }
                    view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                    view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                    val layout = view.layout
                    val contentBottom = view.height - view.totalPaddingTop - view.totalPaddingBottom
                    for (span in spans) {
                        testedSpans++
                        val paint = TextPaint(view.paint)
                        span.updateDrawState(paint)
                        for (index in styled.getSpanStart(span) until styled.getSpanEnd(span)) {
                            val glyph = Rect()
                            paint.getTextBounds(styled[index].toString(), 0, 1, glyph)
                            val line = layout.getLineForOffset(index)
                            val glyphBottom = layout.getLineBaseline(line) + paint.baselineShift + glyph.bottom
                            if (glyphBottom > minOf(contentBottom, layout.getLineBottom(line))) {
                                failures += "$id at ${size}sp: ${styled[index]} ends at $glyphBottom in a line ending at ${layout.getLineBottom(line)}"
                            }
                        }
                    }
                }
            }
        }
        check(testedSpans > 0 && failures.isEmpty()) { failures.take(12).joinToString("\n") }
        val config = screen.resources.configuration
        sendStatus(0, Bundle().apply {
            putString("stream", "\nSubscripts: $testedSpans runs, ${config.densityDpi} dpi, font scale ${config.fontScale}\n")
        })
    }

    private fun checkHomeControls() {
        for (subject in listOf("理論", "電力", "機械", "法規")) {
            click("$subject\n", prefix = true)
            check(texts().any { it.startsWith("この科目の") })
            if (subject == "理論") shot("subject")
            click("戻る")
        }
        click("間違えた問題を復習", prefix = true)
        check(texts().any { it == "復習する問題はありません。" })
        click("戻る")
        click("公式一覧")
        shot("formula-index")
        click("戻る")
        click("公式一覧")
        pressDeviceBack()
        check(texts().containsAll(listOf("電験三種 計算ドリル", "10問に挑戦"))) {
            "端末の戻るキーで公式一覧からホームに戻れません。"
        }
        click("記録の消去")
        shot("clear-dialog")
        checkDialogButton("キャンセル")
        val filter = IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addDataScheme("https")
            addDataAuthority("kmr-gks.github.io", null)
            addDataPath("/android-indie-lab/denken3-calculation/privacy/", PatternMatcher.PATTERN_LITERAL)
        }
        val browser = addMonitor(filter, ActivityResult(Activity.RESULT_OK, null), true)
        click("プライバシーポリシー")
        check(browser.hits == 1)
        removeMonitor(browser)
        shot("home-bottom")
    }

    private fun pressDeviceBack() {
        sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        waitForIdleSync()
        uiAutomation.waitForIdle(320, 5_000)
    }

    private fun checkDialogButton(text: String) {
        val root = checkNotNull(uiAutomation.rootInActiveWindow)
        val button = checkNotNull(root.findAccessibilityNodeInfosByText(text).firstOrNull { it.isClickable })
        val bounds = Rect()
        button.getBoundsInScreen(bounds)
        tap(bounds)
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
        clickView(text) {
            val value = if (spoken) it.contentDescription?.toString() else (it as? TextView)?.text?.toString()
            if (prefix) value?.startsWith(text) == true else value == text
        }
    }

    private fun clickRadio(index: Int) =
        clickView("選択肢 ${index + 1}") { it is RadioButton && it.text.startsWith("${index + 1}.") }

    private fun clickView(name: String, predicate: (View) -> Boolean) {
        uiAutomation.waitForIdle(320, 5_000)
        val bounds = Rect()
        var visible = false
        runOnMainSync {
            val view = views(screen.window.decorView).firstOrNull { it.isShown && predicate(it) }
            if (view != null) {
                view.requestRectangleOnScreen(Rect(0, 0, view.width, view.height), true)
                visible = view.isEnabled && view.getGlobalVisibleRect(bounds) && bounds.height() >= minOf(24, view.height)
            }
        }
        check(visible) { "Button is outside the viewport or missing: $name; ${texts().take(7)}" }
        tap(bounds)
    }

    private fun tap(bounds: Rect) {
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action,
                bounds.exactCenterX(), bounds.exactCenterY(), 0)
            sendPointerSync(event)
            event.recycle()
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
