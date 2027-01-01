package com.qingluan.ledger

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class EdgeBounceTest {
    @Test
    fun limitsPullAndReleasesBothEdges() = runBlocking {
        val edge = EdgeBounce(90f)
        val drag = NestedScrollSource.UserInput
        assertEquals(Offset.Zero, edge.onPostScroll(Offset.Zero, Offset(83f, 0f), drag))
        assertEquals(
            Offset.Zero,
            edge.onPostScroll(Offset.Zero, Offset(0f, 83f), NestedScrollSource.SideEffect),
        )
        for (sign in listOf(1f, -1f)) {
            edge.onPostScroll(Offset.Zero, Offset(0f, sign * 60f), drag)
            val first = edge.distance * sign
            assertTrue(first in 1f..59f)
            edge.onPostScroll(Offset.Zero, Offset(0f, sign * 60f), drag)
            assertTrue(edge.distance * sign < 2 * first)
            repeat(30) { edge.onPostScroll(Offset.Zero, Offset(0f, sign * 85f), drag) }
            assertTrue(edge.distance * sign <= 90f)
            edge.onPreScroll(Offset(0f, -sign * 40f), drag)
            assertTrue(edge.distance * sign in 0f..89f)
            val clock = BroadcastFrameClock()
            val release =
                launch(clock, start = CoroutineStart.UNDISPATCHED) {
                    edge.onPreFling(Velocity.Zero)
                }
            repeat(120) {
                clock.sendFrame(it * 16_666_667L)
                yield()
            }
            assertTrue(release.isCompleted)
            assertEquals(0f, edge.distance, 0f)
        }
    }
}
