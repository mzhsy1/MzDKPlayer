package org.mz.mzdkplayer.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mz.mzdkplayer.ui.phone.model.PhoneFileProtocol
import org.mz.mzdkplayer.viewmodel.SettingsUiState

class PhoneScrapeSourcesTest {
    @Test
    fun masterSwitchOverridesAndPreservesEverySourcePreference() {
        val enabled = SettingsUiState(
            phoneAutoScrape = true, smb = true, webdav = true, ftp = true,
            nfs = true, local = true, http = true,
        )
        val disabled = enabled.copy(scrapingEnabled = false)
        for (protocol in PhoneFileProtocol.entries) {
            assertTrue(disabled.sourceEnabled(protocol))
            assertEquals(PhoneScrapeMode.OFF, disabled.scrapeMode(protocol))
            assertEquals(PhoneScrapeMode.AUTO, enabled.scrapeMode(protocol))
            assertEquals(PhoneScrapeMode.MANUAL, enabled.copy(phoneAutoScrape = false).scrapeMode(protocol))
        }
    }

    @Test
    fun disablingOneSourceOnlyStopsAutomaticScrapingForThatSource() {
        val state = SettingsUiState(phoneAutoScrape = true, webdav = false, smb = true)
        assertEquals(PhoneScrapeMode.MANUAL, state.scrapeMode(PhoneFileProtocol.WEBDAV))
        assertEquals(PhoneScrapeMode.AUTO, state.scrapeMode(PhoneFileProtocol.SMB))
        assertEquals(PhoneScrapeMode.OFF, state.copy(scrapingEnabled = false).scrapeMode(PhoneFileProtocol.WEBDAV))
    }
}
