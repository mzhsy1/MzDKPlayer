package org.mz.mzdkplayer.data.datasource

import android.net.Uri
import android.util.Log
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import org.mz.mzdkplayer.tool.logic.FileBrowserLogic
import org.mz.mzdkplayer.tool.logic.ProtocolUriParser
import java.io.Closeable
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

// SMBJ 0.15.0 的 anonymous() 仍是空账号，部分 SMB3 服务端未返回匿名标志时会触发空会话密钥异常。
internal fun smbAuthentication(username: String, password: String, domain: String? = null): AuthenticationContext =
    if (username.isBlank()) AuthenticationContext.guest()
    else AuthenticationContext(username, password.toCharArray(), domain)

/** 每次打开文件独占一条连接。按获取的逆序释放，LOGOFF 失败也要继续关闭连接和客户端。 */
internal class SmbResources(
    private val onCloseError: (Exception) -> Unit = { Log.w("SmbResources", "SMB 资源关闭失败", it) }
) : Closeable {
    private val resources = ArrayDeque<AutoCloseable>()

    fun <T : AutoCloseable> own(resource: T): T = resource.also { resources.addFirst(it) }

    // ExoPlayer 快速跳转时会中断加载线程。SMBJ 无法再等待网络应答，
    // 此时直接由最外层 SMBClient.close() 断开该路连接，保留线程中断标记。
    fun <T : AutoCloseable> ownRemote(resource: T): T {
        own(Closeable { if (!Thread.currentThread().isInterrupted) resource.close() })
        return resource
    }

    fun openFile(uri: Uri, config: SmbConfig = SmbConfig.createDefaultConfig()): File {
        val host = uri.host ?: throw IOException("Invalid SMB URI: no host")
        val port = uri.port.takeUnless { it == -1 } ?: FileBrowserLogic.DEFAULT_SMB_PORT
        val path = uri.path?.let(ProtocolUriParser::parseSmbPath)?.takeIf { it.filePath.isNotEmpty() }
            ?: throw IOException("Invalid SMB URI: no share or file path")
        val (username, password) = FileBrowserLogic.smbCredentials(uri.encodedUserInfo)

        val client = own(SMBClient(config))
        val connection = ownRemote(client.connect(host, port))
        val session = ownRemote(connection.authenticate(smbAuthentication(username, password, "")))
        val share = ownRemote(session.connectShare(path.shareName)) as? DiskShare
            ?: throw IOException("Not a disk share")
        return ownRemote(
            share.openFile(
                path.filePath, setOf(AccessMask.GENERIC_READ), null,
                SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null
            )
        )
    }

    // SMBJ 的 FileInputStream.close() 只清空读缓冲，并不关闭文件及其会话。
    fun managedStream(stream: InputStream): InputStream = object : FilterInputStream(own(stream)) {
        override fun close() = this@SmbResources.close()
    }

    override fun close() {
        while (resources.isNotEmpty()) {
            try {
                resources.removeFirst().close()
            } catch (e: Exception) {
                onCloseError(e)
            }
        }
    }
}
