package jp.androidindielab.colorsortfactory

import android.app.Activity
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors
import java.util.concurrent.Future

class GameActivity : Activity() {
    private lateinit var preferences: SharedPreferences
    private lateinit var progress: FactoryProgress
    private lateinit var game: SortGame
    private lateinit var playArea: LinearLayout
    private lateinit var title: TextView
    private lateinit var instructions: TextView
    private lateinit var board: FactoryBoard
    private lateinit var status: TextView
    private lateinit var undo: Button
    private lateinit var reset: Button
    private lateinit var hintButton: Button
    private lateinit var next: Button
    private var rejectedTube: Int? = null
    private var saveFailed = false
    private var showingResult = false
    private val executor = Executors.newSingleThreadExecutor()
    private var request: Future<*>? = null
    private var requestId = 0L
    private var hint: SortGame.Move? = null
    private var hintMessage: Int? = null
    private var solution: ArrayDeque<SortGame.Move>? = null
    private val landscape: Boolean
        get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    private val clearRejection = Runnable {
        rejectedTube = null
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = progressPreferences()
        progress = FactoryProgress(preferences.all)
        val number = savedInstanceState?.getInt(STAGE_NUMBER) ?: intent.getIntExtra(STAGE_NUMBER, 1)
        if (!progress.isUnlocked(number)) {
            finish()
            return
        }
        game = progress.open(number, keepClearedBoard = savedInstanceState != null)
        val selection = savedInstanceState?.getInt(SELECTION, -1) ?: -1
        if (selection in 0 until game.tubeCount) game.tap(selection)
        saveProgress()
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        title = factoryHeading()
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(factoryControl(R.string.stage_select) { finish() })
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(header)
        instructions = factoryLabel(14f, 0xFFB4CFDC.toInt()).apply { setText(R.string.instructions) }
        content.addView(instructions)
        val feedback = createFeedback()
        if (landscape) content.addView(feedback)

        playArea = LinearLayout(this).apply {
            orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        content.addView(playArea, LinearLayout.LayoutParams(-1, 0, 1f))
        val controls = createControls()
        if (landscape) {
            playArea.addView(controls, LinearLayout.LayoutParams(dp(146), -2).apply { marginStart = dp(8) })
        } else {
            content.addView(feedback)
            content.addView(controls, LinearLayout.LayoutParams(-1, -2))
        }
        addBoard()
        factoryScreen(content)
        render()
    }

    private fun createFeedback(): FrameLayout {
        fun label() = factoryLabel(14f, 0xFFFFD479.toInt()).apply { typeface = Typeface.DEFAULT_BOLD }
        status = label().apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        // Reserve space for wrapped feedback at the current width and font size.
        val examples = listOf(
            getString(R.string.hint_unsolvable, Int.MAX_VALUE),
            getString(R.string.final_clear, Int.MAX_VALUE, Int.MAX_VALUE),
        )
        return FrameLayout(this).apply {
            examples.forEach { example ->
                addView(label().apply {
                    text = example
                    visibility = View.INVISIBLE
                }, FrameLayout.LayoutParams(-1, -2))
            }
            addView(status, FrameLayout.LayoutParams(-1, -1))
        }
    }

    private fun feedbackWithSaveWarning(message: String): String =
        getString(R.string.feedback_with_warning, message, getString(R.string.save_failed))

    private fun createControls(): LinearLayout {
        undo = factoryControl(R.string.undo) { changeBoard(game::undo) }
        reset = factoryControl(R.string.reset) { changeBoard(game::reset) }
        hintButton = factoryControl(R.string.hint, ::requestHint)
        next = factoryControl(R.string.next_stage) {
            if (showingResult && game.stage.number < Stages.all.size) {
                clearFeedback()
                solution = null
                playArea.removeView(board)
                game = progress.open(game.stage.number + 1)
                saveProgress()
                addBoard()
                render()
            }
        }
        listOf(undo, reset, hintButton, next).forEach { button ->
            button.minimumWidth = 0
            button.minWidth = 0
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
            outState.putInt(SELECTION, game.selected ?: -1)
        }
        super.onSaveInstanceState(outState)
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
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun addBoard() {
        board = FactoryBoard(this, game.tubeCount, ::tap)
        val params = if (landscape) LinearLayout.LayoutParams(0, -1, 1f)
        else LinearLayout.LayoutParams(-1, -1)
        playArea.addView(board, 0, params)
        title.text = getString(R.string.stage_title, game.stage.number)
        instructions.visibility = if (game.stage.number == 1) View.VISIBLE else View.GONE
    }

    private fun tap(index: Int) {
        if (board.moving || game.cleared) return
        board.removeCallbacks(clearRejection)
        rejectedTube = null
        when (val result = game.tap(index)) {
            is SortGame.Tap.Moved -> {
                clearFeedback()
                if (solution?.firstOrNull() == result.move) solution?.removeFirst()
                else solution = null
                saveProgress()
                board.animateMove(result, ::render)
            }
            is SortGame.Tap.Rejected -> {
                rejectedTube = result.tube
                board.postDelayed(clearRejection, 850L)
            }
            SortGame.Tap.SelectionChanged -> Unit
        }
        render()
    }

    private fun changeBoard(change: () -> Unit) {
        clearFeedback()
        solution = null
        board.finishAnimation()
        change()
        saveProgress()
        render()
    }

    private fun saveProgress() {
        val editor = preferences.edit()
        progress.record(game).forEach { (key, value) -> editor.putString(key, value) }
        // Persist the accepted move and any new record together, before the animation.
        saveFailed = !editor.commit()
    }

    private fun requestHint() {
        if (game.cleared || board.moving || request != null) return
        clearFeedback()
        game.clearSelection()
        val cached = solution?.firstOrNull()
        if (cached != null) {
            hint = cached
        } else {
            val snapshot = game.snapshot()
            val id = requestId
            hintMessage = R.string.hint_searching
            request = executor.submit {
                val result = HintSolver.solve(snapshot)
                runOnUiThread {
                    if (id == requestId && !isFinishing && !isDestroyed) {
                        request = null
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
        requestId++
        request?.cancel(true)
        request = null
        board.removeCallbacks(clearRejection)
        rejectedTube = null
        hint = null
        hintMessage = null
    }

    private fun render() {
        board.show(game, rejectedTube, hint)
        showingResult = game.cleared && !board.moving
        val finalStage = game.stage.number == Stages.all.size
        val suggested = hint
        val message = when {
            showingResult -> getString(
                if (finalStage) R.string.final_clear else R.string.cleared,
                game.moves, progress.bestMoves(game.stage.number) ?: game.moves,
            )
            rejectedTube != null -> getString(R.string.rejected, game.moves)
            suggested != null -> getString(R.string.hint_move, suggested.from + 1, suggested.to + 1, game.moves)
            hintMessage != null -> getString(requireNotNull(hintMessage), game.moves)
            else -> getString(R.string.moves, game.moves)
        }
        val feedback = if (saveFailed) feedbackWithSaveWarning(message) else message
        if (status.text != feedback) status.text = feedback
        undo.isEnabled = game.moves > 0
        hintButton.visibility = if (showingResult) View.INVISIBLE else View.VISIBLE
        hintButton.isEnabled = !game.cleared && !board.moving && request == null
        next.visibility = if (showingResult && !finalStage) View.VISIBLE else View.INVISIBLE
        val resetLabel = getString(if (showingResult) R.string.again else R.string.reset)
        if (reset.text != resetLabel) reset.text = resetLabel
    }

    internal companion object {
        const val STAGE_NUMBER = "factory.stage"
        private const val SELECTION = "factory.selection"
    }
}
