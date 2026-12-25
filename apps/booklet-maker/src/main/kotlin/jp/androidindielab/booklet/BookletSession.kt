package jp.androidindielab.booklet

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.DocumentsContract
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

internal enum class Screen { HOME, SETTINGS, PROOF }

internal class BookletSession(private val context: Context) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val preferences = context.getSharedPreferences("print-settings", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver
    private val workRoot = File(context.cacheDir, "imposition")
    private val processDirectory = File(workRoot, processId)
    private val working = File(processDirectory, UUID.randomUUID().toString())
    private val shared = File(context.cacheDir, "shared-pdf")
    private val pdf = PdfFiles(working)
    private var current: Future<*>? = null
    private var generation = 0
    private var closed = false

    var onChange: (() -> Unit)? = null
    var onShare: ((Intent) -> Unit)? = null
    private var pendingShare: Intent? = null
    var screen = Screen.HOME
        private set
    var options = restore()
        private set
    var manuscript: Manuscript? = null
        private set
    var proof: Proof? = null
        private set
    var busy: String? = null
        private set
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
            workRoot.listFiles()?.filter { it != processDirectory }?.forEach { it.deleteRecursively() }
            val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            shared.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
        }
    }

    fun deliverShare() {
        val callback = onShare ?: return
        val share = pendingShare ?: return
        pendingShare = null
        callback(share)
    }

    private fun changed() = onChange?.invoke()

    fun open(uri: Uri?) {
        clearFiles()
        screen = Screen.HOME
        val binding = options.binding
        run("PDFを読み込んでいます…", discard = { it.file.delete() }, work = {
            if (!working.isDirectory && !working.mkdirs()) throw IOException()
            val file = File.createTempFile("original-", ".pdf", working)
            try {
                val name = if (uri == null) {
                    pdf.sample(file, binding)
                    "8ページの見本"
                } else {
                    val name = runCatching {
                        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                            if (it.moveToFirst()) it.getString(0) else null
                        }
                    }.getOrNull()
                    resolver.openInputStream(uri)?.use { input ->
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
        changed()
    }

    private inline fun <reified T : Enum<T>> choice(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == preferences.getString(key, null) } ?: default

    private fun restore() = Options(
        choice("method", Method.SADDLE), choice("binding", Binding.RIGHT), choice("paper", Paper.A4),
        choice("duplex", Duplex.SHORT), choice("extent", Extent.ALL), choice("fit", Fit.CONTAIN),
        preferences.getInt("outer", 0).coerceIn(0, 20), preferences.getInt("gutter", 0).coerceIn(0, 20),
        preferences.getBoolean("back", true), preferences.getBoolean("guides", false),
    )

    fun layout(): Layout? {
        val source = manuscript ?: return null
        if (options.method == Method.FOLD && source.sizes.size > 8) return null
        return impose(source.sizes.size, options)
    }

    fun makeProof() {
        val source = manuscript ?: return
        val layout = layout() ?: return
        deleteProof()
        run("印刷用PDFを作っています…", discard = Proof::delete, work = { update ->
            pdf.write(source, layout) { done, total -> update("用紙の面を配置中　$done / $total") }
        }) {
            proof = it
            screen = Screen.PROOF
            book = true
            index = 0
            showPage()
        }
    }

    val isRendering get() = busy == "ページを表示しています…"

    fun showPage(book: Boolean = this.book, index: Int = this.index) {
        val currentProof = proof ?: return
        this.book = book
        this.index = index
        bitmap = null
        run("ページを表示しています…", discard = Bitmap::recycle, work = {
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
            .replace(Regex("[/\\\\\\p{Cntrl}]"), "_").trim().take(60).ifBlank { "原稿" }
        val type = if (options.method == Method.FOLD) "折り本" else "中綴じ"
        val layout = proof?.layout
        val area = if (layout == null || layout.exportFaces.size == layout.faces.size) "" else {
            if (options.extent == Extent.COVER) "_表紙" else "_本文"
        }
        return "${base}_${type}_${options.paper.name}$area.pdf"
    }

    fun save(uri: Uri) {
        val file = proof?.export
        if (file == null) {
            run("保存先を片付けています…", work = { removeCreatedDocument(uri) }) { removed ->
                val remaining = if (removed) "" else " 作成された空のファイルは保存先から削除してください。"
                error = "保存できませんでした。原稿を選び直してください。$remaining"
            }
            return
        }
        run("保存しています…", ioError = "保存先に書き込めませんでした。別の保存先を選んでください。", work = {
            try {
                resolver.openOutputStream(uri, "w")?.use { target -> file.inputStream().use { copyPdf(it, target) } }
                    ?: throw IOException()
            } catch (failure: Throwable) {
                removeCreatedDocument(uri)
                throw failure
            }
        }) { status = "PDFを保存しました。" }
    }

    private fun removeCreatedDocument(uri: Uri): Boolean =
        runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)

    fun share() {
        val file = proof?.export ?: return
        val name = fileName()
        run("共有するPDFを準備しています…", work = {
            val folder = File(shared, UUID.randomUUID().toString())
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
        stop()
        error = null
        status = "中止しました。"
        changed()
    }

    private fun deleteProof() {
        proof?.let { old -> worker.execute { old.delete() } }
        proof = null
        bitmap = null
    }

    private fun clearFiles() {
        stop()
        deleteProof()
        manuscript?.let { old -> worker.execute { old.file.delete() } }
        manuscript = null
    }

    private fun stop() {
        generation++
        current?.cancel(true)
        current = null
        busy = null
    }

    fun close() {
        closed = true
        clearFiles()
        worker.execute { working.deleteRecursively() }
        worker.shutdown()
    }

    private fun <T> run(
        label: String,
        ioError: String = "PDFを処理できませんでした。ファイルが壊れていないか確認し、元のアプリでPDFを作り直してください。",
        discard: (T) -> Unit = {},
        work: ((String) -> Unit) -> T,
        complete: (T) -> Unit,
    ) {
        stop()
        val token = generation
        error = null
        status = null
        busy = label
        current = worker.submit {
            try {
                val result = work { message ->
                    main.post {
                        if (generation == token) {
                            busy = message
                            changed()
                        }
                    }
                }
                main.post {
                    if (!closed && generation == token) {
                        busy = null
                        current = null
                        complete(result)
                        changed()
                    } else discard(result)
                }
            } catch (_: CancellationException) {
                // A cancelled job has already been superseded on the main thread.
            } catch (failure: Exception) {
                fail(token, when (failure) {
                    is PdfProblem -> failure.message ?: ioError
                    else -> if (outOfSpace(failure)) {
                        "空き容量が足りません。端末に空き容量を作るか、別の保存先を選んでください。"
                    } else ioError
                })
            } catch (_: OutOfMemoryError) {
                fail(token, "メモリが足りません。ほかのアプリを閉じるか、原稿を分けて試してください。")
            }
        }
        changed()
    }

    private fun outOfSpace(failure: Exception): Boolean =
        generateSequence<Throwable>(failure) { it.cause.takeUnless { cause -> cause === it } }
            .any { it.message.orEmpty().lowercase(Locale.ROOT).let { text ->
                "enospc" in text || "no space" in text || "not enough space" in text
            } } || runCatching { StatFs(context.cacheDir.path).availableBytes < 1024 * 1024 }.getOrDefault(false)

    private fun fail(token: Int, message: String) {
        main.post {
            if (!closed && generation == token) {
                busy = null
                current = null
                error = message
                changed()
            }
        }
    }

    private companion object {
        val processId: String = UUID.randomUUID().toString()
    }
}
