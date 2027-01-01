package com.qingluan.ledger

import androidx.compose.ui.unit.*
import org.junit.Assert.assertEquals
import org.junit.Test

class MenuPositionTest {
    private val provider = MenuPosition(4)

    private fun position(x: Int, y: Int, width: Int = 174, height: Int = 240) =
        provider.calculatePosition(
            IntRect(x, y, x + 174, y + 56),
            IntSize(384, 760),
            LayoutDirection.Ltr,
            IntSize(width, height),
        )

    @Test
    fun equalFiltersOpenBelowTheirOwnField() {
        assertEquals(IntOffset(16, 460), position(16, 400))
        assertEquals(IntOffset(194, 460), position(194, 400))
    }

    @Test
    fun avoidClippingAtWindowEdges() {
        assertEquals(IntOffset(0, 460), position(16, 400, 268))
        assertEquals(IntOffset(120, 460), position(194, 400, 264))
        assertEquals(IntOffset(194, 396), position(194, 640))
    }
}
