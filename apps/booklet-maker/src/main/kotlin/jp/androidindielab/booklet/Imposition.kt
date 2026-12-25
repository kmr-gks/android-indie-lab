package jp.androidindielab.booklet

import kotlin.math.max
import kotlin.math.min

internal enum class Method(val label: String) { SADDLE("中綴じ"), FOLD("8ページ折り本") }
internal enum class Binding(val label: String) { RIGHT("右綴じ"), LEFT("左綴じ") }
internal enum class Duplex { SHORT, LONG }
internal enum class Extent(val label: String) {
    ALL("すべて"), COVER("表紙の用紙だけ"), BODY("本文の用紙だけ")
}
internal enum class Fit { CONTAIN, FILL }
internal enum class Edge { LEFT, RIGHT }

internal enum class Paper(val shortMm: Int, val longMm: Int, val saddle: String, val fold: String) {
    A4(210, 297, "A5", "A7"), B4(257, 364, "B5", "B7"),
    A3(297, 420, "A4", "A6"), B5(182, 257, "B6", "B8");

    val width get() = points(longMm.toDouble())
    val height get() = points(shortMm.toDouble())
}

internal fun points(mm: Double) = mm * 72.0 / 25.4

internal data class Options(
    val method: Method = Method.SADDLE,
    val binding: Binding = Binding.RIGHT,
    val paper: Paper = Paper.A4,
    val duplex: Duplex = Duplex.SHORT,
    val extent: Extent = Extent.ALL,
    val fit: Fit = Fit.CONTAIN,
    val outerMm: Int = 0,
    val gutterMm: Int = 0,
    val keepBack: Boolean = true,
    val guides: Boolean = false,
)

internal data class Box(val x: Double, val y: Double, val w: Double, val h: Double) {
    fun turned(width: Double, height: Double) = Box(width - x - w, height - y - h, w, h)
}

internal data class Slot(
    val box: Box,
    val bookPage: Int,
    val sourcePage: Int?,
    val upsideDown: Boolean,
    val gutter: Edge,
) {
    fun turned(width: Double, height: Double) =
        copy(box = box.turned(width, height), upsideDown = !upsideDown)
}

internal data class Face(val sheet: Int, val back: Boolean, val slots: List<Slot>)

internal data class Guide(val x1: Double, val y1: Double, val x2: Double, val y2: Double, val cut: Boolean = false)

internal data class Layout(val options: Options, val faces: List<Face>, val pageCount: Int) {
    val sheetCount = faces.last().sheet
    val exportFaces = when {
        sheetCount == 1 || options.extent == Extent.ALL -> faces
        options.extent == Extent.COVER -> faces.filter { it.sheet == 1 }
        else -> faces.filter { it.sheet > 1 }
    }
    val byPage = faces.flatMapIndexed { index, face -> face.slots.map { it.bookPage to (index to it) } }.toMap()
    val blanks = byPage.values.map { it.second }.filter { it.sourcePage == null }.map { it.bookPage }.sorted()
    val spreads = buildList {
        add(listOf(1))
        for (page in 2 until pageCount step 2) {
            add(if (options.binding == Binding.RIGHT) listOf(page + 1, page) else listOf(page, page + 1))
        }
        add(listOf(pageCount))
    }
    val guides: List<Guide> get() {
        if (options.method != Method.FOLD) return emptyList()
        val w = options.paper.width
        val h = options.paper.height
        return (1..3).map { Guide(w * it / 4, 0.0, w * it / 4, h) } + listOf(
            Guide(0.0, h / 2, w / 4, h / 2),
            Guide(w / 4, h / 2, w * 3 / 4, h / 2, cut = true),
            Guide(w * 3 / 4, h / 2, w, h / 2),
        )
    }
}

internal fun impose(sourceCount: Int, options: Options): Layout {
    require(sourceCount in 1..200)
    require(options.method != Method.FOLD || sourceCount <= 8)
    val fold = options.method == Method.FOLD
    val count = if (fold) 8 else (sourceCount + 3) / 4 * 4
    val width = options.paper.width
    val height = options.paper.height
    fun slot(page: Int, col: Int, row: Int = 0): Slot {
        val w = width / if (fold) 4 else 2
        val h = height / if (fold) 2 else 1
        val useBack = options.keepBack && sourceCount in 2 until count
        val source = when {
            useBack && page == count -> sourceCount
            useBack && page >= sourceCount -> null
            page <= sourceCount -> page
            else -> null
        }
        val leftGutter = (page % 2 == 1) == (options.binding == Binding.LEFT)
        return Slot(Box(w * col, h * row, w, h), page, source, fold && row == 0,
            if (leftGutter) Edge.LEFT else Edge.RIGHT)
    }

    val faces = if (fold) {
        val left = listOf(listOf(7, 6, 5, 4), listOf(8, 1, 2, 3))
        listOf(Face(1, false, left.flatMapIndexed { row, pages ->
            val ordered = if (options.binding == Binding.LEFT) pages else pages.reversed()
            ordered.mapIndexed { col, page -> slot(page, col, row) }
        }))
    } else {
        (0 until count / 4).flatMap { i ->
            fun side(back: Boolean, left: Int, right: Int): Face {
                val pages = if (options.binding == Binding.LEFT) listOf(left, right) else listOf(right, left)
                val slots = pages.mapIndexed { col, page -> slot(page, col) }
                val physicalSlots = if (back && options.duplex == Duplex.LONG) {
                    slots.asReversed().map { it.turned(width, height) }
                } else slots
                return Face(i + 1, back, physicalSlots)
            }
            listOf(side(false, count - 2 * i, 1 + 2 * i), side(true, 2 + 2 * i, count - 1 - 2 * i))
        }
    }
    return Layout(options, faces, count)
}

internal data class Placement(val clip: Box, val image: Box, val scale: Double)

internal fun place(slot: Slot, sourceWidth: Double, sourceHeight: Double, options: Options): Placement {
    val outer = points(options.outerMm.toDouble())
    val gutter = points(options.gutterMm.toDouble())
    val left = if (slot.gutter == Edge.LEFT) gutter else outer
    val clip = Box(left, outer, slot.box.w - outer - gutter, slot.box.h - 2 * outer)
    val wScale = clip.w / sourceWidth
    val hScale = clip.h / sourceHeight
    val scale = if (options.fit == Fit.CONTAIN) min(wScale, hScale) else max(wScale, hScale)
    val w = sourceWidth * scale
    val h = sourceHeight * scale
    return Placement(clip, Box(clip.x + (clip.w - w) / 2, clip.y + (clip.h - h) / 2, w, h), scale)
}
