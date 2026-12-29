package org.mz.mzdkplayer.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hierynomus.msfscc.fileinformation.FileIdBothDirectoryInformation
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.data.model.FileConnectionStatus
import org.mz.mzdkplayer.data.datasource.smbAuthentication
import org.mz.mzdkplayer.tool.logic.FileBrowserLogic
import java.util.concurrent.TimeUnit

import kotlin.collections.forEach

class SMBConViewModel : ViewModel() {
    private val _connectionStatus: MutableStateFlow<FileConnectionStatus> =
        MutableStateFlow(FileConnectionStatus.Disconnected)
    val connectionStatus: StateFlow<FileConnectionStatus> = _connectionStatus
    private val _fileList = MutableStateFlow<List<SMBFileItem>>(emptyList())
    val fileList: StateFlow<List<SMBFileItem>> = _fileList

    private var connection: Connection? = null
    private var session: Session? = null
    private var share: DiskShare? = null
    private var client: SMBClient? = null
    private val mutex = Mutex()

    @Volatile
    private var connectedConfig: SMBConfig? = null

    fun isConnectedTo(config: SMBConfig): Boolean =
        connectedConfig == config.copy(path = "/") && connection?.isConnected == true

    fun connectToSMB(config: SMBConfig, test: Boolean = false) {
        viewModelScope.launch {
            _connectionStatus.value = FileConnectionStatus.Connecting
            mutex.withLock {
                _connectionStatus.value = FileConnectionStatus.Connecting
                try {
                    withContext(Dispatchers.IO) {
                        if (!isConnectedTo(config)) {
                            closeConnection()
                            val smbClient = if (test) {
                                SMBClient(SmbConfig.builder().withTimeout(15, TimeUnit.SECONDS).build())
                            } else {
                                SMBClient()
                            }
                            client = smbClient
                            val smbConnection = smbClient.connect(config.server, config.port)
                            connection = smbConnection
                            val auth = smbAuthentication(config.username, config.password)
                            val smbSession = smbConnection.authenticate(auth)
                            session = smbSession
                            share = smbSession.connectShare(config.share) as DiskShare
                            connectedConfig = config.copy(path = "/")
                        }
                    }
                    if (test) {
                        loadDirectory(config)
                    } else {
                        _connectionStatus.value = FileConnectionStatus.Connected
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    reportFailure("连接失败", e)
                }
            }
        }
    }

    fun listSMBFiles(config: SMBConfig) {
        viewModelScope.launch {
            _connectionStatus.value = FileConnectionStatus.LoadingFile
            mutex.withLock {
                if (!isConnectedTo(config)) {
                    _fileList.value = emptyList()
                    _connectionStatus.value = FileConnectionStatus.Error("SMB 客户端未初始化或连接失败")
                    return@withLock
                }
                try {
                    loadDirectory(config)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    reportFailure("读取目录失败", e)
                }
            }
        }
    }

    private suspend fun loadDirectory(config: SMBConfig) {
        _connectionStatus.value = FileConnectionStatus.LoadingFile
        val files = withContext(Dispatchers.IO) {
            val cleanPath = FileBrowserLogic.normalizeSmbDirectory(config.path)
            checkNotNull(share).list(cleanPath).mapNotNull { fileInfo: FileIdBothDirectoryInformation ->
                val fileName = fileInfo.fileName
                if (FileBrowserLogic.isHiddenDirEntry(fileName)) return@mapNotNull null

                val filePath = FileBrowserLogic.joinSmbPath(cleanPath, fileName)
                SMBFileItem(
                    name = fileName,
                    fullPath = FileBrowserLogic.toSmbDisplayPath(filePath),
                    isDirectory = isDirectory(fileInfo.fileAttributes),
                    fileSize = fileInfo.endOfFile,
                    server = config.server,
                    share = config.share,
                    username = config.username,
                    password = config.password,
                    modified = fileInfo.lastWriteTime?.toEpochMillis() ?: 0L,
                    port = config.port,
                )
            }.sortedBy { it.name }
        }
        _fileList.value = files
        _connectionStatus.value = FileConnectionStatus.FilesLoaded
    }

    private suspend fun reportFailure(message: String, error: Exception) {
        withContext(Dispatchers.IO) { closeConnection() }
        Log.e("SMBConViewModel", message, error)
        _fileList.value = emptyList()
        _connectionStatus.value = FileConnectionStatus.Error("$message: ${error.message}")
    }

    fun disconnectSMB() {
        viewModelScope.launch {
            mutex.withLock {
                withContext(Dispatchers.IO) { closeConnection() }
                _connectionStatus.value = FileConnectionStatus.Disconnected
                _fileList.value = emptyList()
            }
        }
    }

    private fun closeConnection() {
        connectedConfig = null
        runCatching { share?.close() }
        runCatching { session?.close() }
        runCatching { connection?.close() }
        runCatching { client?.close() }
        share = null
        session = null
        connection = null
        client = null
    }

    fun parseSMBPath(path: String): SMBConfig? {
        val parts = FileBrowserLogic.parseSmbUrl(path) ?: return null
        return SMBConfig(
            server = parts.server,
            share = parts.share,
            path = parts.path,
            username = parts.username,
            password = parts.password,
            port = parts.port,
        )
    }

    // 方法1：使用 FileAttributes 常量进行位运算判断
    fun isDirectory(fileAttributes: Long): Boolean {
        return FileBrowserLogic.isSmbDirectory(fileAttributes)
    }

    suspend fun scanVideosRecursive(config: SMBConfig, maxDepth: Int): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val diskShare = share?.takeIf { isConnectedTo(config) } ?: return@withContext emptyList()
        val result = mutableListOf<Pair<String, String>>()

        val cleanPath = FileBrowserLogic.normalizeSmbDirectory(config.path)

        fun scanRecursive(currentPath: String, currentDepth: Int) {
            ensureActive()
            if (currentDepth > maxDepth) return

            try {
                diskShare.list(currentPath).forEach { fileInfo ->
                    ensureActive()
                    val fileName = fileInfo.fileName
                    if (FileBrowserLogic.isHiddenDirEntry(fileName)) return@forEach

                    val isDirectory = isDirectory(fileInfo.fileAttributes)
                    val filePath = FileBrowserLogic.joinSmbPath(currentPath, fileName)
                    val fullPath = FileBrowserLogic.toSmbDisplayPath(filePath)

                    if (isDirectory) {
                        scanRecursive(filePath, currentDepth + 1)
                    } else if (org.mz.mzdkplayer.tool.Tools.containsVideoFormat(org.mz.mzdkplayer.tool.Tools.extractFileExtension(fileName))) {
                        val fullUri = FileBrowserLogic.buildSmbUrlWithCredentials(
                            config.server, config.share, fullPath, config.username, config.password, config.port
                        )
                        result.add(fileName to fullUri)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                Log.e("SMBConViewModel", "Error scanning $currentPath", e)
            }
        }

        scanRecursive(cleanPath, 0)
        result
    }
}

// --- 状态枚举 ---


data class SMBConfig(
    val server: String,
    val share: String,
    val path: String,
    val username: String,
    val password: String,
    val port: Int = FileBrowserLogic.DEFAULT_SMB_PORT,
)

data class SMBFileItem(
    val name: String,
    val fullPath: String,
    val isDirectory: Boolean,
    val fileSize: Long = 0L,
    val server: String,
    val share: String,
    val username: String,
    val password: String,
    /** 最后修改时间（毫秒），取不到时为 0；电视端「按时间排序」用 */
    val modified: Long = 0L,
    val port: Int = FileBrowserLogic.DEFAULT_SMB_PORT,
) {
    fun playbackUri(): String =
        FileBrowserLogic.buildSmbUrlWithCredentials(server, share, fullPath, username, password, port)
}
