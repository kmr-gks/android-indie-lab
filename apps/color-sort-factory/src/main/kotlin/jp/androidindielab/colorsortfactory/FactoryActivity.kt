package jp.androidindielab.colorsortfactory

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import kotlin.math.ceil
import android.os.Build
import android.os.Bundle
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import jp.androidindielab.gameui.dp
import jp.androidindielab.gameui.privacyPolicyButton

class FactoryActivity : Activity() {
    private lateinit var stages: List<Button>
    private lateinit var summary: TextView
    private lateinit var scroll: ScrollView
    private var launching = false
    private var resumedOnce = false
    private var lastNext = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && !isTaskRoot &&
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        ) {
            finish()
            return
        }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(factoryHeading().apply { setText(R.string.app_name) })
        content.addView(factoryLabel(16f).apply { setText(R.string.stage_select) })
        summary = factoryLabel(16f, 0xFFFFD479.toInt())
        content.addView(summary)
        content.addView(factoryLabel(12f).apply { setText(R.string.stage_rule_legend) })
        stages = Stages.all.map { stage ->
            factoryControl(0) { play(stage.number) }.apply {
                isAllCaps = false
                textSize = 12f
                minWidth = dp(48)
                minimumWidth = dp(48)
                minHeight = dp(60)
                setPadding(dp(2), dp(4), dp(2), dp(4))
            }
        }
        val columns = stageColumns()
        stages.chunked(columns).forEach { buttons ->
            val row = LinearLayout(this)
            row.weightSum = columns.toFloat()
            row.setPaddingRelative(0, 0, (columns - buttons.size) * dp(4), 0)
            buttons.forEachIndexed { index, button ->
                row.addView(button, LinearLayout.LayoutParams(0, -1, 1f).apply {
                    if (index != 0) marginStart = dp(4)
                })
            }
            content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        }
        scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }
        fitFactoryScreen(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(
                privacyPolicyButton(PRIVACY_POLICY_URL, 0xFFB4CFDC.toInt()),
                LinearLayout.LayoutParams(-1, -2),
            )
        })
        val resume = if (savedInstanceState == null) readProgress().resumeStage() else null
        lastNext = savedInstanceState?.getInt(NEXT) ?: 0
        if (savedInstanceState != null) {
            beforeFirstDraw {
                val anchor = stages[savedInstanceState.getInt(ANCHOR)]
                val offset = savedInstanceState.getInt(OFFSET)
                scroll.scrollTo(0, if (offset < 0) -offset - 1 else bounds(anchor).top + offset.coerceAtMost(anchor.height - 1))
                if (savedInstanceState.getBoolean(VISIBLE_NEXT)) {
                    stages.getOrNull(lastNext - 1)?.let(::revealStage)
                }
            }
        } else if (isPreview && resume != null) {
            beforeFirstDraw { revealStage(stages[resume - 1]) }
        }
        resume?.let(::play)
    }

    private fun bounds(button: Button): Rect {
        val bounds = Rect(0, 0, button.width, button.height)
        scroll.offsetDescendantRectToMyCoords(button, bounds)
        return bounds
    }

    private fun revealStage(button: Button) {
        val bounds = bounds(button)
        if (bounds.top < scroll.scrollY) scroll.scrollTo(0, bounds.top)
        val visibleBottom = scroll.scrollY + scroll.height - scroll.paddingBottom
        if (bounds.bottom > visibleBottom) scroll.scrollBy(0, bounds.bottom - visibleBottom)
    }

    override fun onResume() {
        super.onResume()
        if (!::stages.isInitialized) return
        // The initial resume can still be part of the launch started in onCreate.
        if (resumedOnce) launching = false
        resumedOnce = true
        val progress = readProgress()
        val next = if (isPreview) 0 else progress.nextUncleared ?: 0
        if (next != lastNext) {
            lastNext = next
            if (next > 0) beforeFirstDraw { revealStage(stages[next - 1]) }
        }
        stages.forEachIndexed { index, button ->
            val stage = Stages.all[index]
            val number = stage.number
            val marks = buildString {
                if (stage.shipping.isNotEmpty()) append(getString(R.string.stage_mark_shipping))
                if (stage.conveyor.isNotEmpty()) append(getString(R.string.stage_mark_conveyor))
            }
            val suffix = if (marks.isEmpty()) "" else " $marks"
            val rules = buildList {
                if (stage.shipping.isNotEmpty()) add(getString(R.string.shipping_order))
                if (stage.conveyor.isNotEmpty()) add(getString(R.string.conveyor))
            }
            val best = progress.bestMoves(number)
            button.isEnabled = progress.isUnlocked(number)
            button.text = when {
                best != null -> getString(R.string.stage_tile_cleared, number, suffix, best)
                button.isEnabled -> getString(R.string.stage_tile_next, number, suffix)
                else -> getString(R.string.stage_tile_locked, number, suffix)
            }
            val description = when {
                best != null -> getString(R.string.stage_cleared, number, best)
                button.isEnabled -> getString(R.string.stage_open, number)
                else -> getString(R.string.stage_locked, number)
            }
            button.contentDescription = if (rules.isEmpty()) description else getString(
                R.string.stage_description_rules, description,
                rules.joinToString(getString(R.string.ball_separator)),
            )
        }
        val done = progress.clearedCount
        summary.text = if (done == Stages.all.size) getString(R.string.all_cleared)
        else getString(R.string.stage_summary, done, Stages.all.size)
    }

    private fun stageColumns(): Int {
        val width = if (Build.VERSION.SDK_INT >= 30) {
            val metrics = windowManager.currentWindowMetrics
            val safe = metrics.windowInsets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            metrics.bounds.width() - safe.left - safe.right
        } else dp(resources.configuration.screenWidthDp)
        val available = width - 2 * dp(12)
        val tile = maxOf(dp(48), ceil(stages.first().paint.measureText("60 順帯")).toInt() + dp(6))
        val maxColumns = ((available + dp(4)) / (tile + dp(4))).coerceAtLeast(1)
        val preferred = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            (available / dp(68)).coerceAtLeast(6)
        } else 5
        return preferred.coerceAtMost(maxColumns).coerceAtMost(stages.size)
    }

    private fun beforeFirstDraw(action: () -> Unit) {
        scroll.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                scroll.viewTreeObserver.removeOnPreDrawListener(this)
                action()
                return true
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::scroll.isInitialized && scroll.isLaidOut) {
            val y = scroll.scrollY
            val index = stages.indexOfFirst { bounds(it).bottom > y }.coerceAtLeast(0)
            val top = bounds(stages[index]).top
            outState.putInt(ANCHOR, index)
            outState.putInt(OFFSET, if (index == 0 && y < top) -y - 1 else (y - top).coerceAtLeast(0))
            outState.putInt(NEXT, lastNext)
            stages.getOrNull(lastNext - 1)?.let {
                val rect = bounds(it)
                outState.putBoolean(VISIBLE_NEXT, rect.bottom > y && rect.top < y + scroll.height)
            }
        }
        super.onSaveInstanceState(outState)
    }

    private fun play(number: Int) {
        if (launching) return
        launching = true
        startActivity(Intent(this, GameActivity::class.java).putExtra(GameActivity.STAGE_NUMBER, number))
    }

    private companion object {
        const val PRIVACY_POLICY_URL = "https://kmr-gks.github.io/android-indie-lab/color-sort-factory/privacy/"
        const val ANCHOR = "stage.anchor"
        const val OFFSET = "stage.offset"
        const val NEXT = "stage.next"
        const val VISIBLE_NEXT = "stage.visibleNext"
    }
}
