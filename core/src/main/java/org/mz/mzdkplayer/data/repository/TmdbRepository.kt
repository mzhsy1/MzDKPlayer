package org.mz.mzdkplayer.data.repository

import kotlinx.coroutines.CancellationException
import org.mz.mzdkplayer.data.api.TmdbApiService
import org.mz.mzdkplayer.data.api.TmdbServiceCreator
import retrofit2.Response

class TmdbRepository(
    private val service: () -> TmdbApiService = TmdbServiceCreator::service,
    private val language: () -> String = {
        SettingsRepository.tmdbResultLang.ifEmpty { java.util.Locale.getDefault().toLanguageTag() }
    }
) {
    suspend fun getPopularMovies(page: Int = 1) = safeApiCall {
        service().getPopularMovies(page = page, language = language())
    }

    suspend fun getTopRatedMovies(page: Int = 1) = safeApiCall {
        service().getTopRatedMovies(page = page, language = language())
    }

    suspend fun searchMovies(query: String, page: Int = 1, year: String) = safeApiCall {
        service().searchMovies(query = query, page = page, year = year, language = language())
    }

    suspend fun searchTV(query: String, page: Int = 1, year: String) = safeApiCall {
        service().searchTV(query = query, page = page, year = year, language = language())
    }

    suspend fun getMovieDetails(movieId: Int) = safeApiCall {
        service().getMovieDetails(movieId = movieId, language = language())
    }

    suspend fun getTVSeriesDetails(seriesId: Int) = safeApiCall {
        service().getTVSeriesDetails(seriesId = seriesId, language = language())
    }

    suspend fun getTVEpisodeDetails(
        seriesId: Int,
        seasonNumber: Int,
        episodeNumber: Int
    ) = safeApiCall {
        service().getTVEpisodeDetails(
            seriesId = seriesId,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            language = language()
        )
    }

    //  提取通用安全调用逻辑
    private suspend fun <T> safeApiCall(apiCall: suspend () -> Response<T>): Resource<T> {
        return try {
            val response = apiCall()
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(body)
            } else {
                response.errorBody()?.close()
                Resource.Error("HTTP ${response.code()}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error("Network error: ${e.javaClass.simpleName}", e)
        }
    }

    companion object {
        val instance = TmdbRepository()
    }
}
