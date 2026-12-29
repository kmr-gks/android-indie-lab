package jp.androidindielab.watercalc

import android.app.Activity
import jp.androidindielab.gameui.append
import jp.androidindielab.gameui.column
import jp.androidindielab.gameui.pageScroll
import jp.androidindielab.gameui.roundedSurface
import jp.androidindielab.gameui.useJapaneseGlyphs
import android.content.Intent
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.KeyEvent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import jp.androidindielab.gameui.dp
import jp.androidindielab.watercalc.calc.CalculationResult
import jp.androidindielab.watercalc.calc.DoseBasis
import jp.androidindielab.watercalc.calc.InputField
import jp.androidindielab.watercalc.calc.InputState
import jp.androidindielab.watercalc.calc.MeasureUnit
import jp.androidindielab.watercalc.calc.Notice
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CalculatorActivity : Activity() {
    private data class ScreenState(
        val inputs: InputState,
        val result: CalculationResult?,
        val calculatedAt: Long?,
        val scrollPosition: Int,
    )

    private data class FieldViews(
        val group: LinearLayout,
        val input: EditText,
        val unit: Spinner?,
        val help: TextView,
        val label: TextView,
    )

    private lateinit var content: CalculationContent
    private lateinit var preferences: UnitPreferences
    private lateinit var scroll: ScrollView
    private lateinit var results: LinearLayout
    private lateinit var focusTarget: View
    private lateinit var form: LinearLayout
    private val text = CalculationText { id, arguments ->
        if (arguments.isEmpty()) getString(id) else getString(id, *arguments)
    }
    private val views = linkedMapOf<String, FieldViews>()
    private val errors = linkedMapOf<String, TextView>()
    private val values = mutableMapOf<String, String>()
    private val units = mutableMapOf<String, MeasureUnit>()
    private var basis: DoseBasis? = null
    private var basisSelector: Spinner? = null
    private var calculation: CalculationResult? = null
    private var calculatedAt: Long? = null

    private fun inputState() = InputState(values.toMap(), units.toMap(), basis)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(CALCULATOR_ID)
        val definition = CalculationContent.all.firstOrNull { it.id == id }
        if (definition == null) {
            finish()
            return
        }
        content = definition
        title = getString(content.name)
        preferences = UnitPreferences(this)
        val retained = lastNonConfigurationInstance as? ScreenState
        for (field in content.calculator.fields) {
            values[field.key] = retained?.inputs?.values?.get(field.key) ?: field.initialText
            units[field.key] = retained?.inputs?.units?.get(field.key) ?: preferences.load(content.id, field)
        }
        basis = retained?.inputs?.doseBasis

        form = column(20).apply {
            focusTarget = View(this@CalculatorActivity).apply {
                isFocusableInTouchMode = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            addView(focusTarget, 1, 1)
            append(backButton())
            append(heading(content.name, 26f), 8)
            append(body(getString(content.description)), 8)
            content.introductoryNotices.forEach { append(body(getString(it.text), color = MUTED_INK), 8) }
        }
        val fields = content.calculator.fields
        for (field in fields) {
            if (field.key == "dose_rate" && content.calculator.doseBases.isNotEmpty()) form.append(basisField(), 18)
            form.append(fieldView(field), 18)
        }
        form.append(action(R.string.calculate, primary = true, handler = ::calculate), 18)
        results = column().apply { visibility = View.GONE }
        form.append(results)
        form.append(action(R.string.clear, handler = ::clear), 12)
        scroll = pageScroll().apply { addView(form) }
        fitCalculatorScreen()
        focusTarget.requestFocus()
        refreshFields()

        if (retained != null) {
            calculation = retained.result
            calculatedAt = retained.calculatedAt
            when (val result = retained.result) {
                is CalculationResult.Success -> showResult(result)
                is CalculationResult.Invalid -> showErrors(result)
                null -> Unit
            }
            scroll.post { scroll.scrollTo(0, retained.scrollPosition) }
        }
    }

    // Android keeps this object only for configuration changes, outside the saved-state bundle.
    override fun onRetainNonConfigurationInstance(): Any =
        ScreenState(inputState(), calculation, calculatedAt, scroll.scrollY)

    private fun fitCalculatorScreen() {
        val frame = FrameLayout(this).apply { addView(scroll) }
        if (Build.VERSION.SDK_INT >= 30) {
            if (Build.VERSION.SDK_INT < 35) {
                @Suppress("DEPRECATION")
                window.setDecorFitsSystemWindows(false)
            }
            frame.setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime(),
                )
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                insets
            }
        }
        setContentView(frame)
        scroll.requestApplyInsets()
    }

    private fun fieldView(field: InputField): LinearLayout {
        val group = column()
        val input = object : EditText(this) {
            override fun onTextContextMenuItem(id: Int): Boolean =
                super.onTextContextMenuItem(if (id == android.R.id.paste) android.R.id.pasteAsPlainText else id)
        }.apply {
            id = View.generateViewId()
            isSaveEnabled = false
            setSingleLine()
            // Keep the normal text key listener so paste reaches the core's numeric validation.
            setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
            setOnEditorActionListener { _, action, event ->
                when {
                    event != null || action != EditorInfo.IME_ACTION_NEXT -> false
                    else -> advance(this)
                }
            }
            setOnKeyListener { _, key, event ->
                val forward = key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER ||
                    key == KeyEvent.KEYCODE_TAB
                if (!forward || !event.hasNoModifiers()) return@setOnKeyListener false
                // Key-up reaches the new field. Do not let TextView advance again.
                if (event.action == KeyEvent.ACTION_UP) return@setOnKeyListener true
                if (event.repeatCount > 0) return@setOnKeyListener true
                if (advance(this)) return@setOnKeyListener true
                if (key == KeyEvent.KEYCODE_TAB) return@setOnKeyListener false
                hideKeyboard()
                true
            }
            minHeight = dp(48)
            textSize = 18f
            setTextColor(INK)
            setText(values.getValue(field.key))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    values[field.key] = s.toString()
                    invalidateCalculation()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        val chooseUnit = if (field.units.size > 1) {
            picker(field.units.map { getString(it.text) }, field.units.indexOf(units.getValue(field.key))) { selected ->
                val unit = field.units[selected]
                if (units[field.key] != unit) {
                    units[field.key] = unit
                    preferences.save(content.id, field, unit)
                    invalidateCalculation()
                    refreshFields()
                }
            }
        } else null
        val fixedUnit = units.getValue(field.key).text
        val unitView = chooseUnit ?: fixedUnit.takeIf { it != 0 }?.let {
            body(getString(it), color = MUTED_INK).apply {
                gravity = Gravity.CENTER_VERTICAL
                setTextIsSelectable(false)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setPadding(dp(8), 0, dp(8), 0)
            }
        }
        val name = getString(content.fieldLabel(field))
        val label = body(name, size = 17f).apply {
            labelFor = input.id
            setTextIsSelectable(false)
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.text = this@CalculatorActivity.text.inputLabel((host as TextView).text.toString(), units.getValue(field.key))
                }
            }
        }
        val help = body(size = 14f, color = MUTED_INK).apply { setTextIsSelectable(false) }
        val error = body(size = 15f, color = ERROR_INK).apply {
            setTextIsSelectable(false)
            visibility = View.GONE
        }
        attachError(input, error)
        group.append(label)
        group.append(if (unitView == null) input else inputWithUnit(input, unitView))
        group.append(help, 4)
        group.append(error, 4)
        views[field.key] = FieldViews(group, input, chooseUnit, help, label)
        errors[field.key] = error
        return group
    }

    private fun inputWithUnit(input: EditText, unitView: View): LinearLayout =
        object : LinearLayout(this) {
            init {
                gravity = Gravity.CENTER_VERTICAL
                orientation = VERTICAL
                addView(input, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
                addView(unitView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }

            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val sideBySide = resources.configuration.fontScale < 1.3f &&
                    MeasureSpec.getSize(widthMeasureSpec) >= dp(300)
                val direction = if (sideBySide) HORIZONTAL else VERTICAL
                if (orientation != direction) {
                    orientation = direction
                    input.layoutParams = if (sideBySide) LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
                        else LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                    unitView.layoutParams = LayoutParams(
                        if (sideBySide) LayoutParams.WRAP_CONTENT else LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT,
                    )
                }
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            }
        }

    private fun basisField(): LinearLayout {
        val options = content.calculator.doseBases
        val error = body(size = 15f, color = ERROR_INK).apply {
            setTextIsSelectable(false)
            visibility = View.GONE
        }
        val selector = picker(listOf(getString(R.string.basis_prompt)) + options.map { getString(it.text) },
            options.indexOf(basis) + 1) { selected ->
            val choice = options.getOrNull(selected - 1)
            if (basis != choice) {
                basis = choice
                invalidateCalculation()
                refreshFields()
            }
        }.apply { id = View.generateViewId() }
        basisSelector = selector
        attachError(selector, error)
        errors[DOSE_BASIS] = error
        return column().apply {
            append(body(getString(R.string.field_dose_basis), 17f).apply {
                labelFor = selector.id
                setTextIsSelectable(false)
            })
            append(selector)
            append(body(getString(R.string.basis_help), 14f, MUTED_INK).apply { setTextIsSelectable(false) }, 4)
            append(error, 4)
        }
    }

    private fun picker(labels: List<String>, initial: Int, onChange: (Int) -> Unit) =
        Spinner(this, Spinner.MODE_DROPDOWN).apply {
            isSaveEnabled = false
            minimumHeight = dp(48)
            adapter = object : ArrayAdapter<String>(this@CalculatorActivity, android.R.layout.simple_spinner_item, labels) {
                init { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                    wrapOption(super.getView(position, convertView, parent))

                override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View =
                    wrapOption(super.getDropDownView(position, convertView, parent))

                private fun wrapOption(view: View): View = (view as TextView).apply {
                    useJapaneseGlyphs()
                    setSingleLine(false)
                    ellipsize = null
                    minHeight = dp(48)
                    gravity = (gravity and Gravity.VERTICAL_GRAVITY_MASK.inv()) or Gravity.CENTER_VERTICAL
                }
            }
            setSelection(initial)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = onChange(position)
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }

    private fun attachError(control: View, message: TextView) {
        control.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                if (message.visibility == View.VISIBLE) {
                    info.isContentInvalid = true
                    info.error = message.text
                }
            }
        }
    }

    private fun advance(input: EditText): Boolean {
        val next = input.nextFocusForwardId
        return next != View.NO_ID && findViewById<EditText>(next).requestFocus()
    }

    private fun refreshFields() {
        val state = inputState()
        for (field in content.calculator.fields) {
            val row = views.getValue(field.key)
            val unit = units.getValue(field.key)
            val label = getString(content.fieldLabel(field, unit))
            row.label.text = label
            row.group.visibility = if (field.visibleWhen(state)) View.VISIBLE else View.GONE
            row.unit?.contentDescription = getString(R.string.unit_picker, label, getString(unit.text))
            val help = content.fieldHelp(field, state)
            row.help.visibility = if (help.isEmpty()) View.GONE else View.VISIBLE
            row.help.text = help.joinToString("\n") { getString(it) }
        }
        val visible = views.values.filter { it.group.visibility == View.VISIBLE }
        visible.forEachIndexed { index, row ->
            val next = visible.getOrNull(index + 1)?.input
            row.input.nextFocusForwardId = next?.id ?: View.NO_ID
            val action = if (next == null) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT
            val options = action or EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            if (row.input.imeOptions != options) {
                row.input.imeOptions = options
                if (row.input.hasFocus()) getSystemService(InputMethodManager::class.java).restartInput(row.input)
            }
        }
    }

    private fun invalidateCalculation() {
        calculation = null
        calculatedAt = null
        results.visibility = View.GONE
        results.removeAllViews()
        errors.values.forEach { it.visibility = View.GONE }
    }

    private fun calculate() {
        invalidateCalculation()
        hideKeyboard()
        val result = content.calculator.calculate(inputState())
        calculation = result
        when (result) {
            is CalculationResult.Invalid -> {
                showErrors(result)
                val first = errors.values.first { it.visibility == View.VISIBLE }
                val group = first.parent as ViewGroup
                first.contentDescription = "${(group.getChildAt(0) as TextView).text}、${first.text}"
                group.post {
                    if (!first.isShown) return@post
                    group.requestRectangleOnScreen(Rect(0, 0, group.width, group.height), true)
                    focusForReading(first)
                }
            }
            is CalculationResult.Success -> {
                calculatedAt = System.currentTimeMillis()
                val summary = showResult(result)
                scroll.post {
                    if (summary.isAttachedToWindow) {
                        scroll.scrollTo(0, results.top)
                        focusForReading(summary)
                    }
                }
            }
        }
    }

    private fun focusForReading(view: View) {
        view.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS, null)
        view.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
    }

    private fun showErrors(result: CalculationResult.Invalid) {
        for ((key, error) in result.errors) {
            errors.getValue(key).apply {
                contentDescription = null
                visibility = View.VISIBLE
                this.text = this@CalculatorActivity.text.error(error)
            }
        }
    }

    private fun showResult(result: CalculationResult.Success): TextView {
        results.visibility = View.VISIBLE
        val values = result.outputs.map { text.output(it.quantity) }
        val primary = values.first()
        val summary = SpannableStringBuilder(primary).apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (values.size > 1) {
                append('\n')
                val secondaryStart = length
                append(values.drop(1).joinToString("\n"))
                setSpan(RelativeSizeSpan(0.75f), secondaryStart, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val summaryView = body(summary, size = 32f)
        results.append(column(16).apply {
            background = roundedSurface(0xFFF0F6F7.toInt())
            append(heading(R.string.result))
            append(summaryView, 6)
            if (Notice.ROUNDED_STOCK_VOLUME in result.notices) {
                append(body(getString(R.string.rounded_stock_volume)), 6)
            }
            append(body(getString(Notice.REFERENCE_VALUES.text), color = MUTED_INK), 8)
        }, 16)
        if (result.warnings.isNotEmpty()) {
            results.append(heading(R.string.warning, 17f), 10)
            result.warnings.forEach { results.append(body(text.warning(content, it)), 6) }
            results.append(body(getString(R.string.warning_scope), color = MUTED_INK), 6)
        }
        results.append(heading(R.string.steps), 20)
        text.steps(content, inputState(), result).forEach { results.append(body(it), 6) }
        if (content.ranges.isNotEmpty()) {
            results.append(heading(R.string.reference_ranges), 20)
            content.ranges.forEach { results.append(body(getString(it)), 6) }
        }
        val notices = result.notices.filterNot { it == Notice.REFERENCE_VALUES || it == Notice.ROUNDED_STOCK_VOLUME }
        if (notices.isNotEmpty()) results.append(heading(R.string.notice), 20)
        notices.forEach { results.append(body(getString(it.text)), 6) }
        results.append(action(R.string.share) { share(result) }, 12)
        return summaryView
    }

    private fun share(result: CalculationResult.Success) {
        val millis = calculatedAt ?: return
        val time = SimpleDateFormat(getString(R.string.date_pattern), Locale.JAPAN).format(Date(millis))
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text.share(content, inputState(), result, time))
        startActivity(Intent.createChooser(send, getString(R.string.share)))
    }

    private fun clear() {
        hideKeyboard()
        for (field in content.calculator.fields) {
            views.getValue(field.key).input.setText(field.initialText)
        }
        // A new calculation must explicitly choose its basis. Units remain selected.
        basisSelector?.setSelection(0)
        basis = null
        invalidateCalculation()
        refreshFields()
        scroll.smoothScrollTo(0, 0)
    }

    private fun hideKeyboard() {
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(scroll.windowToken, 0)
        focusTarget.requestFocus()
    }

    companion object {
        internal const val CALCULATOR_ID = "calculator_id"
        private const val DOSE_BASIS = "dose_basis"
    }
}
