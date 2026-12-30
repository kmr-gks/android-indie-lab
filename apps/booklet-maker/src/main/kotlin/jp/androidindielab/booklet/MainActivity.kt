package jp.androidindielab.booklet

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.window.OnBackInvokedDispatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.BaseAdapter
import android.widget.ListView
import android.widget.FrameLayout
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import jp.androidindielab.gameui.privacyPolicyButton
import java.util.Locale

private const val PRIVACY_POLICY_URL = "https://kmr-gks.github.io/android-indie-lab/booklet-maker/privacy/"
private const val OPEN_PDF = 1
private const val SAVE_PDF = 2
internal const val OPEN_IMAGES = 3
internal const val ADD_IMAGES = 4
private const val LOST_IMAGE_ORDER = "アプリが終了したため、追加前の画像と順番は失われました。"
internal const val INK = 0xFF192C29.toInt()
internal const val TEAL = 0xFF145E55.toInt()
private const val SURFACE = 0xFFF4F7F3.toInt()
private const val TINT = 0xFFE5EFE9.toInt()
private const val WARNING = 0xFF754018.toInt()

@Suppress("SetTextI18n")
class MainActivity : Activity() {
    private lateinit var session: BookletSession
    private lateinit var notice: TextView
    private lateinit var scroll: ScrollView
    private lateinit var root: LinearLayout
    private lateinit var body: LinearLayout
    private lateinit var order: LinearLayout
    private lateinit var container: FrameLayout
    private var pageList: ListView? = null
    private var orderHeader: LinearLayout? = null
    private var orderFooter: LinearLayout? = null
    private var compactOrder = false
    private var orderPosition = -1
    private var orderTop = 0
    private var pageFocus: PageFocus? = null

    private data class PageFocus(val row: Int, val action: Int, val keyboard: Boolean, val accessibility: Boolean)
    private var progress: TextView? = null
    private var paintedScreen: Screen? = null
    private var settingsOffset = 0
    private var settingsSource: Manuscript? = null
    private var detailed = false
    private var proofViews: ProofViews? = null
    private val settingViews = mutableMapOf<String, View>()
    private var settingFocus: SettingFocus? = null

    private data class SettingFocus(val key: String, val keyboard: Boolean, val accessibility: Boolean)

    private data class ProofViews(
        val book: Button, val sheets: Button, val label: TextView, val wholeBook: TextView,
        val image: ImageView, val loading: ProgressBar, val previous: Button, val next: Button,
        val retry: Button, val actions: List<Button>, val message: TextView, val cancel: Button,
    )

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        @Suppress("DEPRECATION")
        val retained = lastNonConfigurationInstance as? BookletSession
        if (state == null && retained == null && !isTaskRoot &&
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        ) {
            finish()
            return
        }
        session = retained ?: BookletSession(applicationContext)
        pickingImages = state?.getBoolean("pickingImages") ?: false
        choosingDestination = state?.getBoolean("destination") ?: false
        if (state?.getString("workingProcess")?.let { it != BookletSession.processId } == true &&
            !pickingImages && !choosingDestination
        ) session.reportLostWork()
        detailed = state?.getBoolean("details") ?: false
        settingsOffset = state?.getInt("settingsOffset") ?: 0
        settingsSource = session.manuscript
        compactOrder = state?.getBoolean("compactOrder") ?: false
        scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(SURFACE)
        }
        body = column().apply { setPadding(dp(20), dp(16), dp(20), dp(28)) }
        root = body
        scroll.addView(body)
        order = object : LinearLayout(this) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val header = orderHeader
                val footer = orderFooter
                if (header != null && footer != null) {
                    val width = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
                    val exactWidth = MeasureSpec.makeMeasureSpec(width.coerceAtLeast(0), MeasureSpec.EXACTLY)
                    val wrapHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                    header.measure(exactWidth, wrapHeight)
                    footer.measure(exactWidth, wrapHeight)
                    val available = MeasureSpec.getSize(heightMeasureSpec) - paddingTop - paddingBottom -
                        header.measuredHeight - footer.measuredHeight
                    val compact = available < dp(150)
                    if (compact != compactOrder) post {
                        if (orderHeader === header && order.isShown && compact != compactOrder) {
                            rememberOrderPosition()
                            // Keep the heading visible when entering the list at its top.
                            if (compact && orderPosition == 0 && orderTop == 0) orderPosition = -1
                            compactOrder = compact
                            paintOrder()
                        }
                    }
                }
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(12))
        }
        container = FrameLayout(this).apply {
            setBackgroundColor(SURFACE)
            addView(scroll, FrameLayout.LayoutParams(-1, -1))
            addView(order, FrameLayout.LayoutParams(-1, -1))
        }
        notice = TextView(this).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        container.addView(notice, FrameLayout.LayoutParams(1, 1))
        orderPosition = state?.getInt("orderPosition", -1) ?: -1
        orderTop = state?.getInt("orderTop") ?: 0
        // Before enforced edge-to-edge, DecorView already fits the content to the safe area.
        if (Build.VERSION.SDK_INT >= 35) ViewCompat.setOnApplyWindowInsetsListener(container) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
        setContentView(container)
        if (Build.VERSION.SDK_INT >= 27) {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT < 35) window.navigationBarColor = SURFACE
            androidx.core.view.WindowCompat.getInsetsController(window, container)
                .isAppearanceLightNavigationBars = true
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        }
        ViewCompat.requestApplyInsets(container)
        session.onChange = ::paint
        paint()
        if (retained != null && state != null) {
            repeat(state.getInt("dialogCount")) { index ->
                state.getBundle("dialog$index")?.let(::restoreDialog)
            }
        }
        val offset = state?.getInt("scroll") ?: 0
        if (session.screen != Screen.HOME) scroll.post { scroll.scrollTo(0, offset) }
    }

    override fun onResume() {
        super.onResume()
        if (!::session.isInitialized) return
        session.onShare = { openIntent(Intent.createChooser(it, "PDFを共有")) }
        session.deliverShare()
    }

    override fun onPause() {
        if (::session.isInitialized) session.onShare = null
        super.onPause()
    }

    override fun onRetainNonConfigurationInstance(): Any = session

    override fun onSaveInstanceState(outState: Bundle) {
        rememberOrderPosition()
        outState.putBoolean("compactOrder", compactOrder)
        outState.putInt("orderPosition", orderPosition)
        outState.putInt("orderTop", orderTop)
        outState.putBoolean("pickingImages", pickingImages)
        outState.putBoolean("destination", choosingDestination)
        if (session.manuscript != null || session.images.isNotEmpty() || session.canUndo || session.busy != null) {
            outState.putString("workingProcess", BookletSession.processId)
        }
        outState.putBoolean("details", detailed)
        outState.putInt("settingsOffset", settingsOffset)
        outState.putInt("scroll", scroll.scrollY)
        outState.putInt("dialogCount", dialogs.size)
        dialogs.values.forEachIndexed { index, save -> outState.putBundle("dialog$index", save()) }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (!::session.isInitialized) {
            super.onDestroy()
            return
        }
        if (Build.VERSION.SDK_INT >= 33) updateBackCallback(false)
        dialogs.keys.toList().asReversed().forEach { it.dismiss() }
        dialogs.clear()
        session.onChange = null
        session.onShare = null
        if (!isChangingConfigurations) session.close()
        super.onDestroy()
    }

    // Legacy back events and direct calls use the same priorities as the dispatcher.
    @SuppressLint("GestureBackNavigation")
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() = goBack()

    private var backCallback: android.window.OnBackInvokedCallback? = null

    @android.annotation.TargetApi(33)
    private fun updateBackCallback(intercept: Boolean) {
        if (intercept && backCallback == null) {
            val callback = android.window.OnBackInvokedCallback { goBack() }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            backCallback = callback
        } else if (!intercept) {
            backCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
            backCallback = null
        }
    }

    private fun goBack() {
        when {
            session.operation == Operation.SAVE && !session.canCancelSave -> Unit
            session.isRendering -> session.settings()
            session.busy != null -> session.cancel()
            session.screen == Screen.PROOF -> session.settings()
            session.screen == Screen.SETTINGS && session.images.isNotEmpty() -> session.order()
            session.screen == Screen.SETTINGS || session.screen == Screen.ORDER -> returnHome()
            else -> finish()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == OPEN_IMAGES || requestCode == ADD_IMAGES) {
            pickingImages = false
            val uris = if (resultCode == RESULT_OK && data != null) {
                data.clipData?.let { clips ->
                    (0 until clips.itemCount).mapNotNull { clips.getItemAt(it).uri }
                } ?: listOfNotNull(data.data)
            } else emptyList()
            session.receiveImages(uris.distinct(), adding = requestCode == ADD_IMAGES)
            return
        }
        if (requestCode == SAVE_PDF) {
            choosingDestination = false
            if (session.proof == null && (resultCode != RESULT_OK || data?.data == null)) {
                session.reportLostWork()
                paint()
            }
        }
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            OPEN_PDF -> session.open(uri)
            SAVE_PDF -> session.save(uri)
        }
    }

    private val dialogs = linkedMapOf<AlertDialog, () -> Bundle>()

    private fun AlertDialog.Builder.present(key: String, save: Bundle.() -> Unit = {}): AlertDialog {
        val dialog = show()
        dialogs[dialog] = { Bundle().apply { putString("key", key); save() } }
        dialog.setOnDismissListener {
            dialogs.remove(dialog)
            val focus = settingFocus
            if (focus?.key == key && !isDestroyed) {
                settingFocus = null
                scroll.post { restoreSettingFocus(focus) }
            }
        }
        return dialog
    }

    private fun restoreDialog(state: Bundle) {
        val key = state.getString("key") ?: return
        when (key) {
            "印刷と折り方" -> instructions()
            "ライセンス" -> licenses()
            "読み込めなかった画像" -> dialog(key) { session.imageIssues.forEach { text(it) } }
            "home" -> returnHome()
            "move" -> {
                val row = state.getInt("row")
                if (row in session.images.indices) {
                    moveDialog(PageFocus(row, 3, state.getBoolean("keyboard"), state.getBoolean("accessibility")),
                        session.images.size, state.getString("number").orEmpty())
                }
            }
            "message" -> showMessage(state.getString("body").orEmpty())
            else -> if (key.startsWith("license/")) license(key.removePrefix("license/"))
                else settingViews[key]?.performClick()
        }
        val content = dialogs.keys.lastOrNull()?.window?.decorView?.findViewWithTag<ScrollView>("dialogScroll")
        content?.post { content.scrollTo(0, state.getInt("offset")) }
    }

    @SuppressLint("AppBundleLocaleChanges") // Only selects Japanese glyphs for framework widgets.
    private fun dialogBuilder(): AlertDialog.Builder {
        val localized = android.view.ContextThemeWrapper(this, R.style.BookletTheme)
        localized.applyOverrideConfiguration(android.content.res.Configuration().apply {
            fontScale = 0f
            setLocale(Locale.JAPAN)
        })
        return AlertDialog.Builder(localized)
    }

    private fun openIntent(intent: Intent, request: Int? = null): Boolean {
        try {
            if (request == null) startActivity(intent) else {
                @Suppress("DEPRECATION")
                startActivityForResult(intent, request)
            }
            return true
        } catch (_: ActivityNotFoundException) {
            val message = if (request == OPEN_IMAGES || request == ADD_IMAGES)
                "画像を選べるアプリが見つかりません。"
            else "PDFを扱えるアプリが見つかりません。"
            showMessage(message)
            return false
        }
    }

    private fun showMessage(message: String) {
        dialogBuilder().setMessage(message).setPositiveButton("閉じる", null)
            .present("message") { putString("body", message) }
    }

    private fun returnHome() {
        if (session.images.isEmpty() && !session.canUndo) return session.home()
        dialogBuilder().setTitle("ホームに戻りますか？")
            .setMessage("取り込んだ画像と順番を破棄します。元の画像は残ります。")
            .setNegativeButton("キャンセル", null)
            .setPositiveButton("破棄して戻る") { _, _ -> session.home() }.present("home")
    }

    private fun pick() {
        openIntent(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/pdf"), OPEN_PDF)
    }

    private var choosingDestination = false
    private var pickingImages = false

    private fun pickImages() {
        if (pickingImages) return
        pickingImages = true
        if (session.screen == Screen.HOME) {
            orderPosition = -1
            orderTop = 0
        }
        // Android returns the request code even when the session has been recreated.
        val request = if (session.images.isEmpty()) OPEN_IMAGES else ADD_IMAGES
        if (openIntent(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/png", "image/jpeg"))
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), request)) {
            session.expectImages()
        } else pickingImages = false
    }

    private fun rememberOrderPosition() {
        pageList?.let {
            val first = it.getChildAt(0) ?: return
            orderPosition = it.firstVisiblePosition - it.headerViewsCount
            orderTop = first.top
        }
    }

    private var lastUp = -1000L
    private var lastX = 0f
    private var lastY = 0f
    private var replaced = false
    private var repeatPage: ImagePage? = null
    private var repeatAction = -1
    private var repeatedTouch = false
    private var previousOperation: Operation? = null

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            if (replaced && event.eventTime - lastUp in 0..350 &&
                kotlin.math.abs(lastX - event.x) < dp(24) && kotlin.math.abs(lastY - event.y) < dp(24)) return true
            repeatedTouch = event.eventTime - lastUp in 0..700 &&
                kotlin.math.abs(lastX - event.x) < dp(24) && kotlin.math.abs(lastY - event.y) < dp(24)
            if (!repeatedTouch) repeatPage = null
            replaced = false
        } else if (event.actionMasked == android.view.MotionEvent.ACTION_UP) {
            lastUp = event.eventTime
            lastX = event.x
            lastY = event.y
        }
        return super.dispatchTouchEvent(event)
    }

    private fun paint() {
        if (Build.VERSION.SDK_INT >= 33) updateBackCallback(session.screen != Screen.HOME || session.busy != null)
        if (session.screen != Screen.ORDER || session.busy != null) repeatPage = null
        val operation = session.operation.takeUnless { session.isRendering }
        if (paintedScreen != session.screen || previousOperation != operation) replaced = true
        previousOperation = operation
        val announcement = session.error ?: session.status ?: operation?.label
            ?: session.imageIssues.takeIf { session.screen == Screen.ORDER && it.isNotEmpty() }
                ?.let { "読み込めなかった画像が${it.size}件あります。" }
        if (notice.text.toString() != announcement.orEmpty()) notice.text = announcement.orEmpty()
        if (session.screen == Screen.ORDER) {
            scroll.visibility = View.GONE
            order.visibility = View.VISIBLE
            if (paintedScreen == Screen.ORDER && session.operation == Operation.IMPORT &&
                progress != null) {
                progress?.text = session.busy
                return
            }
            rememberOrderPosition()
            paintedScreen = Screen.ORDER
            paintOrder()
            return
        }
        if (paintedScreen == Screen.ORDER) {
            rememberOrderPosition()
            order.removeAllViews()
            orderHeader = null
            orderFooter = null
            pageList = null
        }
        order.visibility = View.GONE
        scroll.visibility = View.VISIBLE
        root = body
        if (session.screen == Screen.PROOF && paintedScreen == Screen.PROOF) {
            updateProof()
            return
        }
        val busy = session.busy
        val currentProgress = progress
        if (currentProgress != null && session.operation == Operation.IMPOSE && paintedScreen == session.screen) {
            currentProgress.text = busy
            return
        }
        val offset = when {
            session.screen == Screen.SETTINGS && settingsSource !== session.manuscript -> {
                settingsSource = session.manuscript
                0
            }
            paintedScreen == Screen.PROOF && session.screen == Screen.SETTINGS -> settingsOffset
            paintedScreen == session.screen -> scroll.scrollY
            else -> 0
        }
        paintedScreen = session.screen
        root.removeAllViews()
        settingViews.clear()
        proofViews = null
        progress = null
        when (session.screen) {
            Screen.HOME -> home(busy != null)
            Screen.ORDER -> Unit
            Screen.SETTINGS -> settings(busy != null)
            Screen.PROOF -> proof()
        }
        if (session.screen == Screen.PROOF) {
            scroll.post { scroll.scrollTo(0, offset) }
            return
        }
        if (busy != null) {
            root.addView(ProgressBar(this), LinearLayout.LayoutParams(dp(36), dp(36)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(16)
            })
            progress = text(busy)
            if (session.operation != Operation.SAVE || session.canCancelSave) button("中止", action = session::cancel)
        }
        session.error?.let { text(it, color = WARNING) }
        session.status?.let { text(it) }
        if (session.screen == Screen.HOME) {
            button("ライセンス", action = ::licenses)
            addButton(privacyPolicyButton(PRIVACY_POLICY_URL, TEAL).apply {
                textLocale = Locale.JAPAN
                textSize = 16f
            })
        }
        scroll.post {
            val lower = progress?.bottom?.plus(dp(60)) ?: 0
            scroll.scrollTo(0, maxOf(offset, lower - scroll.height))
            settingFocus?.let { focus ->
                restoreSettingFocus(focus)
                settingFocus = null
            }
        }
    }

    private fun restoreSettingFocus(focus: SettingFocus) {
        val view = settingViews[focus.key] ?: return
        if (focus.keyboard) view.requestFocus()
        if (focus.accessibility) view.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
    }

    private fun rememberFocus(key: String) {
        val view = settingViews[key] ?: return
        val node = view.createAccessibilityNodeInfo()
        settingFocus = SettingFocus(key, view.isFocused, node.isAccessibilityFocused)
        @Suppress("DEPRECATION")
        node.recycle()
    }

    private fun home(disabled: Boolean) {
        heading(getString(R.string.app_name))
        if (session.lostWork) text("作業中にアプリが終了しました。原稿を選び直してください。", color = WARNING)
        text("PDFを印刷して折るだけで、本の形に。自宅やコンビニで印刷できる用紙を作ります。")
        if (session.imageOrderLost) text(LOST_IMAGE_ORDER, color = WARNING)
        button("PDFを選ぶ", disabled, primary = true, action = ::pick)
        button("画像を選ぶ", disabled, action = ::pickImages)
        button("見本で試す", disabled) { session.open(null) }
        text("8ページの見本は、ページの順番や印刷設定を試し刷りで確かめるのにも使えます。")
        group {
            heading("中綴じ", 20)
            text("両面印刷した用紙を重ね、半分に折って中央をホチキスで留めます。")
        }
        group {
            heading("8ページ折り本", 20)
            text("用紙1枚を片面印刷し、中央に切り込みを入れて8ページの本に折ります。")
        }
    }

    private fun moveDialog(focus: PageFocus, count: Int, number: String = "") {
        val field = android.widget.EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            textLocale = Locale.JAPAN
            setText(number)
            setSelection(number.length)
            hint = "1〜${count}ページ"
        }
        val dialog = dialogBuilder().setTitle("何ページ目へ移動しますか？")
            .setView(column().apply {
                setPadding(dp(24), 0, dp(24), 0)
                addView(field)
            }).setNegativeButton("キャンセル", null).setPositiveButton("移動", null).present("move") {
                putInt("row", focus.row)
                putBoolean("keyboard", focus.keyboard)
                putBoolean("accessibility", focus.accessibility)
                putString("number", field.text.toString())
            }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val target = field.text.toString().toIntOrNull()
            if (target == null || target !in 1..count) {
                field.error = "1〜${count}の番号を入力してください。"
            } else {
                dialog.dismiss()
                pageFocus = focus.copy(row = target - 1)
                session.moveImage(focus.row, target - 1)
            }
        }
    }

    private fun paintOrder() {
        val pages = session.images
        val busy = session.busy
        val focus = pageFocus
        pageFocus = null
        order.removeAllViews()
        val header = column()
        root = header
        heading("ページの順番")
        text("${pages.size}ページ / 最大200ページ")
        if (session.canUndo && busy == null) button("元に戻す") {
            replaced = true
            session.undoRemoval()
        }
        if (session.imageOrderLost) text(LOST_IMAGE_ORDER, color = WARNING)
        session.error?.let { text(it, color = WARNING) }
        session.status?.let { text(it) }
        progress = busy?.takeUnless { compactOrder }?.let { text(it) }
        if (session.imageIssues.isNotEmpty()) {
            val issues = session.imageIssues
            button("読み込めなかった画像（${issues.size}件）") {
                dialog("読み込めなかった画像") { issues.forEach { text(it) } }
            }
            if (issues.size == 1) text(issues.first(), color = WARNING)
            button("警告を閉じる", busy != null, action = session::dismissIssues)
        }
        val list = ListView(this).apply {
            divider = null
            itemsCanFocus = true
        }
        val rows = object : BaseAdapter() {
            override fun getCount() = pages.size
            override fun getItem(position: Int) = pages[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun isEnabled(position: Int) = false

            override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
                val page = getItem(position)
                val oldRoot = root
                val row = column().apply {
                    setPadding(dp(8), dp(6), dp(8), dp(2))
                    setBackgroundColor(0xffffffff.toInt())
                }
                root = row
                val header = LinearLayout(this@MainActivity).apply { gravity = Gravity.CENTER_VERTICAL }
                row.addView(header)
                val thumbnail = ImageView(this@MainActivity).apply {
                    setImageBitmap(BitmapFactory.decodeFile(page.thumbnail.path))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    setBackgroundColor(TINT)
                }
                header.addView(thumbnail, LinearLayout.LayoutParams(dp(48), dp(56)))
                val label = column().apply { setPadding(dp(12), 0, 0, 0) }
                header.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
                root = label
                text("${position + 1}ページ", 16, bold = true)
                text(page.name, 14).apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                }
                root = row
                group(LinearLayout.HORIZONTAL) {
                    val actions = root
                    fun control(title: String, action: Int, disabled: Boolean) {
                        button(title, busy != null || disabled) {
                            val view = actions.getChildAt(action)
                            val info = view.createAccessibilityNodeInfo()
                            val touch = !view.isFocused && !info.isAccessibilityFocused && view.isInTouchMode
                            val from = if (touch && repeatedTouch && repeatAction == action) {
                                pages.indexOfFirst { it === repeatPage }.takeIf { it >= 0 } ?: position
                            } else position
                            val target = when (action) {
                                0 -> from - 1
                                1 -> from + 1
                                else -> position.coerceAtMost(pages.lastIndex - 1)
                            }
                            repeatPage = if (touch && action < 2) pages[from] else null
                            repeatAction = action
                            pageFocus = PageFocus(target, action, view.isFocused, info.isAccessibilityFocused)
                            @Suppress("DEPRECATION")
                            info.recycle()
                            if (action == 2) {
                                replaced = true
                                session.removeImage(position)
                            } else session.moveImage(from, target)
                        }.apply {
                            textSize = 14f
                            setPadding(dp(3), dp(8), dp(3), dp(8))
                            contentDescription = "${position + 1}ページ、$title"
                        }
                    }
                    control("前へ移動", 0, position == 0)
                    control("後ろへ移動", 1, position == pages.lastIndex)
                    control("削除", 2, false)
                }
                button("○ページ目へ移動", busy != null || pages.size < 2) {
                    val view = row.getChildAt(2)
                    val node = view.createAccessibilityNodeInfo()
                    val focus = PageFocus(position, 3, view.isFocused, node.isAccessibilityFocused)
                    @Suppress("DEPRECATION")
                    node.recycle()
                    moveDialog(focus, pages.size)
                }.apply {
                    contentDescription = "${position + 1}ページ、移動先を指定"
                    textSize = 14f
                }
                root = oldRoot
                return row
            }
        }
        val footer = column()
        root = footer
        if (busy != null) {
            if (compactOrder) progress = text(busy)
            button("中止", action = session::cancel)
        } else {
            group(LinearLayout.HORIZONTAL) {
                button("画像を追加", pages.size >= MAX_IMAGE_PAGES, action = ::pickImages)
                button("ホームに戻る", action = ::returnHome)
            }
            button("この順番で進む", pages.isEmpty(), primary = true, action = session::useImages)
        }
        orderHeader = header
        orderFooter = footer
        if (compactOrder) {
            // Keep positions selectable so ListView can restore offsets in keyboard mode.
            list.addHeaderView(header)
            list.addFooterView(footer)
        } else order.addView(header, LinearLayout.LayoutParams(-1, -2))
        list.adapter = rows
        pageList = list
        order.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        if (!compactOrder) order.addView(footer, LinearLayout.LayoutParams(-1, -2))

        if (list.count > 0) {
            val headerCount = list.headerViewsCount
            val previous = orderPosition + headerCount
            val position = previous.coerceIn(0, list.count - 1)
            val focusPosition = focus?.row?.takeIf { it in pages.indices }?.plus(headerCount)
            if (focusPosition != null && focusPosition < position) list.setSelectionFromTop(focusPosition, 0)
            else list.setSelectionFromTop(position, if (position == previous) orderTop else 0)
            if (focus != null && focusPosition != null) {
                list.post {
                    if (pageList !== list) return@post
                    if (!restorePageFocus(list, focus)) {
                        list.setSelectionFromTop(focusPosition, 0)
                        list.post { restorePageFocus(list, focus) }
                    }
                }
            }
        }
        root = body
    }

    @SuppressLint("AccessibilityFocus") // Restore the focus of the control just used to move this page.
    private fun restorePageFocus(list: ListView, focus: PageFocus): Boolean {
        if (pageList !== list) return false
        val row = list.getChildAt(focus.row + list.headerViewsCount - list.firstVisiblePosition) as? LinearLayout ?: return false
        val actions = row.getChildAt(1) as LinearLayout
        val view = if (focus.action == 3) row.getChildAt(2) else actions.getChildAt(focus.action).takeIf { it.isEnabled }
            ?: actions.getChildAt(1 - focus.action)?.takeIf { it.isEnabled }
            ?: actions.getChildAt(2)
        if (focus.keyboard) view.requestFocus()
        if (focus.accessibility) view.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
        if (row.height <= list.height) list.smoothScrollBy(if (row.bottom > list.height) row.bottom - list.height else minOf(0, row.top), 150)
        return true
    }

    private fun settings(disabled: Boolean) {
        val source = session.manuscript ?: return
        val options = session.options
        val layout = session.layout()
        heading("本の作り方を設定")
        text(source.name, 18, bold = true)
        text("原稿 ${source.sizes.size}ページ")
        if (session.images.isEmpty()) button("別の原稿を選ぶ", disabled, action = ::pick)
        else button("ページの順番に戻る", disabled, action = session::order)
        choice("作り方", Method.entries, options.method, Method::label, disabled) {
            session.change(options.copy(method = it))
        }
        choice("綴じ方向", Binding.entries, options.binding, {
            if (it == Binding.RIGHT) "右綴じ（縦書き・漫画）" else "左綴じ（横書き）"
        }, disabled && !session.sampleOutdated) { session.change(options.copy(binding = it)) }
        choice("用紙", Paper.entries, options.paper, { it.name + if (it.name.startsWith("B")) "（JIS）" else "" },
            disabled) { session.change(options.copy(paper = it)) }
        if (options.method == Method.SADDLE && (layout?.sheetCount ?: 0) > 1) {
            choice("書き出す範囲", Extent.entries, options.extent, Extent::label, disabled) {
                session.change(options.copy(extent = it))
            }
        }
        button(if (detailed) "詳細設定を閉じる" else "詳細設定", disabled) {
            rememberFocus("詳細設定")
            detailed = !detailed
            paint()
        }.also { settingViews["詳細設定"] = it }
        if (detailed) details(options, disabled)
        if (layout == null) {
            text("8ページ折り本は用紙1枚で作るため、原稿は8ページまでです。「中綴じ」を選んでください。",
                color = WARNING)
        } else group { summary(layout, source) }
        if (options.outerMm < 3) text("多くのプリンターは用紙の端の数mmを印刷できません。", color = WARNING)
        if (source.missingContents.isNotEmpty()) {
            text("${source.missingContents.joinToString("、")}ページ目の内容が見つかりません。白紙や一部が欠けた状態で出力される可能性があります。",
                color = WARNING)
        }
        if (source.annotations) text("リンク以外の注釈があります。注釈とフォームの入力値は出力に入りません。", color = WARNING)
        if (session.sampleOutdated && !disabled) {
            button("見本を作り直す") { session.open(null) }
        }
        button("仕上がりを確認", disabled || session.sampleOutdated || layout == null, primary = true) {
            settingsOffset = scroll.scrollY
            session.makeProof()
        }
        button("印刷と折り方", disabled, action = ::instructions)
        button("ホームに戻る", disabled, action = ::returnHome)
    }

    private fun details(options: Options, disabled: Boolean) = group {
        margin("外側（上・下・外の端）", options.outerMm, disabled) {
            session.change(session.options.copy(outerMm = it))
        }
        margin("のど（綴じる側）", options.gutterMm, disabled) {
            session.change(session.options.copy(gutterMm = it))
        }
        choice("原稿の収め方", Fit.entries, options.fit, {
            if (it == Fit.CONTAIN) "全体を収める" else "枠いっぱいに広げて端を切る"
        }, disabled) { session.change(options.copy(fit = it)) }
        check("最後のページを裏表紙にする", options.keepBack, disabled) {
            session.change(options.copy(keepBack = it))
        }
        if (options.method == Method.FOLD) {
            check("折り線と切り込み線を印刷する", options.guides, disabled) {
                session.change(options.copy(guides = it))
            }
        } else {
            choice("両面印刷のとじ方", Duplex.entries, options.duplex, {
                if (it == Duplex.SHORT) "短辺とじ（推奨）" else "長辺とじ"
            }, disabled) { session.change(options.copy(duplex = it)) }
        }
    }

    private fun summary(layout: Layout, source: Manuscript) {
        val options = layout.options
        val paper = options.paper
        val fold = options.method == Method.FOLD
        heading("仕上がり", 20)
        val w = paper.longMm / if (fold) 4.0 else 2.0
        val h = paper.shortMm / if (fold) 2.0 else 1.0
        val dimensions = String.format(Locale.JAPAN, "%.2f × %.2f mm", w, h)
        text("${if (fold) paper.fold else paper.saddle}相当（$dimensions）")
        val exportSheets = layout.exportFaces.count { !it.back }
        val total = if (exportSheets == layout.sheetCount) "" else "（全${layout.sheetCount}枚のうち）"
        text("必要な用紙 $exportSheets 枚$total")
        if (layout.sheetCount > 15) {
            text("枚数が多いと、ホチキスで綴じにくく、内側のページが外にはみ出します。", color = WARNING)
        }
        if (layout.blanks.isEmpty()) text("白紙の追加なし")
        else {
            val first = layout.blanks.first()
            val last = layout.blanks.last()
            val where = if (first == last) "${first}ページ目" else "$first〜${last}ページ目"
            text("白紙 ${layout.blanks.size} ページを追加（$where）")
        }
        val pixels = session.images.map(ImagePage::pixels)
        if (pixels.isNotEmpty()) {
            val dpi = imageDpi(layout, pixels)
            text("1ページ目の印刷解像度 約${dpi.first().toInt()} dpi")
            val low = dpi.mapIndexedNotNull { i, value -> (i + 1).takeIf { value < 200 } }
            if (low.isNotEmpty()) {
                text("印刷すると粗く見えることがあります（原稿の ${formatPageRanges(low)} ページ目）。", color = WARNING)
            }
            val first = pixels.first()
            if (pixels.any { it.width * first.height != first.width * it.height }) {
                text("縦横比が異なるため、余白や切れ方がページごとに変わります。")
            }
            return
        }
        val size = source.sizes.first()
        val scale = place(layout.byPage.getValue(1).second, size.width, size.height, options).scale
        text("1ページ目の印刷倍率 " + String.format(Locale.JAPAN, "%.1f%%", scale * 100) + "（100%で原寸）")
    }

    private fun proof() {
        val layout = session.proof?.layout ?: return
        heading("仕上がりを確認")
        lateinit var book: Button
        lateinit var sheets: Button
        group(LinearLayout.HORIZONTAL) {
            book = button("本の順") { if (!session.book && canTurnPage()) session.showPage(true, 0) }
            sheets = button("用紙の順") { if (session.book && canTurnPage()) session.showPage(false, 0) }
        }
        val label = text("", 18, bold = true, live = true)
        val wholeBook = text("本全体を表示しています。今回保存する面は「用紙の順」で確認できます。")
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(TINT)
        }
        val loading = ProgressBar(this)
        val frame = FrameLayout(this).apply {
            addView(image, FrameLayout.LayoutParams(-1, -1))
            addView(loading, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER))
        }
        val config = resources.configuration
        val height = minOf(config.screenHeightDp / 2, maxOf(270, config.smallestScreenWidthDp * 3 / 4))
        root.addView(frame, LinearLayout.LayoutParams(-1, dp(height)))
        lateinit var previous: Button
        lateinit var next: Button
        group(LinearLayout.HORIZONTAL) {
            previous = button("前へ") {
                if (canTurnPage() && session.index > 0) session.showPage(index = session.index - 1)
            }
            next = button("次へ") {
                val count = if (session.book) layout.spreads.size else layout.exportFaces.size
                if (canTurnPage() && session.index + 1 < count) session.showPage(index = session.index + 1)
            }
        }
        val retry = button("もう一度表示") { session.showPage() }
        heading("PDFを書き出す", 20)
        text(session.fileName())
        val bytes = checkNotNull(session.proof).export.length()
        text("PDFの容量　" + android.text.format.Formatter.formatFileSize(this, bytes))
        val actions = mutableListOf<Button>()
        group(LinearLayout.HORIZONTAL) {
            actions += button("保存", primary = true) {
                choosingDestination = openIntent(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/pdf").putExtra(Intent.EXTRA_TITLE, session.fileName()), SAVE_PDF)
            }
            actions += button("共有", action = session::share)
        }
        actions += button("印刷と折り方", action = ::instructions)
        actions += button("設定に戻る", action = session::settings)
        proofViews = ProofViews(book, sheets, label, wholeBook, image, loading, previous, next,
            retry, actions, text(""), button("中止", action = session::cancel))
        updateProof()
    }

    private fun canTurnPage() = session.busy == null || session.isRendering

    private fun updateProof() {
        val views = proofViews ?: return
        val layout = session.proof?.layout ?: return
        val index = session.index
        val book = session.book
        val count = if (book) layout.spreads.size else layout.exportFaces.size
        val description = if (book) {
            val pages = layout.spreads[index].sorted().joinToString("と") { "${it}ページ" }
            when (index) {
                0 -> "表紙　$pages"
                count - 1 -> "裏表紙　$pages"
                else -> pages
            }
        } else {
            val face = layout.exportFaces[index]
            "用紙 ${face.sheet}枚目・${if (face.back) "裏" else "表"}"
        }
        val caption = "$description　${index + 1} / $count"
        if (views.label.text != caption) views.label.text = caption
        views.wholeBook.visibility = if (book && layout.exportFaces.size != layout.faces.size) View.VISIBLE else View.GONE
        views.image.setImageBitmap(session.bitmap)
        views.image.contentDescription = description.takeIf { session.bitmap != null }
        views.loading.visibility = if (session.isRendering) View.VISIBLE else View.GONE
        views.retry.visibility = if (session.bitmap == null && session.busy == null) View.VISIBLE else View.GONE
        for ((tab, selected) in listOf(views.book to book, views.sheets to !book)) {
            tab.isSelected = selected
            tab.isEnabled = canTurnPage()
            tab.alpha = if (tab.isEnabled) 1f else 0.54f
            tab.setTextColor(if (selected) 0xFFFFFFFF.toInt() else TEAL)
            tab.backgroundTintList = ColorStateList.valueOf(if (selected) TEAL else TINT)
        }
        for ((button, available) in listOf(views.previous to (index > 0), views.next to (index + 1 < count))) {
            button.isEnabled = canTurnPage()
            button.alpha = if (available && canTurnPage()) 1f else 0.54f
            ViewCompat.setStateDescription(button, when {
                available -> null
                button === views.previous -> "この前のページはありません"
                else -> "この先のページはありません"
            })
        }
        val cancel = session.canCancelSave || session.operation == Operation.SHARE
        if (cancel != (views.cancel.visibility == View.VISIBLE)) {
            views.cancel.visibility = if (cancel) View.VISIBLE else View.GONE
            if (cancel) scroll.post { scroll.smoothScrollTo(0, views.cancel.bottom - scroll.height) }
        }
        views.actions.forEach {
            it.isEnabled = canTurnPage()
            it.alpha = if (it.isEnabled) 1f else 0.54f
        }
        val message = session.error ?: session.status ?: session.busy.takeUnless { session.isRendering }
        if (views.message.text.toString() != message.orEmpty()) {
            views.message.text = message.orEmpty()
            views.message.visibility = if (message == null) View.GONE else View.VISIBLE
            views.message.setTextColor(if (session.error != null) WARNING else INK)
            if (message != null) scroll.post { scroll.smoothScrollTo(0, views.message.bottom - scroll.height) }
        }
    }

    private fun instructions() {
        val options = session.options
        dialog("印刷と折り方") {
            if (options.method == Method.SADDLE) {
                val edge = if (options.duplex == Duplex.SHORT) "短辺とじ" else "長辺とじ"
                text("1. 用紙を横向きにして、両面・$edge・倍率100%（実際のサイズ）で印刷します。")
                text("2. 表紙の用紙を一番外にして、用紙番号順に重ねます。")
                text("3. 真ん中で折り、折り目をホチキスで留めます。")
                text("コンビニでは「小冊子」を選ぶとページが再配置されます。通常の両面印刷を選んでください。")
            } else {
                text("1. 用紙を横向きにして、片面・倍率100%（実際のサイズ）で印刷します。")
                text("2. 図の破線で折り目を付け、用紙を縦横に8等分します。")
                root.addView(FoldDiagram(this, impose(8, options)), LinearLayout.LayoutParams(-1, dp(180)))
                text("3. 用紙を広げて横向きに置き、真ん中の実線に沿って中央2列分だけ切ります。")
                text("4. 印刷面を外にして横長に半分に折ります。両端を押し寄せ、切り込みを開いて十字の形にします。")
                text("5. 十字の羽を、1ページが表、8ページが裏になるように順にたたみます。")
            }
            text("印刷設定の項目名は、お店や機種によって異なります。")
        }
    }

    private fun licenses() = dialog("ライセンス") {
        text("このアプリに含まれるライブラリとフォントの著作権表示・ライセンスです。")
        assets.list("licenses").orEmpty().sorted().forEach { entry ->
            val name = entry.substringAfter('_').substringBeforeLast('.')
            button(name) { license(entry) }
        }
    }

    private fun license(entry: String) {
        dialog(entry.substringAfter('_').substringBeforeLast('.'), "license/$entry") {
            text(assets.open("licenses/$entry").bufferedReader().use { it.readText() })
        }
    }

    private fun dialog(title: String, key: String = title, content: () -> Unit) {
        val old = root
        root = column().apply { setPadding(dp(20), dp(8), dp(20), dp(16)) }
        content()
        val scroller = ScrollView(this)
        scroller.tag = "dialogScroll"
        scroller.addView(root)
        root = old
        dialogBuilder().setTitle(title).setView(scroller).setPositiveButton("閉じる", null)
            .present(key) { putInt("offset", scroller.scrollY) }
    }

    private fun margin(label: String, value: Int, disabled: Boolean, update: (Int) -> Unit) {
        val display = text("$label　$value mm", bold = true)
        val slider = SeekBar(this).apply {
            max = 20
            progress = value
            minimumHeight = dp(48)
            isEnabled = !disabled
            contentDescription = "$label、0〜20 mm"
            ViewCompat.setStateDescription(this, "$value mm")
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                private var dragging = false
                override fun onStartTrackingTouch(bar: SeekBar) { dragging = true }
                override fun onStopTrackingTouch(bar: SeekBar) {
                    dragging = false
                    rememberFocus(label)
                    update(bar.progress)
                }
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    ViewCompat.setStateDescription(bar, "$progress mm")
                    display.text = "$label　$progress mm"
                    if (fromUser && !dragging) {
                        rememberFocus(label)
                        update(progress)
                    }
                }
            })
        }
        settingViews[label] = slider
        root.addView(slider, LinearLayout.LayoutParams(-1, dp(48)))
    }

    private fun check(label: String, checked: Boolean, disabled: Boolean, action: (Boolean) -> Unit) {
        val checkbox = CheckBox(this).apply {
            text = label
            minimumHeight = dp(48)
            textLocale = Locale.JAPAN
            setTextColor(INK)
            isChecked = checked
            isEnabled = !disabled
            setOnCheckedChangeListener { _, value ->
                rememberFocus(label)
                action(value)
            }
        }
        settingViews[label] = checkbox
        root.addView(checkbox, LinearLayout.LayoutParams(-1, -2))
    }

    private fun <T> choice(
        label: String, values: List<T>, selected: T, describe: (T) -> String,
        disabled: Boolean, action: (T) -> Unit,
    ) {
        button("$label　${describe(selected)}　▾", disabled) {
            rememberFocus(label)
            val accessibility = getSystemService(android.view.accessibility.AccessibilityManager::class.java)
            if (accessibility.isTouchExplorationEnabled) settingFocus = settingFocus?.copy(accessibility = true)
            val dialog = dialogBuilder().setTitle(label).setSingleChoiceItems(
                values.map(describe).toTypedArray(), values.indexOf(selected),
            ) { picker, index ->
                picker.dismiss()
                action(values[index])
            }.setNegativeButton("閉じる", null).present(label)
            dialog.listView.minimumHeight = dp(48)
        }.also { settingViews[label] = it }
    }

    private fun heading(value: String, size: Int = 28) {
        ViewCompat.setAccessibilityHeading(text(value, size, bold = true), true)
    }

    private fun text(value: String, size: Int = 16, bold: Boolean = false, color: Int = INK,
                     live: Boolean = false): TextView = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        textLocale = Locale.JAPAN
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        if (live) accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        setPadding(0, dp(5), 0, dp(5))
        root.addView(this, LinearLayout.LayoutParams(-1, -2))
    }

    private fun button(label: String, disabled: Boolean = false, primary: Boolean = false, action: () -> Unit): Button {
        val button = Button(this).apply {
            text = label
            isAllCaps = false
            textLocale = Locale.JAPAN
            textSize = 16f
            setTextColor(if (primary) 0xFFFFFFFF.toInt() else TEAL)
            backgroundTintList = ColorStateList.valueOf(if (primary) TEAL else TINT)
            minHeight = dp(48)
            minimumHeight = dp(48)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isEnabled = !disabled
            alpha = if (disabled) 0.54f else 1f
            setOnClickListener { action() }
        }
        addButton(button)
        return button
    }

    private fun addButton(button: Button) {
        val horizontal = root.orientation == LinearLayout.HORIZONTAL
        root.addView(button, LinearLayout.LayoutParams(if (horizontal) 0 else -1, -2, if (horizontal) 1f else 0f)
            .apply { setMargins(if (horizontal) dp(2) else 0, dp(3), if (horizontal) dp(2) else 0, dp(3)) })
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun group(orientation: Int = LinearLayout.VERTICAL, content: () -> Unit) {
        val outer = root
        val group = LinearLayout(this).apply {
            this.orientation = orientation
            if (orientation == LinearLayout.VERTICAL) {
                setBackgroundColor(0xFFFFFFFF.toInt())
                setPadding(dp(14), dp(10), dp(14), dp(10))
            }
        }
        outer.addView(group, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        root = group
        content()
        root = outer
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
}
