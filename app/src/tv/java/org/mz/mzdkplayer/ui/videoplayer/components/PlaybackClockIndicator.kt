package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import org.mz.mzdkplayer.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.mz.mzdkplayer.ui.theme.TvListItemPalette

/** 暂停时显示时钟，控制栏收起后仍可见。 */
@Composable
fun PlaybackClockIndicator(modifier: Modifier = Modifier) {
    val formatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var timeText by remember { mutableStateOf(formatter.format(Date())) }

    LaunchedEffect(formatter) {
        while (true) {
            val now = System.currentTimeMillis()
            timeText = formatter.format(Date(now))
            delay(60_000L - now % 60_000L)
        }
    }
    PlaybackReadout(timeText, R.drawable.player_clock, modifier)
}

@Composable
internal fun PlaybackReadout(text: String, @DrawableRes icon: Int, modifier: Modifier) {
    Row(
        modifier = modifier
            .background(TvListItemPalette.container.copy(alpha = 0.66f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(17.dp), tint = TvListItemPalette.content)
        Text(
            text = text,
            style = TextStyle(fontFeatureSettings = "tnum"),
            color = TvListItemPalette.content,
            maxLines = 1,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
