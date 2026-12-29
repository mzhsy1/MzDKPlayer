package org.mz.mzdkplayer.ui.phone.screen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.tool.logic.PhoneScrapeLogic
import org.mz.mzdkplayer.ui.phone.PhoneIcons
import org.mz.mzdkplayer.ui.phone.PhoneScrapeMode
import org.mz.mzdkplayer.ui.phone.model.PhoneBrowserEntry
import org.mz.mzdkplayer.viewmodel.MediaMetaViewModel
import org.mz.mzdkplayer.viewmodel.MovieViewModel

/** 刮削结果 → 列表展示形态（只取列表要用的字段，方便纯逻辑单测） */
internal fun MediaCacheEntity.toScrapeMeta(): PhoneScrapeLogic.Meta = PhoneScrapeLogic.Meta(
    title = title,
    year = PhoneScrapeLogic.yearOf(releaseDate),
    voteAverage = voteAverage,
    mediaType = mediaType,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    posterPath = posterPath,
    backdropPath = backdropPath,
    overview = overview,
    genres = genres.map { it.name },
)

/**
 * 浏览器页的刮削状态。
 *
 * 由 [rememberPhoneScrapeUi] 组装，页面只需要把它交给 `PhoneBrowserScaffold`：
 * 顶栏会出现「刮削本目录」按钮与进度，行内会显示海报与刮削标题。
 */
internal class PhoneBrowserScrapeUi(
    private val metaByUri: Map<String, PhoneScrapeLogic.Meta>,
    val scanning: Boolean = false,
    val scannedCount: Int = 0,
    val scanTotal: Int = 0,
    /** 本目录还没刮削过的视频数量（0 表示没得刮） */
    val pendingCount: Int = 0,
    val onScrapeAll: () -> Unit = {},
) {
    fun metaOf(uri: String?): PhoneScrapeLogic.Meta? = uri?.let { metaByUri[it] }

    /** 扫描进度（0..1），没开始时为 0 */
    val progress: Float
        get() = PhoneScrapeLogic.progressPercent(scannedCount, scanTotal) / 100f
}

/** 目录订阅 Room，拿到首批缓存后再判断是否要自动刮削。 */
@Composable
internal fun rememberPhoneScrapeUi(
    movieViewModel: MovieViewModel,
    mediaMetaViewModel: MediaMetaViewModel,
    dataSourceType: String,
    connectionName: String,
    scrapeMode: PhoneScrapeMode,
    entries: List<PhoneBrowserEntry>,
    snackbarHostState: SnackbarHostState,
): PhoneBrowserScrapeUi {
    val items = remember(entries) {
        entries.map { PhoneScrapeLogic.Item(name = it.name, playbackUri = it.playbackUri) }
    }
    val allTargets = remember(items) { PhoneScrapeLogic.scrapeTargets(items) }
    val videoUris = remember(allTargets) { allTargets.map { it.second } }
    val cache by key(videoUris) {
        remember(mediaMetaViewModel, videoUris) {
            mediaMetaViewModel.observeMany(videoUris)
        }.collectAsState(initial = null)
    }
    val metaByUri = remember(cache) { cache.orEmpty().mapValues { it.value.toScrapeMeta() } }
    // 关闭时仍展示 Room 缓存，但不提供目录操作或启动自动任务。
    if (scrapeMode == PhoneScrapeMode.OFF) return PhoneBrowserScrapeUi(metaByUri)

    val scan by movieViewModel.scan.collectAsState()
    val pending = remember(items, cache) {
        cache?.let { PhoneScrapeLogic.pendingTargets(items, it.keys) }.orEmpty()
    }

    // 前一个目录还在扫描时等待，扫描结束后再尝试当前目录。未命中的条目不会反复重试。
    var autoRequested by remember(videoUris) { mutableStateOf(false) }
    LaunchedEffect(videoUris, pending, scrapeMode, scan.scanning) {
        if (scrapeMode == PhoneScrapeMode.AUTO && !autoRequested && pending.isNotEmpty() && !scan.scanning) {
            autoRequested = movieViewModel.batchScrapeVideoInfo(pending, dataSourceType, connectionName)
        }
    }

    val scope = rememberCoroutineScope()
    val nothingToScrapeText = stringResource(R.string.phone_scrape_none)
    val startedText = stringResource(R.string.phone_scrape_started)

    // 每次都新建：它只是一份「当前状态 + 一个动作」，不持有需要跨重组保留的东西
    return PhoneBrowserScrapeUi(
        metaByUri = metaByUri,
        scanning = scan.scanning,
        scannedCount = scan.completed,
        scanTotal = scan.total,
        pendingCount = pending.size,
        onScrapeAll = {
            if (allTargets.isEmpty()) {
                scope.launch { snackbarHostState.showSnackbar(nothingToScrapeText) }
            } else if (movieViewModel.batchScrapeVideoInfo(allTargets, dataSourceType, connectionName)) {
                autoRequested = true
                scope.launch { snackbarHostState.showSnackbar(startedText.format(allTargets.size)) }
            }
        },
    )
}

/**
 * 顶栏的刮削入口：待刮数量做成角标，扫描中改成进度文字。
 *
 * 扫描中不显示按钮（`batchScrapeVideoInfo` 本来也会忽略重复请求），避免用户以为没反应。
 */
@Composable
internal fun PhoneScrapeAction(ui: PhoneBrowserScrapeUi, modifier: Modifier = Modifier) {
    if (ui.scanning) {
        Text(
            text = stringResource(R.string.phone_scrape_scanning, ui.scannedCount, ui.scanTotal),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(end = 12.dp),
        )
        return
    }
    if (ui.pendingCount <= 0) return

    IconButton(onClick = ui.onScrapeAll, modifier = modifier) {
        BadgedBox(
            badge = {
                Badge { Text(ui.pendingCount.toString()) }
            },
        ) {
            Icon(
                imageVector = PhoneIcons.Scrape,
                contentDescription = stringResource(R.string.phone_scrape_action),
            )
        }
    }
}

/** 扫描中的细进度条，接在顶栏下面 */
@Composable
internal fun PhoneScrapeProgressBar(ui: PhoneBrowserScrapeUi, modifier: Modifier = Modifier) {
    if (!ui.scanning) return
    LinearProgressIndicator(
        progress = { ui.progress },
        modifier = modifier.fillMaxWidth(),
    )
}
