package org.mz.mzdkplayer.tool.server

import fi.iki.elonen.NanoHTTPD
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class RemoteProtocol(val addressExample: String) {
    SMB("192.168.1.2"),
    FTP("192.168.1.8"),
    NFS("192.168.1.4"),
    WebDAV("http://192.168.1.4:5006/dav/"),
    HTTP("http://192.168.1.4:81"),
}

// 加上这个注解，即使代码混淆了，JSON 解析依然能匹配到正确的字段名
data class RemoteConfig(
    @SerializedName("ip") val ip: String? = null,
    @SerializedName("username") val username: String? = null,
    @SerializedName("password") val password: String? = null,
    @SerializedName("port") val port: String? = null,
    @SerializedName("shareName") val shareName: String? = null,
    @SerializedName("aliasName") val aliasName: String? = null
)

class RemoteInputServer(
    port: Int,
    private val protocol: RemoteProtocol,
    private val onReceive: (RemoteConfig) -> Unit
) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        if (session.method == Method.POST) {
            return try {
                val files = HashMap<String, String>()
                // 这一步是必须的，否则无法读取 POST 的内容
                session.parseBody(files)

                // 手机端直接 fetch 发送的是 JSON 字符串，通常在 "postData" 键里
                val json = files["postData"]

                if (json.isNullOrBlank()) {
                    return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "Empty Data")
                }

                // 解析
                val config = Gson().fromJson(json, RemoteConfig::class.java)

                CoroutineScope(Dispatchers.Main).launch {
                    onReceive(config)
                }

                // 返回给手机端的响应头，允许跨域（如果是调试环境）
                val response = newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, "success")
                response.addHeader("Access-Control-Allow-Origin", "*")
                response
            } catch (e: Exception) {
                e.printStackTrace()
                // 将详细错误发回手机，方便调试
                newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Server Error: ${e.message}")
            }
        }
        // 返回给手机的 HTML 页面
        return newFixedLengthResponse(Response.Status.OK, MIME_HTML, getHtmlPage())
    }

    private fun getHtmlPage(): String {
        val accent = when (protocol) {
            RemoteProtocol.SMB -> "#72d0ff"
            RemoteProtocol.FTP -> "#ffc471"
            RemoteProtocol.NFS -> "#98d19b"
            RemoteProtocol.WebDAV -> "#ce91da"
            RemoteProtocol.HTTP -> "#82c3fa"
        }
        fun portField(example: String, sendEmpty: Boolean = false) = """
            <label for="port" class="port">端口
                <input id="port" type="number" inputmode="numeric" min="1" max="65535"
                       placeholder="$example" ${if (sendEmpty) "data-send-empty" else ""}>
            </label>"""

        val (port, hint) = when (protocol) {
            RemoteProtocol.SMB -> portField("默认 445", sendEmpty = true) to "端口留空将使用默认值 445。"
            RemoteProtocol.FTP -> portField("例如 21") to "端口留空将保留电视上的值。"
            else -> "" to "发送后，请在电视上确认并保存。"
        }
        fun pathField(label: String, example: String) = """
            <label for="shareName">$label
                <input id="shareName" autocapitalize="none" spellcheck="false" placeholder="例如 $example">
            </label>"""

        val path = when (protocol) {
            RemoteProtocol.SMB -> pathField("共享名称", "Movies")
            RemoteProtocol.FTP -> pathField("起始目录", "/movies")
            RemoteProtocol.NFS -> pathField("导出路径", "/volume1/media")
            RemoteProtocol.HTTP -> pathField("共享路径", "/movies")
            RemoteProtocol.WebDAV -> ""
        }
        val login = when (protocol) {
            RemoteProtocol.NFS, RemoteProtocol.HTTP -> ""
            else -> """
                <label for="username">用户名
                    <input id="username" autocapitalize="none" spellcheck="false" placeholder="服务器账号">
                </label>
                <label for="password">密码
                    <input id="password" type="password" placeholder="请输入密码">
                </label>"""
        }
        return """
            <!DOCTYPE html>
            <html lang="zh-CN">
            <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="theme-color" content="#111116">
                <title>$protocol 连接设置 · MzDKPlayer</title>
                <style>
                    :root { color-scheme: dark; --accent: $accent; }
                    * { box-sizing: border-box; }
                    body {
                        margin: 0; padding: 24px 16px; background: #111116; color: #fff8f0;
                        font: 16px/1.5 system-ui, sans-serif;
                    }
                    main { max-width: 480px; margin: auto; }
                    header, .address, button { display: flex; align-items: center; gap: 12px; }
                    header { margin: 0 0 20px; }
                    header svg { flex: none; padding: 10px; border-radius: 14px; color: var(--accent); background: ${accent}20; }
                    h1 { font-size: 22px; margin: 0; }
                    p { margin: 4px 0 0; color: #b4b4c2; font-size: 14px; }
                    .fields {
                        display: grid; gap: 14px; padding: 18px; border: 1px solid #31313c;
                        border-radius: 20px; background: #1b1b22;
                    }
                    label { display: block; min-width: 0; color: #e1dfeb; font-size: 14px; font-weight: 500; }
                    label:focus-within { color: var(--accent); }
                    .address label { flex: 1; }
                    .address .port { flex: 0 0 100px; }
                    input, button { width: 100%; font: inherit; font-size: 16px; border-radius: 11px; }
                    input {
                        display: block; margin-top: 6px; padding: 10px 12px;
                        border: 1px solid #3d3d49; background: #111116; color: #fff8f0;
                    }
                    input::placeholder { color: #9696a7; }
                    input:focus { outline: none; border-color: var(--accent); box-shadow: 0 0 0 3px ${accent}25; }
                    button {
                        justify-content: center; margin-top: 20px; padding: 14px; border: none;
                        background: var(--accent); color: #092330; font-weight: 650; cursor: pointer;
                    }
                    button:active { filter: brightness(1.16); }
                    #status { margin-top: 12px; text-align: center; }
                    #status.success { color: #84e1b7; }
                    #status.error { color: #ff9898; }
                    @media (max-width: 359px) {
                        body { padding: 16px 12px; }
                        .fields { padding: 14px; }
                        .address { flex-wrap: wrap; }
                        .address label { flex-basis: 148px; }
                        .address .port { flex-grow: 1; }
                    }
                </style>
            </head>
            <body>
                <main>
                    <header>
                        <svg aria-hidden="true" width="48" height="48" viewBox="0 0 24 24" fill="none"
                             stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
                            <rect x="2" y="4" width="20" height="14" rx="3"/>
                            <path d="M8 21h8M12 18v3"/>
                        </svg>
                        <div>
                            <h1>$protocol 连接设置</h1>
                            <p>$hint</p>
                        </div>
                    </header>
                    <div class="fields">
                        <div class="address">
                            <label for="ip">${if (protocol == RemoteProtocol.WebDAV) "完整 WebDAV 地址" else "服务器地址"}
                                <input id="ip" inputmode="url" autocapitalize="none" spellcheck="false"
                                       placeholder="${protocol.addressExample}">
                            </label>
                            $port
                        </div>
                        $path
                        $login
                        <label for="aliasName">连接别名
                            <input id="aliasName" placeholder="例如 家庭影院">
                        </label>
                    </div>
                    <button type="button" onclick="send()">发送到电视</button>
                    <p id="status" role="status"></p>
                </main>
                <script>
                    function send() {
                        const statusEl = document.getElementById('status');
                        const data = {};
                        document.querySelectorAll('.fields input').forEach(field => {
                            if (field.value || field.hasAttribute('data-send-empty')) data[field.id] = field.value;
                        });
                        statusEl.innerText = '正在发送…';
                        statusEl.className = '';

                        fetch('/', {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json; charset=UTF-8' },
                            body: JSON.stringify(data)
                        }).then(res => {
                            if (res.ok) {
                                statusEl.innerText = '已发送，请在电视上确认并保存。';
                                statusEl.className = 'success';
                            } else {
                                statusEl.innerText = '发送失败，请重新扫描电视上的二维码。';
                                statusEl.className = 'error';
                            }
                        }).catch(() => {
                            statusEl.innerText = '无法连接电视，请检查手机和电视是否在同一局域网。';
                            statusEl.className = 'error';
                        });
                    }
                </script>
            </body>
            </html>
        """.trimIndent()
    }
}

