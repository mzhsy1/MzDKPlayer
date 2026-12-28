package org.mz.mzdkplayer.data.api

import org.mz.mzdkplayer.core.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import org.mz.mzdkplayer.data.repository.SettingsRepository
import java.io.IOException
import java.util.concurrent.TimeUnit

object TmdbServiceCreator {

    /**
     * 带 API Key 自动注入的拦截器，顺带把每次请求的响应状态与耗时打进日志。
     *
     * 这里**不做熔断**（曾经做过一轮：连续网络失败就把这个源短路一段时间）。去掉的原因是它会误伤 ——
     * 一次网络抖动就能让随后几分钟内本来能成功的请求直接失败；而刮削本来就是「一个文件一两次请求」
     * 的低频操作，靠超时值兜住体感就够了。
     */
    private val apiKeyInterceptor = Interceptor { chain ->
        val originalUrl = chain.request().url
        val url = originalUrl.newBuilder()
            .addQueryParameter("api_key", BuildConfig.TMDB_API_KEY)
            .build()

        val request = chain.request().newBuilder()
            .url(url)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("User-Agent", "MzDKPlayer/${BuildConfig.APP_VERSION_NAME} (Android)")
            .build()

        val start = System.currentTimeMillis()
        try {
            chain.proceed(request).also { response ->
                android.util.Log.d(
                    "TmdbService",
                    "[SCRAPE] TMDB 响应 HTTP ${response.code} (${System.currentTimeMillis() - start}ms)"
                )
            }
        } catch (e: IOException) {
            android.util.Log.w(
                "TmdbService",
                "[SCRAPE] TMDB 请求失败（${System.currentTimeMillis() - start}ms）: ${e.javaClass.simpleName}"
            )
            throw e
        }
    }

    /**
     * 基础 client：只挂 API Key 拦截器。
     *
     * 超时**不在这里定**：它按设置动态取值（`ScrapeTimeoutPolicy`，默认 5 秒），由 [service]
     * 用 [OkHttpClient.newBuilder] 克隆一份带上当前超时 —— 这样用户在设置里改完超时不必重启应用。
     * 克隆共享连接池与线程池，开销可以忽略。
     */
    private val baseClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(apiKeyInterceptor)
            .build()
    }

    private data class Config(val baseUrl: String, val timeoutSeconds: Int)

    private var cached: Pair<Config, TmdbApiService>? = null

    /** 每次请求都检查配置。只有成功创建服务才替换缓存，避免新地址构建失败后误用旧地址。 */
    @Synchronized
    fun service(): TmdbApiService {
        val config = Config(SettingsRepository.tmdbBaseUrl, SettingsRepository.scrapeTimeoutSeconds)
        cached?.let { (previous, service) -> if (previous == config) return service }

        val seconds = config.timeoutSeconds.toLong()
        val client = baseClient.newBuilder()
            .connectTimeout(seconds, TimeUnit.SECONDS)
            .readTimeout(seconds, TimeUnit.SECONDS)
            .writeTimeout(seconds, TimeUnit.SECONDS)
            .build()
        val service = Retrofit.Builder()
            .baseUrl(config.baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TmdbApiService::class.java)
        cached = config to service
        return service
    }
}
