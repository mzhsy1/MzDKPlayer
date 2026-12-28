package org.mz.mzdkplayer.tool.metadata

import kotlinx.coroutines.CancellationException
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.data.model.Genre
import org.w3c.dom.Element
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory

object NfoTool {
    fun parseNfo(
        inputStream: InputStream,
        videoUri: String,
        dataSourceType: String,
        fileName: String,
        connectionName: String
    ): MediaCacheEntity? {
        val root = readRoot(inputStream) ?: return null
        val movie = root.tagName == "movie"
        val episode = root.tagName == "episodedetails"
        if (!movie && !episode && root.tagName != "tvshow") return null

        val title = root.text("title")
        val showTitle = if (episode) root.text("showtitle") else null
        if (title == null && showTitle == null) return null
        val fileInfo = if (movie) null else MediaInfoExtractorFormFileName.extract(fileName)
        val seriesName = showTitle ?: fileInfo?.takeIf { episode && it.mediaType == "tv" }?.title
        val tmdbId = root.tmdbId(episode) ?: 0
        val plot = root.text("plot")
        val rating = root.first("rating") ?: root.first("ratings")?.first("rating")
        val thumbs = root.children("thumb")
        val poster = root.text("poster") ?: thumbs.firstOrNull { it.getAttribute("aspect") == "poster" }?.value()
        val still = thumbs.firstOrNull { it.getAttribute("aspect") != "poster" }?.value()

        return MediaCacheEntity(
            videoUri = videoUri,
            dataSourceType = dataSourceType,
            fileName = fileName,
            connectionName = connectionName,
            tmdbId = tmdbId,
            mediaType = if (movie) "movie" else "tv",
            title = seriesName ?: title ?: return null,
            overview = plot.orEmpty(),
            posterPath = poster ?: still,
            backdropPath = root.first("fanart")?.text("thumb"),
            releaseDate = root.text("aired") ?: root.text("premiered") ?: root.text("year"),
            voteAverage = (rating?.text("value") ?: rating?.value())?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0,
            genres = root.children("genre").mapNotNull { it.value() }.mapIndexed { i, name -> Genre(i, name) },
            seasonNumber = if (movie) 0 else root.number("season") ?: fileInfo?.season?.toIntOrNull() ?: 0,
            episodeNumber = if (movie) 0 else root.number("episode") ?: fileInfo?.episode?.toIntOrNull() ?: 0,
            episodeName = if (episode) title else null,
            episodeOverview = if (episode) plot else null,
            episodeStillPath = if (episode) still else null,
            episodeAirDate = if (episode) root.text("aired") else null,
            episodeRuntime = if (episode) root.number("runtime") else null,
            isDetailsLoaded = true,
            groupKey = when {
                movie -> "movie_$videoUri"
                tmdbId > 0 -> "tv_$tmdbId"
                else -> "nfo_tv_$videoUri"
            },
        )
    }

    private fun readRoot(input: InputStream): Element? = try {
        // NFO 也可能来自网络共享。拒绝外部资源和带 DTD 的文档，避免依赖桌面 JAXP 特有的 feature。
        val builder = DocumentBuilderFactory.newInstance().apply {
            isExpandEntityReferences = false
        }.newDocumentBuilder()
        builder.setEntityResolver { _, _ -> throw SAXException("External entities are not supported") }
        builder.setErrorHandler(DefaultHandler())
        val doc = builder.parse(input)
        if (doc.doctype == null) doc.documentElement else null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // 格式错误或读取失败按未命中处理，交给所选在线源。
        null
    }

    private fun Element.tmdbId(episode: Boolean): Int? {
        // episodedetails 的 tmdbid / uniqueid 指向单集，不能拿去查整剧。普通 id 也可能属于 TVDB。
        if (episode) return number("tvshowtmdbid") ?: number("tmdbshowid")
        return number("tmdbid")?.takeIf { it > 0 }
            ?: children("uniqueid").firstNotNullOfOrNull {
                if (it.getAttribute("type").equals("tmdb", ignoreCase = true)) {
                    it.value()?.toIntOrNull()?.takeIf { id -> id > 0 }
                } else null
            }
    }

    // 只查当前层，避免把 actor、fanart、trailer 等子节点里的标题、图片或编号当成影片信息。
    private fun Element.children(name: String): List<Element> = buildList {
        val nodes = childNodes
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as? Element ?: continue
            if (element.tagName == name) add(element)
        }
    }

    private fun Element.first(name: String) = children(name).firstOrNull()
    private fun Element.value() = textContent?.trim()?.takeIf { it.isNotEmpty() }
    private fun Element.text(name: String) = first(name)?.value()
    private fun Element.number(name: String) = text(name)?.toIntOrNull()?.takeIf { it >= 0 }
}
