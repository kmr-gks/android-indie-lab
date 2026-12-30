package jp.androidindielab.learning

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.database.sqlite.SQLiteException
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.format.DateUtils
import android.text.style.LocaleSpan
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import java.util.BitSet
import java.util.Locale
import kotlin.math.roundToInt

class StudyActivity : Activity() {
    private enum class Screen { SUBJECTS, QUESTION, HISTORY }

    private lateinit var history: StudyHistory
    private var qualifications = emptyList<Qualification>()
    private var privacyPolicyUrl: String? = null
    private var qualification: Qualification? = null
    private var subjectId: String? = null
    private var study: SubjectStudy? = null
    private var selectedChoice: Int? = null
    private var screen = Screen.SUBJECTS
    private lateinit var scroll: ScrollView
    private lateinit var page: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && !isTaskRoot &&
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        ) {
            finish()
            return
        }
        history = StudyHistory(this)
        try {
            val app = loadStudyApp(assets)
            qualifications = app.qualifications
            privacyPolicyUrl = app.privacyPolicyUrl
        } catch (exception: Exception) {
            Log.e("StudyActivity", "Could not load study content", exception)
            startPage("学習")
            text("問題データを読み込めませんでした。")
            return
        }
        qualification = qualifications.first()
        val restoredScroll = try {
            val qualificationId = if (savedInstanceState != null) {
                savedInstanceState.getString("qualification")
            } else {
                getPreferences(MODE_PRIVATE).getString(LAST_QUALIFICATION, null)
            }
            qualification = qualifications.firstOrNull { it.id == qualificationId }
                ?: qualifications.first()
            restore(savedInstanceState)
        } catch (exception: RuntimeException) {
            Log.w("StudyActivity", "Could not restore study screen", exception)
            null
        }
        render(savedHistory = savedInstanceState)
        if (restoredScroll != null && savedInstanceState != null) restoreScroll(restoredScroll, savedInstanceState)
    }

    private fun restore(state: Bundle?): Int? {
        if (state == null) return null
        val current = checkNotNull(qualification)
        when (state.getString("screen")) {
            Screen.HISTORY.name -> screen = Screen.HISTORY
            Screen.QUESTION.name -> {
                if (current.id != state.getString("qualification")) return null
                val subject = state.getString("subject") ?: return null
                val questionId = state.getString("question") ?: return null
                val questions = current.forSubject(subject)
                val restored = SubjectStudy.resume(current.id, questions, history, questionId) ?: return null
                when (val question = restored.current) {
                    is QuestionStudy.Choice -> {
                        if (state.containsKey("blank")) return null
                        question.session.restore(questionId, state.getInt("answer", -1).takeIf { it >= 0 })
                        selectedChoice = state.getInt("choice", -1).takeIf { it in question.question.choices.indices }
                    }
                    is QuestionStudy.Blanks -> {
                        val saved = state.getString("blank") ?: return null
                        if (!question.restoreState(saved)) return null
                        restoredBlank = state.getLong("openBlank").takeIf { it > 0 }
                    }
                }
                subjectId = subject
                study = restored
                screen = Screen.QUESTION
            }
        }
        return state.getInt("scroll", state.getInt("blankScroll")).coerceAtLeast(0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::scroll.isInitialized) outState.putInt("scroll", scroll.scrollY)
        historyRows?.let { rows ->
            outState.putLong("newest", newestHistoryId)
            outState.putInt("displayed", rows.childCount)
            outState.putByteArray("expanded", expandedRows.toByteArray())
            val top = scroll.scrollY + scroll.paddingTop - page.top - rows.top
            if (top >= 0) {
                for (index in 0 until rows.childCount) {
                    val row = rows.getChildAt(index)
                    if (row.bottom <= top) continue
                    outState.putInt("anchor", index)
                    outState.putInt("offset", top - row.top)
                    break
                }
            }
        }
        outState.putString("screen", screen.name)
        outState.putString("qualification", qualification?.id)
        outState.putString("subject", subjectId)
        study?.current?.let {
            outState.putString("question", it.question.id)
            when (it) {
                is QuestionStudy.Choice -> outState.putInt("answer", it.session.answer ?: -1)
                is QuestionStudy.Blanks -> {
                    if (activeDialog?.isShowing == true) openBlank?.let { number -> outState.putLong("openBlank", number) }
                    outState.putString("blank", it.saveState())
                }
            }
        }
        outState.putInt("choice", selectedChoice ?: -1)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        activeDialog?.dismiss()
        if (::history.isInitialized) history.close()
        super.onDestroy()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() = goBack()

    private var backCallback: OnBackInvokedCallback? = null

    private fun updateBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return
        if (screen == Screen.SUBJECTS) {
            backCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
            backCallback = null
        } else if (backCallback == null) {
            val callback = OnBackInvokedCallback { goBack() }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            backCallback = callback
        }
    }

    private fun goBack() {
        if (screen == Screen.SUBJECTS) finish() else openSubjects()
    }

    internal var restoredBlank: Long? = null
    internal var openBlank: Long? = null
    internal var activeDialog: AlertDialog? = null

    private fun openSubjects() {
        if (activeDialog?.isShowing == true) return
        if ((study?.current as? QuestionStudy.Blanks)?.session?.hasUnsubmittedAnswers == true) {
            openBlank = null
            activeDialog = AlertDialog.Builder(this)
                .setMessage("選んだ解答は保存されません。科目一覧に戻りますか？")
                .setNegativeButton("問題に戻る", null)
                .setPositiveButton("科目一覧へ") { _, _ -> returnToSubjects() }
                .create()
                .showWithJapaneseGlyphs()
            return
        }
        returnToSubjects()
    }

    private fun returnToSubjects() {
        screen = Screen.SUBJECTS
        study = null
        subjectId = null
        selectedChoice = null
        render()
    }

    private fun render(revealResult: Boolean = false, savedHistory: Bundle? = null) {
        val switching = ::page.isInitialized
        val current = qualification ?: return
        historyRows = null
        updateBackCallback()
        when (screen) {
            Screen.SUBJECTS -> showSubjects(current)
            Screen.QUESTION -> showQuestion(current, checkNotNull(study), revealResult)
            Screen.HISTORY -> showHistory(current, savedHistory)
        }
        if (switching) {
            page.ignoreTouchesUntil(SystemClock.uptimeMillis() + TAP_DELAY_MS)
            if (!revealResult) page.getChildAt(0).readAfterLayout()
        }
    }

    private fun View.readAfterLayout() {
        post {
            if (isAttachedToWindow && getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled) {
                focusForAccessibility()
            }
        }
    }

    private fun showSubjects(current: Qualification) {
        startPage(current.name, current.examCategory)
        if (qualifications.size > 1) {
            text("資格を選ぶ", bold = true)
            qualifications.forEach { item ->
                action(item.name, primary = item.id == current.id) {
                    qualification = item
                    getPreferences(MODE_PRIVATE).edit().putString(LAST_QUALIFICATION, item.id).apply()
                    render()
                }
            }
        }
        text("科目を選ぶ", size = 20f, bold = true, top = 16)
        current.subjects.forEach { subject ->
            val questions = current.forSubject(subject.id)
            action("${subject.name}\n${questions.size}問") {
                subjectId = subject.id
                study = SubjectStudy(current.id, questions, history)
                screen = Screen.QUESTION
                render()
            }.apply {
                isEnabled = questions.isNotEmpty()
                contentDescription = "${subject.name}、${questions.size}問"
            }
        }
        action("学習履歴を見る", primary = false) {
            screen = Screen.HISTORY
            render()
        }
        privacyPolicyUrl?.let { url ->
            val link = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
                setText(R.string.privacy_policy)
                textSize = 14f
                isAllCaps = false
                minHeight = dp(48)
                setTextColor(MUTED)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener { openPrivacyPolicy(url) }
            }
            add(link, 12)
        }
    }

    private fun openPrivacyPolicy(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url).normalizeScheme())
            .addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            activeDialog = AlertDialog.Builder(this)
                .setTitle(R.string.privacy_policy)
                .setMessage(getString(R.string.privacy_policy_no_browser, url))
                .setPositiveButton(android.R.string.ok, null)
                .create()
                .showWithJapaneseGlyphs()
        }
    }

    private fun showQuestion(current: Qualification, study: SubjectStudy, revealResult: Boolean) {
        val item = study.current
        val question = item.question
        val subject = current.subjects.first { it.id == question.subjectId }
        startPage(subject.name, "${current.name}  ・  ${study.index + 1} / ${study.total} 問")
        if (!question.isReviewed) text("検証用の問題", size = 13f, color = MUTED, top = 10)
        when (item) {
            is QuestionStudy.Choice -> showChoiceQuestion(item, revealResult)
            is QuestionStudy.Blanks -> showBlankQuestion(item, revealResult) { submitAnswer(item) { item.session.submit() } }
        }
        if (item.isSubmitted) {
            action(if (study.hasNext) "次の問題" else "学習を終える") {
                selectedChoice = null
                if (study.hasNext) {
                    study.next()
                } else {
                    this.study = null
                    subjectId = null
                    screen = Screen.HISTORY
                }
                render()
            }
        }
        action("科目一覧へ", primary = false, onClick = ::openSubjects)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun View.ignoreTouchesUntil(deadline: Long) {
        if (this is ViewGroup) {
            for (index in 0 until childCount) getChildAt(index).ignoreTouchesUntil(deadline)
        } else if (isClickable) {
            setOnTouchListener { _, event -> event.downTime < deadline }
        }
    }

    private fun showChoiceQuestion(study: QuestionStudy.Choice, revealResult: Boolean) {
        val question = study.session.question
        val answer = study.session.answer
        text(question.prompt, size = 20f, bold = true, top = 10)
        if (answer == null) {
            showChoices(study)
        } else {
            val correct = answer == question.correctAnswer
            val result = text(
                if (correct) "正解" else "不正解",
                size = 20f,
                bold = true,
                color = if (correct) ACCENT else INCORRECT,
                top = 20,
            )
            text("あなたの回答　${question.choices[answer]}", color = MUTED)
            text("正答　${question.choices[question.correctAnswer]}", bold = true)
            text("解説", bold = true, top = 20)
            text(question.explanation)
            if (revealResult) revealSubmittedResult(result)
        }
    }

    private fun showChoices(study: QuestionStudy.Choice) {
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        study.session.question.choices.forEachIndexed { index, choice ->
            val option = RadioButton(this).apply {
                id = View.generateViewId()
                tag = index
                text = choice
                textSize = 16f
                setTextColor(INK)
                buttonTintList = ColorStateList.valueOf(ACCENT)
                minHeight = dp(52)
                setPadding(dp(8), dp(6), dp(10), dp(6))
            }
            group.addView(option, RadioGroup.LayoutParams(-1, -2))
            if (selectedChoice == index) group.check(option.id)
        }
        add(group, 14)

        val submit = action("回答する") {
            val choice = selectedChoice ?: return@action
            submitAnswer(study) { study.session.submit(choice) }
        }
        submit.isEnabled = selectedChoice != null
        group.setOnCheckedChangeListener { _, checkedId ->
            selectedChoice = group.findViewById<RadioButton>(checkedId)?.tag as? Int
            submit.isEnabled = selectedChoice != null
        }
    }

    private fun submitAnswer(question: QuestionStudy, save: () -> Unit) {
        if (study?.current !== question || question.isSubmitted) return
        try {
            save()
        } catch (exception: SQLiteException) {
            Log.e("StudyActivity", "Could not save answer", exception)
            val message = SpannableString("回答を保存できませんでした。もう一度お試しください。").apply {
                setSpan(LocaleSpan(Locale.JAPAN), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            return
        }
        render(revealResult = true)
    }

    private var historyRows: LinearLayout? = null
    private var newestHistoryId = 0L
    private var expandedRows = BitSet()

    private fun showHistory(current: Qualification, saved: Bundle?) {
        expandedRows = saved?.getByteArray("expanded")?.let { BitSet.valueOf(it) } ?: BitSet()
        startPage("学習履歴", current.name)
        val questions = current.questions.associateBy { it.id }
        val snapshot: HistorySnapshot
        val first: List<HistoryRow>
        try {
            snapshot = history.summarize(current.id, questions.keys, saved?.getLong("newest", Long.MAX_VALUE) ?: Long.MAX_VALUE)
            first = if (snapshot.count == 0) emptyList() else history.page(current.id, questions.keys, snapshot.newest)
        } catch (exception: SQLiteException) {
            Log.e("StudyActivity", "Could not load history", exception)
            text("履歴を読み込めませんでした。", top = 16)
            action("再読み込み") { render() }
            action("科目一覧へ", primary = false, onClick = ::openSubjects)
            return
        }
        if (snapshot.count == 0) {
            text("まだ回答がありません。", top = 16)
        } else {
            val summary = snapshot.scores
            text("${snapshot.count}件の提出  ・  ${summary.correctCount} / ${summary.totalCount}設問正解", bold = true, top = 16)
            if (summary.unreadableCount > 0) {
                text("${summary.unreadableCount}件の成績を集計できませんでした。", color = MUTED)
            }
        }
        action("科目一覧へ", primary = false, onClick = ::openSubjects)
        if (snapshot.count == 0) return

        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        historyRows = rows
        newestHistoryId = snapshot.newest
        add(rows, 0)
        val more = action("さらに表示", primary = false)
        var through = snapshot.newest
        fun append(batch: List<HistoryRow>) {
            appendHistoryRows(rows, batch, questions)
            if (batch.isEmpty() || rows.childCount >= snapshot.count) more.visibility = View.GONE
            else through = batch.last().id - 1
        }
        append(first)
        fun loadMore(): Boolean {
            try {
                append(history.page(current.id, questions.keys, through))
                return true
            } catch (exception: SQLiteException) {
                Log.e("StudyActivity", "Could not load more history", exception)
                Toast.makeText(this, "履歴を読み込めませんでした。もう一度お試しください。", Toast.LENGTH_LONG).show()
                return false
            }
        }
        more.setOnClickListener { loadMore() }
        val target = saved?.getInt("displayed") ?: 0
        while (rows.childCount < target && more.visibility == View.VISIBLE) {
            if (!loadMore()) break
        }
    }

    private fun appendHistoryRows(
        rows: LinearLayout,
        attempts: List<HistoryRow>,
        questions: Map<String, StudyQuestion>,
    ) {
        attempts.forEach { (_, attempt) ->
            val index = rows.childCount
            val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            add(row, 0, rows)
            val date = DateUtils.formatDateTime(this, attempt.answeredAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME)
            val (label, color) = when (val result = attempt.blankResult) {
                null -> if (attempt.isCorrect) "正解" to ACCENT else "不正解" to INCORRECT
                is BlankResult.Scored -> {
                    val scoreColor = when {
                        result.isFullyCorrect -> ACCENT
                        result.correctCount == 0 -> INCORRECT
                        else -> MUTED
                    }
                    "${result.totalCount}設問中${result.correctCount}問正解" to scoreColor
                }
                BlankResult.Unreadable -> "成績を読み込めませんでした" to MUTED
            }
            text("$label  ・  $date", size = 13f, color = color, top = 16, parent = row)
            val question = questions.getValue(attempt.questionId)
            text(
                if (question is BlankQuestion) question.displayPrompt() else question.prompt,
                parent = row,
            ).enableExpansion(index)
        }
    }

    private fun TextView.enableExpansion(index: Int) {
        fun update() {
            val expanded = expandedRows[index]
            maxLines = if (expanded) Int.MAX_VALUE else 3
            ellipsize = if (expanded) null else TextUtils.TruncateAt.END
            if (isClickable) contentDescription = "$text、" + if (expanded) "折りたたむ" else "全文を表示"
        }
        update()
        addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(view: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                removeOnLayoutChangeListener(this)
                if (lineCount <= 3 && (lineCount == 0 || layout.getEllipsisCount(lineCount - 1) == 0)) return
                minHeight = dp(48)
                isFocusable = true
                setOnClickListener {
                    expandedRows.flip(index)
                    update()
                }
                update()
            }
        })
    }

    private fun startPage(title: String, subtitle: String? = null) {
        val backgroundColor = Color.rgb(243, 246, 243)
        scroll = ScrollView(this).apply {
            setBackgroundColor(backgroundColor)
            isFillViewport = true
            if (Build.VERSION.SDK_INT >= 35) {
                setOnApplyWindowInsetsListener { view, insets ->
                    val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                    insets
                }
            }
        }
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipToPadding = false
            clipChildren = false
            setPadding(dp(24), dp(24), dp(24), dp(32))
        }
        scroll.addView(page, FrameLayout.LayoutParams(-1, -2))
        this.title = title
        val heading = text(title, size = 28f, bold = true)
        if (Build.VERSION.SDK_INT >= 28) {
            page.accessibilityPaneTitle = title
            heading.isAccessibilityHeading = true
        }
        setContentView(scroll)
        subtitle?.let { text(it, size = 14f, color = MUTED) }
    }

    private fun restoreScroll(position: Int, state: Bundle) {
        scroll.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(view: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                view.removeOnLayoutChangeListener(this)
                val rows = historyRows
                val row = rows?.getChildAt(state.getInt("anchor", -1))
                val target = if (rows != null && row != null) {
                    val offset = state.getInt("offset").coerceIn(0, (row.height - 1).coerceAtLeast(0))
                    page.top + rows.top + row.top + offset - view.paddingTop
                } else position
                view.scrollTo(0, target)
            }
        })
    }

    internal fun revealSubmittedResult(result: TextView) {
        val resultScroll = scroll
        val resultPage = page
        resultScroll.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                resultScroll.viewTreeObserver.removeOnPreDrawListener(this)
                val offset = resultPage.top + result.top - resultScroll.paddingTop - dp(12)
                resultScroll.scrollTo(0, offset)
                result.readAfterLayout()
                return true
            }
        })
    }

    internal fun text(
        label: String,
        size: Float = 16f,
        bold: Boolean = false,
        color: Int = INK,
        top: Int = 6,
        parent: LinearLayout = page,
    ): TextView = TextView(this).apply {
        text = label
        textSize = size
        setTextColor(color)
        setLineSpacing(dp(4).toFloat(), 1f)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        add(this, top, parent)
    }

    internal fun action(label: String, primary: Boolean = true, onClick: (() -> Unit)? = null): Button =
        Button(this).apply {
            text = label
            textSize = 16f
            isAllCaps = false
            minHeight = dp(52)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            val states = arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_pressed), intArrayOf())
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                color = ColorStateList(
                    states,
                    if (primary) intArrayOf(0xFFD6DFDA.toInt(), 0xFF08493F.toInt(), ACCENT)
                    else intArrayOf(0xFFD6DFDA.toInt(), 0xFFC7DBD4.toInt(), 0xFFE1EBE6.toInt()),
                )
            }
            setTextColor(ColorStateList(states, intArrayOf(MUTED, if (primary) Color.WHITE else INK, if (primary) Color.WHITE else INK)))
            onClick?.let { setOnClickListener { onClick() } }
            add(this, 12)
        }

    private fun add(view: View, top: Int, parent: LinearLayout = page) {
        view.useJapaneseGlyphs()
        parent.addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
    }

    internal fun dp(value: Int): Int = (resources.displayMetrics.density * value).roundToInt()

    internal companion object {
        private const val TAP_DELAY_MS = 500L
        const val LAST_QUALIFICATION = "last_qualification"
        const val ACCENT = 0xFF10665B.toInt()
        const val INK = 0xFF1A2B28.toInt()
        const val MUTED = 0xFF4B625D.toInt()
        const val INCORRECT = 0xFF9B382A.toInt()
    }
}

internal fun AlertDialog.showWithJapaneseGlyphs(): AlertDialog = apply {
    show()
    window?.decorView?.useJapaneseGlyphs()
}

private fun View.useJapaneseGlyphs() {
    // Select Japanese forms of shared CJK characters without changing formatting or resources.
    when (this) {
        is TextView -> textLocale = Locale.JAPAN
        is ViewGroup -> for (index in 0 until childCount) getChildAt(index).useJapaneseGlyphs()
    }
}
