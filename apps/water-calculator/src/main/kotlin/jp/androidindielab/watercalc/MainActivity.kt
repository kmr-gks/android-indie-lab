package jp.androidindielab.watercalc

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.graphics.Typeface
import android.view.Gravity
import jp.androidindielab.gameui.dp
import jp.androidindielab.gameui.privacyPolicyButton

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = column(10)
        page.append(heading(R.string.app_name, 28f), 12)
        for ((group, entries) in CalculationContent.groups) {
            page.append(heading(group, 18f), 24)
            for (entry in entries) {
                val title = getString(entry.name)
                val label = SpannableStringBuilder(title).append('\n').append(getString(entry.description))
                label.setSpan(StyleSpan(Typeface.BOLD), 0, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                label.setSpan(RelativeSizeSpan(0.875f), title.length + 1, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                page.append(action(entry.name) {
                    startActivity(Intent(this, CalculatorActivity::class.java).putExtra(CalculatorActivity.CALCULATOR_ID, entry.id))
                }.apply {
                    text = label
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                })
            }
        }
        page.append(action(R.string.reference_title) { startActivity(Intent(this, ReferenceActivity::class.java)) }, 24)
        page.append(privacyPolicyButton(getString(R.string.privacy_policy_url), ACCENT))
        showReadingPage(page)
    }
}
