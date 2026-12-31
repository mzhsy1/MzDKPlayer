package org.mz.mzdkplayer.ui.screen.library

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.local.AppDatabase
import org.mz.mzdkplayer.data.local.AudioCacheEntity
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.data.repository.RoomMediaHistoryRepository
import org.mz.mzdkplayer.viewmodel.AudioViewModel
import org.mz.mzdkplayer.viewmodel.MediaLibraryViewModel

class MediaLibraryFocusTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java,
    ).setDriver(AndroidSQLiteDriver()).build()

    @After
    fun close() = db.close()

    @Test
    fun movingThroughLibrariesUpdatesPreviewAndReturnsToSelectedTab() {
        showLibrary(MediaLibraryTab.MOVIE)

        checkRowsAndReturnToTab(MediaLibraryTab.MOVIE, "Movie", "Synopsis 2")
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        checkRowsAndReturnToTab(MediaLibraryTab.TV, "Series", "Story 2")
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        checkRowsAndReturnToTab(MediaLibraryTab.MUSIC, "Song", "Album 2")
    }

    @Test
    fun scrollingPastTheViewportAndBackKeepsPreviewOnTheFocusedRow() {
        runBlocking {
            db.mediaDao().insertAll((10..25).map { video("movie", it, "Row $it", "Preview $it") })
        }
        showLibrary(MediaLibraryTab.MOVIE)
        focused("Movie 1")
        // 两行 Movie 之后是 Row 10..25，越过首屏再反向滚动。
        repeat(15) { press(Key.DirectionDown) }
        focused("Row 23")
        compose.onNodeWithText("Preview 23").assertIsDisplayed()
        repeat(15) { press(Key.DirectionUp) }
        focused("Movie 1")
        compose.onNodeWithText("Synopsis 1").assertIsDisplayed()
    }

    @Test
    fun changingMovieSortOrderKeepsPreviewOnFocusedFile() {
        showLibrary(MediaLibraryTab.MOVIE)
        focused("Movie 1")
        press(Key.DirectionDown)
        focused("Movie 2")
        runBlocking {
            db.mediaDao().insertMedia(video("movie", 2, "A new title", "Updated synopsis"))
        }
        focused("A new title")
        compose.onNodeWithText("Updated synopsis").assertIsDisplayed()
    }

    @Test
    fun selectingSeriesFocusesItsFirstEpisode() {
        showLibrary(MediaLibraryTab.TV)
        focused("Series 1")
        press(Key.DirectionDown)
        focused("Series 2")
        press(Key.DirectionCenter)
        focused(compose.activity.getString(R.string.ui_label_episode_format, 1, 1, ""))
        compose.onNodeWithText(
            compose.activity.getString(R.string.ui_label_select_episode_for_title, "Series 2")
        ).assertIsDisplayed()
    }

    private fun checkRowsAndReturnToTab(tab: MediaLibraryTab, title: String, preview: String) {
        focused("$title 1")
        press(Key.DirectionDown)
        focused("$title 2")
        compose.onNodeWithText(preview).assertIsDisplayed()
        press(Key.DirectionUp)
        focused("$title 1")
        press(Key.DirectionUp)
        focused(compose.activity.getString(tab.labelRes))
    }

    private fun press(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun focused(text: String) {
        // 分页查询在后台完成。只匹配有焦点的行，排除左侧预览里的同名标题。
        val row = isFocused() and hasText(text)
        compose.waitUntilExactlyOneExists(row, timeoutMillis = 5_000)
        compose.onNode(row).assertIsDisplayed()
    }

    private fun showLibrary(tab: MediaLibraryTab) {
        runBlocking {
            for (id in 1..2) {
                db.mediaDao().insertMedia(video("movie", id, "Movie $id", "Synopsis $id"))
                db.mediaDao().insertMedia(video("tv", id, "Series $id", "Story $id"))
                db.audioDao().insertAudio(
                    AudioCacheEntity(
                        audioUri = "file:///$id.mp3", dataSourceType = "LOCAL",
                        fileName = "$id.mp3", connectionName = "Test",
                        title = "Song $id", artist = "Artist $id", album = "Album $id",
                    )
                )
            }
        }
        compose.setContent {
            MediaLibraryScreen(
                libraryViewModel = viewModel {
                    MediaLibraryViewModel(db.mediaDao(), RoomMediaHistoryRepository(db.mediaHistoryDao()))
                },
                audioViewModel = viewModel { AudioViewModel(db.audioDao()) },
                navController = rememberNavController(),
                homeNavController = rememberNavController(),
                settingsViewModel = viewModel(),
                initialTab = tab.key,
            )
        }
    }

    private fun video(type: String, id: Int, title: String, overview: String) = MediaCacheEntity(
        videoUri = "file:///$type$id.mkv", dataSourceType = "LOCAL",
        fileName = "$type$id.mkv", connectionName = "Test",
        tmdbId = id, mediaType = type, title = title, overview = overview,
        posterPath = null, backdropPath = null, releaseDate = null, voteAverage = 0.0,
        seasonNumber = 1, episodeNumber = 1, groupKey = "$type$id",
    )
}
