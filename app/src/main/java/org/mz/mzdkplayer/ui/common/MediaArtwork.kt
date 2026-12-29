package org.mz.mzdkplayer.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import org.mz.mzdkplayer.data.repository.SettingsRepository

/** 海报、剧照等随匹配结果保存的是 URL。关闭刮削时只展示已缓存的图片。 */
@Composable
internal fun MediaArtwork(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    crossfade: Boolean = false,
    allowHardware: Boolean = true,
    onSuccess: ((AsyncImagePainter.State.Success) -> Unit)? = null,
) {
    val context = LocalContext.current
    val enabled by SettingsRepository.scrapingEnabledFlow.collectAsState()
    // Coil 默认比较请求时会忽略网络策略。切换时重建请求，沿用原缓存键。
    key(enabled) {
        val request = remember(context, model, crossfade, allowHardware) {
            ImageRequest.Builder(context)
                .data(model)
                .networkCachePolicy(if (enabled) CachePolicy.ENABLED else CachePolicy.DISABLED)
                .crossfade(crossfade)
                .allowHardware(allowHardware)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            onSuccess = onSuccess,
        )
    }
}
