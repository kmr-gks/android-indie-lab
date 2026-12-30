package jp.androidindielab.rollescape

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import android.window.OnBackInvokedDispatcher
import jp.androidindielab.gameui.ControlColors
import jp.androidindielab.gameui.dp
import jp.androidindielab.gameui.fitGameScreen
import jp.androidindielab.gameui.gameControl
import jp.androidindielab.gameui.gameHeading
import jp.androidindielab.gameui.gameLabel
import jp.androidindielab.gameui.privacyPolicyButton

private const val INK = 0xFFFFECD9.toInt()
private const val SECONDARY = 0xFFCBBCE4.toInt()

private val controls = ControlColors(
    disabled = 0xFFB0A3BD.toInt(),
    text = INK,
    fill = 0xFF372C4E.toInt(),
    stroke = 0xFF79649A.toInt(),
    ripple = 0x55F5AD73,
)

class RollActivity : Activity() {
    private enum class Screen { SELECT, PLAY, PAUSED, RESULT }
    private data class RetainedRun(val stage: Int, val run: RollRun, val started: Boolean, val clock: FixedClock)

    private lateinit var preferences: SharedPreferences
    private lateinit var progress: RollProgress
    private lateinit var run: RollRun
    private lateinit var board: RollBoard
    private lateinit var timer: TextView
    private lateinit var best: TextView
    private lateinit var status: TextView
    private lateinit var pause: View
    private lateinit var resume: View
    private lateinit var next: View
    private val sounds = RollSounds()
    private var clock = FixedClock()

    private var acceptButtonsAt = 0L
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var pendingDraw: ButtonGuard? = null

    private fun blockButtonsUntilDrawn() {
        pendingDraw?.cancel()
        acceptButtonsAt = Long.MAX_VALUE
        val guard = ButtonGuard(window.decorView)
        pendingDraw = guard
        guard.start()
    }

    private inner class ButtonGuard(private val root: View) :
        View.OnAttachStateChangeListener, ViewTreeObserver.OnDrawListener {
        private var observer: ViewTreeObserver? = null
        private var drawn = false
        private val fallback = Runnable { finish(0L) }
        private val armFallback = Runnable { mainHandler.postDelayed(fallback, 2_000L) }
        private val afterDraw = Runnable { finish(300L) }

        fun start() {
            // Before API 26, a floating ViewTreeObserver loses draw listeners on attachment.
            root.addOnAttachStateChangeListener(this)
            if (root.isAttachedToWindow) onViewAttachedToWindow(root)
            // Even a window that never attaches or draws must release the guard.
            mainHandler.post(armFallback)
        }

        override fun onViewAttachedToWindow(view: View) {
            observer = view.viewTreeObserver.also { it.addOnDrawListener(this) }
        }

        override fun onViewDetachedFromWindow(view: View) = finish(0L)

        override fun onDraw() {
            if (drawn) return
            drawn = true
            mainHandler.removeCallbacks(armFallback)
            mainHandler.removeCallbacks(fallback)
            // Remove the listener only after the draw traversal has finished.
            mainHandler.post(afterDraw)
        }

        private fun finish(delay: Long) {
            if (pendingDraw !== this) return
            cancel()
            acceptButtonsAt = android.os.SystemClock.uptimeMillis() + delay
        }

        fun cancel() {
            root.removeOnAttachStateChangeListener(this)
            observer?.let { if (it.isAlive) it.removeOnDrawListener(this) }
            mainHandler.removeCallbacks(armFallback)
            mainHandler.removeCallbacks(fallback)
            mainHandler.removeCallbacks(afterDraw)
            pendingDraw = null
        }
    }

    override fun onDestroy() {
        pendingDraw?.cancel()
        super.onDestroy()
    }

    private var gameBack: android.window.OnBackInvokedCallback? = null
    private var screen = Screen.SELECT
        set(value) {
            field = value
            blockButtonsUntilDrawn()
            if (Build.VERSION.SDK_INT < 33) return
            if (value == Screen.SELECT) {
                gameBack?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
                gameBack = null
            } else if (gameBack == null) {
                val callback = android.window.OnBackInvokedCallback { backFromGame() }
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
                gameBack = callback
            }
        }
    private var index = 0
    private var started = false
    private var visible = false
    private var framePosted = false
    private var soundEnabled = true
    private var resultTicks = 0
    private var shownTenths = -1
    private lateinit var selection: ScrollView
    private lateinit var stageButtons: List<Button>
    private var selectionStage = -1
    private var selectionOffset = 0
    private var selectionFocus = -1
    private var idleSince = 0L
    private val frame = Runnable {
        framePosted = false
        if (canAnimate()) {
            val now = System.nanoTime()
            if (board.hasPointer) idleSince = now
            if (now - idleSince >= 60_000_000_000L) {
                pauseGame()
                return@Runnable
            }
            clock.advance(now, run)
            updateTimer()
            board.invalidate()
            scheduleFrame()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val retained = lastNonConfigurationInstance as? RetainedRun
        if (savedInstanceState == null && retained == null && !isTaskRoot &&
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        ) {
            finish()
            return
        }
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        preferences = getSharedPreferences("roll.progress", MODE_PRIVATE)
        progress = RollProgress(readPreferences() ?: emptyMap<String, Any>(), resources.getBoolean(R.bool.roll_preview))
        soundEnabled = progress.soundEnabled
        selectionStage = savedInstanceState?.getInt("selectionStage", -1) ?: -1
        selectionOffset = savedInstanceState?.getInt("selectionOffset") ?: 0
        selectionFocus = savedInstanceState?.getInt("selectionFocus", -1) ?: -1
        val stage = retained?.stage ?: savedInstanceState?.getInt("stage", -1) ?: -1
        if (!progress.unlocked(stage)) {
            showSelection()
        } else {
            val restoredResult = savedInstanceState?.getInt("result") ?: 0
            val resumed = retained ?: if (savedInstanceState?.getBoolean("started") == true) {
                RollRun.restore(stage, savedInstanceState.getDoubleArray("run"))?.let {
                    // A finger cannot survive process death.
                    it.tilt(0.0, 0.0)
                    RetainedRun(stage, it, true, FixedClock())
                }
            } else null
            when {
                restoredResult > 0 -> openStage(stage, Screen.RESULT, restoredResult)
                resumed != null && resumed.started -> openStage(stage, Screen.PAUSED, retained = resumed)
                else -> openStage(stage)
            }
        }
    }

    private fun readPreferences(): Map<String, *>? {
        // A malformed preferences file can throw on some platform versions.
        return try {
            preferences.all
        } catch (_: IllegalStateException) {
            null
        }
    }

    override fun onRetainNonConfigurationInstance(): Any? {
        if (screen != Screen.PLAY && screen != Screen.PAUSED) return null
        stopFrames()
        run.onEvent = null
        return RetainedRun(index, run, started, clock)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (screen == Screen.SELECT) rememberSelection()
        outState.putInt("selectionStage", selectionStage)
        outState.putInt("selectionOffset", selectionOffset)
        outState.putInt("selectionFocus", selectionFocus)
        if (screen != Screen.SELECT) {
            outState.putInt("stage", index)
            outState.putInt("result", resultTicks)
            if (screen == Screen.PLAY || screen == Screen.PAUSED) {
                outState.putBoolean("started", started)
                outState.putDoubleArray("run", run.snapshot(index))
            }
        }
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        visible = true
        if (soundEnabled) sounds.prepare()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) pauseGame()
    }

    override fun onPause() {
        visible = false
        if (screen == Screen.PLAY) pauseGame()
        else stopFrames()
        sounds.release()
        super.onPause()
    }

    @SuppressLint("GestureBackNavigation") // API 33+ uses the platform OnBackInvokedDispatcher above.
    @Deprecated("Used for system back on Android 12 and earlier")
    override fun onBackPressed() = backFromGame()

    private fun backFromGame() {
        when (screen) {
            Screen.SELECT -> finish()
            Screen.PLAY -> pauseGame()
            Screen.PAUSED, Screen.RESULT -> showSelection()
        }
    }

    private fun showSelection() {
        val returning = screen != Screen.SELECT
        stopFrames()
        screen = Screen.SELECT
        val content = column()
        content.addView(gameHeading(INK).apply { setText(R.string.app_name) })
        content.addView(gameLabel(16f, SECONDARY).apply {
            setText(R.string.choose_stage)
            setPadding(0, dp(4), 0, dp(12))
        })
        val findNext = nextUnclearedStage()
        val reveal = when {
            returning && resultTicks > 0 && findNext == index + 1 -> findNext
            returning -> index
            selectionStage < 0 -> findNext
            else -> selectionFocus
        }
        stageButtons = courses.indices.map { stage ->
            val number = stage + 1
            val stars = progress.stars(stage)
            val unlocked = progress.unlocked(stage)
            val label = getString(R.string.stage_number, number)
            control(0) {
                rememberSelection()
                openStage(stage)
            }.apply {
                val detail = when {
                    !unlocked -> getString(R.string.locked)
                    stars > 0 -> starLabel(stars)
                    else -> ""
                }
                text = if (detail.isEmpty()) label else "$label\n$detail"
                isEnabled = unlocked
                contentDescription = when {
                    !unlocked -> getString(R.string.stage_locked_description, number)
                    stars == 0 -> getString(R.string.stage_new_description, number)
                    else -> getString(R.string.stage_record_description, number, stars, elapsed(progress.best(stage)))
                }
                minWidth = dp(48)
                minHeight = dp(56)
                maxLines = 2
            }
        }
        content.addView(StageGrid(stageButtons))
        lateinit var sound: Button
        sound = control(soundLabel()) {
            soundEnabled = !soundEnabled
            preferences.edit().putBoolean(RollProgress.SOUND_KEY, soundEnabled).apply()
            if (soundEnabled) sounds.prepare() else sounds.release()
            sound.setText(soundLabel())
            sound.contentDescription = getString(soundLabel())
        }
        content.addView(sound, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        val privacy = privacyPolicyButton(PRIVACY_POLICY_URL, SECONDARY)
        content.addView(control(0) { privacy.callOnClick() }.apply {
            text = privacy.text
            setTextColor(SECONDARY)
            background = privacy.background
        }, LinearLayout.LayoutParams(MATCH, WRAP))
        selection = scrolling(content)
        val scroll = selection
        scroll.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(view: View, left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int) {
                view.removeOnLayoutChangeListener(this)
                val anchor = stageButtons.getOrNull(selectionStage)
                if (anchor != null) scroll.scrollTo(0, rowTop(anchor) + selectionOffset.coerceAtMost(anchor.height - 1))
                val button = stageButtons.getOrNull(reveal) ?: return
                val rowTop = rowTop(button)
                val viewport = scroll.height - scroll.paddingTop - scroll.paddingBottom
                when {
                    rowTop < scroll.scrollY -> scroll.scrollTo(0, rowTop)
                    rowTop + button.height > scroll.scrollY + viewport ->
                        scroll.scrollTo(0, rowTop + button.height - viewport)
                }
            }
        })
        fitGameScreen(scroll, getColor(R.color.roll_background))
    }

    private fun rowTop(button: Button): Int {
        val row = button.parent as View
        val grid = row.parent as View
        return button.top + row.top + grid.top
    }

    private fun nextUnclearedStage(): Int =
        courses.indices.firstOrNull { progress.unlocked(it) && progress.best(it) == 0 } ?: courses.lastIndex

    private fun rememberSelection() {
        if (!::selection.isInitialized || !selection.isLaidOut) return
        val scrollY = selection.scrollY
        val first = stageButtons.indexOfFirst { rowTop(it) + it.height > scrollY }
        if (first < 0) return
        selectionStage = first
        selectionOffset = scrollY - rowTop(stageButtons[first])
        val next = nextUnclearedStage()
        val button = stageButtons[next]
        val viewport = selection.height - selection.paddingTop - selection.paddingBottom
        selectionFocus = if (rowTop(button) >= scrollY && rowTop(button) + button.height <= scrollY + viewport) next else -1
    }

    @SuppressLint("ViewConstructor")
    private inner class StageGrid(private val buttons: List<Button>) : LinearLayout(this@RollActivity) {
        private var columns = 0

        init {
            orientation = VERTICAL
        }

        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            val margin = dp(3)
            val button = buttons.first()
            val textWidth = listOf(getString(R.string.locked), starLabel(3), starLabel(2), starLabel(1))
                .maxOf(button.paint::measureText)
            val cellWidth = maxOf(dp(82), kotlin.math.ceil(textWidth).toInt() +
                button.paddingLeft + button.paddingRight + 2 * margin + dp(2))
            val count = (MeasureSpec.getSize(widthSpec) / cellWidth).coerceIn(1, 6)
            if (count != columns) {
                for (buttonInGrid in buttons) (buttonInGrid.parent as? ViewGroup)?.removeView(buttonInGrid)
                removeAllViews()
                columns = count
                val lineHeight = button.paint.fontMetricsInt.run { bottom - top }
                val height = maxOf(dp(56), 2 * lineHeight + button.paddingTop + button.paddingBottom)
                for (group in buttons.chunked(columns)) {
                    val row = LinearLayout(this@RollActivity).apply {
                        isBaselineAligned = false
                        weightSum = columns.toFloat()
                    }
                    addView(row, LayoutParams(MATCH, WRAP))
                    repeat(columns) { index ->
                        val cell = group.getOrNull(index) ?: Space(this@RollActivity)
                        row.addView(cell, LayoutParams(0, height, 1f).apply {
                            setMargins(margin, margin, margin, margin)
                        })
                    }
                }
            }
            super.onMeasure(widthSpec, heightSpec)
        }

    }

    private fun openStage(
        stage: Int,
        initial: Screen = Screen.PLAY,
        restoredResult: Int = 0,
        retained: RetainedRun? = null,
    ) {
        stopFrames()
        index = stage
        clock = retained?.clock ?: FixedClock()
        started = retained?.started ?: false
        shownTenths = -1
        resultTicks = restoredResult
        screen = initial
        run = retained?.run ?: RollRun(courses[index])
        run.onEvent = ::onRollEvent
        board = RollBoard(this, run, clock) {
            idleSince = System.nanoTime()
            if (!started && screen == Screen.PLAY) {
                started = true
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            if (canAnimate()) {
                clock.advance(System.nanoTime(), run)
                scheduleFrame()
            }
        }

        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val content = LinearLayout(this).apply {
            orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            isBaselineAligned = false
        }
        val heading = gameHeading(INK).apply { text = getString(R.string.stage_title, index + 1) }
        val statusSlot = FrameLayout(this)
        val stageTimer = gameLabel(17f, INK)
        timer = stageTimer
        val panel = column().apply { gravity = Gravity.CENTER_VERTICAL }
        val details = scrolling(panel)
        val actions = column()
        val container = object : LinearLayout(this) {
            init {
                orientation = VERTICAL
            }

            override fun onMeasure(widthSpec: Int, heightSpec: Int) {
                // Reserve the buttons first. Only the text above them can scroll.
                val available = MeasureSpec.getSize(heightSpec)
                val innerWidth = MeasureSpec.getSize(widthSpec) - paddingLeft - paddingRight
                val width = MeasureSpec.makeMeasureSpec(innerWidth.coerceAtLeast(0), MeasureSpec.EXACTLY)
                val unlimited = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                val padding = paddingTop + paddingBottom
                val normal = if (landscape) available else available * 55 / 100
                // RollBoard fits 17.3 vertical units. Reserve enough for a 10dp ball when possible.
                val boardHeight = (10 * resources.displayMetrics.density * 17.3 / (2 * BALL_RADIUS)).toInt()
                val limit = if (landscape) available else minOf(normal, available - boardHeight)
                panel.measure(width, unlimited)
                actions.measure(width, unlimited)
                val natural = panel.measuredHeight + actions.measuredHeight + padding
                val pinTimer = limit < normal && natural > limit
                val timerParent = if (pinTimer) actions else panel
                if (stageTimer.parent !== timerParent) {
                    (stageTimer.parent as ViewGroup).removeView(stageTimer)
                    timerParent.addView(stageTimer, if (pinTimer) 0 else 2)
                    actions.measure(width, unlimited)
                }
                val fixed = actions.measuredHeight + padding
                val minimum = fixed + heading.measuredHeight + statusSlot.measuredHeight
                val cap = maxOf(limit, minimum).coerceAtMost(if (landscape) available else available * 3 / 4)
                val remaining = (cap - fixed).coerceAtLeast(0)
                details.measure(width,
                    MeasureSpec.makeMeasureSpec(remaining, MeasureSpec.AT_MOST))
                val total = if (landscape) cap else minOf(cap, fixed + details.measuredHeight)
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(total, MeasureSpec.EXACTLY))
            }
        }.apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(details, LinearLayout.LayoutParams(MATCH, 0, 1f))
            addView(actions, LinearLayout.LayoutParams(MATCH, WRAP))
            setPadding(if (landscape) dp(10) else 0, dp(4), 0, dp(4))
        }
        if (landscape) {
            content.addView(board, LinearLayout.LayoutParams(0, MATCH, 1.25f))
            content.addView(container, LinearLayout.LayoutParams(0, MATCH, 1f))
        } else {
            content.addView(board, LinearLayout.LayoutParams(MATCH, 0, 1f))
            content.addView(container, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        panel.addView(heading)
        panel.addView(statusSlot, LinearLayout.LayoutParams(MATCH, WRAP))
        // Keep enough space for the result even when the status is hidden or says "paused".
        statusSlot.addView(gameLabel(19f, INK).apply {
            text = resultLabel(3)
            visibility = View.INVISIBLE
        }, FrameLayout.LayoutParams(MATCH, WRAP))
        status = gameLabel(19f, INK).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            statusSlot.addView(this, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        panel.addView(stageTimer)
        best = gameLabel(15f, SECONDARY).also { panel.addView(it) }
        panel.addView(gameLabel(14f, SECONDARY).apply {
            text = getString(R.string.targets, run.course.goldSeconds, run.course.silverSeconds)
        })
        panel.addView(gameLabel(14f, SECONDARY).apply {
            setText(when (index) {
                0 -> R.string.controls_hint
                1 -> R.string.wall_hint
                2 -> R.string.hole_hint
                3 -> R.string.shuttle_hint
                4 -> R.string.boost_hint
                13 -> R.string.spring_hint
                17 -> R.string.gate_hint
                else -> R.string.course_hint
            })
            setPadding(0, dp(5), 0, dp(5))
        })

        val primary = LinearLayout(this).also { actions.addView(it) }
        // Measure the three actions in the same slot, even when a large font wraps one of them.
        val actionSlot = FrameLayout(this)
        primary.addView(actionSlot, actionParams())
        pause = control(R.string.pause, ::pauseGame).also { actionSlot.addView(it, MATCH, WRAP) }
        resume = control(R.string.resume, ::resumeGame).also { actionSlot.addView(it, MATCH, WRAP) }
        next = control(R.string.next) { openStage(index + 1) }.also { actionSlot.addView(it, MATCH, WRAP) }
        primary.addView(control(R.string.retry) { openStage(index) }, actionParams())
        val selectParent = if (resources.configuration.screenHeightDp < 300) panel else actions
        selectParent.addView(control(R.string.select, ::showSelection), LinearLayout.LayoutParams(MATCH, WRAP))
        updateScreenState()
        fitGameScreen(content, getColor(R.color.roll_background))
    }

    private fun scrolling(content: LinearLayout) = ScrollView(this).apply {
        isFillViewport = true
        addView(content, ViewGroup.LayoutParams(MATCH, WRAP))
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun control(label: Int, action: () -> Unit) = gameControl(label, controls) {
        if (android.os.SystemClock.uptimeMillis() >= acceptButtonsAt) action()
    }.apply {
        isAllCaps = false
        if (label in listOf(R.string.pause, R.string.resume, R.string.retry, R.string.next, R.string.select)) {
            val width = resources.configuration.screenWidthDp
            val narrow = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val cell = if (narrow) (width - 20) / 4.5 - 10 else (width - 20) / 2.0 - 4
            // Keep even the longest action within two lines on narrow split screens.
            val fit = ((cell - 16) / 3.1).coerceIn(10.0, 21.0).toFloat() * resources.displayMetrics.density
            if (textSize > fit) setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, fit)
        }
        if (label != 0) contentDescription = getString(label)
    }

    private fun actionParams() =
        LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(2), 0, dp(2), dp(4)) }

    private fun pauseGame() {
        if (screen != Screen.PLAY) return
        screen = Screen.PAUSED
        stopFrames()
        updateScreenState()
    }

    private fun resumeGame() {
        idleSince = System.nanoTime()
        screen = Screen.PLAY
        if (started) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        updateScreenState()
        scheduleFrame()
    }

    private fun updateScreenState() {
        board.takesInput = screen == Screen.PLAY
        board.contentDescription = getString(if (screen == Screen.PAUSED) R.string.paused else R.string.board_description)
        board.showExit = screen == Screen.RESULT
        board.invalidate()
        status.visibility = if (screen == Screen.PLAY) View.INVISIBLE else View.VISIBLE
        when (screen) {
            Screen.PAUSED -> status.setText(R.string.paused)
            Screen.RESULT -> status.text = resultLabel(run.course.stars(resultTicks))
            else -> status.text = null
        }
        if (status.visibility == View.VISIBLE) {
            val message = status
            message.post {
                if (message.isShown) {
                    message.requestRectangleOnScreen(android.graphics.Rect(0, 0, message.width, message.height), true)
                }
            }
        }
        pause.visibility = if (screen == Screen.PLAY) View.VISIBLE else View.INVISIBLE
        resume.visibility = if (screen == Screen.PAUSED) View.VISIBLE else View.INVISIBLE
        next.visibility = if (screen == Screen.RESULT && index < courses.lastIndex) View.VISIBLE else View.INVISIBLE
        val record = progress.best(index)
        best.text = if (record == 0) getString(R.string.no_record) else getString(R.string.best, elapsed(record))
        updateTimer()
    }

    private fun resultLabel(stars: Int): String =
        getString(if (index == courses.lastIndex) R.string.all_cleared else R.string.cleared, stars)

    private fun onRollEvent(event: RollEvent) {
        if (event == RollEvent.CLEAR) {
            resultTicks = run.ticks
            saveRecord()
            screen = Screen.RESULT
            stopFrames()
            updateScreenState()
        }
        if (soundEnabled) sounds.play(event)
    }

    @SuppressLint("ApplySharedPref") // The player needs to know whether the write succeeded.
    private fun saveRecord() {
        progress.record(index, resultTicks)
        val saved = readPreferences()
        if (saved != null) {
            val latest = RollProgress(saved, resources.getBoolean(R.bool.roll_preview))
            for (stage in courses.indices) progress.record(stage, latest.best(stage))
            val bestTicks = progress.best(index)
            if (latest.best(index) == bestTicks) return
            try {
                if (preferences.edit().putInt(RollProgress.recordKey(index), bestTicks).commit()) return
            } catch (_: IllegalStateException) {
                // Keep the in-memory unlock even if preferences become unavailable.
            }
        }
        android.widget.Toast.makeText(this, R.string.save_failed, android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun canAnimate() = visible && screen == Screen.PLAY && started

    private fun scheduleFrame() {
        if (!canAnimate() || framePosted) return
        framePosted = true
        board.postOnAnimation(frame)
    }

    private fun stopFrames() {
        if (::board.isInitialized) {
            board.removeCallbacks(frame)
            board.releaseTilt()
        }
        framePosted = false
        clock.pause()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun updateTimer() {
        val ticks = if (screen == Screen.RESULT) resultTicks else run.ticks
        val tenths = displayTenths(ticks)
        if (tenths == shownTenths) return
        shownTenths = tenths
        timer.text = getString(R.string.timer, elapsed(ticks))
    }

    // Round up so a visible star deadline agrees with the result.
    private fun displayTenths(ticks: Int) = ((ticks.toLong() + TICKS_PER_SECOND / 10 - 1) / (TICKS_PER_SECOND / 10)).toInt()

    private fun elapsed(ticks: Int): String {
        val tenths = displayTenths(ticks)
        return getString(R.string.seconds, tenths / 10, tenths % 10)
    }

    private fun starLabel(stars: Int): String = getString(when (stars) {
        3 -> R.string.star_three
        2 -> R.string.star_two
        else -> R.string.star_one
    })

    private fun soundLabel() = if (soundEnabled) R.string.sound_on else R.string.sound_off

    private companion object {
        const val PRIVACY_POLICY_URL = "https://kmr-gks.github.io/android-indie-lab/roll-escape/privacy/"
        const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
        const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    }
}
