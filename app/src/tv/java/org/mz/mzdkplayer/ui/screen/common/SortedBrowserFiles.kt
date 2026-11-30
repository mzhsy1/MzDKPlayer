package org.mz.mzdkplayer.ui.screen.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.tool.logic.FileSortLogic
import org.mz.mzdkplayer.tool.logic.FileSortOption

@Composable
internal fun <T> rememberSortedBrowserFiles(
    files: List<T>,
    option: FileSortOption,
    query: String,
    nameOf: (T) -> String,
    isDirectoryOf: (T) -> Boolean,
    modifiedOf: (T) -> Long = { 0L },
    sizeOf: (T) -> Long = { 0L },
): List<T>? {
    if (files.isEmpty()) return files

    // 保留当前目录的行，直到新顺序可用，避免切换排序时丢掉遥控器焦点。
    var sorted by remember(files) { mutableStateOf<List<T>?>(null) }
    LaunchedEffect(files, option, nameOf, isDirectoryOf, modifiedOf, sizeOf) {
        sorted = withContext(Dispatchers.Default) {
            FileSortLogic.sort(files, option, nameOf, isDirectoryOf, modifiedOf, sizeOf)
        }
    }

    val rows = sorted ?: return null
    return remember(rows, query, nameOf) {
        if (query.isBlank()) rows else rows.filter { nameOf(it).contains(query, ignoreCase = true) }
    }
}
