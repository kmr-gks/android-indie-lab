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
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ScrollView
import android.widget.RadioButton
import android.widget.TextView
import jp.androidindielab.denken3calc.drill.Catalog
import jp.androidindielab.denken3calc.drill.Key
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
    private var storeGraphics = false
    private var keyboardOnly = false
    private var nextCaptureSession: Bundle? = null
    @Volatile private var resumed: Activity? = null
    @Volatile private var resumedSignal: CountDownLatch? = null

    override fun onCreate(arguments: Bundle) {
        super.onCreate(arguments)
        capture = arguments.getString("screenshots") == "true"
        landscape = arguments.getString("landscape") == "true"
        mathOnly = arguments.getString("mathOnly") == "true"
        storeGraphics = arguments.getString("storeGraphics") == "true"
        keyboardOnly = arguments.getString("keyboardOnly") == "true"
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
        if (keyboardOnly) {
            checkCalculatorKeyboardFocus()
            return
        }
        if (storeGraphics) {
            captureStoreGraphics()
            return
        }
        if (landscape) rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
        checkMathText()
        if (mathOnly) return
        checkMigratedProgress(prefs)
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
        click("数値を変えてもう一度")
        check(texts().any { it.startsWith("追加練習") })
        click("次の問題")
        repeat(9) { index ->
            clickRadio(0)
            click("解答する")
            click(if (index == 8) "結果を見る" else "次の問題")
        }
        shot("result")
        val resultRecords = prefs.all.toMap()
        val resultAction = visibleButton("間違えた問題をもう一度", scrollTo = true)
        if (resultAction != null) runOnMainSync {
            val now = SystemClock.uptimeMillis()
            val down = now - 1_000
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(down, now, action, 8f, 8f, 0)
                resultAction.dispatchTouchEvent(event)
                event.recycle()
            }
        }
        check(texts().any { it == "結果" })
        val firstResult = checkNotNull(visibleButton("1.　", scrollTo = true, prefix = true))
        val firstPosition = pageScrollY()
        click((firstResult as TextView).text.toString())
        check(prompt() == firstPrompt)
        check(texts().any { it.startsWith("選んだ答え　1.") })
        check(texts().none { it in setOf("解答する", "次の問題", "数値を変えてもう一度") })
        recreate()
        check(prompt() == firstPrompt)
        pressDeviceBack()
        check(texts().any { it == "結果" } && pageScrollY() == firstPosition)
        val lastResult = checkNotNull(visibleButton("10.　", scrollTo = true, prefix = true)) as TextView
        val lastPosition = pageScrollY()
        if (landscape) check(lastPosition > 0)
        click(lastResult.text.toString())
        check(texts().any { it == "10問目の見直し" })
        click("戻る")
        uiAutomation.waitForIdle(320, 5_000)
        check(pageScrollY() == lastPosition)
        check(prefs.all == resultRecords)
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
        checkListReturn("この公式の問題を解く")
        click("戻る")
        click("戻る")
        click("機械\n", prefix = true)
        checkListReturn("昇圧チョッパ", prefix = true)
        click("戻る")
        checkReviewReturn(prefs)
        checkFailedRecord(prefs)
    }

    private fun checkMigratedProgress(prefs: android.content.SharedPreferences) {
        val old = "D3-T03"
        val replacement = "$old-2"
        check(prefs.edit().putString("progress.$old", "4|2|○×○×|0")
            .putLong("seed.$old", 21L).putString("last.$old", "old:2").commit())
        val store = ProgressStore(prefs)
        check(store.progress(replacement) == store.progress(old))
        check(store.previousSeed(replacement) == null && store.recentAnswer("old", replacement) == null)
        recreate()
        check(texts().any { it.startsWith("理論") && it.endsWith("回答 4 件") })
        click("間違えた問題を復習（1件）")
        check(texts().count { it.contains("直列コンデンサの分担電圧") } == 1)
        check(store.record("new", replacement, 25, 0, true))
        recreate()
        check(texts().any { it.contains("連続正解 1 / 2 回") })
        click("戻る")
        check(texts().any { it.startsWith("理論") && it.endsWith("回答 5 件") })
        click("記録の消去")
        checkDialogButton("消去")
        check(prefs.all.isEmpty())
        recreate()
    }

    private fun checkCalculatorKeyboardFocus() {
        click("10問に挑戦")
        sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
        val toggle = checkNotNull(visibleButton("電卓を開く", scrollTo = false))
        runOnMainSync { check(toggle.requestFocus()) }
        for (expected in listOf("電卓を閉じる", "電卓を開く")) {
            sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
            waitForIdleSync()
            uiAutomation.waitForIdle(320, 5_000)
            runOnMainSync {
                check((screen.currentFocus as? TextView)?.text == expected) {
                    "電卓の開閉後にキーボードの位置が失われました: $expected"
                }
            }
        }
    }

    private fun captureStoreGraphics() {
        capture = true
        click("公式一覧")
        click("理論")
        shot("04-formulas")
        click("戻る")
        click("戻る")
        click("理論\n", prefix = true)
        click("RL直列回路の電流\n", prefix = true)
        val template = Catalog.all.single { it.id == "D3-T11" }
        val key = (0L..1000L).asSequence().map { template.generate(it) }.first {
            it.inputs.any { input -> input.symbol == "R" && input.value == 12.0 } &&
                it.inputs.any { input -> input.symbol == "X" && input.value == 16.0 }
        }.key
        nextCaptureSession = Session(Mode.SINGLE, listOf(key)).save()
        recreate()
        shot("01-question")
        val text = checkNotNull(prompt())
        fun given(symbol: String) = checkNotNull(Regex(" $symbol = ([0-9]+) Ω").find(text)).groupValues[1]
        click("電卓を開く")
        for (value in listOf(given("R"), given("X"))) {
            value.forEach { click(it.toString()) }
            click("×")
            value.forEach { click(it.toString()) }
            click("M+")
        }
        click("MR")
        click("√")
        shot("02-calculator")
        click("電卓を閉じる")
        clickRadio(0)
        click("解答する")
        SystemClock.sleep(500)
        shot("03-explanation")
        click("戻る")
        click("この科目の10問")
        repeat(10) { index ->
            clickRadio(0)
            click("解答する")
            click(if (index == 9) "結果を見る" else "次の問題")
        }
        shot("05-results")
    }

    private fun visibleButton(text: String, scrollTo: Boolean, prefix: Boolean = false): View? {
        var found: View? = null
        runOnMainSync {
            val matches = views(screen.window.decorView).filterIsInstance<TextView>().filter {
                it.isClickable && if (prefix) it.text.startsWith(text) else it.text == text
            }
            found = matches.lastOrNull()?.apply {
                if (scrollTo) requestRectangleOnScreen(Rect(0, 0, width, height), true)
            }
        }
        return found
    }

    private fun pageScrollY(): Int {
        var y = 0
        runOnMainSync { y = views(screen.window.decorView).filterIsInstance<ScrollView>().first().scrollY }
        return y
    }

    private fun checkListReturn(text: String, prefix: Boolean = false) {
        val button = checkNotNull(visibleButton(text, scrollTo = true, prefix = prefix)) as TextView
        val y = pageScrollY()
        check(y > 0) { "一覧をスクロールできませんでした: $text" }
        click(button.text.toString(), last = true)
        recreate()
        click("戻る")
        uiAutomation.waitForIdle(320, 5_000)
        check(pageScrollY() == y) { "一覧のスクロール位置が復元されませんでした: $text" }
    }

    private fun checkReviewReturn(prefs: android.content.SharedPreferences) {
        val editor = prefs.edit()
        for (template in Catalog.all) editor.putString("progress.${template.id}", "2|1|×○|1")
        check(editor.commit())
        recreate()
        click("間違えた問題を復習", prefix = true)
        val item = checkNotNull(visibleButton("法規　変圧器の1日", scrollTo = true, prefix = true)) as TextView
        val before = pageScrollY()
        check(before > 0)
        click(item.text.toString())
        val state = Bundle()
        runOnMainSync { callActivityOnSaveInstanceState(screen, state) }
        val session = checkNotNull(Session.restore(state.getBundle("session"), Catalog.all.map { it.id }.toSet()))
        val question = Catalog.all.single { it.id == session.key.templateId }.generate(session.key.seed)
        clickRadio(question.correctIndex)
        click("解答する")
        click("戻る")
        uiAutomation.waitForIdle(320, 5_000)
        check(texts().none { it == item.text.toString() })
        check(pageScrollY() in 1..before)
        click("戻る")
    }

    private fun checkFailedRecord(prefs: android.content.SharedPreferences) {
        click("10問に挑戦")
        clickRadio(0)
        val before = prefs.all.toMap()
        val directory = File(targetContext.applicationInfo.dataDir, "shared_prefs")
        val saved = File(directory.parentFile, "shared_prefs-restoration-check")
        check(directory.renameTo(saved))
        try {
            check(directory.createNewFile())
            click("解答する")
            check(texts().any { it.startsWith("正答") })
            check(texts().none { it == "解答する" })
            check(prefs.all == before)
            recreate()
            check(texts().any { it.startsWith("正答") })
            check(prefs.all == before)
        } finally {
            if (directory.isFile) check(directory.delete())
            check(saved.renameTo(directory))
        }
    }

    private fun checkLastKeyVisible() {
        val config = screen.resources.configuration
        if (config.screenHeightDp < 340 || config.fontScale > 1.01f) return
        runOnMainSync {
            val buttons = views(screen.window.decorView).filter { it.tag == "calculator-key" }.toList()
            check(buttons.size == Key.entries.size)
            for (button in buttons) {
                val visible = Rect()
                check(button.getGlobalVisibleRect(visible) &&
                    visible.width() == button.width && visible.height() == button.height &&
                    button.width >= screen.dp(48) && button.height >= screen.dp(48)) {
                    "標準文字サイズで電卓の ${(button as TextView).text} キーが収まりません。"
                }
            }
        }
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
        val deadline = SystemClock.uptimeMillis() + 5_000L
        while (SystemClock.uptimeMillis() < deadline) {
            val button = uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText(text)
                ?.firstOrNull { it.text?.toString() == text && it.isClickable && it.isVisibleToUser }
            if (button?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) {
                uiAutomation.waitForIdle(320, 5_000)
                return
            }
            SystemClock.sleep(50)
        }
        error("ダイアログのボタンが表示されません: $text")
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

    private fun click(text: String, prefix: Boolean = false, spoken: Boolean = false, last: Boolean = false) {
        clickView(text, last) {
            val value = if (spoken) it.contentDescription?.toString() else (it as? TextView)?.text?.toString()
            if (prefix) value?.startsWith(text) == true else value == text
        }
    }

    private fun clickRadio(index: Int) =
        clickView("選択肢 ${index + 1}") { it is RadioButton && it.text.startsWith("${index + 1}.") }

    private fun clickView(name: String, last: Boolean = false, predicate: (View) -> Boolean) {
        uiAutomation.waitForIdle(320, 5_000)
        val bounds = Rect()
        var clicked = false
        val deadline = SystemClock.uptimeMillis() + 3_000L
        while (!clicked && SystemClock.uptimeMillis() < deadline) {
            runOnMainSync {
                val matches = views(screen.window.decorView).filter { it.isShown && predicate(it) }
                val view = if (last) matches.lastOrNull() else matches.firstOrNull()
                if (view != null) {
                    view.requestRectangleOnScreen(Rect(0, 0, view.width, view.height), true)
                    if (view.isEnabled && view.getGlobalVisibleRect(bounds) && bounds.height() >= minOf(24, view.height)) {
                        clicked = view.performClick()
                    }
                }
            }
            if (!clicked) SystemClock.sleep(50)
        }
        check(clicked) { "Button is outside the viewport or missing: $name; ${texts().take(7)}" }
        waitForIdleSync()
    }

    private fun rotate(request: Int, expected: Int) {
        if (screen.resources.configuration.orientation != expected) {
            replaceActivity { requestedOrientation = request }
            check(screen.resources.configuration.orientation == expected)
        }
    }

    private fun recreate() = replaceActivity { recreate() }

    override fun callActivityOnCreate(activity: Activity, icicle: Bundle?) {
        val captureSession = nextCaptureSession
        if (captureSession != null && icicle != null) {
            icicle.putBundle("session", captureSession)
            nextCaptureSession = null
        }
        super.callActivityOnCreate(activity, icicle)
    }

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
