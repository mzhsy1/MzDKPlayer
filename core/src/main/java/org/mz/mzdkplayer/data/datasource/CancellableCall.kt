package org.mz.mzdkplayer.data.datasource

import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import okhttp3.OkHttpClient
import java.io.IOException

/**
 * 将一次同步请求（包括 Sardine 内部创建的请求）及响应体读取绑定到当前协程。
 * 无子任务的 signal 在父任务取消时立刻完成，无需等待阻塞的 execute/read 返回。
 * 只取消本次调用，不影响同一客户端上正在浏览或播放的请求。
 */
internal suspend fun <T> OkHttpClient.withCancellableCall(block: suspend (OkHttpClient) -> T): T {
    val signal = Job(currentCoroutineContext().job)
    try {
        signal.ensureActive()
        val client = newBuilder().addInterceptor { chain ->
            val call = chain.call()
            signal.invokeOnCompletion { cause -> if (cause != null) call.cancel() }
            chain.proceed(chain.request())
        }.build()
        return block(client)
    } catch (e: IOException) {
        // OkHttp 在取消阻塞请求时会抛 IOException，向上游保留协程取消语义。
        signal.ensureActive()
        throw e
    } finally {
        signal.complete()
    }
}
