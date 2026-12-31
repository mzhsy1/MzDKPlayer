package org.mz.mzdkplayer.ui.screen.common

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

private val CoverScrim = Brush.verticalGradient(
    listOf(Color(0xC60B0910), Color(0xE60B0910))
)

/** 复用前景封面，叠一层静态深色遮罩。无封面时保留纯色底。 */
@Composable
internal fun ClassicCoverBackdrop(cover: Bitmap?) {
    Box(Modifier.fillMaxSize().background(Color(0xFF18171D))) {
        if (cover != null) {
            Image(
                bitmap = remember(cover) { cover.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Spacer(Modifier.matchParentSize().background(CoverScrim))
        }
    }
}
