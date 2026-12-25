package jp.androidindielab.booklet

import org.junit.Assert.*
import org.junit.Test

class ImpositionTest {
    @Test fun saddleTablesInPrintOrder() {
        val left = mapOf(
            4 to listOf(4, 1, 2, 3),
            5 to listOf(8, 1, 2, 7, 6, 3, 4, 5),
            8 to listOf(8, 1, 2, 7, 6, 3, 4, 5),
            12 to listOf(12, 1, 2, 11, 10, 3, 4, 9, 8, 5, 6, 7),
        )
        val right = mapOf(
            4 to listOf(1, 4, 3, 2),
            5 to listOf(1, 8, 7, 2, 3, 6, 5, 4),
            8 to listOf(1, 8, 7, 2, 3, 6, 5, 4),
            12 to listOf(1, 12, 11, 2, 3, 10, 9, 4, 5, 8, 7, 6),
        )
        val longLeft = mapOf(
            4 to listOf(4, 1, 3, 2),
            5 to listOf(8, 1, 7, 2, 6, 3, 5, 4),
            8 to listOf(8, 1, 7, 2, 6, 3, 5, 4),
            12 to listOf(12, 1, 11, 2, 10, 3, 9, 4, 8, 5, 7, 6),
        )
        val longRight = mapOf(
            4 to listOf(1, 4, 2, 3),
            5 to listOf(1, 8, 2, 7, 3, 6, 4, 5),
            8 to listOf(1, 8, 2, 7, 3, 6, 4, 5),
            12 to listOf(1, 12, 2, 11, 3, 10, 4, 9, 5, 8, 6, 7),
        )
        for ((binding, duplex, table) in listOf(
            Triple(Binding.LEFT, Duplex.SHORT, left), Triple(Binding.RIGHT, Duplex.SHORT, right),
            Triple(Binding.LEFT, Duplex.LONG, longLeft), Triple(Binding.RIGHT, Duplex.LONG, longRight),
        )) for ((size, pages) in table) {
            val layout = impose(size, Options(binding = binding, duplex = duplex))
            assertEquals(pages, layout.faces.flatMap { face -> face.slots.map(Slot::bookPage) })
            layout.faces.forEachIndexed { index, face ->
                assertEquals(index / 2 + 1, face.sheet)
                assertEquals(index % 2 == 1, face.back)
                assertEquals(0.0, face.slots[0].box.x, 1e-9)
                assertEquals(420.94488189, face.slots[1].box.x, 1e-8)
                assertTrue(face.slots.all { it.upsideDown == (face.back && duplex == Duplex.LONG) })
            }
        }
    }

    @Test fun stackAndTurnSheetsThenReadEveryLeaf() {
        for (count in listOf(4, 5, 8, 12, 200)) for (binding in Binding.entries) {
            for (duplex in Duplex.entries) {
                val layout = impose(count, Options(binding = binding, duplex = duplex))
                // Match the back artwork to the front-facing physical halves for the selected printer flip.
                val halves = layout.faces.chunked(2).map { (front, back) ->
                    val attached = if (duplex == Duplex.SHORT) back.slots.reversed() else back.slots
                    front.slots.zip(attached).map { (recto, verso) -> listOf(recto.bookPage, verso.bookPage) }
                }
                val first = if (binding == Binding.RIGHT) 0 else 1
                val folded = halves.flatMap { it[first] } +
                    halves.reversed().flatMap { it[1 - first].reversed() }
                assertEquals((1..layout.pageCount).toList(), folded)
                val backs = halves.flatten().flatMap { (a, b) -> listOf(a to b, b to a) }.toMap()
                assertEquals((2..layout.pageCount step 2).toList(), (1..layout.pageCount step 2).map(backs::getValue))
                assertEquals((1..layout.pageCount step 2).toList(), (2..layout.pageCount step 2).map(backs::getValue))
            }
        }
    }

    @Test fun foldTablesAndCut() {
        val left = impose(8, Options(method = Method.FOLD, binding = Binding.LEFT))
        val right = impose(8, Options(method = Method.FOLD))
        assertEquals(listOf(7, 6, 5, 4, 8, 1, 2, 3), left.faces.single().slots.map(Slot::bookPage))
        assertEquals(listOf(4, 5, 6, 7, 3, 2, 1, 8), right.faces.single().slots.map(Slot::bookPage))
        assertEquals(listOf(true, true, true, true, false, false, false, false),
            left.faces.single().slots.map(Slot::upsideDown))
        val cut = left.guides.single { it.cut }
        assertEquals(210.47244094, cut.x1, 1e-8)
        assertEquals(631.41732283, cut.x2, 1e-8)
        assertEquals(297.63779528, cut.y1, 1e-8)
        assertEquals(cut.y1, cut.y2, 0.0)
    }

    @Test fun paddingRangesAndSpreadOrder() {
        val options = Options()
        val five = impose(5, options)
        assertEquals(listOf(5, 6, 7), five.blanks)
        assertEquals(listOf(1, 2, 3, 4, null, null, null, 5),
            (1..8).map { five.byPage.getValue(it).second.sourcePage })
        assertEquals(listOf(6, 7, 8), impose(5, options.copy(keepBack = false)).blanks)
        assertEquals(listOf(2, 3, 4), impose(1, options).blanks)
        assertEquals(listOf(3, 4, 5, 6, 7), impose(3, options.copy(method = Method.FOLD)).blanks)
        assertEquals(listOf(listOf(1), listOf(3, 2), listOf(5, 4), listOf(7, 6), listOf(8)), five.spreads)
        assertEquals(listOf(listOf(1), listOf(2, 3), listOf(4)), impose(4, options.copy(binding = Binding.LEFT)).spreads)
        val cover = impose(12, options.copy(extent = Extent.COVER))
        assertEquals(listOf(1, 1), cover.exportFaces.map(Face::sheet))
        assertEquals(listOf(false, true), cover.exportFaces.map(Face::back))
        assertEquals(listOf(2, 2, 3, 3), impose(12, options.copy(extent = Extent.BODY)).exportFaces.map(Face::sheet))
        assertEquals(2, impose(4, options.copy(extent = Extent.BODY)).exportFaces.size)
    }

    @Test fun marginsAreRelativeToUprightPage() {
        for (method in Method.entries) {
            val right = impose(8, Options(method = method))
            val left = impose(8, Options(method = method, binding = Binding.LEFT))
            assertEquals(Edge.RIGHT, right.byPage.getValue(1).second.gutter)
            assertEquals(Edge.LEFT, right.byPage.getValue(2).second.gutter)
            assertEquals(Edge.LEFT, left.byPage.getValue(1).second.gutter)
            assertEquals(Edge.RIGHT, left.byPage.getValue(2).second.gutter)
        }
        val options = Options(method = Method.FOLD, outerMm = 2, gutterMm = 8)
        val reversed = impose(8, options).byPage.getValue(4).second
        assertTrue(reversed.upsideDown)
        assertEquals(22.67716535, place(reversed, 100.0, 100.0, options).clip.x, 1e-8)
    }

    @Test fun sizingAndCentering() {
        assertEquals(72.0, points(25.4), 1e-10)
        assertEquals(841.88976378, Paper.A4.width, 1e-8)
        assertEquals(595.27559055, Paper.A4.height, 1e-8)
        assertEquals(1031.81102362, Paper.B4.width, 1e-8)
        assertEquals(1190.55118110, Paper.A3.width, 1e-8)
        assertEquals(515.90551181, Paper.B5.height, 1e-8)
        val slot = Slot(Box(0.0, 0.0, 200.0, 300.0), 1, 1, false, Edge.LEFT)
        val contained = place(slot, 100.0, 100.0, Options())
        assertEquals(2.0, contained.scale, 0.0)
        assertEquals(Box(0.0, 50.0, 200.0, 200.0), contained.image)
        val filled = place(slot, 100.0, 100.0, Options(fit = Fit.FILL))
        assertEquals(3.0, filled.scale, 0.0)
        assertEquals(Box(-50.0, 0.0, 300.0, 300.0), filled.image)
        assertEquals(Box(0.0, 0.0, 200.0, 300.0), filled.clip)
    }
}
