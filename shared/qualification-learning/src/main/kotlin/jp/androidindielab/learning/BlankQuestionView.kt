package jp.androidindielab.learning

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.TextView
import jp.androidindielab.learning.StudyActivity.Companion.ACCENT
import jp.androidindielab.learning.StudyActivity.Companion.INCORRECT
import jp.androidindielab.learning.StudyActivity.Companion.MUTED

internal fun StudyActivity.showBlankQuestion(study: QuestionStudy.Blanks, revealResult: Boolean, submit: () -> Unit) {
    val question = study.question
    val prompt = text(question.displayPrompt(study.session.selections), size = 20f, bold = true, top = 10)
    val result = study.session.result
    if (result != null) {
        showBlankResult(question, result, revealResult)
        return
    }

    var activeDialog: AlertDialog? = null
    val buttons = question.blanks.sortedBy { it.number }.associateWith { blank ->
        action(getString(R.string.blank_answer_button, blank.number, getString(R.string.blank_unanswered)), primary = false)
    }
    val progress = text("", color = MUTED, top = 14)
    val submitButton = action("回答する") {
        if (activeDialog?.isShowing == true) return@action
        val remaining = question.blanks.size - study.session.selections.size
        if (remaining == 0) {
            submit()
        } else if (remaining < question.blanks.size) {
            activeDialog = AlertDialog.Builder(this)
                .setMessage("未回答の設問が${remaining}件あります。")
                .setNegativeButton("見直す", null)
                .setPositiveButton("そのまま提出") { _, _ -> submit() }
                .show()
        }
    }

    fun updateAnswers() {
        val selections = study.session.selections
        prompt.text = question.displayPrompt(selections)
        for ((blank, button) in buttons) {
            val option = question.groupFor(blank).options.firstOrNull { it.id == selections[blank.number] }
            button.text = getString(R.string.blank_answer_button, blank.number, option?.text ?: getString(R.string.blank_unanswered))
        }
        progress.text = getString(R.string.blank_answer_progress, question.blanks.size, selections.size)
        submitButton.isEnabled = selections.isNotEmpty()
    }
    for ((blank, button) in buttons) {
        button.setOnClickListener {
            if (activeDialog?.isShowing == true) return@setOnClickListener
            activeDialog = showAnswerGroup(study, blank, button, ::updateAnswers)
        }
    }
    updateAnswers()
}

private fun StudyActivity.showAnswerGroup(
    study: QuestionStudy.Blanks,
    blank: Blank,
    anchor: Button,
    updateAnswers: () -> Unit,
): AlertDialog {
    val group = study.question.groupFor(blank)
    val selections = study.session.selections
    val usedOptions = if (group.allowReuse) {
        emptyMap()
    } else {
        study.question.blanks
            .filter { it.number != blank.number && it.groupId == group.id }
            .mapNotNull { other -> selections[other.number]?.let { it to other.number } }
            .toMap()
    }
    val dialog = AlertDialog.Builder(this)
        .setTitle("設問${blank.number}の解答群")
        .setNegativeButton("閉じる", null)
        .setNeutralButton("選択を解除") { _, _ ->
            study.session.select(blank.number, null)
            updateAnswers()
        }
        .create()
    val content = LinearLayout(dialog.context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(8), dp(20), dp(8))
    }
    if (group.allowReuse) {
        content.addView(TextView(dialog.context).apply {
            text = "同じ選択肢を複数の設問で使えます。"
            textSize = 16f
            setPadding(0, 0, 0, dp(8))
        })
    }
    for (option in group.options) {
        val usedBy = usedOptions[option.id]
        val row = RadioButton(dialog.context).apply {
            text = if (usedBy == null) option.text else "${option.text}（設問${usedBy}で使用中）"
            textSize = 16f
            minHeight = dp(52)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            isChecked = option.id == selections[blank.number]
            isEnabled = usedBy == null
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setOnClickListener {
                study.session.select(blank.number, option.id)
                updateAnswers()
                dialog.dismiss()
            }
        }
        content.addView(row, LinearLayout.LayoutParams(-1, -2))
    }
    dialog.setView(ScrollView(dialog.context).apply { addView(content) })
    dialog.setOnDismissListener { anchor.restoreAnswerFocus() }
    dialog.show()
    dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled = blank.number in selections
    return dialog
}

private fun Button.restoreAnswerFocus() {
    if (!isInTouchMode) requestFocus()
    if (!context.getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled) return

    val restore = Runnable {
        if (hasWindowFocus()) focusForAccessibility()
    }
    // Wait for TalkBack to process the window change before restoring the dialog's origin.
    if (hasWindowFocus()) {
        postDelayed(restore, 300)
    } else {
        viewTreeObserver.addOnWindowFocusChangeListener(object : ViewTreeObserver.OnWindowFocusChangeListener {
            override fun onWindowFocusChanged(hasFocus: Boolean) {
                if (!hasFocus) return
                viewTreeObserver.removeOnWindowFocusChangeListener(this)
                postDelayed(restore, 300)
            }
        })
    }
}

private fun StudyActivity.showBlankResult(question: BlankQuestion, result: BlankResult.Scored, revealResult: Boolean) {
    val (label, color) = when {
        result.isFullyCorrect -> "正解" to ACCENT
        result.correctCount == 0 -> "不正解" to INCORRECT
        else -> "部分正解" to MUTED
    }
    val summary = text(
        "$label　${result.totalCount}設問中${result.correctCount}問正解",
        size = 20f, bold = true, color = color, top = 20,
    )
    val blanks = question.blanks.associateBy { it.number }
    for (answer in result.answers.sortedBy { it.number }) {
        val options = blanks[answer.number]?.let(question::groupFor)?.options.orEmpty()
        val status = when {
            answer.selectedOptionId == null -> "未回答"
            answer.isCorrect -> "正解"
            else -> "不正解"
        }
        text("設問${answer.number}　$status", bold = true, top = 14)
        val selected = answer.selectedOptionId?.let { id -> options.firstOrNull { it.id == id }?.text ?: id }
        val correct = options.firstOrNull { it.id == answer.correctOptionId }?.text ?: answer.correctOptionId
        text("あなたの回答　${selected ?: "未回答"}", color = MUTED)
        text("正答　$correct", bold = true)
    }
    text("解説", bold = true, top = 20)
    text(question.explanation)
    if (revealResult && getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled) {
        summary.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                summary.viewTreeObserver.removeOnPreDrawListener(this)
                summary.post {
                    summary.requestRectangleOnScreen(Rect(0, 0, summary.width, summary.height), true)
                    summary.focusForAccessibility()
                }
                return true
            }
        })
    }
}

// Restore the dialog's origin, or read the result of an explicit submission.
@SuppressLint("AccessibilityFocus")
private fun View.focusForAccessibility() {
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
    performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
}
