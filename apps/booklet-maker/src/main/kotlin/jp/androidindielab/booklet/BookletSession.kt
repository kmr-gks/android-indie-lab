package jp.androidindielab.booklet

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.OpenableColumns
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

internal fun exportName(base: String, suffix: String): String {
    val boundaries = android.icu.text.BreakIterator.getCharacterInstance(Locale.JAPAN)
    boundaries.setText(base)
    var end = 0
    var count = 0
    while (count < 60) {
        val next = boundaries.next()
        if (next == android.icu.text.BreakIterator.DONE || base.substring(0, next).toByteArray().size +
            suffix.toByteArray().size > 255) break
        // Old ICU versions may split newer joined emoji.
        if (next < base.length && (base[next - 1] == '\u200d' || base[next] == '\u200d' ||
            base.codePointAt(next) in 0x1f3fb..0x1f3ff)) continue
        end = next
        count++
    }
    return base.take(end).ifBlank { "原稿" } + suffix
}

internal enum class Operation(val label: String) {
    OPEN("PDFを読み込んでいます…"),
    IMPORT("画像を読み込んでいます…"),
    COMPOSE("画像から原稿PDFを作っています…"),
    IMPOSE("印刷用PDFを作っています…"),
    RENDER("ページを表示しています…"),
    SAVE("保存しています…"),
    SHARE("共有するPDFを準備しています…"),
}

internal enum class Screen { HOME, ORDER, SETTINGS, PROOF }

internal class BookletSession(private val context: Context) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val preferences = context.getSharedPreferences("print-settings", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver
    private val workRoot = File(context.noBackupFilesDir, "imposition")
    private val processDirectory = File(workRoot, processId)
    private val working = File(processDirectory, UUID.randomUUID().toString())
    private val shared = File(context.cacheDir, "shared-pdf")
    private val pdf = PdfFiles(working)
    private var providerSignal: CancellationSignal? = null
    private var pendingFolder: File? = null
    var canCancelSave = false
        private set
    private var current: Future<*>? = null
    private var generation = 0
    @Volatile private var closed = false
    private var resumePreview = false
    private var sampleBinding: Binding? = null
    private var receivedImages = false

    var onChange: (() -> Unit)? = null
    var onShare: ((Intent) -> Unit)? = null
    private var pendingShare: Intent? = null
    var screen = Screen.HOME
        private set
    var options = restore()
        private set
    var images: List<ImagePage> = emptyList()
        private set
    var imageIssues: List<String> = emptyList()
        private set
    var imageOrderLost = false
        private set
    var manuscript: Manuscript? = null
        private set
    var proof: Proof? = null
        private set
    var operation: Operation? = null
        private set
    private var progress: String? = null
    val busy get() = progress ?: operation?.label
    var error: String? = null
        private set
    var status: String? = null
        private set
    var bitmap: Bitmap? = null
        private set
    var book = true
        private set
    var index = 0
        private set

    init {
        PDFBoxResourceLoader.init(context)
        worker.execute {
            // A retained session survives rotation. A fresh process has no live manuscript.
            File(context.cacheDir, "imposition").deleteRecursively()
            workRoot.listFiles()?.filter { it != processDirectory }?.forEach { it.deleteRecursively() }
            val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            shared.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
        }
    }

    var lostWork = false
        private set

    fun reportLostWork() {
        lostWork = true
    }

    fun deliverShare() {
        val callback = onShare ?: return
        val share = pendingShare ?: return
        pendingShare = null
        callback(share)
    }

    private fun changed() = onChange?.invoke()

    fun open(uri: Uri?) {
        val binding = options.binding
        val folder = if (uri == null) working else File(working, UUID.randomUUID().toString())
        run(Operation.OPEN, provider = uri != null, staging = folder.takeIf { uri != null }, discard = { it.file.delete() }, work = {
            if (!folder.isDirectory && !folder.mkdirs()) throw IOException()
            val file = File.createTempFile("original-", ".pdf", folder)
            try {
                val name = if (uri == null) {
                    pdf.sample(file, binding)
                    "8ページの見本"
                } else {
                    val name = displayName(uri, this)
                    input(uri, this)?.use { input ->
                        file.outputStream().use { copyPdf(input, it) }
                    } ?: throw IOException()
                    name?.takeIf { it.isNotBlank() } ?: "原稿.pdf"
                }
                pdf.inspect(file, name)
            } catch (failure: Throwable) {
                file.delete()
                throw failure
            }
        }) {
            clearFiles()
            sampleBinding = binding.takeIf { uri == null }
            manuscript = it
            screen = Screen.SETTINGS
        }
    }

    private fun input(uri: Uri, signal: CancellationSignal): java.io.InputStream? {
        checkpoint()
        return resolver.openAssetFileDescriptor(uri, "r", signal)?.createInputStream()
    }

    private fun displayName(uri: Uri, signal: CancellationSignal): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null, signal)?.use {
            val column = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && it.moveToFirst()) it.getString(column)?.takeIf(String::isNotBlank) else null
        }
    }.getOrNull()

    fun expectImages() {
        receivedImages = false
    }

    fun receiveImages(uris: List<Uri>, adding: Boolean) {
        if (busy != null || receivedImages) return
        receivedImages = true
        val lostOrder = adding && images.isEmpty()
        if (lostOrder) imageOrderLost = true
        if (uris.isNotEmpty()) openImages(uris)
        else if (lostOrder) changed()
    }

    private fun openImages(uris: List<Uri>) {
        screen = Screen.ORDER
        val available = MAX_IMAGE_PAGES - images.size
        val previousIssues = imageIssues
        val folder = File(working, UUID.randomUUID().toString())
        val imageFiles = ImageFiles(folder)
        run(Operation.IMPORT, provider = true, staging = folder, discard = { it.first.forEach(ImagePage::delete) }, work = { update ->
            val added = mutableListOf<ImagePage>()
            val issues = mutableListOf<String>()
            try {
                val named = uris.mapIndexed { index, uri ->
                    checkpoint()
                    uri to (displayName(uri, this) ?: "画像 ${index + 1}")
                }.sortedWith(compareBy(naturalFileOrder) { it.second })
                for ((index, entry) in named.withIndex()) {
                    checkpoint()
                    if (added.size >= available) {
                        issues += "上限は200ページです。残りの${named.size - index}枚は追加できませんでした。"
                        break
                    }
                    val (uri, name) = entry
                    update("画像を読み込み中　${index + 1} / ${named.size}")
                    try {
                        val page = input(uri, this)?.use { imageFiles.import(name, it) }
                            ?: throw ImageProblem("ファイルを開けませんでした。")
                        added += page
                    } catch (failure: CancellationException) {
                        throw failure
                    } catch (failure: Exception) {
                        val reason = when {
                            failure is ImageProblem -> failure.message
                            outOfSpace(failure) -> "端末の空き容量が足りません。"
                            failure is SecurityException -> "ファイルを開く権限を取得できませんでした。"
                            else -> "データが壊れているか、読み込めません。書き出し直してください。"
                        }
                        issues += "$name：$reason"
                    }
                }
                added to issues
            } catch (failure: Throwable) {
                added.forEach(ImagePage::delete)
                throw failure
            }
        }) { (added, issues) ->
            if (added.isNotEmpty()) forgetRemoval()
            images = images + added
            imageIssues = issues.ifEmpty { previousIssues }
        }
    }

    fun moveImage(from: Int, to: Int) {
        images = images.movePage(from, to)
        changed()
    }

    private var removed: Pair<Int, ImagePage>? = null
    val canUndo get() = removed != null

    private fun forgetRemoval() {
        removed?.second?.let { page -> worker.execute { page.delete() } }
        removed = null
    }

    fun undoRemoval() {
        val (index, page) = removed ?: return
        removed = null
        images = images.toMutableList().apply { add(index, page) }
        changed()
    }

    fun removeImage(index: Int) {
        val page = images.getOrNull(index) ?: return
        images = images.removePage(index)
        forgetRemoval()
        removed = index to page
        changed()
    }

    fun order() {
        clearManuscript()
        screen = Screen.ORDER
        error = null
        status = null
        changed()
    }

    fun useImages() {
        if (images.isEmpty()) return
        forgetRemoval()
        val pages = images
        val base = pages.first().name.replace(Regex("(?i)\\.(png|jpe?g)$"), "").ifBlank { "画像原稿" }
        val name = if (pages.size > 1) "$base ほか" else base
        run(Operation.COMPOSE, ioError = "画像から原稿PDFを作れませんでした。",
            discard = { it.file.delete() }, work = {
                if (pages.any { !it.encoded.exists() || it.profile?.exists() == false }) {
                    throw PdfProblem("作業用の画像がありません。画像を選び直してください。")
                }
                val file = File.createTempFile("original-", ".pdf", working)
                try {
                    pdf.imageManuscript(file, pages, name)
                } catch (failure: Throwable) {
                    file.delete()
                    throw failure
                }
            }) {
            manuscript = it
            screen = Screen.SETTINGS
        }
    }

    fun change(options: Options) {
        stop()
        deleteProof()
        this.options = options
        preferences.edit()
            .putString("method", options.method.name).putString("binding", options.binding.name)
            .putString("paper", options.paper.name).putString("duplex", options.duplex.name)
            .putString("extent", options.extent.name).putString("fit", options.fit.name)
            .putInt("outer", options.outerMm).putInt("gutter", options.gutterMm)
            .putBoolean("back", options.keepBack).putBoolean("guides", options.guides).apply()
        error = null
        status = null
        if (sampleBinding != null && sampleBinding != options.binding) open(null) else changed()
    }

    private inline fun <reified T : Enum<T>> choice(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == preferences.getString(key, null) } ?: default

    private fun restore() = Options(
        choice("method", Method.SADDLE), choice("binding", Binding.RIGHT), choice("paper", Paper.A4),
        choice("duplex", Duplex.SHORT), choice("extent", Extent.ALL), choice("fit", Fit.CONTAIN),
        preferences.getInt("outer", 0).coerceIn(0, 20), preferences.getInt("gutter", 0).coerceIn(0, 20),
        preferences.getBoolean("back", true), preferences.getBoolean("guides", false),
    )

    val sampleOutdated get() = sampleBinding != null && sampleBinding != options.binding

    fun layout(): Layout? {
        val source = manuscript ?: return null
        if (options.method == Method.FOLD && source.sizes.size > 8) return null
        return impose(source.sizes.size, options)
    }

    fun makeProof() {
        if (sampleOutdated) return
        val source = manuscript ?: return
        val layout = layout() ?: return
        deleteProof()
        run(Operation.IMPOSE, discard = Proof::delete, work = { update ->
            if (!source.file.exists()) throw PdfProblem("作業用の原稿がありません。原稿を選び直してください。")
            pdf.write(source, layout) { done, total -> update("用紙の面を配置中　$done / $total") }
        }) {
            proof = it
            screen = Screen.PROOF
            book = true
            index = 0
            showPage()
        }
    }

    val isRendering get() = operation == Operation.RENDER

    fun showPage(book: Boolean = this.book, index: Int = this.index) = renderPage(book, index)

    private fun renderPage(book: Boolean, index: Int, preserveMessages: Boolean = false) {
        val currentProof = proof ?: return
        this.book = book
        this.index = index
        bitmap = null
        run(Operation.RENDER, preserveMessages = preserveMessages, discard = Bitmap::recycle,
            work = {
                checkProof(if (book) currentProof.full else currentProof.export)
                ProofRenderer.render(currentProof, book, index)
            }) { bitmap = it }
    }

    fun settings() {
        stop()
        deleteProof()
        screen = Screen.SETTINGS
        error = null
        status = null
        changed()
    }

    fun home() {
        clearFiles()
        screen = Screen.HOME
        error = null
        status = null
        changed()
    }

    fun fileName(): String {
        val original = manuscript?.name.orEmpty()
        val base = original.replace(Regex("(?i)\\.pdf$"), "")
            .replace(Regex("[/\\\\\\p{Cntrl}]"), "_").trim().ifBlank { "原稿" }
        val type = if (options.method == Method.FOLD) "折り本" else "中綴じ"
        val layout = proof?.layout
        val area = if (layout == null || layout.exportFaces.size == layout.faces.size) "" else {
            if (options.extent == Extent.COVER) "_表紙" else "_本文"
        }
        return exportName(base, "_${type}_${options.paper.name}$area.pdf")
    }

    fun save(uri: Uri) {
        val file = proof?.export
        if (file == null) {
            run(Operation.SAVE, work = { PdfDestination(resolver, this).recoverWithoutProof(uri) }) { error = it }
            return
        }
        run(Operation.SAVE, resumePreview = true, work = { PdfDestination(resolver, this).write(uri, file) }) { verified ->
            status = if (verified) "PDFを保存しました。"
                else "書き込みは完了しました。保存先のファイルを開いて確認してください。"
        }
    }

    private fun checkProof(file: File) {
        if (file.length() == 0L) throw PdfProblem("作業用のPDFがありません。設定に戻って作り直してください。")
    }

    fun share() {
        val file = proof?.export ?: return
        val name = fileName()
        val folder = File(shared, UUID.randomUUID().toString())
        run(Operation.SHARE, resumePreview = true, discard = { folder.deleteRecursively() }, work = {
            checkProof(file)
            if (!folder.mkdirs()) throw IOException()
            val copy = File(folder, name)
            try {
                file.inputStream().use { input -> copy.outputStream().use { copyPdf(input, it) } }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", copy)
                Intent(Intent.ACTION_SEND).setType("application/pdf")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .apply {
                        clipData = android.content.ClipData.newRawUri(name, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
            } catch (failure: Throwable) {
                folder.deleteRecursively()
                throw failure
            }
        }) {
            pendingShare = it
            deliverShare()
        }
    }

    fun cancel() {
        val redraw = resumePreview
        val saving = operation == Operation.SAVE
        stop()
        error = null
        status = if (saving) "保存を中止しました。保存先のファイルが不完全な可能性があります。" else "中止しました。"
        updateAfterWork(redraw)
    }

    private fun updateAfterWork(redraw: Boolean) {
        if (redraw && screen == Screen.PROOF && proof != null && bitmap == null) {
            renderPage(book, index, preserveMessages = true)
        } else changed()
    }

    private fun deleteProof() {
        proof?.let { old -> worker.execute { old.delete() } }
        proof = null
        bitmap = null
    }

    private fun clearFiles() {
        clearManuscript()
        forgetRemoval()
        val old = images
        images = emptyList()
        imageIssues = emptyList()
        imageOrderLost = false
        if (old.isNotEmpty()) worker.execute { old.forEach(ImagePage::delete) }
    }

    private fun clearManuscript() {
        stop()
        deleteProof()
        manuscript?.let { old -> worker.execute { old.file.delete() } }
        manuscript = null
        sampleBinding = null
    }

    private fun stop() {
        generation++
        current?.cancel(true)
        providerSignal?.let { signal -> cancellations.execute { signal.cancel() } }
        pendingFolder?.let { folder -> worker.execute { folder.deleteRecursively() } }
        providerSignal = null
        pendingFolder = null
        canCancelSave = false
        current = null
        operation = null
        progress = null
        resumePreview = false
    }

    fun close() {
        closed = true
        clearFiles()
        worker.execute { working.deleteRecursively() }
        worker.shutdown()
    }

    private fun <T> run(
        operation: Operation,
        ioError: String = "PDFを処理できませんでした。ファイルが壊れていないか確認し、元のアプリでPDFを作り直してください。",
        discard: (T) -> Unit = {},
        preserveMessages: Boolean = false,
        resumePreview: Boolean = false,
        provider: Boolean = operation == Operation.SAVE,
        staging: File? = null,
        work: CancellationSignal.((String) -> Unit) -> T,
        complete: (T) -> Unit,
    ) {
        stop()
        val token = generation
        if (!preserveMessages) {
            error = null
            status = null
        }
        this.resumePreview = resumePreview
        lostWork = false
        this.operation = operation
        val signal = CancellationSignal()
        providerSignal = signal.takeIf { provider }
        pendingFolder = staging
        if (operation == Operation.SAVE) main.postDelayed({
            if (!closed && generation == token && this.operation == Operation.SAVE) {
                canCancelSave = true
                changed()
            }
        }, 3000)
        val task = Runnable {
            try {
                val result = signal.work { message ->
                    main.post {
                        if (generation == token) {
                            progress = message
                            changed()
                        }
                    }
                }
                main.post {
                    if (!closed && generation == token) {
                        finishWork { complete(result) }
                    } else {
                        discard(result)
                        staging?.deleteRecursively()
                        if (closed) working.delete()
                    }
                }
            } catch (_: CancellationException) {
                main.post {
                    if (!closed && generation == token) finishWork { status = "中止しました。" }
                }
            } catch (failure: Exception) {
                fail(token, when (failure) {
                    is PdfProblem -> failure.message ?: ioError
                    is DestinationFailure -> {
                        val message = if (outOfSpace(failure)) {
                            "空き容量が足りません。端末に空き容量を作るか、別の保存先を選んでください。"
                        } else {
                            "保存先に書き込めませんでした。別の保存先を選んでください。"
                        }
                        when {
                            !failure.wasEmpty || failure.cause is SavedLengthMismatch -> "$message 保存先のファイルの内容が壊れた可能性があります。"
                            !failure.removed -> "$message 書きかけのファイルは保存先から削除してください。"
                            else -> message
                        }
                    }
                    else -> if (outOfSpace(failure)) {
                        "空き容量が足りません。端末に空き容量を作るか、別の保存先を選んでください。"
                    } else ioError
                })
            } catch (_: StackOverflowError) {
                fail(token, "PDFの構造が複雑すぎて読み込めません。元のアプリでPDFを作り直してください。")
            } catch (_: OutOfMemoryError) {
                fail(token, "メモリが足りません。ほかのアプリを閉じるか、原稿を分けて試してください。")
            } finally {
                staging?.delete() // Only if empty. Successful imports retain their files.
                if (closed) staging?.deleteRecursively()
                if (closed) working.delete()
            }
        }
        try {
            current = (if (provider) providers else worker).submit(task)
        } catch (_: RejectedExecutionException) {
            fail(token, "ファイルの提供元が応答していません。しばらくしてから試してください。")
        }
        changed()
    }

    private fun outOfSpace(failure: Exception): Boolean =
        generateSequence<Throwable>(failure) { it.cause.takeUnless { cause -> cause === it } }
            .any { it.message.orEmpty().lowercase(Locale.ROOT).let { text ->
                "enospc" in text || "no space" in text || "not enough space" in text
            } } || runCatching { StatFs(context.noBackupFilesDir.path).availableBytes < 1024 * 1024 }.getOrDefault(false)

    private fun fail(token: Int, message: String) {
        main.post {
            if (!closed && generation == token) {
                finishWork { if (error == null) error = message }
            }
        }
    }

    private inline fun finishWork(complete: () -> Unit) {
        val redraw = resumePreview
        providerSignal = null
        pendingFolder = null
        canCancelSave = false
        operation = null
        progress = null
        current = null
        resumePreview = false
        complete()
        updateAfterWork(redraw)
    }

    companion object {
        // A provider can ignore interruption indefinitely. Never queue new work behind it.
        private val providers = ThreadPoolExecutor(0, 4, 30, TimeUnit.SECONDS, SynchronousQueue())
        private val cancellations = ThreadPoolExecutor(0, 4, 30, TimeUnit.SECONDS, SynchronousQueue(),
            ThreadPoolExecutor.DiscardPolicy())
        val processId: String = UUID.randomUUID().toString()
    }
}
