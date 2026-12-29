package jp.androidindielab.booklet

import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProofNavigationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun rapidTurnsKeepControlsAndFocusAndRenderOnlyTheLastSelection() {
        instrumentation.setInTouchMode(false)
        val activity = instrumentation.startActivitySync(
            Intent(instrumentation.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        val root = activity.window.decorView
        try {
            click(root, "見本で試す")
            click(root, "詳細設定")
            val backCover = "最後のページを裏表紙にする"
            instrumentation.runOnMainSync {
                val setting = find(root, backCover) as CheckBox
                val bars = allViews(root).filterIsInstance<android.widget.SeekBar>().toList()
                assertEquals(2, bars.size)
                bars.forEach { assertTrue(it.height >= 48 * it.resources.displayMetrics.density) }
                assertTrue(setting.requestFocus())
                setting.performClick()
            }
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync {
                val setting = find(root, backCover) as CheckBox
                assertTrue(setting.isFocused)
                val changed = setting.isChecked
                setting.performClick()
                assertEquals(!changed, (find(root, backCover) as CheckBox).isChecked)
            }
            click(root, "仕上がりを確認")
            await(root) { view -> view is ImageView && view.contentDescription == "表紙　1ページ" }
            instrumentation.runOnMainSync {
                assertTrue(allViews(root).filterIsInstance<TextView>().any { it.text.startsWith("PDFの容量　") })
                assertNotNull(find(root, "表紙　1ページ　1 / 5"))
                val next = find(root, "次へ") as Button
                val previous = find(root, "前へ") as Button
                val preview = allViews(root).filterIsInstance<ImageView>().first { it.contentDescription == "表紙　1ページ" }
                val height = preview.height
                assertTrue(height > 0)
                assertTrue(next.requestFocus())
                repeat(3) { assertTrue(next.performClick()) }
                assertTrue(previous.performClick())
                assertSame(next, find(root, "次へ"))
                assertTrue(next.isFocused)
                assertEquals(height, preview.height)
                assertNull(preview.contentDescription)
            }
            await(root) { view -> view is ImageView && view.contentDescription == "4ページと5ページ" }
            instrumentation.runOnMainSync {
                find(root, "次へ")!!.performClick()
                @Suppress("DEPRECATION")
                activity.onBackPressed()
                assertNotNull(find(root, "本の作り方を設定"))
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
        }
    }

    private fun click(root: View, label: String) {
        await(root) { it is TextView && it.text.toString() == label && it.isEnabled }
        instrumentation.runOnMainSync { assertTrue(find(root, label)!!.performClick()) }
    }

    private fun await(root: View, predicate: (View) -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 7_000L
        while (SystemClock.uptimeMillis() < deadline) {
            var found = false
            instrumentation.runOnMainSync { found = allViews(root).any(predicate) }
            if (found) return
            SystemClock.sleep(40)
        }
        fail("Expected view did not appear")
    }

    private fun find(root: View, label: String): TextView? =
        allViews(root).filterIsInstance<TextView>().firstOrNull { it.text.toString() == label }

    private fun allViews(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) yieldAll(allViews(view.getChildAt(i)))
    }
}
