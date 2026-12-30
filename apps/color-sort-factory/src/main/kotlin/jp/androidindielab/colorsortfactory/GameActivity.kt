package jp.androidindielab.colorsortfactory

import android.app.Activity
import android.app.AlertDialog
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Bundle
import android.text.Layout
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import jp.androidindielab.gameui.dp
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.math.ceil

class GameActivity : Activity() {
    private lateinit var preferences: SharedPreferences
    private lateinit var progress: FactoryProgress
    private lateinit var game: SortGame
    private lateinit var playArea: LinearLayout
    private lateinit var title: TextView
    private lateinit var shipping: FactoryLane
    private lateinit var conveyor: FactoryLane
    private lateinit var instructions: TextView
    private lateinit var board: FactoryBoard
    private lateinit var status: TextView
    private lateinit var undo: Button
    private lateinit var reset: Button
    private lateinit var hintButton: Button
    private lateinit var next: Button
    private var dialog: AlertDialog? = null
    private var rejectedTube: Int? = null
    private var nextShipment: Ball? = null
    private var saveFailed = false
    private var acceptHintsAt = 0L
    private var showingResult = false
    private val executor = Executors.newSingleThreadExecutor()
    private var request: Future<*>? = null
    private var requestId = 0L
    private var hint: SortGame.Move? = null
    private var stageAnnouncement: String? = null
    private var undoDistance: Int? = null
    private var hintMessage: Int? = null
    private var solution: ArrayDeque<SortGame.Move>? = null
    private val landscape: Boolean
        get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            resources.configuration.screenWidthDp >= 480
    private val clearRejection = Runnable {
        rejectedTube = null
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = progressPreferences()
        progress = readProgress(preferences)
        val number = savedInstanceState?.getInt(STAGE_NUMBER) ?: intent.getIntExtra(STAGE_NUMBER, 1)
        if (!progress.isUnlocked(number)) {
            finish()
            return
        }
        game = progress.open(number, keepClearedBoard = savedInstanceState != null)
        saveProgress()
        val select = factoryControl(R.string.stage_select) { finish() }
        title = factoryHeading().apply { textSize = 20f }
        instructions = factoryLabel(13f, 0xFFB4CFDC.toInt())
        shipping = FactoryLane(this, isConveyor = false)
        conveyor = FactoryLane(this, isConveyor = true) { tap(game.conveyorSource) }
        // Reserve board space on short screens and when larger text needs more lines.
        val configuration = resources.configuration
        val roomy = configuration.screenHeightDp >= 600 + 100 * (configuration.fontScale - 1f).coerceAtLeast(0f)
        playArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(shipping, LinearLayout.LayoutParams(-1, dp(if (roomy) 58 else 32)))
            addView(conveyor, LinearLayout.LayoutParams(-1, dp(if (roomy) 58 else 48)).apply { topMargin = dp(2) })
        }
        // Detached views never get LayoutParams from a parent. TextView needs
        // them in checkForRelayout when its text changes after measurement.
        fun <T : View> T.forMeasurement(): T = apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        val samples = createFeedback().forMeasurement()
        val probe = feedbackLabel().forMeasurement()
        val headingProbe = factoryHeading().forMeasurement()
        val feedback = FrameLayout(this).apply {
            addView(status, FrameLayout.LayoutParams(-1, -1))
        }
        val controls = createControls()
        val selectSize = select.textSize
        val titleSize = title.textSize
        val actionSize = undo.textSize
        val sideWidth = landscapeControlsWidth(select)
        var viewport = 0
        val feedbackSize = status.textSize
        val content = object : LinearLayout(this) {
            init { orientation = VERTICAL }

            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val available = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
                val side = minOf(sideWidth, available / 2)
                if (landscape) (select.parent as View).layoutParams.width = side
                val row = if (landscape) (side - dp(6)) / 2 else (available - dp(12)) / 3
                val action = if (landscape) side else row
                undo.fitLabel(actionSize, row, getText(R.string.undo))
                reset.fitLabel(actionSize, row, getText(R.string.reset), getText(R.string.again))
                hintButton.fitLabel(actionSize, action, getText(R.string.hint))
                next.fitLabel(actionSize, action, getText(R.string.next_stage))
                select.fitLabel(selectSize, side, select.text)
                val playWidth = if (landscape) available - side - dp(6) else available
                val columns = (playWidth / ceil(48 * resources.displayMetrics.density).toInt()).coerceAtLeast(1)
                val rows = (game.tubeCount + columns - 1) / columns
                val lanes = listOf(shipping, conveyor).filter { it.visibility == VISIBLE }
                    .sumOf { it.layoutParams.height + (it.layoutParams as LayoutParams).topMargin }
                val playHeight = lanes + rows * ceil(48 * resources.displayMetrics.density).toInt()
                fun heightOf(view: View, width: Int): Int {
                    view.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
                    return view.measuredHeight
                }
                val controlWidth = if (landscape) side else available
                val normalTitle = getString(R.string.stage_title, game.stage.number)
                val buttons = heightOf(controls, controlWidth)
                val selectHeight = heightOf(select, side)
                val step = resources.displayMetrics.density
                // Measure detached labels so trying larger sizes cannot trigger another layout.
                fun sampleHeightAt(size: Float): Int {
                    for (index in 0 until samples.childCount) {
                        (samples.getChildAt(index) as TextView).setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
                    }
                    return heightOf(samples, controlWidth)
                }
                val titleRoom = viewport - buttons - sampleHeightAt(12 * step) -
                    if (landscape) selectHeight else playHeight
                if (!TextUtils.equals(headingProbe.text, normalTitle)) headingProbe.text = normalTitle
                headingProbe.fitLabel(titleSize, side, normalTitle)
                val headingSize = fittingSize(headingProbe.textSize, step, titleRoom) {
                    headingProbe.setTextSize(TypedValue.COMPLEX_UNIT_PX, it)
                    heightOf(headingProbe, side)
                }
                val header = if (landscape) selectHeight + headingProbe.measuredHeight
                    else maxOf(selectHeight, headingProbe.measuredHeight)
                val budget = feedbackBudget(viewport, landscape, playHeight, header, buttons)
                val reservedSize = fittingSize(feedbackSize, step, budget, ::sampleHeightAt)
                val sampleHeight = samples.measuredHeight
                val reserve = if (reservedSize == feedbackSize) sampleHeight else maxOf(sampleHeight, budget)
                if (!TextUtils.equals(probe.text, status.text)) probe.text = status.text
                val size = fittingSize(feedbackSize, step, if (landscape) budget else reserve) {
                    probe.setTextSize(TypedValue.COMPLEX_UNIT_PX, it)
                    heightOf(probe, controlWidth)
                }
                if (status.textSize != size) status.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
                val required = maxOf(reserve, probe.measuredHeight)
                if (feedback.minimumHeight != required) feedback.minimumHeight = required
                val minimum = if (landscape) maxOf(playHeight, header + buttons + required)
                    else playHeight + header + buttons + required
                val hide = instructions.text.isNotEmpty() &&
                    viewport < (if (landscape) playHeight else minimum) + heightOf(instructions, playWidth) + dp(16)
                val visibility = if (hide || instructions.text.isEmpty()) GONE else VISIBLE
                if (instructions.visibility != visibility) instructions.visibility = visibility
                val heading = getString(if (hide) R.string.stage_help else R.string.stage_title, game.stage.number)
                if (!TextUtils.equals(title.text, heading)) title.text = heading
                if (title.isClickable != hide) title.isClickable = hide
                if (title.isFocusable != hide) title.isFocusable = hide
                title.fitLabel(headingSize, side, heading)
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxOf(viewport, minimum), MeasureSpec.EXACTLY))
            }
        }
        if (landscape) {
            playArea.addView(instructions, 0, LinearLayout.LayoutParams(-1, -2))
            val columns = LinearLayout(this)
            columns.addView(playArea, LinearLayout.LayoutParams(0, -1, 1f))
            columns.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                addView(select, LinearLayout.LayoutParams(-1, -2))
                addView(title)
                addView(feedback, LinearLayout.LayoutParams(-1, 0, 1f))
                addView(controls, LinearLayout.LayoutParams(-1, -2))
            }, LinearLayout.LayoutParams(sideWidth, -1).apply { marginStart = dp(6) })
            content.addView(columns, LinearLayout.LayoutParams(-1, 0, 1f))
        } else {
            content.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(select, LinearLayout.LayoutParams(-2, -2))
                addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            })
            content.addView(instructions)
            content.addView(playArea, LinearLayout.LayoutParams(-1, 0, 1f))
            content.addView(feedback)
            content.addView(controls, LinearLayout.LayoutParams(-1, -2))
        }
        addBoard()
        title.setOnClickListener {
            if (dialog == null && instructions.visibility == View.GONE && instructions.text.isNotEmpty()) {
                dialog = AlertDialog.Builder(this).setMessage(instructions.text)
                    .setPositiveButton(android.R.string.ok, null)
                    .setOnDismissListener { if (dialog === it) dialog = null }.show()
            }
        }
        fitFactoryScreen(object : ScrollView(this) {
            init { addView(content, LayoutParams(-1, -2)) }

            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                viewport = MeasureSpec.getSize(heightMeasureSpec) - paddingTop - paddingBottom
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            }
        })
        render()
    }

    private fun feedbackLabel() = factoryLabel(13f, 0xFFFFD479.toInt()).apply {
        typeface = Typeface.DEFAULT_BOLD
        includeFontPadding = false
    }

    private fun createFeedback(): FrameLayout {
        status = feedbackLabel().apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            // Attach the introduction to the existing move-count update, so
            // the screen reader receives one live region change per stage.
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(
                    host: View, info: android.view.accessibility.AccessibilityNodeInfo,
                ) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    stageAnnouncement?.let { info.text = "$it　${info.text}" }
                }
            }
        }
        // Reserve space for wrapped feedback at the current width and font size.
        val examples = listOf(
            feedbackWithSaveWarning(getString(R.string.hint_unsolvable, 9999)),
            feedbackWithSaveWarning(getString(R.string.final_clear, 9999, 9999)),
            feedbackWithSaveWarning(getString(R.string.shipping_rejected, getString(R.string.ball_orange), 9999)),
        )
        return FrameLayout(this).apply {
            examples.forEach { example ->
                addView(feedbackLabel().apply { text = example }, FrameLayout.LayoutParams(-1, -2))
            }
        }
    }

    private fun feedbackWithSaveWarning(message: String): String =
        getString(R.string.feedback_with_warning, message, getString(R.string.save_failed))

    private fun TextView.fitLabel(preferred: Float, width: Int, vararg labels: CharSequence) {
        val available = (width - compoundPaddingLeft - compoundPaddingRight - dp(2)).coerceAtLeast(1)
        val sample = android.text.TextPaint(paint).apply {
            set(paint)
            textSize = preferred
        }
        val needed = labels.maxOf { Layout.getDesiredWidth(it, sample) }.coerceAtLeast(1f)
        val size = minOf(preferred, preferred * available / needed)
        if (textSize != size) setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }

    private fun landscapeControlsWidth(select: Button): Int {
        fun width(button: Button, label: Int): Int =
            ceil(Layout.getDesiredWidth(getText(label), button.paint)).toInt() +
                button.compoundPaddingLeft + button.compoundPaddingRight

        // The two buttons in the row have equal widths, including after the stage is cleared.
        val rowButtonWidth = maxOf(
            width(undo, R.string.undo),
            width(reset, R.string.reset),
            width(reset, R.string.again),
        )
        return maxOf(
            dp(168),
            width(select, R.string.stage_select),
            2 * rowButtonWidth + dp(6),
            width(hintButton, R.string.hint),
            width(next, R.string.next_stage),
        )
    }

    private fun confirmReset() {
        if (game.moves == 0 || game.cleared) {
            changeBoard(game::reset)
            return
        }
        if (dialog != null) return
        dialog = AlertDialog.Builder(this)
            .setMessage(R.string.confirm_reset)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.reset) { _, _ -> changeBoard(game::reset) }
            .setOnDismissListener { if (dialog === it) dialog = null }
            .show()
    }

    private fun createControls(): LinearLayout {
        undo = factoryControl(R.string.undo) { changeBoard(game::undo) }
        reset = factoryControl(R.string.reset, ::confirmReset)
        hintButton = factoryControl(R.string.hint, ::requestHint)
        next = factoryControl(R.string.next_stage) {
            if (showingResult && game.stage.number < Stages.all.size) {
                clearFeedback()
                solution = null
                playArea.removeView(board)
                progress = progress.refresh(preferences.all)
                game = progress.open(game.stage.number + 1)
                saveProgress()
                addBoard()
                stageAnnouncement = listOf(title.text, instructions.text).filter { it.isNotEmpty() }.joinToString("　")
                render()
                acceptHintsAt = android.os.SystemClock.uptimeMillis() + android.view.ViewConfiguration.getDoubleTapTimeout()
            }
        }
        listOf(undo, reset, hintButton, next).forEach { button ->
            button.minimumWidth = 0
            button.minWidth = 0
            button.setSingleLine()
            button.textSize = 14f
            button.setPadding(dp(2), 0, dp(2), 0)
        }
        val action = FrameLayout(this).apply {
            addView(hintButton, FrameLayout.LayoutParams(-1, -1))
            addView(next, FrameLayout.LayoutParams(-1, -1))
        }
        val row = LinearLayout(this).apply {
            gravity = Gravity.BOTTOM
            addView(undo, LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(6) })
            addView(reset, LinearLayout.LayoutParams(0, -1, 1f))
            if (!landscape) {
                addView(action, LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = dp(6) })
            }
        }
        return if (landscape) LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(row, LinearLayout.LayoutParams(-1, -2))
            addView(action, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        } else row
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::game.isInitialized) {
            outState.putInt(STAGE_NUMBER, game.stage.number)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        if (::board.isInitialized) {
            refreshProgress()
            render()
        }
    }

    private fun refreshProgress(): Boolean {
        val latest = progress.refresh(preferences.all)
        val changed = progress.boardChanged(game.stage.number, latest)
        progress = latest
        if (changed) {
            dialog?.dismiss()
            clearFeedback()
            solution = null
            board.finishAnimation()
            game = progress.open(game.stage.number, keepClearedBoard = true)
            saveFailed = false
            render()
        }
        return changed
    }

    override fun onStop() {
        if (::board.isInitialized) {
            clearFeedback()
            board.finishAnimation()
            if (saveFailed) saveProgress()
            render()
        }
        super.onStop()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        requestId++
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun addBoard() {
        board = FactoryBoard(this, game.tubeCount, ::tap)
        playArea.addView(board, LinearLayout.LayoutParams(-1, 0, 1f))
        title.text = getString(R.string.stage_title, game.stage.number)
        val intro = when (game.stage.number) {
            1 -> R.string.instructions
            Stages.firstShipping -> R.string.shipping_instructions
            Stages.firstConveyor -> R.string.conveyor_instructions
            Stages.firstCombined -> R.string.combined_instructions
            else -> null
        }
        instructions.visibility = if (intro == null) View.GONE else View.VISIBLE
        instructions.text = if (intro == null) "" else getText(intro)
        shipping.visibility = if (game.stage.shipping.isEmpty()) View.GONE else View.VISIBLE
        conveyor.visibility = if (game.stage.conveyor.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun tap(index: Int) {
        stageAnnouncement = null
        // Ending on the UI thread runs the previous move's render before handling this tap.
        board.finishAnimation()
        if (game.cleared || (index == game.conveyorSource && game.conveyor.isEmpty())) return
        board.removeCallbacks(clearRejection)
        rejectedTube = null
        nextShipment = null
        if (request != null || undoDistance != null) clearFeedback()
        when (val result = game.tap(index)) {
            is SortGame.Tap.Moved -> {
                clearFeedback()
                if (solution?.firstOrNull() == result.move) solution?.removeFirst()
                else solution = null
                if (!saveProgress()) return
                board.animateMove(result, ::render)
            }
            is SortGame.Tap.Rejected -> {
                rejectedTube = result.tube
                nextShipment = result.nextShipment
                saveProgress(transient = true)
                if (nextShipment == null) board.postDelayed(clearRejection, 850L)
            }
            SortGame.Tap.SelectionChanged -> saveProgress(transient = true)
        }
        render()
    }

    private fun changeBoard(change: () -> Unit) {
        if (game.cleared && board.moving) return
        clearFeedback()
        solution = null
        board.finishAnimation()
        change()
        saveProgress()
        render()
    }

    private fun saveProgress(transient: Boolean = false): Boolean {
        if (refreshProgress()) return false
        val editor = preferences.edit()
        progress.record(game).forEach { (key, value) -> editor.putString(key, value) }
        // Persist the accepted move and any new record together, before the animation.
        if (transient && !saveFailed) editor.apply() else saveFailed = !editor.commit()
        // SharedPreferences updates its in-memory map even on a failed disk write.
        progress = progress.refresh(preferences.all)
        return true
    }

    private fun requestHint() {
        if (android.os.SystemClock.uptimeMillis() < acceptHintsAt) return
        board.finishAnimation()
        if (game.cleared || request != null) return
        clearFeedback()
        game.clearSelection()
        if (!saveProgress(transient = true)) return
        val cached = solution?.firstOrNull()
        if (cached != null) {
            hint = cached
        } else {
            val snapshot = game.position()
            val stage = game.stage
            val history = game.save()
            val id = requestId
            hintMessage = R.string.hint_searching
            request = executor.submit {
                val result = HintSolver.solve(snapshot)
                val distance = if (result == HintSolver.Result.Unsolvable) {
                    HintSolver.undoDistance(stage, history)
                } else null
                runOnUiThread {
                    if (id == requestId && !isFinishing && !isDestroyed) {
                        request = null
                        undoDistance = distance
                        hintMessage = when (result) {
                            is HintSolver.Result.Solution -> {
                                solution = ArrayDeque(result.moves)
                                hint = solution?.firstOrNull()
                                null
                            }
                            HintSolver.Result.Unsolvable -> R.string.hint_unsolvable
                            HintSolver.Result.Limited -> R.string.hint_limited
                        }
                        render()
                    }
                }
            }
        }
        render()
    }

    private fun clearFeedback() {
        stageAnnouncement = null
        requestId++
        request?.cancel(true)
        request = null
        board.removeCallbacks(clearRejection)
        rejectedTube = null
        nextShipment = null
        hint = null
        undoDistance = null
        hintMessage = null
    }

    private fun render() {
        board.show(game, rejectedTube, hint)
        shipping.show(game)
        conveyor.show(game, isHint = hint?.from == game.conveyorSource, moving = board.moving)
        showingResult = game.cleared && !board.moving
        val finalStage = game.stage.number == Stages.all.size
        val suggested = hint
        val message = when {
            showingResult -> getString(
                if (finalStage && progress.clearedCount == Stages.all.size) R.string.final_clear else R.string.cleared,
                game.moves, progress.bestMoves(game.stage.number) ?: game.moves,
            )
            nextShipment != null -> getString(R.string.shipping_rejected, getString(requireNotNull(nextShipment).description), game.moves)
            rejectedTube != null -> getString(R.string.rejected, game.moves)
            suggested?.from == game.conveyorSource -> getString(R.string.hint_conveyor, suggested.to + 1, game.moves)
            suggested != null -> getString(R.string.hint_move, suggested.from + 1, suggested.to + 1, game.moves)
            undoDistance != null -> getString(R.string.hint_undo, undoDistance, game.moves)
            hintMessage != null -> getString(requireNotNull(hintMessage), game.moves)
            else -> getString(R.string.moves, game.moves)
        }
        val feedback = if (saveFailed) feedbackWithSaveWarning(message) else message
        if (status.text != feedback) {
            status.text = feedback
            status.requestLayout()
        }
        val finishing = game.cleared && board.moving
        val canUndo = game.moves > 0 && !finishing
        val canHint = !game.cleared && request == null
        val canAdvance = showingResult && !finalStage
        // Move focus before Android chooses the first enabled control.
        if (!board.isInTouchMode && (
                (undo.isFocused && !canUndo) || (reset.isFocused && finishing) ||
                    (hintButton.isFocused && !canHint) || (next.isFocused && !canAdvance)
                )
        ) {
            board.getChildAt(0).requestFocus()
        }
        undo.isEnabled = canUndo
        reset.isEnabled = !finishing
        hintButton.visibility = if (showingResult) View.INVISIBLE else View.VISIBLE
        hintButton.isEnabled = canHint
        next.visibility = if (canAdvance) View.VISIBLE else View.INVISIBLE
        val resetLabel = getString(if (showingResult) R.string.again else R.string.reset)
        if (reset.text != resetLabel) reset.text = resetLabel
    }

    internal companion object {
        const val STAGE_NUMBER = "factory.stage"
    }
}
