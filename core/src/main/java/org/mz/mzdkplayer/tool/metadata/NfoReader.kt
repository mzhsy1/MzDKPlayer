package org.mz.mzdkplayer.tool.metadata

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.mz.mzdkplayer.data.datasource.LimitedInputStream
import org.mz.mzdkplayer.data.datasource.SmbUtils
import org.mz.mzdkplayer.data.datasource.WebDavHttpClient
import org.mz.mzdkplayer.data.datasource.withCancellableCall
import org.mz.mzdkplayer.tool.logic.SidecarPathLogic
import org.mz.mzdkplayer.tool.logic.StreamSizePolicy
import java.io.FilterInputStream
import java.io.InputStream

object NfoReader {
    // 与字幕、弹幕一样按元数据读取，使用 StreamSizePolicy 的上限。
    private const val MIME = "application/xml"
    private val httpClient by lazy { OkHttpClient() }

    /** 在同一任务中打开、读取并关闭同名 NFO，取消后不再向共享盘读取下一块数据。 */
    suspend fun <T> readNfo(
        context: Context,
        videoUri: String,
        dataSourceType: String,
        parse: (InputStream) -> T,
    ): T? = withContext(Dispatchers.IO) {
        suspend fun read(stream: InputStream): T = stream.use {
            runInterruptible {
                parse(object : FilterInputStream(stream) {
                    override fun read(): Int {
                        ensureActive()
                        return super.read()
                    }

                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        ensureActive()
                        return super.read(b, off, len)
                    }
                })
            }
        }

        try {
            val uri = videoUri.toUri()
            val nfo = constructNfoUri(uri) ?: return@withContext null
            when (uri.scheme?.lowercase()) {
                "smb" -> read(SmbUtils.openSmbFileInputStream(nfo, MIME))
                "http", "https" -> if (dataSourceType == "WEBDAV") {
                    WebDavHttpClient.restrictedTrustOkHttpClient.withCancellableCall {
                        read(SmbUtils.openWebDavFileInputStream(nfo, MIME, it))
                    }
                } else {
                    httpClient.withCancellableCall {
                        read(SmbUtils.openHTTPLinkXmlInputStream(nfo.toString(), MIME, it))
                    }
                }
                "file" -> context.contentResolver.openInputStream(nfo)?.let {
                    read(LimitedInputStream(it, StreamSizePolicy.MAX_BYTES))
                }
                "ftp" -> read(SmbUtils.openFtpFileInputStream(nfo, MIME))
                "nfs" -> read(SmbUtils.openNfsFileInputStream(nfo, MIME))
                else -> null
            }.also { ensureActive() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ensureActive()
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
