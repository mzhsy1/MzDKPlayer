package org.mz.mzdkplayer.data.local

import androidx.paging.PagingSource
import androidx.room3.Dao
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.paging.PagingSourceDaoReturnTypeConverter
import kotlinx.coroutines.flow.Flow

@Dao
@DaoReturnTypeConverters(PagingSourceDaoReturnTypeConverter::class)
interface MediaDao {
    @Query("SELECT * FROM media_cache WHERE videoUri = :uri LIMIT 1")
    suspend fun getMediaByUri(uri: String): MediaCacheEntity?

    @Query("SELECT * FROM media_cache WHERE videoUri = :uri LIMIT 1")
    fun observeMedia(uri: String): Flow<MediaCacheEntity?>

    @Query("SELECT * FROM media_cache WHERE videoUri IN (:uris)")
    fun observeMediaByUris(uris: List<String>): Flow<List<MediaCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(media: MediaCacheEntity)

    /** 网络请求期间可能已手动纠正匹配或清理缓存。只在写入前的短事务里核对原记录。 */
    @Transaction
    suspend fun saveScrapeIfUnchanged(
        expected: MediaCacheEntity?,
        result: MediaCacheEntity,
    ): MediaCacheEntity? {
        val current = getMediaByUri(result.videoUri)
        if (current != expected) return current
        insertMedia(result)
        return result
    }

    // 在线条目用来源和编号分组。没有可靠编号的 NFO（包括旧记录）只能按文件区分。
    @Query("""
        SELECT * FROM media_cache WHERE mediaType = 'movie'
        GROUP BY source, tmdbId, CASE WHEN tmdbId <= 0 THEN videoUri END ORDER BY title
    """)
    fun getMoviesPaged(): PagingSource<Int, MediaCacheEntity>

    @Query("""
        SELECT * FROM media_cache WHERE mediaType = 'movie' AND tmdbId = :tmdbId AND source = :source
        AND (:tmdbId > 0 OR videoUri = :videoUri)
    """)
    suspend fun getMovieVersions(tmdbId: Int, source: String, videoUri: String): List<MediaCacheEntity>

    @Query("""
        SELECT * FROM media_cache WHERE mediaType = 'tv'
        GROUP BY source, tmdbId, CASE WHEN tmdbId <= 0 THEN videoUri END ORDER BY title
    """)
    fun getTVSeriesPaged(): PagingSource<Int, MediaCacheEntity>

    @Query("""
        SELECT * FROM media_cache
        GROUP BY groupKey, CASE WHEN tmdbId <= 0 THEN videoUri END ORDER BY dateAdded DESC
    """)
    fun getRecentlyAddedPaged(): PagingSource<Int, MediaCacheEntity>

    @Query("""
        SELECT * FROM media_cache WHERE mediaType = 'tv' AND tmdbId = :tmdbId AND source = :source
        AND (:tmdbId > 0 OR videoUri = :videoUri)
        ORDER BY seasonNumber, episodeNumber
    """)
    suspend fun getEpisodesForSeries(tmdbId: Int, source: String, videoUri: String): List<MediaCacheEntity>

    @Query("DELETE FROM media_cache")
    suspend fun clearAllMediaCache()

    @Query("""
        SELECT * FROM media_cache
        WHERE (title LIKE '%' || :query || '%' OR fileName LIKE '%' || :query || '%')
        GROUP BY groupKey, CASE WHEN tmdbId <= 0 THEN videoUri END
        ORDER BY CASE WHEN title LIKE :query || '%' THEN 1 ELSE 2 END, title
    """)
    fun searchMediaPaged(query: String): PagingSource<Int, MediaCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(mediaList: List<MediaCacheEntity>)
}
