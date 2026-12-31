package org.mz.mzdkplayer.ui.screen.common

import android.app.ActivityManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mz.mzdkplayer.ui.audioplayer.components.AudioPlayerBackground
import org.mz.mzdkplayer.ui.screen.library.LibraryBackdrop
import org.mz.mzdkplayer.ui.theme.LocalAdvancedVisualEffects
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class ImmersiveBackdropTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun detailBlurFollowsTheSwitchAndDeviceCapabilities() {
        assumeTrue(Build.VERSION.SDK_INT >= 26) // PixelCopy
        val activity = compose.activity
        val file = File.createTempFile("stripes", ".png", activity.cacheDir)
        try {
            val bitmap = stripedCover()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val loaded = AtomicBoolean()
            val advanced = mutableStateOf(true)
            compose.setContent {
                CompositionLocalProvider(LocalAdvancedVisualEffects provides advanced.value) {
                    Box(Modifier.size(320.dp, 180.dp).background(Color.Black).testTag("backdrop")) {
                        ImmersiveBackdrop(file.absolutePath, Color.Black) { loaded.set(true) }
                    }
                }
            }
            compose.waitUntil(timeoutMillis = 5_000) { loaded.get() }
            compose.mainClock.advanceTimeBy(500) // 等待 Coil 淡入完成。
            val backdrop = compose.onNodeWithTag("backdrop")
            val pixels = backdrop.captureToImage().toPixelMap()
            val top = pixels.contrast(0.2f)
            val bottom = pixels.contrast(0.65f)
            assertTrue("Top contrast = $top", top > 0.65f)
            val lowRam = activity.getSystemService(ActivityManager::class.java)?.isLowRamDevice
            val supported = Build.VERSION.SDK_INT >= 33 && lowRam == false
            if (supported) {
                assertTrue("Blurred contrast = $bottom", bottom < 0.12f)
            } else {
                assertTrue("Gradient contrast = $bottom", bottom > 0.2f)
            }
            compose.runOnIdle { advanced.value = false }
            val masked = backdrop.captureToImage().toPixelMap().contrast(0.65f)
            assertTrue("Masked contrast = $masked", masked in 0.2f..0.55f)
            if (supported) {
                compose.runOnIdle { advanced.value = true }
                val restored = backdrop.captureToImage().toPixelMap()
                assertTrue(restored.contrast(0.2f) > 0.65f && restored.contrast(0.65f) < 0.12f)
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun libraryAndMusicKeepSharpStripesUnderADarkMaskWhenDisabled() {
        assumeTrue(Build.VERSION.SDK_INT >= 26)
        val bitmap = stripedCover()
        compose.setContent {
            CompositionLocalProvider(LocalAdvancedVisualEffects provides false) {
                Column {
                    Box(Modifier.size(240.dp, 135.dp).testTag("library")) {
                        LibraryBackdrop(bitmap, Color.Red)
                    }
                    Box(Modifier.size(240.dp, 135.dp).testTag("music")) {
                        AudioPlayerBackground(
                            coverBitmap = bitmap,
                            isPlaying = true,
                            currentAudioSessionId = 0,
                            advancedEffects = LocalAdvancedVisualEffects.current,
                            hasAudioPermission = false
                        )
                    }
                }
            }
        }
        for (tag in listOf("library", "music")) {
            val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
            val top = pixels.contrast(0.2f)
            val bottom = pixels.contrast(0.8f)
            assertTrue("$tag top = $top, bottom = $bottom", top in 0.12f..0.22f && bottom in 0.06f..0.13f && bottom < top)
        }
    }

    private fun stripedCover(): Bitmap {
        val bitmap = createBitmap(640, 360)
        val stripes = IntArray(bitmap.width) { if (it / 6 % 2 == 0) 0xFFE8E8E8.toInt() else 0xFF181818.toInt() }
        for (y in 0 until bitmap.height) bitmap.setPixels(stripes, 0, bitmap.width, 0, y, bitmap.width, 1)
        return bitmap
    }

    private fun PixelMap.contrast(fraction: Float): Float {
        // 右侧避开横向遮罩。纯色渐变只能压暗条纹，渐进模糊会混合相邻条纹。
        val y = (height * fraction).toInt()
        val values = (width * 2 / 3 until width * 5 / 6).map { this[it, y].red }
        return values.max() - values.min()
    }
}
