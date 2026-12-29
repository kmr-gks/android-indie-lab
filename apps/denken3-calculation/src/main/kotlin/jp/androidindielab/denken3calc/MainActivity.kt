package jp.androidindielab.denken3calc

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Toast
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import jp.androidindielab.denken3calc.drill.Calculator
import jp.androidindielab.denken3calc.drill.Catalog
import jp.androidindielab.denken3calc.drill.Key
import jp.androidindielab.denken3calc.drill.Question
import jp.androidindielab.denken3calc.drill.ReviewStatus
import jp.androidindielab.denken3calc.drill.Subject
import jp.androidindielab.denken3calc.drill.Template
import jp.androidindielab.denken3calc.drill.differentQuestion
import jp.androidindielab.denken3calc.drill.sessionTemplates
import jp.androidindielab.gameui.append
import jp.androidindielab.gameui.column
import jp.androidindielab.gameui.dp
import jp.androidindielab.gameui.fitGameScreen
import jp.androidindielab.gameui.pageScroll
import jp.androidindielab.gameui.privacyPolicyButton
import jp.androidindielab.gameui.roundedSurface
import jp.androidindielab.gameui.useJapaneseGlyphs
import kotlin.math.roundToInt
import kotlin.random.Random

class MainActivity : Activity() {
    private enum class Page { HOME, SUBJECT, REVIEW, FORMULAS, FORMULA_SUBJECT, QUIZ }

    private val templates = Catalog.available(BuildConfig.INCLUDE_DRAFTS)
    private val allowed = templates.associateBy(Template::id)
    private lateinit var store: ProgressStore
    private var page = Page.HOME
    private var quizReturn = Page.HOME
    private var quizReturnY = 0
    private var subject = Subject.THEORY
    private var session: Session? = null
    private var reviewIndex = -1
    private var resultY = 0
    private var calculator = Calculator()
    private var calculatorOpen = false
    private var scroll: ScrollView? = null
    private var calculatorScroll: ScrollView? = null
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && lastNonConfigurationInstance == null && !isTaskRoot &&
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        ) {
            finish()
            return
        }
        store = ProgressStore(getSharedPreferences("study", MODE_PRIVATE))
        page = parsePage(savedInstanceState?.getString("page"))
        quizReturn = parsePage(savedInstanceState?.getString("quizReturn"))
        quizReturnY = savedInstanceState?.getInt("quizReturnY") ?: 0
        subject = Subject.entries.firstOrNull { it.name == savedInstanceState?.getString("subject") } ?: Subject.THEORY
        session = Session.restore(savedInstanceState?.getBundle("session"), allowed.keys)
        reviewIndex = savedInstanceState?.getInt("reviewIndex", -1) ?: -1
        resultY = savedInstanceState?.getInt("resultY") ?: 0
        calculator = Calculator.restore(savedInstanceState?.getStringArrayList("calculator"))
        calculatorOpen = savedInstanceState?.getBoolean("calculatorOpen") ?: false
        if (page == Page.QUIZ && session == null) page = Page.HOME
        render(savedInstanceState?.getInt("scroll") ?: 0, savedInstanceState?.getInt("calculatorScroll") ?: 0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("page", page.name)
        outState.putString("quizReturn", quizReturn.name)
        outState.putInt("quizReturnY", quizReturnY)
        outState.putString("subject", subject.name)
        outState.putBundle("session", session?.save())
        outState.putInt("reviewIndex", reviewIndex)
        outState.putInt("resultY", resultY)
        outState.putStringArrayList("calculator", calculator.save())
        outState.putBoolean("calculatorOpen", calculatorOpen)
        outState.putInt("scroll", scroll?.scrollY ?: 0)
        outState.putInt("calculatorScroll", calculatorScroll?.scrollY ?: 0)
    }

    // API 24–32 have no platform gesture callback.
    @SuppressLint("GestureBackNavigation")
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (Build.VERSION.SDK_INT < 33 && page != Page.HOME) goBack() else super.onBackPressed()
    }

    private fun goBack() {
        if (page == Page.QUIZ && reviewIndex >= 0) {
            reviewIndex = -1
            render(resultY)
            return
        }
        val drill = session
        if (page == Page.QUIZ && drill != null && drill.mode != Mode.SINGLE &&
            !drill.finished && drill.scores.any { it != 0 }
        ) {
            AlertDialog.Builder(this)
                .setTitle("練習を終了しますか？")
                .setMessage("ここまでの回答は学習記録に残ります。この練習の続きは再開できません。")
                .setNegativeButton("続ける", null)
                .setPositiveButton("終了する") { _, _ -> navigate(quizReturn) }
                .show().window?.decorView?.useJapaneseGlyphs()
            return
        }
        navigate(when (page) {
            Page.QUIZ -> quizReturn
            Page.FORMULA_SUBJECT -> Page.FORMULAS
            else -> Page.HOME
        })
    }

    private fun updateBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return
        val callback = backCallback
        if (page == Page.HOME && callback != null) {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
            backCallback = null
        } else if (page != Page.HOME && callback == null) {
            backCallback = OnBackInvokedCallback(::goBack).also {
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, it)
            }
        }
    }

    private fun parsePage(name: String?) = Page.entries.firstOrNull { it.name == name } ?: Page.HOME

    private fun navigate(to: Page) {
        val y = if (page == Page.QUIZ && to == quizReturn) quizReturnY else 0
        if (to != Page.QUIZ) session = null
        page = to
        render(y)
    }

    private fun render(
        y: Int = 0,
        calculatorY: Int = 0,
        focusTag: String? = null,
        keyboard: Boolean = false,
    ) {
        updateBackCallback()
        calculatorScroll = null
        if (page == Page.QUIZ && session?.finished == false) {
            showQuestion(checkNotNull(session), y, calculatorY)
            val root = window.decorView
            if (focusTag != null) root.post {
                val target = root.findViewWithTag<View>(focusTag) ?: return@post
                if (keyboard && !target.isInTouchMode) {
                    target.isFocusable = true
                    target.requestFocus()
                }
                val accessibility = getSystemService(AccessibilityManager::class.java)
                if (accessibility.isEnabled && accessibility.isTouchExplorationEnabled) {
                    target.performAccessibilityAction(
                        AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null,
                    )
                }
            }
            return
        }
        val content = column(10)
        when (page) {
            Page.HOME -> home(content)
            Page.SUBJECT -> subjectPage(content)
            Page.REVIEW -> reviewPage(content)
            Page.FORMULAS -> formulaIndex(content)
            Page.FORMULA_SUBJECT -> formulaPage(content)
            Page.QUIZ -> {
                val drill = checkNotNull(session)
                if (reviewIndex in drill.keys.indices) reviewAnswer(content, drill) else results(content, drill)
            }
        }
        val viewport = pageScroll().apply { addView(content) }
        scroll = viewport
        fitGameScreen(viewport, Color.WHITE)
        protectNewControls(viewport)
        if (y > 0) viewport.post { viewport.scrollTo(0, y) }
    }

    private fun header(content: LinearLayout, text: String, back: Page? = null) {
        if (back != null) content.append(backControl { navigate(back) }, 0)
        content.append(title(text), 8)
    }

    private fun home(content: LinearLayout) = with(content) {
        header(this, getString(R.string.app_name))
        if (templates.any { it.reviewStatus == ReviewStatus.draft }) {
            append(label("内容確認前の問題を含む試用版です", 14f, MUTED), 8)
        }
        if (templates.isEmpty()) append(label("公開できる問題を確認中です。"), 14)
        val wholeDrill = if (templates.size >= 10 || templates.isEmpty()) "10問に挑戦" else "${templates.size}問に挑戦"
        append(control(wholeDrill, primary = true) { startMixed(templates) }.apply {
            isEnabled = templates.isNotEmpty()
        }, 16)
        for (entry in Subject.entries) {
            val group = forSubject(entry)
            val records = group.map { store.progress(it.id) }
            val answered = records.sumOf { it.answered }
            val correct = records.sumOf { it.correct }
            val rate = if (answered == 0L) "—" else "${(100.0 * correct / answered).roundToInt()}%"
            append(row("${entry.label}\n正答率 $rate　回答 $answered 件") {
                subject = entry
                navigate(Page.SUBJECT)
            }.apply { isEnabled = group.isNotEmpty() }, 8)
        }
        rule()
        append(row("間違えた問題を復習（${reviewTemplates().size}件）") { navigate(Page.REVIEW) }, 12)
        append(row("公式一覧") { navigate(Page.FORMULAS) }, 8)
        append(control("記録の消去") { confirmClear() }, 10)
        append(privacyPolicyButton("https://kmr-gks.github.io/android-indie-lab/denken3-calculation/privacy/", ACCENT))
    }

    private fun forSubject(value: Subject) = templates.filter { it.subject == value }
    private fun reviewTemplates() = templates.filter { store.progress(it.id).needsReview }

    private fun subjectPage(content: LinearLayout) = with(content) {
        header(this, subject.label, Page.HOME)
        val group = forSubject(subject)
        val count = minOf(10, group.size)
        append(control("この科目の${count}問", primary = true) { startMixed(group) }, 12)
        for (template in group) {
            val recent = store.progress(template.id).recent
            val history = if (recent.isEmpty()) "未回答" else "直近　${recent.toList().joinToString(" ")}"
            append(row("${template.title}\n$history") { start(Mode.SINGLE, listOf(template)) }, 8)
        }
    }

    private fun reviewPage(content: LinearLayout) = with(content) {
        header(this, "間違えた問題を復習", Page.HOME)
        append(label("間違えた問題は、同じ種類の問題に2回続けて正解すると一覧から外れます。"), 8)
        val pending = reviewTemplates()
        if (pending.isEmpty()) {
            append(label("復習する問題はありません。", color = MUTED), 12)
        } else {
            append(control("まとめて復習", primary = true) {
                start(Mode.REVIEW, sessionTemplates(pending, Random.nextLong(), pending.size))
            }, 12)
            for (template in pending) {
                val streak = store.progress(template.id).reviewStreak
                append(row("${template.subject.label}　${template.title}\n連続正解 $streak / 2 回") {
                    start(Mode.SINGLE, listOf(template))
                }, 8)
            }
        }
    }

    private fun formulaIndex(content: LinearLayout) = with(content) {
        header(this, "公式一覧", Page.HOME)
        if (templates.isEmpty()) append(label("公開できる問題を確認中です。"), 12)
        for (entry in Subject.entries) {
            append(row(entry.label) {
                subject = entry
                navigate(Page.FORMULA_SUBJECT)
            }.apply { isEnabled = forSubject(entry).isNotEmpty() }, 8)
        }
        append(label("このアプリは試験実施機関とは関係のない非公式アプリです。", 13f, MUTED), 20)
    }

    private fun formulaPage(content: LinearLayout) = with(content) {
        header(this, "${subject.label}の公式", Page.FORMULAS)
        for (template in forSubject(subject)) {
            rule()
            append(title(template.title, 19f), 12)
            append(label(mathText(template.formula), 17f, ACCENT), 6)
            append(label(mathText(template.symbols), 14f, MUTED), 8)
            if (template.conversion.isNotEmpty()) {
                append(title("単位換算", 16f), 10)
                append(label(mathText(template.conversion), 15f), 4)
            }
            append(label(mathText(template.note), 15f), 8)
            append(control("この公式の問題を解く") { start(Mode.SINGLE, listOf(template)) }, 6)
        }
    }

    private fun confirmClear() {
        val dialog = AlertDialog.Builder(this)
            .setTitle("学習記録を消去しますか？")
            .setMessage("回答の記録と復習する問題が消えます。")
            .setNegativeButton("キャンセル", null)
            .setPositiveButton("消去") { _, _ ->
                if (store.clear()) render() else storageError()
            }.show()
        dialog.window?.decorView?.useJapaneseGlyphs()
    }

    private fun startMixed(templates: List<Template>) = start(Mode.TEN, sessionTemplates(templates, Random.nextLong()))

    private fun start(mode: Mode, templates: List<Template>, previous: Map<String, Question> = emptyMap()) {
        if (templates.isEmpty()) return
        if (page != Page.QUIZ) {
            quizReturn = page
            quizReturnY = scroll?.scrollY ?: 0
        }
        reviewIndex = -1
        session = Session(mode, templates.map {
            val last = store.previousSeed(it.id)?.let(it::generate)
            differentQuestion(it, Random.nextLong(), previous[it.id], last).key
        })
        navigate(Page.QUIZ)
    }

    private fun showQuestion(drill: Session, y: Int, calculatorY: Int) {
        val template = allowed.getValue(drill.key.templateId)
        val question = template.generate(drill.key.seed)
        if (drill.answer == -1) {
            store.recentAnswer(drill.token, template.id)?.let { drill.confirm(it, it == question.correctIndex) }
        }

        val content = column(10)
        val viewport = pageScroll().apply { addView(content) }
        scroll = viewport
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val split = landscape &&
            resources.configuration.screenWidthDp >= 540 && calculatorOpen
        val frame = column()
        val panes = if (split) LinearLayout(this) else StackedQuestionPanes(this)
        panes.addView(viewport, if (split) LinearLayout.LayoutParams(0, -1, 0.39f)
            else LinearLayout.LayoutParams(-1, 0, 1f))
        frame.addView(panes, LinearLayout.LayoutParams(-1, 0, 1f))
        val calculatorToggle = control(if (calculatorOpen) "電卓を閉じる" else "電卓を開く") {
            calculatorOpen = !calculatorOpen
            render(viewport.scrollY, focusTag = "calculator-toggle", keyboard = !viewport.isInTouchMode)
        }.apply { tag = "calculator-toggle" }
        val calculatorControls = LinearLayout(this).apply {
            addView(calculatorToggle, LinearLayout.LayoutParams(0, -2, 1f))
            if (calculatorOpen) {
                addView(control("使い方") {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("電卓の使い方")
                        .setMessage(
                            "逆数は 1 ÷ 数 = で求められます。\n" +
                                "表示中の値の逆数は、続けて ÷ ÷ = = と押します。\n" +
                                "÷ = だけでは逆数にならず、1 になります。",
                        )
                        .setPositiveButton("閉じる", null)
                        .show().window?.decorView?.useJapaneseGlyphs()
                })
            }
        }
        frame.append(calculatorControls)
        if (calculatorOpen) {
            val calculatorPane = calculatorPanel(compact = landscape && resources.configuration.screenWidthDp >= 330)
            panes.addView(calculatorPane, if (split) LinearLayout.LayoutParams(0, -1, 0.61f)
                else LinearLayout.LayoutParams(-1, -2))
            calculatorScroll?.let { keys -> keys.post { keys.scrollTo(0, calculatorY) } }
        }

        content.append(backControl(::goBack))
        val position = when {
            drill.mode == Mode.SINGLE -> "個別練習"
            drill.retry != null -> "追加練習　${drill.index + 1} / ${drill.keys.size} 問"
            else -> "${drill.index + 1} / ${drill.keys.size} 問"
        }
        content.append(label("$position　${template.subject.label}・${template.field}", 14f, ACCENT).apply {
            tag = "question-start"
        }, 4)
        content.append(title(template.title, 22f), 8)
        content.append(label(mathText(question.prompt)), 8)
        val answer = drill.answer
        val group = RadioGroup(this)
        val submit = control("解答する", primary = true) {
            val chosen = drill.choice
            if (chosen in question.choices.indices) {
                val correct = chosen == question.correctIndex
                val recorded = store.record(drill.token, template.id, question.key.seed, chosen, correct)
                drill.confirm(chosen, correct)
                render(viewport.scrollY, calculatorScroll?.scrollY ?: 0, focusTag = "verdict")
                scroll?.let { newScroll ->
                    newScroll.post {
                        val verdict = newScroll.findViewWithTag<View>("verdict")
                        if (verdict != null) newScroll.smoothScrollTo(0, verdict.top)
                    }
                }
                if (!recorded) storageError()
            }
        }.apply { isEnabled = drill.choice != -1 }
        for ((index, option) in question.choices.withIndex()) {
            val suffix = when {
                answer == -1 -> ""
                index == question.correctIndex && index == answer -> "（選んだ答え・正答）"
                index == question.correctIndex -> "（正答）"
                index == answer -> "（選んだ答え・不正解）"
                else -> ""
            }
            group.addView(RadioButton(this).apply {
                id = View.generateViewId()
                text = "${index + 1}.　${option.display}$suffix"
                textSize = 16f
                minimumHeight = dp(48)
                setPadding(dp(4), dp(6), dp(4), dp(6))
                setTextColor(if (answer != -1 && index == question.correctIndex) CORRECT else INK)
                isClickable = answer == -1
                isFocusable = true
                isChecked = index == if (answer == -1) drill.choice else answer
                setOnClickListener {
                    if (answer == -1) {
                        drill.choice = index
                        submit.isEnabled = true
                    }
                }
                isClickable = answer == -1
            }, RadioGroup.LayoutParams(-1, -2))
        }
        content.append(group, 10)
        if (answer == -1) {
            content.append(submit, 8)
        } else {
            showAnswer(content, answer, template, question, answer == question.correctIndex)
            content.append(control("数値を変えてもう一度") { retry(drill, template, question) }, 16)
        }
        if (drill.mode != Mode.SINGLE && (answer != -1 || drill.retry != null)) {
            val next = if (drill.index == drill.keys.lastIndex) "結果を見る" else "次の問題"
            content.append(control(next, primary = true) {
                drill.index++
                drill.retry = null
                drill.attempt = 0
                drill.choice = -1
                drill.answer = -1
                render(calculatorY = calculatorScroll?.scrollY ?: 0,
                    focusTag = "question-start", keyboard = !viewport.isInTouchMode)
            }, 5)
        }
        frame.useJapaneseGlyphs()
        fitGameScreen(frame, Color.WHITE)
        protectNewControls(frame)
        viewport.post { viewport.scrollTo(0, y) }
    }

    private fun showAnswer(
        content: LinearLayout,
        answer: Int,
        template: Template,
        question: Question,
        correct: Boolean,
    ) = with(content) {
        rule(8)
        append(label(if (correct) "正解" else "不正解", 21f, if (correct) CORRECT else WRONG).apply {
            tag = "verdict"
        }, 8)
        append(label("正答　${question.correctIndex + 1}.　${question.choices[question.correctIndex].display}"), 8)
        if (!correct && answer in question.choices.indices) {
            val reason = question.choices[answer].explanation
                ?: "よくある誤りには当てはまりません。途中式と比べてみましょう。"
            append(label(mathText("選んだ答え　$reason"), color = WRONG), 8)
        }
        for (section in question.solution) {
            append(title(section.substringBefore('\n'), 17f), 13)
            append(label(mathText(section.substringAfter('\n'))), 4)
        }
        val otherErrors = question.choices.withIndex().filter { it.index != answer && it.value.explanation != null }
        if (otherErrors.isNotEmpty()) {
            append(title("ほかの選択肢の考え違い", 17f), 16)
            for ((index, option) in otherErrors) {
                append(label(mathText("${index + 1}.　${option.explanation}"), 15f, MUTED), 5)
            }
        }
        append(label(mathText(template.note), 15f), 12)
    }

    private fun retry(drill: Session, template: Template, question: Question) {
        drill.retry = differentQuestion(template, Random.nextLong(), question).key
        drill.attempt++
        drill.choice = -1
        drill.answer = -1
        render(calculatorY = calculatorScroll?.scrollY ?: 0,
            focusTag = "question-start", keyboard = scroll?.isInTouchMode == false)
    }

    private fun results(content: LinearLayout, drill: Session) = with(content) {
        header(this, "結果", quizReturn)
        append(title("${drill.scores.count { it == 1 }} / ${drill.keys.size} 問正解", 22f), 12)
        for ((index, key) in drill.keys.withIndex()) {
            val template = allowed.getValue(key.templateId)
            val verdict = if (drill.scores[index] == 1) "正解" else "不正解"
            append(row("${index + 1}.　${template.title}\n$verdict") {
                resultY = scroll?.scrollY ?: 0
                reviewIndex = index
                render()
            }.apply { setTextColor(if (drill.scores[index] == 1) CORRECT else WRONG) }, 10)
        }
        val missed = drill.keys.filterIndexed { index, _ -> drill.scores[index] == -1 }
        if (missed.isNotEmpty()) append(control("間違えた問題をもう一度", primary = true) {
            val previous = missed.associate { it.templateId to allowed.getValue(it.templateId).generate(it.seed) }
            start(Mode.REVIEW, missed.map { allowed.getValue(it.templateId) }, previous)
        }, 18)
        append(control("ホームへ") { navigate(Page.HOME) }, 8)
    }

    private fun reviewAnswer(content: LinearLayout, drill: Session) = with(content) {
        val key = drill.keys[reviewIndex]
        val template = allowed.getValue(key.templateId)
        val question = template.generate(key.seed)
        val answer = drill.scoredAnswers[reviewIndex]
        append(backControl(::goBack))
        header(this, "${reviewIndex + 1}問目の見直し")
        append(title(template.title, 22f), 8)
        append(label(mathText(question.prompt)), 8)
        val selected = question.choices.getOrNull(answer)
        append(label(if (selected == null) "選んだ答えは保存されていません。"
            else "選んだ答え　${answer + 1}.　${selected.display}"), 10)
        showAnswer(this, answer, template, question, drill.scores[reviewIndex] == 1)
    }

    private fun calculatorPanel(compact: Boolean): LinearLayout {
        val panel = column(6).apply { background = roundedSurface(TINT, BORDER) }
        val pad = column()
        val display = monoLabel(calculator.display, 27f).apply {
            tag = "calculator-display"
            setSingleLine()
        }
        val displaySize = display.textSize
        fun fitDisplay(width: Int) {
            val available = width - display.compoundPaddingLeft - display.compoundPaddingRight
            if (available <= 0) return
            val paint = android.text.TextPaint(display.paint).apply { textSize = displaySize }
            val measured = paint.measureText(display.text.toString())
            val size = if (measured > available) displaySize * (available - 1) / measured else displaySize
            display.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size)
        }
        display.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) fitDisplay(right - left)
        }
        display.apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            gravity = android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL
        }
        val memory = label("M", 15f, ACCENT).apply { contentDescription = "メモリ使用中" }
        val header = LinearLayout(this).apply {
            gravity = android.view.Gravity.CENTER_VERTICAL
            addView(memory, LinearLayout.LayoutParams(-2, -2))
            addView(display, LinearLayout.LayoutParams(0, -2, 1f))
        }
        fun update() {
            display.text = calculator.display
            fitDisplay(display.width)
            memory.visibility = if (calculator.hasMemory) View.VISIBLE else View.GONE
        }
        panel.append(header)
        update()
        val rows = if (compact) listOf(
            listOf(Key.SEVEN, Key.EIGHT, Key.NINE, Key.DIVIDE, Key.MEMORY_CLEAR, Key.MEMORY_READ),
            listOf(Key.FOUR, Key.FIVE, Key.SIX, Key.TIMES, Key.MEMORY_MINUS, Key.MEMORY_PLUS),
            listOf(Key.ONE, Key.TWO, Key.THREE, Key.MINUS, Key.SIGN, Key.ROOT),
            listOf(Key.ZERO, Key.POINT, Key.EQUALS, Key.PLUS, Key.ALL_CLEAR, Key.CLEAR),
        ) else listOf(
            listOf(Key.MEMORY_CLEAR, Key.MEMORY_READ, Key.MEMORY_MINUS, Key.MEMORY_PLUS),
            listOf(Key.ALL_CLEAR, Key.CLEAR, Key.SIGN, Key.ROOT),
            listOf(Key.SEVEN, Key.EIGHT, Key.NINE, Key.DIVIDE),
            listOf(Key.FOUR, Key.FIVE, Key.SIX, Key.TIMES),
            listOf(Key.ONE, Key.TWO, Key.THREE, Key.MINUS),
            listOf(Key.ZERO, Key.POINT, Key.EQUALS, Key.PLUS),
        )
        for (keys in rows) {
            val row = LinearLayout(this)
            val margin = dp(if (compact) 1 else 2)
            for (key in keys) {
                val button: Button = calculatorKey(key.label, primary = key == Key.EQUALS) {
                    calculator.press(key)
                    update()
                }.apply {
                    tag = "calculator-key"
                    contentDescription = key.spoken
                    minWidth = dp(48)
                    minimumWidth = dp(48)
                }
                row.addView(button, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(margin, margin, margin, margin) })
            }
            pad.append(row)
        }
        val keys = ScrollView(this).apply {
            isFillViewport = true
            addView(pad)
        }
        calculatorScroll = keys
        panel.addView(keys, LinearLayout.LayoutParams(-1, 0, 1f))
        return panel
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun protectNewControls(root: View) {
        val deadline = SystemClock.uptimeMillis() + 500L
        fun visit(view: View) {
            if (view.isClickable && view.tag != "calculator-key") {
                view.setOnTouchListener { _, event -> event.downTime < deadline }
            }
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) visit(view.getChildAt(index))
            }
        }
        visit(root)
    }

    private fun storageError() {
        Toast.makeText(this, "学習記録を保存できませんでした。", Toast.LENGTH_LONG).show()
    }
}
