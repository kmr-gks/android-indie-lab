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
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProofNavigationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun instructionsKeepTextScaleAndScrollOnRecreation() {
        val context = instrumentation.targetContext
        var activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        fun instructions(): android.widget.ScrollView? {
            val field = MainActivity::class.java.getDeclaredField("dialogs").apply { isAccessible = true }
            val dialog = (field.get(activity) as Map<*, *>).keys.firstOrNull() as? android.app.AlertDialog
            return dialog?.window?.decorView?.findViewWithTag("dialogScroll")
        }
        try {
            click(activity.window.decorView, "見本で試す")
            click(activity.window.decorView, "印刷と折り方")
            instrumentation.await { (instructions()?.height ?: 0) > 0 }
            var offset = 0
            val original = activity
            instrumentation.runOnMainSync {
                val scroll = checkNotNull(instructions())
                val title = allViews(scroll.rootView).filterIsInstance<TextView>().first { it.text == "印刷と折り方" }
                assertEquals(activity.resources.configuration.fontScale, title.resources.configuration.fontScale, 0.01f)
                scroll.scrollTo(0, 100)
                offset = scroll.scrollY
                original.recreate()
            }
            instrumentation.await {
                val resumed = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                activity = resumed.firstOrNull { it is MainActivity && it !== original } ?: return@await false
                instructions()?.let { it.height > 0 && it.scrollY == offset } == true
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
        }
    }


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
                bars.forEach {
                    assertTrue(it.height >= 48 * it.resources.displayMetrics.density)
                    assertEquals("${it.progress} mm", androidx.core.view.ViewCompat.getStateDescription(it))
                }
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
                assertEquals("この前のページはありません", androidx.core.view.ViewCompat.getStateDescription(previous))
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
