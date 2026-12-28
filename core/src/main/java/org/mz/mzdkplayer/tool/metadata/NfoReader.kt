package org.mz.mzdkplayer.tool.metadata

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.data.datasource.LimitedInputStream
import org.mz.mzdkplayer.data.datasource.SmbUtils
import org.mz.mzdkplayer.tool.logic.SidecarPathLogic
import org.mz.mzdkplayer.tool.logic.StreamSizePolicy
import java.io.InputStream

object NfoReader {
    // 与字幕、弹幕一样按元数据读取，使用 StreamSizePolicy 的上限。
    private const val MIME = "application/xml"

    /** 打开同名 NFO，调用方负责关闭流。 */
    suspend fun getNfoStream(
        context: Context,
        videoUri: String,
        dataSourceType: String
    ): InputStream? = withContext(Dispatchers.IO) {
        try {
            val uri = videoUri.toUri()
            val nfo = constructNfoUri(uri) ?: return@withContext null
            when (uri.scheme?.lowercase()) {
                "smb" -> SmbUtils.openSmbFileInputStream(nfo, MIME)
                "http", "https" -> if (dataSourceType == "WEBDAV") {
                    SmbUtils.openWebDavFileInputStream(nfo, MIME)
                } else {
                    SmbUtils.openHTTPLinkXmlInputStream(nfo.toString(), MIME)
                }
                "file" -> context.contentResolver.openInputStream(nfo)?.let {
                    LimitedInputStream(it, StreamSizePolicy.MAX_BYTES)
                }
                "ftp" -> SmbUtils.openFtpFileInputStream(nfo, MIME)
                "nfs" -> SmbUtils.openNfsFileInputStream(nfo, MIME)
                else -> null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 异常消息也可能含带账号密码的完整 URI。
            Log.d("NfoReader", "未读取到 NFO ($dataSourceType, ${e.javaClass.simpleName})")
            null
        }
    }

    private fun constructNfoUri(uri: Uri): Uri? {
        if (uri.scheme.equals("nfs", ignoreCase = true)) {
            val (export, path) = SidecarPathLogic.splitNfsRaw(uri.path ?: return null) ?: return null
            val sidecar = SidecarPathLogic.joinNfsPath(export, SidecarPathLogic.withExtension(path, ".nfo"))
            // 保留导出目录和文件路径之间的冒号。
            return uri.buildUpon().encodedPath(Uri.encode(sidecar, "/:")).build()
        }
        val path = uri.encodedPath ?: return null
        return uri.buildUpon().encodedPath(SidecarPathLogic.withExtension(path, ".nfo")).build()
    }
}
