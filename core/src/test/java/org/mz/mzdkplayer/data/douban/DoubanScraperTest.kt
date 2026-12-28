package org.mz.mzdkplayer.data.douban

import com.google.gson.Gson
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mz.mzdkplayer.tool.logic.DoubanLogic
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** 拦截实际的 OkHttp 请求并返回本地响应，覆盖 Retrofit 解析和协程取消，无需联网。 */
class DoubanScraperTest {
    private val requests = mutableListOf<Request>()

    private fun scraper(respond: Interceptor.Chain.() -> Response): DoubanScraper {
        val client = DoubanScraper.defaultClient().newBuilder().addInterceptor { chain ->
            requests += chain.request()
            chain.respond()
        }.build()
        return DoubanScraper(client, Gson()) { _, _ -> }
    }

    private fun Interceptor.Chain.reply(body: ResponseBody, status: Int = 200): Response =
        Response.Builder()
            .request(request())
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("test")
            .body(body)
            .build()

    private val detail = """{"id":"42","title":"三体","is_tv":true}"""

    @Test
    fun `自动匹配跳过无效候选，详情 404 换类型，按实际类型取剧照`() = runBlocking {
        val scraper = scraper {
            when (requests.size) {
                1 -> reply("""[null,{"id":"bad","title":"三体"},{"id":"42","title":"三体"}]""".toResponseBody())
                2 -> reply("{}".toResponseBody(), 404)
                3 -> reply(detail.toResponseBody())
                else -> reply("""{"photos":[{"image":{"large":{"url":"wide.jpg"}}}]}""".toResponseBody())
            }
        }

        val subject = scraper.scrape("三体", 2023, preferTv = false)
        assertEquals("wide.jpg", subject?.backdropUrl)
        assertEquals(
            listOf(
                DoubanLogic.searchUrl("三体"),
                DoubanLogic.detailUrl("42", false),
                DoubanLogic.detailUrl("42", true),
                DoubanLogic.photosUrl("42", true),
            ),
            requests.map { it.url.toString() },
        )
        assertEquals(DoubanLogic.SEARCH_REFERER, requests.first().header("Referer"))
        assertTrue(requests.drop(1).all { it.header("Referer") == DoubanLogic.DETAIL_REFERER })
    }

    @Test
    fun `详情请求被限流不换类型重试`() = runBlocking {
        val scraper = scraper { reply("{}".toResponseBody(), 429) }
        assertNull(scraper.fetchById("42", preferTv = true))
        assertEquals(1, requests.size)
    }

    @Test
    fun `手动匹配读剧照响应体超时依然保留详情`() = runBlocking {
        val timeout = object : ForwardingSource(Buffer()) {
            override fun read(sink: Buffer, byteCount: Long): Long = throw SocketTimeoutException()
        }
        val scraper = scraper {
            if (requests.size == 1) reply(detail.toResponseBody()) else reply(timeout.buffer().asResponseBody())
        }
        val subject = scraper.fetchById("42", preferTv = true)
        assertEquals("三体", subject?.title)
        assertNull(subject?.backdropUrl)
        assertEquals(2, requests.size)
    }

    @Test
    fun `取消搜索同步中止进行中的网络请求`() = runBlocking {
        val started = CompletableDeferred<Call>()
        val release = CountDownLatch(1)
        val scraper = scraper {
            started.complete(call())
            release.await(5, TimeUnit.SECONDS)
            reply("[]".toResponseBody())
        }
        val job = launch { scraper.search("三体") }
        try {
            val call = withTimeout(5_000) { started.await() }
            job.cancelAndJoin()
            assertTrue(call.isCanceled())
        } finally {
            release.countDown()
        }
    }
}
