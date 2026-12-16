package com.koma.reader.ui.reader

import com.koma.reader.data.model.ReadingDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpreadLayoutEngineTest {

    @Test
    fun foldedRtlSplitsWideSpreadRightThenLeft() {
        val slots = SpreadLayoutEngine.buildSlots(
            pageCount = 3,
            widePages = setOf(1),
            direction = ReadingDirection.RTL,
            isUnfolded = false,
            dualPageWhenUnfolded = true,
            autoSplitWideSpreads = true,
            spreadOffset = false
        )

        assertEquals(4, slots.size)
        assertEquals(ReaderSlot.SinglePage(0), slots[0])
        assertEquals(ReaderSlot.SplitSpreadHalf(1, HorizontalHalf.RIGHT, isFirstHalfInReadingOrder = true), slots[1])
        assertEquals(ReaderSlot.SplitSpreadHalf(1, HorizontalHalf.LEFT, isFirstHalfInReadingOrder = false), slots[2])
        assertEquals(ReaderSlot.SinglePage(2), slots[3])
    }

    @Test
    fun foldedLtrSplitsWideSpreadLeftThenRight() {
        val slots = SpreadLayoutEngine.buildSlots(
            pageCount = 2,
            widePages = setOf(0),
            direction = ReadingDirection.LTR,
            isUnfolded = false,
            dualPageWhenUnfolded = true,
            autoSplitWideSpreads = true,
            spreadOffset = false
        )

        assertEquals(3, slots.size)
        assertEquals(ReaderSlot.SplitSpreadHalf(0, HorizontalHalf.LEFT, isFirstHalfInReadingOrder = true), slots[0])
        assertEquals(ReaderSlot.SplitSpreadHalf(0, HorizontalHalf.RIGHT, isFirstHalfInReadingOrder = false), slots[1])
        assertEquals(ReaderSlot.SinglePage(1), slots[2])
    }

    @Test
    fun unfoldedRtlPairsPagesWithCoverOffsetAndRendersWideSpreadSolo() {
        val slots = SpreadLayoutEngine.buildSlots(
            pageCount = 6,
            widePages = setOf(3),
            direction = ReadingDirection.RTL,
            isUnfolded = true,
            dualPageWhenUnfolded = true,
            autoSplitWideSpreads = true,
            spreadOffset = true
        )

        // Page 0 solo (cover), pages 1+2 paired (2 on left, 1 on right), page 3 wide solo, pages 4+5 paired
        assertEquals(4, slots.size)
        assertEquals(ReaderSlot.SinglePage(0), slots[0])
        assertEquals(ReaderSlot.DualPage(leftPageIndex = 2, rightPageIndex = 1, primaryPageIndex = 1), slots[1])
        assertEquals(ReaderSlot.WideSinglePage(3), slots[2])
        assertEquals(ReaderSlot.DualPage(leftPageIndex = 5, rightPageIndex = 4, primaryPageIndex = 4), slots[3])
    }

    @Test
    fun foldUnfoldContinuityPreservesExactPageIndex() {
        val unfoldedSlots = SpreadLayoutEngine.buildSlots(
            pageCount = 10,
            widePages = emptySet(),
            direction = ReadingDirection.RTL,
            isUnfolded = true,
            dualPageWhenUnfolded = true,
            autoSplitWideSpreads = true,
            spreadOffset = true
        )

        // Page 4 is inside DualPage(left=4, right=3) at slot index 2
        val slotForPage4 = SpreadLayoutEngine.findSlotIndexForPage(unfoldedSlots, 4)
        assertEquals(2, slotForPage4)
        assertTrue(4 in unfoldedSlots[slotForPage4].containedPages)
    }
}
