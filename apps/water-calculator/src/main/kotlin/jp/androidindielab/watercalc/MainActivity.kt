package jp.androidindielab.watercalc

import android.app.Activity
import jp.androidindielab.gameui.append
import jp.androidindielab.gameui.column
import jp.androidindielab.gameui.roundedSurface
import jp.androidindielab.gameui.showReadingPage
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import jp.androidindielab.gameui.dp
import jp.androidindielab.gameui.privacyPolicyButton

class MainActivity : Activity() {
    private var openingPage = false

    override fun onResume() {
        super.onResume()
        openingPage = false
    }

    private fun openPage(intent: Intent) {
        if (openingPage) return
        openingPage = true
        startActivity(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && lastNonConfigurationInstance == null && !isTaskRoot &&
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        ) {
            finish()
            return
        }
        val page = column(10)
        page.append(heading(R.string.app_name, 28f), 12)
        for ((group, entries) in CalculationContent.groups) {
            page.append(heading(group, 18f), 24)
            for (entry in entries) {
                val title = getString(entry.name)
                val label = SpannableStringBuilder(title).append('\n').append(getString(entry.description))
                label.setSpan(StyleSpan(Typeface.BOLD), 0, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                label.setSpan(RelativeSizeSpan(0.875f), title.length + 1, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                label.setSpan(ForegroundColorSpan(MUTED_INK), title.length + 1, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                page.append(action(entry.name) {
                    openPage(Intent(this, CalculatorActivity::class.java).putExtra(CalculatorActivity.CALCULATOR_ID, entry.id))
                }.apply {
                    text = label
                    setTextColor(INK)
                    backgroundTintList = null
                    background = RippleDrawable(
                        ColorStateList.valueOf(0x22145868),
                        roundedSurface(Color.WHITE, 0xFFCCD7DB.toInt()),
                        null,
                    )
                    stateListAnimator = null
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }, 8)
            }
        }
        page.append(action(R.string.reference_title) { openPage(Intent(this, ReferenceActivity::class.java)) }, 24)
        page.append(privacyPolicyButton(getString(R.string.privacy_policy_url), ACCENT))
        showReadingPage(page)
        (page.parent as android.widget.ScrollView).id = R.id.reading_scroll
    }
}
