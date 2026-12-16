package com.koma.reader.ui.reader

import com.koma.reader.data.model.ReadingDirection

sealed interface ReaderSlot {
    val primaryPageIndex: Int
    val containedPages: List<Int>

    data class SinglePage(val pageIndex: Int) : ReaderSlot {
        override val primaryPageIndex: Int get() = pageIndex
        override val containedPages: List<Int> get() = listOf(pageIndex)
    }

    data class SplitSpreadHalf(
        val pageIndex: Int,
        val half: HorizontalHalf,
        val isFirstHalfInReadingOrder: Boolean
    ) : ReaderSlot {
        override val primaryPageIndex: Int get() = pageIndex
        override val containedPages: List<Int> get() = listOf(pageIndex)
    }

    data class WideSinglePage(val pageIndex: Int) : ReaderSlot {
        override val primaryPageIndex: Int get() = pageIndex
        override val containedPages: List<Int> get() = listOf(pageIndex)
    }

    /**
     * [leftPageIndex] is rendered on the visual left half of the screen;
     * [rightPageIndex] is rendered on the visual right half of the screen.
     */
    data class DualPage(
        val leftPageIndex: Int,
        val rightPageIndex: Int,
        override val primaryPageIndex: Int
    ) : ReaderSlot {
        override val containedPages: List<Int> get() = listOf(leftPageIndex, rightPageIndex)
    }
}

object SpreadLayoutEngine {
    const val WIDE_SPREAD_ASPECT_THRESHOLD = 1.15f

    fun isWideSpread(width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        return width.toFloat() / height.toFloat() >= WIDE_SPREAD_ASPECT_THRESHOLD
    }

    fun buildSlots(
        pageCount: Int,
        widePages: Set<Int>,
        direction: ReadingDirection,
        isUnfolded: Boolean,
        dualPageWhenUnfolded: Boolean,
        autoSplitWideSpreads: Boolean,
        spreadOffset: Boolean
    ): List<ReaderSlot> {
        if (pageCount <= 0) return emptyList()

        if (direction == ReadingDirection.WEBTOON) {
            return (0 until pageCount).map { ReaderSlot.SinglePage(it) }
        }

        val useDualPage = isUnfolded && dualPageWhenUnfolded
        if (!useDualPage) {
            return buildList {
                for (page in 0 until pageCount) {
                    if (autoSplitWideSpreads && page in widePages) {
                        if (direction == ReadingDirection.RTL) {
                            add(ReaderSlot.SplitSpreadHalf(page, HorizontalHalf.RIGHT, isFirstHalfInReadingOrder = true))
                            add(ReaderSlot.SplitSpreadHalf(page, HorizontalHalf.LEFT, isFirstHalfInReadingOrder = false))
                        } else {
                            add(ReaderSlot.SplitSpreadHalf(page, HorizontalHalf.LEFT, isFirstHalfInReadingOrder = true))
                            add(ReaderSlot.SplitSpreadHalf(page, HorizontalHalf.RIGHT, isFirstHalfInReadingOrder = false))
                        }
                    } else {
                        add(ReaderSlot.SinglePage(page))
                    }
                }
            }
        }

        // Dual-page pairing for unfolded Galaxy Z Fold / landscape screens
        return buildList {
            var i = 0
            if (spreadOffset && i < pageCount) {
                if (i in widePages) {
                    add(ReaderSlot.WideSinglePage(i))
                } else {
                    add(ReaderSlot.SinglePage(i))
                }
                i++
            }

            while (i < pageCount) {
                if (i in widePages) {
                    add(ReaderSlot.WideSinglePage(i))
                    i++
                    continue
                }

                val next = i + 1
                if (next >= pageCount || next in widePages) {
                    add(ReaderSlot.SinglePage(i))
                    i++
                } else {
                    if (direction == ReadingDirection.RTL) {
                        // In RTL manga, earlier page (i) goes on the right, next page (i+1) on the left
                        add(ReaderSlot.DualPage(leftPageIndex = next, rightPageIndex = i, primaryPageIndex = i))
                    } else {
                        // In LTR comics, earlier page (i) goes on the left, next page (i+1) on the right
                        add(ReaderSlot.DualPage(leftPageIndex = i, rightPageIndex = next, primaryPageIndex = i))
                    }
                    i += 2
                }
            }
        }
    }

    /**
     * Maps a canonical 0-based page index into the matching slot index after a fold/unfold
     * or spread-offset change so the user never loses their place.
     */
    fun findSlotIndexForPage(slots: List<ReaderSlot>, pageIndex: Int): Int {
        if (slots.isEmpty()) return 0
        val exact = slots.indexOfFirst { pageIndex in it.containedPages }
        if (exact >= 0) return exact
        return (slots.size - 1).coerceAtLeast(0)
    }
}
