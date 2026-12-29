package org.mz.mzdkplayer.data.datasource

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class CancellableCallTest {
    @Test
    fun `取消扫描时同步中止阻塞请求并保留同一客户端的浏览请求`() = runBlocking {
        val client = OkHttpClient()
        val release = CountDownLatch(1)
        val browsing = CompletableDeferred<Call>()
        val scanning = CompletableDeferred<Call>()

        fun request(http: OkHttpClient, started: CompletableDeferred<Call>) {
            val local = http.newBuilder().addInterceptor { chain ->
                started.complete(chain.call())
                release.await(5, TimeUnit.SECONDS)
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("".toResponseBody())
                    .build()
            }.build()
            local.newCall(Request.Builder().url("https://test.invalid/").build()).execute().close()
        }

        launch(Dispatchers.IO) { request(client, browsing) }
        val scan = launch(Dispatchers.IO) { client.withCancellableCall { request(it, scanning) } }
        try {
            val (browseCall, scanCall) = withTimeout(5_000) { browsing.await() to scanning.await() }
            scan.cancel()
            assertTrue(scanCall.isCanceled())
            assertFalse(browseCall.isCanceled())
        } finally {
            release.countDown()
        }
    }
}
