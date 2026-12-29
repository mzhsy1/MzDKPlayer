package org.mz.mzdkplayer.ui.phone

import org.mz.mzdkplayer.ui.phone.model.PhoneFileProtocol
import org.mz.mzdkplayer.viewmodel.SettingsUiState

/**
 * 手机端「哪个来源要刮削」的口径（原写在 `PhoneApp.kt` 末尾）。
 *
 * 存储是**与电视端共用**的同一份 `SettingsRepository`，所以这里只是把
 * `SettingsUiState` 的六个开关按协议映射出来，不改任何存储键。
 */

/** 该来源的自动刮削偏好，不随总开关改变。 */
internal fun SettingsUiState.sourceEnabled(protocol: PhoneFileProtocol): Boolean = when (protocol) {
    PhoneFileProtocol.LOCAL -> local
    PhoneFileProtocol.SMB -> smb
    PhoneFileProtocol.FTP -> ftp
    PhoneFileProtocol.NFS -> nfs
    PhoneFileProtocol.WEBDAV -> webdav
    PhoneFileProtocol.HTTP -> http
}

enum class PhoneScrapeMode { OFF, MANUAL, AUTO }

/** 总开关同时控制手动和自动刮削，来源开关只限制进目录时的自动刮削。 */
internal fun SettingsUiState.scrapeMode(protocol: PhoneFileProtocol): PhoneScrapeMode = when {
    !scrapingEnabled -> PhoneScrapeMode.OFF
    phoneAutoScrape && sourceEnabled(protocol) -> PhoneScrapeMode.AUTO
    else -> PhoneScrapeMode.MANUAL
}

/** 与 `SettingsViewModel.toggleSource` 的入参对齐（那几个字符串是电视端的历史口径，不能改） */
internal val PhoneFileProtocol.scrapeKey: String
    get() = when (this) {
        PhoneFileProtocol.LOCAL -> "Local"
        PhoneFileProtocol.SMB -> "SMB"
        PhoneFileProtocol.FTP -> "FTP"
        PhoneFileProtocol.NFS -> "NFS"
        PhoneFileProtocol.WEBDAV -> "WebDav"
        PhoneFileProtocol.HTTP -> "HTTP"
    }
