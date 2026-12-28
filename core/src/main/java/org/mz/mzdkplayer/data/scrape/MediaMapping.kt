package org.mz.mzdkplayer.data.scrape

import org.mz.mzdkplayer.data.douban.DoubanSubject
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.data.model.Genre
import org.mz.mzdkplayer.data.model.MediaItem
import org.mz.mzdkplayer.data.model.Movie
import org.mz.mzdkplayer.data.model.MovieDetails
import org.mz.mzdkplayer.data.model.TVData
import org.mz.mzdkplayer.data.model.TVEpisode
import org.mz.mzdkplayer.data.model.TVSeriesDetails

internal fun Movie.toCandidate() = MediaItem(
    id = id, title = title, overview = overview.orEmpty(), posterPath = posterPath,
    backdropPath = backdropPath, releaseDate = releaseDate, voteAverage = voteAverage, isMovie = true,
)

internal fun TVData.toCandidate() = MediaItem(
    id = id, title = name, overview = overview.orEmpty(), posterPath = posterPath,
    backdropPath = backdropPath, releaseDate = firstAirDate, voteAverage = voteAverage, isMovie = false,
)

/** TMDB 详情暂时不可用时仍保存所选条目，下次用同一个 id 补全。 */
internal fun MediaItem.toEntity(file: ScrapeTarget, season: Int, episode: Int) = MediaCacheEntity(
    videoUri = file.videoUri,
    fileName = file.fileName,
    dataSourceType = file.dataSourceType,
    connectionName = file.connectionName,
    tmdbId = id,
    source = MediaCacheEntity.SOURCE_TMDB,
    mediaType = if (isMovie) "movie" else "tv",
    title = title.orEmpty(),
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = releaseDate,
    voteAverage = voteAverage,
    seasonNumber = if (isMovie) 0 else season,
    episodeNumber = if (isMovie) 0 else episode,
    status = "未知状态",
    groupKey = if (isMovie) "movie_${file.videoUri}" else "tv_$id",
)

internal fun DoubanSubject.toEntity(
    file: ScrapeTarget, tv: Boolean, season: Int, episode: Int,
): MediaCacheEntity? {
    val subjectId = id.toIntOrNull()?.takeIf { it > 0 } ?: return null
    return MediaCacheEntity(
        videoUri = file.videoUri,
        fileName = file.fileName,
        dataSourceType = file.dataSourceType,
        connectionName = file.connectionName,
        tmdbId = subjectId,
        source = MediaCacheEntity.SOURCE_DOUBAN,
        mediaType = if (tv) "tv" else "movie",
        title = title,
        overview = overview,
        posterPath = posterUrl,
        backdropPath = backdropUrl,
        releaseDate = releaseDate,
        voteAverage = rating,
        seasonNumber = if (tv) season else 0,
        episodeNumber = if (tv) episode else 0,
        status = "未知状态",
        genres = genres.mapIndexed { index, name -> Genre(index, name) },
        originCountry = countries,
        numberOfEpisodes = episodesCount,
        isDetailsLoaded = true,
        groupKey = if (tv) "douban_tv_$subjectId" else "douban_movie_${file.videoUri}",
    )
}

internal fun MediaCacheEntity.withMovie(movie: MovieDetails) = copy(
    title = movie.title.orFallback(title),
    overview = movie.overview.orFallback(overview),
    posterPath = movie.posterPath ?: posterPath,
    backdropPath = movie.backdropPath ?: backdropPath,
    voteAverage = movie.voteAverage,
    releaseDate = movie.releaseDate ?: releaseDate,
    genres = movie.genreList.orEmpty(),
    originCountry = movie.originCountry.orEmpty(),
    status = movie.status.orFallback(status),
    isDetailsLoaded = true,
)

internal fun MediaCacheEntity.withSeries(series: TVSeriesDetails) = copy(
    title = series.name.orFallback(title),
    overview = series.overview.orFallback(overview),
    posterPath = series.posterPath ?: posterPath,
    backdropPath = series.backdropPath ?: backdropPath,
    voteAverage = series.voteAverage,
    releaseDate = series.firstAirDate ?: releaseDate,
    genres = series.genreList.orEmpty(),
    originCountry = series.originCountry.orEmpty(),
    status = series.status.orFallback(status),
    numberOfSeasons = series.numberOfSeasons,
    numberOfEpisodes = series.numberOfEpisodes,
    isDetailsLoaded = true,
)

private fun String?.orFallback(previous: String) = if (isNullOrBlank()) previous else this

internal fun MediaCacheEntity.withEpisode(episode: TVEpisode) = copy(
    episodeName = episode.name,
    episodeOverview = episode.overview,
    episodeStillPath = episode.stillPath,
    episodeAirDate = episode.airDate,
    episodeRuntime = episode.runtime,
)

internal fun MediaCacheEntity.movieDetails() = MovieDetails(
    id = tmdbId, title = title, status = status, overview = overview, posterPath = posterPath,
    backdropPath = backdropPath, voteAverage = voteAverage, releaseDate = releaseDate,
    originCountry = originCountry, genreList = genres,
)

internal fun MediaCacheEntity.seriesDetails() = TVSeriesDetails(
    id = tmdbId, name = title, overview = overview, posterPath = posterPath,
    backdropPath = backdropPath, voteAverage = voteAverage, firstAirDate = releaseDate,
    status = status, genreList = genres, originCountry = originCountry,
    numberOfSeasons = numberOfSeasons, numberOfEpisodes = numberOfEpisodes, lastAirDate = null,
)

internal fun MediaCacheEntity.episodeDetails(): TVEpisode? = episodeName?.let { name ->
    TVEpisode(
        id = 0, name = name, overview = episodeOverview.orEmpty(), stillPath = episodeStillPath,
        airDate = episodeAirDate.orEmpty(), runtime = episodeRuntime, seasonNumber = seasonNumber,
        episodeNumber = episodeNumber, voteAverage = 0.0, voteCount = 0, episodeType = "standard",
        productionCode = "",
    )
}
