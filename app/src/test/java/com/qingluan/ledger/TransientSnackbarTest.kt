package com.qingluan.ledger

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransientSnackbarTest {
    @Test
    fun undoMessageDismissesAtThreeSecondsEvenWithAction() = runTest {
        val host = SnackbarHostState()
        var result: SnackbarResult? = null
        val job = launch { result = showTransientSnackbar(host, "已删除", "撤销", true) }
        runCurrent()
        assertEquals("撤销", host.currentSnackbarData?.visuals?.actionLabel)
        advanceTimeBy(2999)
        runCurrent()
        assertNotNull(host.currentSnackbarData)
        advanceTimeBy(1)
        runCurrent()
        assertNull(host.currentSnackbarData)
        assertEquals(SnackbarResult.Dismissed, result)
        job.join()
    }

    @Test
    fun undoActionStillWorksBeforeTheTimeout() = runTest {
        val host = SnackbarHostState()
        var result: SnackbarResult? = null
        val job = launch { result = showTransientSnackbar(host, "已删除", "撤销", true) }
        runCurrent()
        advanceTimeBy(1000)
        host.currentSnackbarData!!.performAction()
        runCurrent()
        job.join()
        assertEquals(SnackbarResult.ActionPerformed, result)
        assertNull(host.currentSnackbarData)
    }
}
