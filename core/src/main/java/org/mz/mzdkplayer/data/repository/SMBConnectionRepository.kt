package org.mz.mzdkplayer.data.repository

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.mz.mzdkplayer.data.model.SMBConnection
import org.mz.mzdkplayer.tool.logic.FileBrowserLogic

class SMBConnectionRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("smb_connections_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    // 保存所有连接
    fun saveConnections(connections: List<SMBConnection>) {
        prefs.edit { putString("connections", gson.toJson(connections)) }
    }

    // 获取所有连接
    fun getConnections(): List<SMBConnection> {
        return try {
            val json = prefs.getString("connections", null)
            if (!json.isNullOrEmpty()) {
                val loadedConnections = gson.fromJson<List<SMBConnection>>(json, object : TypeToken<List<SMBConnection>>() {}.type)

                loadedConnections.map { it.normalized() }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.e("SMBConnectionRepository", "解析连接列表失败", e)
            emptyList()
        }
    }

    // 添加新连接
    fun addConnection(connection: SMBConnection) {
        val current = getConnections().toMutableList()
        current.add(connection.normalized())
        saveConnections(current)
    }

    // 删除连接
    fun deleteConnection(id: String) {
        saveConnections(getConnections().filter { it.id != id })
    }

    // 根据 ID 查找连接
    fun getConnectionById(id: String): SMBConnection? {
        return getConnections().find { it.id == id }
    }

    // 更新已存在的连接
    fun updateConnection(connection: SMBConnection) {
        val current = getConnections().toMutableList()
        val safeConnection = connection.normalized()
        val index = current.indexOfFirst { it.id == safeConnection.id }
        if (index >= 0) {
            current[index] = safeConnection
            saveConnections(current)
        } else {
            Log.w("SMBConnectionRepository", "尝试更新一个不存在的连接 ID: ${safeConnection.id}")
        }
    }

    private fun SMBConnection.normalized() = copy(
        name = name ?: "未命名连接",
        ip = ip ?: "未知IP",
        username = username ?: "未知用户",
        password = password ?: "",
        shareName = shareName?.let(FileBrowserLogic::normalizeSmbShareName) ?: "未知路径",
    )
}
