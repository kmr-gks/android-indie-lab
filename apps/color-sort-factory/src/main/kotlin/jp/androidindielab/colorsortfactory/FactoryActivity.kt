package jp.androidindielab.colorsortfactory

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class FactoryActivity : Activity() {
    private lateinit var stages: List<Button>
    private lateinit var summary: TextView
    private lateinit var scroll: ScrollView
    private var launching = false
    private var initialPosition = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            addView(Button(this@FactoryActivity, null, android.R.attr.borderlessButtonStyle).apply {
                setText(R.string.privacy_policy)
                setTextColor(0xFFB4CFDC.toInt())
                isAllCaps = false
                minHeight = dp(48)
                setOnClickListener { openPrivacyPolicy() }
            }, LinearLayout.LayoutParams(-1, -2))
        })
        val progress = FactoryProgress(progressPreferences().all)
        val position = savedInstanceState?.takeIf { it.containsKey(SCROLL_Y) }?.getInt(SCROLL_Y)
        initialPosition = position == null
        beforeFirstDraw {
            if (position == null) {
                val next = FactoryProgress(progressPreferences().all).nextUncleared
                if (next != null) revealStage(stages[next - 1])
                initialPosition = false
            } else {
                scroll.scrollTo(0, position)
            }
        }
        if (savedInstanceState == null) progress.resumeStage()?.let(::play)
    }

    private fun openPrivacyPolicy() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            AlertDialog.Builder(this)
                .setTitle(R.string.privacy_policy)
                .setMessage(getString(R.string.privacy_policy_no_browser, PRIVACY_POLICY_URL))
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun revealStage(button: Button) {
        val bounds = Rect(0, 0, button.width, button.height)
        scroll.offsetDescendantRectToMyCoords(button, bounds)
        val visibleBottom = scroll.scrollY + scroll.height - scroll.paddingBottom
        if (bounds.bottom > visibleBottom) scroll.scrollBy(0, bounds.bottom - visibleBottom)
    }

    override fun onResume() {
        super.onResume()
        val progress = FactoryProgress(progressPreferences().all)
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
        val done = progress.nextUncleared?.minus(1) ?: Stages.all.size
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
        val maxColumns = ((available + dp(4)) / (dp(48) + dp(4))).coerceAtLeast(1)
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

    override fun onStop() {
        launching = false
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (!initialPosition) outState.putInt(SCROLL_Y, scroll.scrollY)
        super.onSaveInstanceState(outState)
    }

    private fun play(number: Int) {
        if (launching) return
        launching = true
        startActivity(Intent(this, GameActivity::class.java).putExtra(GameActivity.STAGE_NUMBER, number))
    }

    private companion object {
        const val PRIVACY_POLICY_URL = "https://kmr-gks.github.io/android-indie-lab/color-sort-factory/privacy/"
        const val SCROLL_Y = "stage.scroll"
    }
}
