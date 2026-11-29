package org.mz.mzdkplayer.data.model

import com.google.gson.annotations.SerializedName
import org.mz.mzdkplayer.tool.logic.FileBrowserLogic

/**
 * SMB单个连接配置DataClass
 **/

data class SMBConnection(
    val id: String? ,// 唯一ID
    val name: String?, // 连接显示名称（如"办公室NAS"）
    val ip: String?,
    val username: String?,
    val password: String?,
    val shareName: String?,
    @SerializedName("port") val port: Int? = null,
) {
    val effectivePort: Int
        get() = port ?: FileBrowserLogic.DEFAULT_SMB_PORT
}
