package jp.androidindielab.colorsortfactory

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class FactoryActivity : Activity() {
    private lateinit var rows: List<Button>
    private lateinit var summary: TextView
    private lateinit var scroll: ScrollView
    private var launching = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(factoryHeading().apply { setText(R.string.app_name) })
        content.addView(factoryLabel(16f).apply { setText(R.string.stage_select) })
        summary = factoryLabel(16f, 0xFFFFD479.toInt())
        content.addView(summary)
        rows = Stages.all.map { stage ->
            factoryControl(0) { play(stage.number) }.also { button ->
                button.isAllCaps = false
                content.addView(button, LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(4)
                })
            }
        }
        scroll = factoryScreen(content)
        val progress = FactoryProgress(progressPreferences().all)
        val position = savedInstanceState?.getInt(SCROLL_Y)
        if (position != null) scroll.post { scroll.scrollTo(0, position) }
        if (savedInstanceState == null) progress.resumeStage()?.let(::play)
    }

    override fun onResume() {
        super.onResume()
        val progress = FactoryProgress(progressPreferences().all)
        rows.forEachIndexed { index, row ->
            val number = index + 1
            val best = progress.bestMoves(number)
            row.isEnabled = progress.isUnlocked(number)
            row.text = when {
                best != null -> getString(R.string.stage_cleared, number, best)
                row.isEnabled -> getString(R.string.stage_open, number)
                else -> getString(R.string.stage_locked, number)
            }
        }
        val done = progress.nextUncleared?.minus(1) ?: Stages.all.size
        summary.text = if (done == Stages.all.size) getString(R.string.all_cleared)
        else getString(R.string.stage_summary, done, Stages.all.size)
    }

    override fun onStop() {
        launching = false
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(SCROLL_Y, scroll.scrollY)
        super.onSaveInstanceState(outState)
    }

    private fun play(number: Int) {
        if (launching) return
        launching = true
        startActivity(Intent(this, GameActivity::class.java).putExtra(GameActivity.STAGE_NUMBER, number))
    }

    private companion object {
        const val SCROLL_Y = "stage.scroll"
    }
}
