package jp.androidindielab.watercalc

import android.app.Activity
import jp.androidindielab.gameui.append
import jp.androidindielab.gameui.column
import jp.androidindielab.gameui.showReadingPage
import jp.androidindielab.gameui.useJapaneseGlyphs
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import jp.androidindielab.gameui.dp
import jp.androidindielab.watercalc.calc.Notice

class ReferenceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.reference_title)
        val page = column(10)
        page.append(backButton())
        page.append(heading(R.string.reference_title, 26f), 12)
        page.append(heading(R.string.reference_formula), 24)
        page.append(body(getString(R.string.reference_units)), 6)
        for (content in CalculationContent.all) {
            page.append(heading(content.name, 18f), 18)
            content.formulas().forEach { page.append(body(getString(it)), 4) }
        }
        page.append(heading(R.string.reference_sources), 24)
        page.append(body(getString(R.string.reference_checked_date)), 6)
        page.append(source(R.string.reference_r1, R.string.reference_r1_url), 8)
        page.append(source(R.string.reference_r2, R.string.reference_r2_url))
        page.append(source(R.string.reference_r3, R.string.reference_r3_url))
        page.append(source(R.string.reference_r4, R.string.reference_r4_url))
        page.append(source(R.string.reference_r6, R.string.reference_r6_url))
        page.append(source(R.string.reference_r7, R.string.reference_r7_url))
        page.append(source(R.string.reference_r8, R.string.reference_r8_url))
        page.append(source(R.string.reference_r9, R.string.reference_r9_url))
        page.append(body(getString(R.string.reference_derived)), 10)
        page.append(heading(R.string.notice), 24)
        page.append(body(getString(Notice.REFERENCE_VALUES.text)), 6)
        page.append(body(getString(Notice.CHECK_MIXING_SAFETY.text)), 6)
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        page.append(body(getString(R.string.reference_version, version), color = MUTED_INK), 24)
        showReadingPage(page)
        (page.parent as android.widget.ScrollView).id = R.id.reading_scroll
    }

    private fun source(label: Int, address: Int) = action(label) {
        val url = getString(address)
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            AlertDialog.Builder(this)
                .setTitle(label)
                .setMessage(url)
                .setPositiveButton(android.R.string.ok, null)
                .show()
                .window?.decorView?.useJapaneseGlyphs()
        }
    }.apply {
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(8))
    }
}
