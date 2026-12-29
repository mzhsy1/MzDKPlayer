package org.mz.mzdkplayer.data.scrape

import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/** 每次开启总开关都创建新的会话。排队中的旧任务即使在重新开启后才调度，也不能继续。 */
internal class ScrapeSession {
    private val lifetime = Job()

    fun stop() = lifetime.cancel()

    fun launchIn(
        scope: CoroutineScope,
        context: CoroutineContext = EmptyCoroutineContext,
        block: suspend CoroutineScope.() -> Unit,
    ): Job = scope.launch(context) { runIfActive(block) }

    /** 关闭时只取消刮削部分，保留调用方的缓存订阅。页面退出等外部取消仍按原路径传播。 */
    suspend fun <T> runIfActive(block: suspend CoroutineScope.() -> T): T? = try {
        coroutineScope {
            val task = coroutineContext.job
            val handle = lifetime.invokeOnCompletion { task.cancel() }
            try {
                ensureActive()
                block()
            } finally {
                handle.dispose()
            }
        }
    } catch (e: CancellationException) {
        currentCoroutineContext().ensureActive()
        if (lifetime.isActive) throw e
        null
    }
}
