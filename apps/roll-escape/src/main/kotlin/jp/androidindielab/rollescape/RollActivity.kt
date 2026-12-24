package jp.androidindielab.rollescape

import android.annotation.SuppressLint
import android.app.Activity
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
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

    private var screen = Screen.SELECT
    private var index = 0
    private var started = false
    private var visible = false
    private var framePosted = false
    private var soundEnabled = true
    private var resultTicks = 0
    private var shownTenths = -1
    private val frame = Runnable {
        framePosted = false
        if (canAnimate()) {
            clock.advance(System.nanoTime(), run)
            updateTimer()
            board.invalidate()
            scheduleFrame()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = getSharedPreferences("roll.progress", MODE_PRIVATE)
        // A malformed preferences file can throw on some platform versions.
        val saved: Map<String, *> = try {
            preferences.all
        } catch (_: IllegalStateException) {
            emptyMap<String, Any>()
        }
        progress = RollProgress(saved, resources.getBoolean(R.bool.roll_preview))
        soundEnabled = progress.soundEnabled
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, ::backFromGame)
        }
        val stage = savedInstanceState?.getInt("stage", -1) ?: -1
        if (!progress.unlocked(stage)) {
            showSelection()
        } else {
            val restoredResult = savedInstanceState?.getInt("result") ?: 0
            openStage(stage, if (restoredResult > 0) Screen.RESULT else Screen.PAUSED, restoredResult)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (screen != Screen.SELECT) {
            outState.putInt("stage", index)
            outState.putInt("result", resultTicks)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        visible = true
        if (soundEnabled) sounds.prepare()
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
        stopFrames()
        screen = Screen.SELECT
        val content = column()
        content.addView(gameHeading(INK).apply { setText(R.string.app_name) })
        content.addView(gameLabel(16f, SECONDARY).apply {
            setText(R.string.choose_stage)
            setPadding(0, dp(4), 0, dp(12))
        })
        val columns = if (resources.configuration.screenWidthDp >= 620) 3 else 2
        for (first in courses.indices step columns) {
            val row = LinearLayout(this).apply { isBaselineAligned = false }
            content.addView(row)
            for (stage in first until first + columns) {
                val params = LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
                if (stage >= courses.size) {
                    // Reserve the empty column's width without stretching the row.
                    params.height = 0
                    row.addView(View(this), params)
                    continue
                }
                val number = stage + 1
                val stars = progress.stars(stage)
                val unlocked = progress.unlocked(stage)
                val label = getString(R.string.stage_number, number)
                val button = control(0) { openStage(stage) }.apply {
                    text = when {
                        !unlocked -> "$label\n${getString(R.string.locked)}"
                        stars > 0 -> "$label\n${starLabel(stars)}"
                        else -> label
                    }
                    isEnabled = unlocked
                    contentDescription = when {
                        !unlocked -> getString(R.string.stage_locked_description, number)
                        stars == 0 -> getString(R.string.stage_new_description, number)
                        else -> getString(R.string.stage_record_description, number, stars, elapsed(progress.best(stage)))
                    }
                    minHeight = dp(64)
                }
                row.addView(button, params)
            }
        }
        lateinit var sound: Button
        sound = control(soundLabel()) {
            soundEnabled = !soundEnabled
            preferences.edit().putBoolean(RollProgress.SOUND_KEY, soundEnabled).apply()
            if (soundEnabled) sounds.prepare() else sounds.release()
            sound.setText(soundLabel())
            sound.contentDescription = getString(soundLabel())
        }
        content.addView(sound, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        content.addView(privacyPolicyButton(PRIVACY_POLICY_URL, SECONDARY), LinearLayout.LayoutParams(MATCH, WRAP))
        installScreen(content)
    }

    private fun openStage(stage: Int, initial: Screen = Screen.PLAY, restoredResult: Int = 0) {
        stopFrames()
        index = stage
        clock = FixedClock()
        started = false
        shownTenths = -1
        resultTicks = restoredResult
        screen = initial
        run = RollRun(courses[index], ::onRollEvent)
        board = RollBoard(this, run) {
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
        val panel = column().apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(if (landscape) dp(10) else 0, dp(4), 0, dp(4))
        }
        if (landscape) {
            content.addView(board, LinearLayout.LayoutParams(0, MATCH, 1.25f))
            content.addView(scrolling(panel), LinearLayout.LayoutParams(0, MATCH, 1f))
        } else {
            content.addView(board, LinearLayout.LayoutParams(MATCH, 0, 1f))
            content.addView(scrolling(panel, shareHeight = true), LinearLayout.LayoutParams(MATCH, WRAP))
        }
        panel.addView(gameHeading(INK).apply { text = getString(R.string.stage_title, index + 1) })
        val statusSlot = FrameLayout(this)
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
        timer = gameLabel(17f, INK).also { panel.addView(it) }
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
                else -> R.string.course_hint
            })
            setPadding(0, dp(5), 0, dp(5))
        })

        val primary = LinearLayout(this).also { panel.addView(it) }
        // Measure the three actions in the same slot, even when a large font wraps one of them.
        val actionSlot = FrameLayout(this)
        primary.addView(actionSlot, actionParams())
        pause = control(R.string.pause, ::pauseGame).also { actionSlot.addView(it, MATCH, WRAP) }
        resume = control(R.string.resume, ::resumeGame).also { actionSlot.addView(it, MATCH, WRAP) }
        next = control(R.string.next) { openStage(index + 1) }.also { actionSlot.addView(it, MATCH, WRAP) }
        primary.addView(control(R.string.retry) { openStage(index) }, actionParams())
        panel.addView(control(R.string.select, ::showSelection), LinearLayout.LayoutParams(MATCH, WRAP))
        updateScreenState()
        fitGameScreen(content, getColor(R.color.roll_background))
    }

    private fun installScreen(content: LinearLayout) =
        fitGameScreen(scrolling(content), getColor(R.color.roll_background))

    private fun scrolling(content: LinearLayout, shareHeight: Boolean = false): ScrollView =
        object : ScrollView(this) {
            init {
                isFillViewport = true
                addView(content, ViewGroup.LayoutParams(MATCH, WRAP))
            }

            override fun onMeasure(widthSpec: Int, heightSpec: Int) {
                // At large font sizes the panel scrolls while the full board stays visible.
                val panelHeight = if (shareHeight && MeasureSpec.getMode(heightSpec) == MeasureSpec.AT_MOST) {
                    MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightSpec) * 55 / 100, MeasureSpec.AT_MOST)
                } else {
                    heightSpec
                }
                super.onMeasure(widthSpec, panelHeight)
            }
        }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun control(label: Int, action: () -> Unit) = gameControl(label, controls, action).apply {
        isAllCaps = false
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
            if (progress.record(index, resultTicks)) {
                preferences.edit().putInt(RollProgress.recordKey(index), resultTicks).apply()
            }
            screen = Screen.RESULT
            stopFrames()
            updateScreenState()
        }
        if (soundEnabled) sounds.play(event)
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
