package jp.androidindielab.booklet

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.ListView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
class ImageOrderActivityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun shortOrderScreenScrollsFromTheWarningToTheProceedButton() {
        val image = instrumentation.testDocument("image", tinyPng())
        val badImage = instrumentation.testDocument("bad-image", byteArrayOf(1, 2, 3))
        val activity = start()
        try {
            instrumentation.runOnMainSync {
                restrictHeight(activity)
                val selection = Intent().apply {
                    clipData = ClipData.newRawUri("images", badImage).apply { addItem(ClipData.Item(image)) }
                }
                deliver(activity, OPEN_IMAGES, selection)
            }
            instrumentation.await {
                val list = list(activity)
                list?.headerViewsCount == 1 && list.footerViewsCount == 1 &&
                    find(activity, "読み込めなかった画像（1件）") != null && list.height > 0
            }
            instrumentation.runOnMainSync {
                val list = checkNotNull(list(activity))
                repeat(8) { list.scrollListBy(list.height / 2) }
            }
            instrumentation.await {
                val proceed = find(activity, "この順番で進む")
                proceed?.isEnabled == true && proceed.getGlobalVisibleRect(Rect())
            }
            instrumentation.runOnMainSync { assertTrue(find(activity, "この順番で進む")!!.performClick()) }
            instrumentation.await { find(activity, "本の作り方を設定") != null }
        } finally {
            finish(activity)
        }
    }

    @Test fun compactListKeepsVisibleRowsAndRestoresFocusAfterMovingOneOf200Images() {
        instrumentation.setInTouchMode(false)
        val image = instrumentation.testDocument("image", tinyPng())
        val activity = start()
        try {
            instrumentation.runOnMainSync {
                restrictHeight(activity)
                val clips = ClipData.newRawUri("images", image)
                for (index in 1 until 200) {
                    clips.addItem(ClipData.Item(image.buildUpon().appendQueryParameter("page", "$index").build()))
                }
                deliver(activity, OPEN_IMAGES, Intent().apply { clipData = clips })
            }
            instrumentation.await { list(activity)?.count == 202 }
            instrumentation.runOnMainSync {
                val list = checkNotNull(list(activity))
                assertTrue(list.childCount < 10)
                list.setSelectionFromTop(100, 0)
            }
            instrumentation.await { control(activity, "100ページ、後ろへ移動")?.isEnabled == true }
            instrumentation.runOnMainSync {
                val move = checkNotNull(control(activity, "100ページ、後ろへ移動"))
                assertNotNull(control(activity, "100ページ、移動先を指定"))
                assertTrue(move.requestFocus())
                assertTrue(move.performClick())
            }
            instrumentation.await { control(activity, "101ページ、後ろへ移動")?.isFocused == true }
            instrumentation.runOnMainSync {
                assertTrue(checkNotNull(list(activity)).firstVisiblePosition in 99..101)
            }
        } finally {
            finish(activity)
        }
    }

    @Test fun restoredAddPickerImportsTheNewSelectionReportsLostOrderAndIgnoresDuplicate() {
        val image = instrumentation.testDocument("image", tinyPng())
        val recreated = start()
        try {
            instrumentation.runOnMainSync {
                // The recreated Activity has no session data from before the picker launched.
                deliver(recreated, ADD_IMAGES, Intent().setData(image))
                val duplicate = image.buildUpon().appendQueryParameter("duplicate", "1").build()
                deliver(recreated, ADD_IMAGES, Intent().setData(duplicate))
            }
            instrumentation.await {
                find(recreated, "image.png") != null &&
                    find(recreated, "1ページ / 最大200ページ") != null &&
                    find(recreated, "アプリが終了したため、追加前の画像と順番は失われました。") != null
            }
        } finally {
            finish(recreated)
        }
    }

    @Test fun undoRestoresRemovedPage() {
        val activity = start()
        try {
            val image = instrumentation.testDocument("image", tinyPng())
            instrumentation.runOnMainSync { deliver(activity, OPEN_IMAGES, Intent().setData(image)) }
            instrumentation.await { control(activity, "1ページ、削除") != null }
            instrumentation.runOnMainSync { control(activity, "1ページ、削除")!!.performClick() }
            instrumentation.await { find(activity, "元に戻す") != null }
            instrumentation.runOnMainSync { find(activity, "元に戻す")!!.performClick() }
            instrumentation.await { find(activity, "image.png") != null }
        } finally {
            finish(activity)
        }
    }

    @Test fun successfulRetryClearsOnlyThatDocumentWarning() {
        val session = BookletSession(instrumentation.targetContext)
        try {
            val first = instrumentation.testDocument("bad-image", byteArrayOf(1))
            val second = instrumentation.testDocument("image", byteArrayOf(2))
            instrumentation.runOnMainSync { session.receiveImages(listOf(first, second), false) }
            instrumentation.await { session.busy == null && session.imageIssues.size == 2 }
            instrumentation.testDocument("image", tinyPng())
            instrumentation.runOnMainSync {
                session.expectImages()
                session.receiveImages(listOf(second), true)
            }
            instrumentation.await { session.busy == null && session.images.size == 1 }
            assertEquals(1, session.imageIssues.size)
            instrumentation.runOnMainSync { session.dismissIssues() }
            assertTrue(session.imageIssues.isEmpty())
        } finally {
            instrumentation.runOnMainSync { session.close() }
        }
    }

    private fun start(): Activity = instrumentation.startActivitySync(
        Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
    )

    private fun finish(activity: Activity) {
        instrumentation.runOnMainSync { activity.finish() }
        instrumentation.await { activity.isDestroyed }
    }

    private fun restrictHeight(activity: Activity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        content.layoutParams = content.layoutParams.apply {
            height = (220 * activity.resources.displayMetrics.density).toInt()
        }
    }

    private fun control(activity: Activity, description: String): View? =
        views(activity.window.decorView).firstOrNull { it.contentDescription == description }

    private fun deliver(activity: Activity, request: Int, data: Intent) {
        // Deliver the pending platform result without launching a file picker.
        MainActivity::class.java.getDeclaredMethod("onActivityResult",
            Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Intent::class.java).apply {
            isAccessible = true
        }.invoke(activity, request, Activity.RESULT_OK, data)
    }

    private fun list(activity: Activity): ListView? =
        views(activity.window.decorView).filterIsInstance<ListView>().firstOrNull()

    private fun find(activity: Activity, label: String): TextView? =
        views(activity.window.decorView).filterIsInstance<TextView>().firstOrNull { it.text.toString() == label }

    private fun views(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) yieldAll(views(view.getChildAt(i)))
    }

    private fun tinyPng(): ByteArray {
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.RED)
            return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }
}
