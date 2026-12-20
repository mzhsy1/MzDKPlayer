package org.mz.mzdkplayer.data.datasource

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.common.SMBRuntimeException
import com.hierynomus.smbj.share.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.min

/** 每路播放独占 SMB 连接，按偏移量读取并缓冲，支持随机定位。 */
@UnstableApi
class SmbDataSource(
    private val config: SmbDataSourceConfig = SmbDataSourceConfig()
) : BaseDataSource(/* isNetwork= */ true) {

    private val resources = SmbResources()
    private var dataSpec: DataSpec? = null
    private var file: File? = null

    private var bytesToRead: Long = 0
    private var bytesRead: Long = 0
    private var opened = false

    // 缓冲区管理
    private var readBuffer: ByteArray? = null
    private var bufferPosition: Int = 0
    private var bufferLimit: Int = 0
    private var currentFileOffset: Long = 0

    @Throws(IOException::class)
    override fun open(dataSpec: DataSpec): Long {
        this.dataSpec = dataSpec
        this.bytesRead = 0
        this.bytesToRead = 0
        transferInitializing(dataSpec)

        try {
            // 同目录浏览一样由 SMBJ 协商 SMB2/3，避免强制 SMB2 时访客被错误签名。
            val clientConfig = SmbConfig.builder()
                .withBufferSize(config.socketBufferSizeBytes)
                .withTimeout(config.soTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .build()
            val openedFile = resources.openFile(dataSpec.uri, clientConfig)
            file = openedFile
            val fileLength = openedFile.fileInformation.standardInformation.endOfFile
            val startPosition = dataSpec.position

            if (startPosition > fileLength) {
                throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
            }

            bytesToRead = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                dataSpec.length
            } else {
                fileLength - startPosition
            }

            // 初始化读取状态
            currentFileOffset = startPosition
            readBuffer = ByteArray(config.bufferSizeBytes)
            bufferPosition = 0
            bufferLimit = 0

            opened = true
            transferStarted(dataSpec)

            return bytesToRead
        } catch (e: Exception) {
            close()
            if (e is IOException) throw e
            throw IOException("Open error: ${e.message}", e)
        }
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
        if (readLength == 0) return 0
        if (bytesRead == bytesToRead) return C.RESULT_END_OF_INPUT

        var totalBytesRead = 0
        var currentOffset = offset
        var remaining = min(readLength.toLong(), bytesToRead - bytesRead).toInt()

        while (remaining > 0) {
            // 1. 如果缓冲区为空，填充它
            if (bufferPosition >= bufferLimit) {
                if (!refillBuffer()) {
                    break
                }
            }

            // 2. 从缓冲区拷贝数据
            val bytesAvailable = bufferLimit - bufferPosition
            val bytesToCopy = min(remaining, bytesAvailable)
            System.arraycopy(readBuffer!!, bufferPosition, buffer, currentOffset, bytesToCopy)

            bufferPosition += bytesToCopy
            currentOffset += bytesToCopy
            totalBytesRead += bytesToCopy
            remaining -= bytesToCopy
            bytesRead += bytesToCopy
            
            bytesTransferred(bytesToCopy)
        }

        return if (totalBytesRead == 0 && readLength > 0) C.RESULT_END_OF_INPUT else totalBytesRead
    }

    private fun refillBuffer(): Boolean {
        val f = file ?: return false
        val bytesRemaining = bytesToRead - bytesRead
        if (bytesRemaining <= 0) return false

        val bytesToReadFromNetwork = min(bytesRemaining, config.bufferSizeBytes.toLong()).toInt()
        
        // 使用随机访问读取，直接指定文件偏移量
        // SMBJ File.read(buffer, fileOffset, bufferOffset, length)
        val bytesReadNow = try {
            f.read(readBuffer!!, currentFileOffset, 0, bytesToReadFromNetwork)
        } catch (e: SMBRuntimeException) {
            // 交给 Media3 的网络错误重试策略，重新 open 时会建立独立的新会话。
            throw IOException("SMB read failed", e)
        }
        
        if (bytesReadNow <= 0) return false

        bufferPosition = 0
        bufferLimit = bytesReadNow
        currentFileOffset += bytesReadNow
        return true
    }

    override fun getUri(): Uri? = dataSpec?.uri

    override fun close() {
        resources.close()
        file = null
        readBuffer = null
        if (opened) {
            opened = false
            transferEnded()
        }
        dataSpec = null
    }
}

@UnstableApi
class SmbDataSourceFactory(
    private val config: SmbDataSourceConfig = SmbDataSourceConfig()
) : DataSource.Factory {
    override fun createDataSource(): DataSource {
        return SmbDataSource(config)
    }
}

data class SmbDataSourceConfig(
    val bufferSizeBytes: Int = 1 * 1024 * 1024,
    val socketBufferSizeBytes: Int = 4 * 1024 * 1024,
    val soTimeoutMs: Int = 60_000,
)
