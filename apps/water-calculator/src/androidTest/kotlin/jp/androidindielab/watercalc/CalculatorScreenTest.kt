package jp.androidindielab.watercalc

import android.app.Activity
import android.content.Intent
import android.graphics.Rect
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.After
import org.junit.Before
import org.junit.Test

class CalculatorScreenTest {
    private val runner = InstrumentationRegistry.getInstrumentation()
    private val context = runner.targetContext
    private val lifecycle get() = ActivityLifecycleMonitorRegistry.getInstance()
    private val screen get() = lifecycle.getActivitiesInStage(Stage.RESUMED).single()
    private val root get() = screen.findViewById<ViewGroup>(android.R.id.content)

    private fun View.tree(): Sequence<View> = sequence {
        yield(this@tree)
        if (this@tree is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).tree())
    }

    private inline fun <reified T : View> widgets() = root.tree().filterIsInstance<T>().filter { it.isShown }.toList()
    private fun line(prefix: String) = widgets<TextView>().first { it.text.startsWith(prefix) }
    private val inputs get() = widgets<EditText>()
    private val scroll get() = widgets<ScrollView>().single()
    private fun calculate() = line("計算する").performClick()

    private fun ui(block: () -> Unit) {
        runner.waitForIdleSync()
        runner.runOnMainSync(block)
        runner.waitForIdleSync()
    }

    @Before fun launch() {
        context.getSharedPreferences("watercalc.units", 0).edit().clear().commit()
        runner.startActivitySync(Intent(context, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
        ))
    }

    @After fun close() = ui {
        lifecycle.getActivitiesInStage(Stage.RESUMED).firstOrNull()?.finishAffinity()
    }

    private fun open(name: String) {
        ui { line(name).performClick() }
        await { screen !is MainActivity && root.width > 0 }
    }

    private fun await(condition: () -> Boolean) {
        repeat(100) {
            var ready = false
            ui { ready = lifecycle.getActivitiesInStage(Stage.RESUMED).size == 1 && condition() }
            if (ready) return
            Thread.sleep(50)
        }
        error("Screen did not settle")
    }

    @Test fun pollutantLoad() {
        open("汚濁負荷量")
        ui {
            inputs[0].setText("200")
            inputs[1].setText("100")
            calculate()
            check(line("20 kg/日").isTextSelectable)
        }
    }

    @Suppress("DEPRECATION")
    private fun doubleOpen(name: String) {
        ui {
            val button = line(name)
            repeat(2) { button.performClick() }
        }
        await { screen !is MainActivity && root.width > 0 }
        ui {
            val tasks = screen.getSystemService(android.app.ActivityManager::class.java).appTasks
            val task = tasks.mapNotNull { it.taskInfo }.single { it.id == screen.taskId }
            check(task.numActivities == 2) { "Task size: ${task.numActivities}" }
        }
    }

    @Test fun singleCalculator() = doubleOpen("薬品注入量")

    @Test fun singleReference() = doubleOpen("計算の根拠")

    @Test fun errorsIncludeTheFieldAndBasisLabel() {
        open("薬品注入量")
        for (basis in listOf(false, true)) {
            ui {
                if (basis) inputs.first().setText("20")
                scroll.scrollTo(0, 10000)
            }
            ui { calculate() }
            await {
                val group = line(if (basis) "注入率の基準を" else "値を入力").parent as View
                val rect = Rect()
                group.getGlobalVisibleRect(rect) && rect.height() == group.height
            }
        }
    }

    @Test fun keyboardLeavesRoomForLastField() {
        open("薬品注入量")
        await { screen.hasWindowFocus() }
        ui {
            inputs.last().requestFocus()
            screen.getSystemService(InputMethodManager::class.java).showSoftInput(inputs.last(), 0)
        }
        await {
            val visible = Rect()
            scroll.getWindowVisibleDisplayFrame(visible)
            val input = Rect()
            inputs.last().getGlobalVisibleRect(input) && input.height() == inputs.last().height &&
                scroll.paddingBottom == 0 && input.bottom <= visible.bottom
        }
    }

    @Test fun headingsRemainSeparate() {
        open("汚濁負荷量")
        ui {
            check(!scroll.getChildAt(0).isFocusable)
            check(screen.currentFocus?.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO)
            check(line("濃度").labelFor == inputs.first().id)
        }
    }

    @Test fun secondarySize() {
        open("滞留時間")
        ui {
            inputs.forEach { it.setText("24") }
            calculate()
            val summary = line("24 h").text as android.text.Spanned
            check(summary.getSpans(0, summary.length, android.text.style.RelativeSizeSpan::class.java).single().sizeChange == 0.75f)
        }
    }

    @Test fun warningBeforeSteps() {
        open("汚濁負荷量")
        ui {
            inputs[1].setText("100")
            for (value in listOf("60000", "200")) {
                inputs.first().setText(value)
                calculate()
                val lines = widgets<TextView>()
                val warnings = lines.filter { it.text.startsWith("入力値と単位") }
                if (value == "200") check(warnings.isEmpty())
                else check(lines.indexOf(warnings.single()) in (lines.indexOf(line("結果")) + 1) until lines.indexOf(line("途中式")))
            }
        }
    }

    @Test fun flowLabelFollowsUnit() {
        open("BOD容積負荷")
        ui { inputs[1].setText("12.5") }
        for (index in listOf(1, 2, 0)) {
            ui { widgets<Spinner>()[1].setSelection(index) }
            val name = if (index == 0) "1日の流入水量" else "流入水量"
            await { widgets<TextView>().any { it.text.toString() == name } }
            ui {
                check(line(name).createAccessibilityNodeInfo().text.startsWith(name))
                check(inputs[1].text.toString() == "12.5")
            }
        }
    }

    private fun checkNext(count: Int) {
        await { inputs.size == count }
        ui {
            inputs.forEachIndexed { index, input ->
                check(input.imeOptions and EditorInfo.IME_FLAG_NO_FULLSCREEN != 0)
                val action = input.imeOptions and EditorInfo.IME_MASK_ACTION
                if (index == count - 1) check(action == EditorInfo.IME_ACTION_DONE)
                else {
                    check(action == EditorInfo.IME_ACTION_NEXT)
                    input.requestFocus()
                    input.onEditorAction(action)
                    check(inputs[index + 1].hasFocus())
                }
            }
        }
    }

    @Test fun operatingHoursNavigation() {
        open("汚濁負荷量")
        checkNext(2)
        ui { widgets<Spinner>()[1].setSelection(1) }
        checkNext(3)
        ui { widgets<Spinner>()[1].setSelection(0) }
        checkNext(2)
    }

    @Test fun strengthNavigationAndHardwareKeys() {
        open("薬品注入量")
        ui { widgets<Spinner>()[1].setSelection(1) }
        checkNext(4)
        ui { widgets<Spinner>()[1].setSelection(2) }
        checkNext(3)
        ui {
            check(!line("有効塩素").isTextSelectable)
            for (key in listOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_TAB)) {
                inputs.first().requestFocus()
                screen.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
                screen.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
                check(inputs[1].hasFocus())
            }
            calculate()
            check(!line("値を入力").isTextSelectable)
        }
    }

    @Test fun repeatedResultsRequestReadingAndFirstErrorNamesField() {
        open("汚濁負荷量")
        ui {
            calculate()
            check(line("値を入力").contentDescription.startsWith("濃度、"))
            inputs.first().setText("200")
            inputs.last().setText("100")
        }
        repeat(2) {
            var requested = false
            ui {
                calculate()
                line("20 kg/日").accessibilityDelegate = object : View.AccessibilityDelegate() {
                    override fun performAccessibilityAction(host: View, action: Int, args: android.os.Bundle?): Boolean {
                        if (action == android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) requested = true
                        return super.performAccessibilityAction(host, action, args)
                    }
                }
            }
            await { requested }
        }
    }

    private fun recreateReadingPage() {
        lateinit var old: Activity
        var position = 0
        ui {
            old = screen
            scroll.scrollTo(0, 200)
            position = scroll.scrollY
            check(position > 0)
            old.recreate()
        }
        await { screen !== old && root.width > 0 && scroll.scrollY == position }
    }

    @Test fun readingPosition() {
        await { root.width > 0 }
        recreateReadingPage()
        open("計算の根拠")
        recreateReadingPage()
    }

    @Test fun launcherDoesNotCoverCalculator() {
        open("汚濁負荷量")
        val monitor = runner.addMonitor(MainActivity::class.java.name, null, false)
        ui {
            screen.startActivity(Intent(screen, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER))
        }
        await { monitor.hits > 0 }
        runner.removeMonitor(monitor)
        await { screen is CalculatorActivity }
    }
}
