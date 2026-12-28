package org.mz.mzdkplayer.data.douban

import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.mz.mzdkplayer.data.repository.SettingsRepository
import org.mz.mzdkplayer.tool.logic.DoubanLogic
import org.mz.mzdkplayer.tool.logic.ScrapeTimeoutPolicy
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

/** 搜索和详情分属两个域名。沿用 DoubanLogic 拼出的完整地址，由 Retrofit 负责取消请求和解析 JSON。 */
internal interface DoubanApi {
    @GET
    suspend fun search(@Url url: String): Response<List<DoubanSuggestDto?>>

    @GET
    suspend fun detail(@Url url: String): Response<DoubanSubjectDto>

    @GET
    suspend fun photos(@Url url: String): Response<DoubanPhotosDto>
}

/** 自动刮削和手动匹配共用搜索、详情和剧照请求。仅自动刮削需要给候选打分。 */
class DoubanScraper internal constructor(
    private val fixedClient: OkHttpClient?,
    gson: Gson,
    private val log: (String, Throwable?) -> Unit,
) {
    @JvmOverloads
    constructor(fixedClient: OkHttpClient? = null, gson: Gson = Gson()) :
        this(fixedClient, gson, { message, error ->
            if (error == null) Log.d(TAG, message) else Log.w(TAG, message, error)
        })

    private val api by lazy {
        Retrofit.Builder()
            .baseUrl(DoubanLogic.SEARCH_REFERER)
            .callFactory { request -> client().newCall(request) }
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(DoubanApi::class.java)
    }

    private var cachedClient: OkHttpClient? = null

    /** 目录并发刮削时共享连接池，设置更新后下一次请求就使用新超时。 */
    @Synchronized
    private fun client(): OkHttpClient {
        fixedClient?.let { return it }
        val timeoutSeconds = SettingsRepository.scrapeTimeoutSeconds.toLong()
        val timeoutMillis = TimeUnit.SECONDS.toMillis(timeoutSeconds)
        cachedClient?.takeIf { it.readTimeoutMillis.toLong() == timeoutMillis }?.let { return it }
        return defaultClient(timeoutSeconds).also { cachedClient = it }
    }

    suspend fun scrape(keyword: String, year: Int?, preferTv: Boolean): DoubanSubject? =
        withContext(Dispatchers.IO) {
            val candidates = search(keyword)
            if (candidates.isEmpty()) return@withContext null

            val scores = mutableListOf<String>()
            val best = DoubanLogic.pickBest(candidates, keyword, year, preferTv) { candidate, score ->
                scores += "$score=${candidate.title}(${candidate.year}${if (candidate.hasEpisode) ",有集" else ""})"
            } ?: return@withContext null
            log("[SCRAPE] 豆瓣「$keyword」($year) 打分 ${scores.joinToString(" ")}，选中 id=${best.id}", null)
            fetchById(best.id, preferTv)
        }

    /** 搜索建议是顶层数组，手动匹配保留接口的顺序。 */
    suspend fun search(keyword: String): List<DoubanLogic.Candidate> {
        if (keyword.isBlank()) return emptyList()
        return request("搜索「$keyword」") {
            api.search(DoubanLogic.searchUrl(keyword)).bodyOrMissing()?.mapNotNull { it?.toCandidate() }
        }.orEmpty()
    }

    /** 只有条目不存在或详情为空时才换类型再查一次，网络故障直接结束。 */
    suspend fun fetchById(subjectId: String, preferTv: Boolean): DoubanSubject? {
        if (subjectId.isBlank()) return null
        val subject = request("详情 id=$subjectId") {
            detail(subjectId, preferTv) ?: detail(subjectId, !preferTv)
        } ?: return null

        // 剧照是可选项，连读取响应体时的超时、解析错误也不能丢掉已经拿到的详情。
        val backdrop = request("剧照 id=$subjectId") {
            api.photos(DoubanLogic.photosUrl(subjectId, subject.isTv)).bodyOrMissing()?.firstWideImageUrl()
        }
        return subject.copy(backdropUrl = backdrop)
    }

    private suspend fun detail(subjectId: String, isTv: Boolean): DoubanSubject? =
        api.detail(DoubanLogic.detailUrl(subjectId, isTv)).bodyOrMissing()?.toSubject()

    private fun <T> Response<T>.bodyOrMissing(): T? = when {
        isSuccessful -> body()
        code() == 404 -> null
        else -> throw HttpException(this)
    }

    private suspend fun <T> request(action: String, block: suspend () -> T?): T? =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("[SCRAPE] 豆瓣$action 失败", e)
                null
            }
        }

    companion object {
        private const val TAG = "DoubanScraper"

        /**
         * 按超时（秒）构建一个豆瓣专用 client。
         *
         * 超时值来自设置（见 `ScrapeTimeoutPolicy`，默认 5 秒）：豆瓣可达时响应是亚秒级，
         * 而连不上时每个文件都要白等满这个超时，所以把它做成用户可调的旋钮。
         */
        fun defaultClient(timeoutSeconds: Long = ScrapeTimeoutPolicy.DEFAULT_SECONDS.toLong()): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request()
                    // 两个接口要的 Referer 不同：搜索要 movie 域，rexxar 详情要 m 域
                    val referer = if (request.url.host.startsWith("m.")) {
                        DoubanLogic.DETAIL_REFERER
                    } else {
                        DoubanLogic.SEARCH_REFERER
                    }
                    chain.proceed(
                        request.newBuilder()
                            .header("User-Agent", DoubanLogic.BROWSER_UA)
                            .header("Referer", referer)
                            .header("Accept", "application/json, text/plain, */*")
                            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                            .build()
                    )
                }
                .build()
    }
}
