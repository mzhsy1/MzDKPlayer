package org.mz.mzdkplayer.player.core

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.mz.mzdkplayer.tool.SubtitleScanner

/** 每个播放器独立记录已提交的字幕。入口在主线程，目录扫描由 SubtitleScanner 切到 IO 线程。 */
class SameNameSubtitleLoader(
    private val videoUri: String,
    private val dataSourceType: String,
    private val addSubtitles: (List<Pair<String, String>>) -> Unit,
    private val scan: suspend (String, String) -> List<Pair<String, String>> = SubtitleScanner::scan,
) {
    private val submitted = mutableSetOf<String>()
    private var automaticScanComplete = false
    var isScanning = false
        private set
    var lastScanUsedFallback = false
        private set

    /** 自动扫描一次，手动可反复扫描后补的字幕。返回本次交给播放器的新增候选数。 */
    suspend fun load(automatic: Boolean): Int {
        if (isScanning || (automatic && automaticScanComplete)) return 0
        isScanning = true
        try {
            val found = try {
                scan(videoUri, dataSourceType)
            } catch (_: SecurityException) {
                // 有权播放单个文件，不一定能列出其所在目录。
                emptyList()
            }
            currentCoroutineContext().ensureActive()
            // 有些 HTTP 服务器不提供目录索引，手动加载时保留原来的裸文件名探测。
            lastScanUsedFallback = !automatic && found.isEmpty() &&
                (videoUri.startsWith("http://", true) || videoUri.startsWith("https://", true))
            val candidates = if (lastScanUsedFallback) directLinks() else found
            val fresh = candidates.distinctBy { it.first }.filterNot { it.first in submitted }
            if (fresh.isNotEmpty()) {
                addSubtitles(fresh)
                fresh.forEach { submitted.add(it.first) }
            }
            // 若 READY 被缓冲打断，上面的扫描会取消，下次 READY 仍会重试。
            if (automatic) automaticScanComplete = true
            return fresh.size
        } finally {
            isScanning = false
        }
    }

    private fun directLinks(): List<Pair<String, String>> {
        val path = videoUri.substringBefore('?').substringBefore('#')
        val name = path.substringAfterLast('/')
        if (name.lastIndexOf('.') <= 0) return emptyList()
        val suffix = videoUri.removePrefix(path)
        val base = path.substringBeforeLast('.')
        return listOf("ass", "srt", "ssa", "vtt").map { ext ->
            "$base.$ext$suffix" to "${name.substringBeforeLast('.')}.$ext"
        }
    }
}
