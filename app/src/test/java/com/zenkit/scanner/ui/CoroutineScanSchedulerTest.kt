package com.zenkit.scanner.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoroutineScanSchedulerTest {

    @Test
    fun schedulesActionAfterDelayAndCancelsPendingTask() {
        val scope = CoroutineScope(Dispatchers.Default)
        try {
            val scheduler = CoroutineScanScheduler(scope)
            val ran = CountDownLatch(1)
            scheduler.schedule(0L) { ran.countDown() }
            assertTrue(ran.await(3, TimeUnit.SECONDS))

            val cancelled = CountDownLatch(1)
            val handle = scheduler.schedule(40L) { cancelled.countDown() }
            handle.cancel()
            assertFalse(cancelled.await(250, TimeUnit.MILLISECONDS))
        } finally {
            scope.cancel()
        }
    }
}
