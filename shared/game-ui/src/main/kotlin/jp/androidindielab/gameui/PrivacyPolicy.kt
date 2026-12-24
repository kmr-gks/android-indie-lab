package jp.androidindielab.gameui

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Button

fun Activity.privacyPolicyButton(url: String, textColor: Int): Button =
    Button(this, null, android.R.attr.borderlessButtonStyle).apply {
        setText(R.string.privacy_policy)
        setTextColor(textColor)
        isAllCaps = false
        minHeight = dp(48)
        setOnClickListener { openPrivacyPolicy(url) }
    }

private fun Activity.openPrivacyPolicy(url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addCategory(Intent.CATEGORY_BROWSABLE)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        AlertDialog.Builder(this)
            .setTitle(R.string.privacy_policy)
            .setMessage(getString(R.string.privacy_policy_no_browser, url))
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }
}
