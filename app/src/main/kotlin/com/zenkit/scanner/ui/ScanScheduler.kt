package com.zenkit.scanner.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 可取消的延时任务句柄。 */
fun interface ScanCancellable {
    fun cancel()
}

/** 延时任务调度抽象：生产环境走协程，单测可手动推进，避免真实等待。 */
fun interface ScanScheduler {
    fun schedule(delayMs: Long, action: () -> Unit): ScanCancellable
}

class CoroutineScanScheduler(private val scope: CoroutineScope) : ScanScheduler {
    override fun schedule(delayMs: Long, action: () -> Unit): ScanCancellable {
        val job: Job = scope.launch {
            delay(delayMs)
            action()
        }
        return ScanCancellable { job.cancel() }
    }
}
