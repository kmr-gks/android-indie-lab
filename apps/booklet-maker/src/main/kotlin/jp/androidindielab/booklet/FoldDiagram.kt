package jp.androidindielab.booklet

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.view.View

@SuppressLint("ViewConstructor") // The layout model is supplied when creating the view in code.
internal class FoldDiagram(context: Context, private val layout: Layout) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val path = android.graphics.Path()
    private val dash = DashPathEffect(floatArrayOf(8f * density, 5f * density), 0f)
    private val paper = layout.options.paper

    init {
        val rows = layout.faces.single().slots.chunked(4)
        contentDescription = "横長の用紙を4列2段。上段は逆さで " +
            rows[0].joinToString("、") { "${it.bookPage}ページ" } + "。下段は " +
            rows[1].joinToString("、") { "${it.bookPage}ページ" } + "。上下の境目の中央2列分を切ります。"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = minOf((width - 12 * density) / paper.width, (height - 12 * density) / paper.height).toFloat()
        if (scale <= 0) return
        val w = paper.width.toFloat() * scale
        val h = paper.height.toFloat() * scale
        canvas.save()
        canvas.translate((width - w) / 2, (height - h) / 2)
        paint.color = 0xFFE5EFE9.toInt()
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.color = TEAL
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * density
        canvas.drawRect(0f, 0f, w, h, paint)
        layout.guides.sortedBy { it.cut }.forEach { line ->
            paint.color = if (line.cut) 0xFF9D3D27.toInt() else TEAL
            paint.strokeWidth = (if (line.cut) 4f else 2f) * density
            paint.pathEffect = if (line.cut) null else dash
            path.rewind()
            path.moveTo(line.x1.toFloat() * scale, line.y1.toFloat() * scale)
            path.lineTo(line.x2.toFloat() * scale, line.y2.toFloat() * scale)
            canvas.drawPath(path, paint)
        }
        paint.pathEffect = null
        paint.style = Paint.Style.FILL
        paint.color = INK
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = minOf(26f * density, h / 5)
        layout.faces.single().slots.forEach { slot ->
            val box = slot.box
            val x = (box.x + box.w / 2).toFloat() * scale
            val y = (box.y + box.h / 2).toFloat() * scale
            canvas.save()
            if (slot.upsideDown) canvas.rotate(180f, x, y)
            canvas.drawText(slot.bookPage.toString(), x, y - (paint.ascent() + paint.descent()) / 2, paint)
            canvas.restore()
        }
        canvas.restore()
    }
}
