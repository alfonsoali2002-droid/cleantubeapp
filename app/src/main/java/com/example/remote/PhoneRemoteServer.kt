package com.example.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

data class RemoteStatusSnapshot(
    val title: String,
    val channel: String,
    val videoId: String,
    val isPlaying: Boolean,
    val positionSeconds: Long,
    val durationSeconds: Long,
    val adsBlocked: Int,
    val queueCount: Int
)

sealed interface RemoteCommand {
    data class Search(val query: String) : RemoteCommand
    data class PlayNow(val input: String) : RemoteCommand
    data class Enqueue(val input: String) : RemoteCommand
    data object TogglePlayPause : RemoteCommand
    data class SeekDelta(val seconds: Int) : RemoteCommand
    data object NextVideo : RemoteCommand
    data object ToggleMute : RemoteCommand
    data class DpadKey(val keyName: String, val keyCode: Int) : RemoteCommand
}

class PhoneRemoteServer(
    private val scope: CoroutineScope,
    private val statusProvider: () -> RemoteStatusSnapshot,
    private val onCommand: (RemoteCommand) -> Unit,
    private val onStateChanged: (isRunning: Boolean, url: String?, lastCommand: String?) -> Unit
) {
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    fun start(preferredPort: Int = 8080) {
        if (acceptJob?.isActive == true) return
        acceptJob = scope.launch(Dispatchers.IO) {
            val socket = runCatching { ServerSocket(preferredPort) }.getOrNull()
                ?: runCatching { ServerSocket(0) }.getOrNull()
            if (socket == null) {
                onStateChanged(false, null, "Unable to bind local port")
                return@launch
            }
            serverSocket = socket
            val ip = resolveLocalIpAddress()
            val url = ip?.let { "http://$it:${socket.localPort}" }
            onStateChanged(true, url, null)

            while (isActive && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch(Dispatchers.IO) { handleClient(client) }
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        onStateChanged(false, null, null)
    }

    fun refreshAddress() {
        val socket = serverSocket ?: return
        if (!socket.isClosed) {
            val ip = resolveLocalIpAddress()
            val url = ip?.let { "http://$it:${socket.localPort}" }
            onStateChanged(true, url, null)
        }
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            runCatching {
                sock.soTimeout = 4000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val rawTarget = parts[1]

                var contentLength = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.lowercase().startsWith("content-length:")) {
                        contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                    }
                }

                val body = if (method == "POST" && contentLength in 1..8192) {
                    val buf = CharArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val n = reader.read(buf, read, contentLength - read)
                        if (n <= 0) break
                        read += n
                    }
                    String(buf, 0, read)
                } else {
                    ""
                }

                val path = rawTarget.substringBefore("?")
                val queryParams = parseQuery(rawTarget.substringAfter("?", ""))
                val out = sock.getOutputStream()

                when {
                    path == "/" || path == "/index.html" -> {
                        sendResponse(out, 200, "text/html; charset=utf-8", REMOTE_HTML)
                    }
                    path == "/api/status" -> {
                        val s = statusProvider()
                        val json = JSONObject().apply {
                            put("title", s.title)
                            put("channel", s.channel)
                            put("videoId", s.videoId)
                            put("isPlaying", s.isPlaying)
                            put("position", s.positionSeconds)
                            put("duration", s.durationSeconds)
                            put("adsBlocked", s.adsBlocked)
                            put("queueCount", s.queueCount)
                        }.toString()
                        sendResponse(out, 200, "application/json", json)
                    }
                    path == "/api/command" -> {
                        val payload = if (body.isNotBlank()) {
                            runCatching { JSONObject(body) }.getOrNull()
                        } else null
                        val action = payload?.optString("action")?.takeIf { it.isNotBlank() }
                            ?: queryParams["action"].orEmpty()
                        val value = payload?.optString("value")?.takeIf { it.isNotBlank() }
                            ?: queryParams["value"].orEmpty()
                        dispatchAction(action, value)
                        sendResponse(out, 200, "application/json", """{"ok":true}""")
                    }
                    else -> {
                        sendResponse(out, 404, "text/plain", "Not Found")
                    }
                }
            }
        }
    }

    private fun dispatchAction(action: String, value: String) {
        when (action.lowercase()) {
            "search" -> if (value.isNotBlank()) {
                onCommand(RemoteCommand.Search(value))
                onStateChanged(true, currentUrl(), "Search: $value")
            }
            "play" -> if (value.isNotBlank()) {
                onCommand(RemoteCommand.PlayNow(value))
                onStateChanged(true, currentUrl(), "Play: $value")
            }
            "queue" -> if (value.isNotBlank()) {
                onCommand(RemoteCommand.Enqueue(value))
                onStateChanged(true, currentUrl(), "Queued: $value")
            }
            "toggle" -> {
                onCommand(RemoteCommand.TogglePlayPause)
                onStateChanged(true, currentUrl(), "Play / Pause")
            }
            "seek" -> {
                val sec = value.toIntOrNull() ?: 10
                onCommand(RemoteCommand.SeekDelta(sec))
                onStateChanged(true, currentUrl(), "Seek ${if (sec >= 0) "+$sec" else sec}s")
            }
            "next" -> {
                onCommand(RemoteCommand.NextVideo)
                onStateChanged(true, currentUrl(), "Next in queue")
            }
            "mute" -> {
                onCommand(RemoteCommand.ToggleMute)
                onStateChanged(true, currentUrl(), "Mute toggled")
            }
            "key" -> {
                val (keyName, code) = when (value.lowercase()) {
                    "up" -> "ArrowUp" to 38
                    "down" -> "ArrowDown" to 40
                    "left" -> "ArrowLeft" to 37
                    "right" -> "ArrowRight" to 39
                    "enter", "ok" -> "Enter" to 13
                    "back" -> "Escape" to 27
                    else -> return
                }
                onCommand(RemoteCommand.DpadKey(keyName, code))
                onStateChanged(true, currentUrl(), "Key: $value")
            }
        }
    }

    private fun currentUrl(): String? {
        val port = serverSocket?.localPort ?: return null
        val ip = resolveLocalIpAddress() ?: return null
        return "http://$ip:$port"
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }

    private fun sendResponse(out: OutputStream, status: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val statusText = if (status == 200) "OK" else "Not Found"
        val headers = buildString {
            append("HTTP/1.1 $status $statusText\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    companion object {
        fun resolveLocalIpAddress(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                var fallback: String? = null
                while (interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val host = addr.hostAddress ?: continue
                            if (nif.name.startsWith("wlan") || nif.name.startsWith("eth")) {
                                return host
                            }
                            if (fallback == null) fallback = host
                        }
                    }
                }
                fallback
            }.getOrNull()
        }

        private val REMOTE_HTML = """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1" />
              <title>CleanTube Remote</title>
              <style>
                :root { --bg:#090b0f; --card:#131822; --accent:#ff3b5c; --mint:#2ee59d; --txt:#f3f6fc; --mut:#97a3ba; }
                * { box-sizing:border-box; font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif; }
                body { margin:0; padding:16px; background:var(--bg); color:var(--txt); max-width:480px; margin-inline:auto; }
                .brand { display:flex; align-items:center; justify-content:space-between; margin-bottom:14px; }
                .badge { background:#0d3b2a; color:var(--mint); font-size:12px; padding:4px 10px; border-radius:99px; font-weight:600; }
                .card { background:var(--card); border:1px solid #242d3f; border-radius:18px; padding:14px; margin-bottom:14px; }
                .now-title { font-weight:700; font-size:15px; margin:4px 0; }
                .now-sub { color:var(--mut); font-size:12px; }
                input { width:100%; padding:12px 14px; border-radius:12px; border:1px solid #2e394f; background:#0d1017; color:#fff; font-size:15px; margin-bottom:10px; }
                .row { display:flex; gap:8px; flex-wrap:wrap; }
                button { flex:1; min-height:46px; border:none; border-radius:12px; background:#1e2638; color:var(--txt); font-weight:600; font-size:14px; cursor:pointer; }
                button.primary { background:var(--accent); color:#fff; }
                button.mint { background:#124433; color:var(--mint); }
                button:active { transform:scale(0.97); }
                .dpad { display:grid; grid-template-columns:repeat(3,1fr); gap:8px; margin-top:8px; }
              </style>
            </head>
            <body>
              <div class="brand">
                <h2 style="margin:0;font-size:20px;">CleanTube Remote</h2>
                <span class="badge" id="adsBadge">Ad-Shield On</span>
              </div>
              <div class="card">
                <div class="now-sub">NOW PLAYING</div>
                <div class="now-title" id="nowTitle">Ready on TV</div>
                <div class="now-sub" id="nowMeta">Waiting for playback…</div>
              </div>
              <div class="card">
                <input id="query" placeholder="Search YouTube or paste video link…" />
                <div class="row">
                  <button class="primary" onclick="sendSearch()">Search</button>
                  <button onclick="sendPlay()">Play Link</button>
                  <button class="mint" onclick="sendQueue()">+ Queue</button>
                </div>
              </div>
              <div class="card">
                <div class="row" style="margin-bottom:8px;">
                  <button onclick="cmd('seek','-10')">-10s</button>
                  <button class="primary" onclick="cmd('toggle','')">Play / Pause</button>
                  <button onclick="cmd('seek','10')">+10s</button>
                </div>
                <div class="row">
                  <button onclick="cmd('mute','')">Mute</button>
                  <button onclick="cmd('next','')">Next Queue</button>
                </div>
              </div>
              <div class="card">
                <div class="now-sub" style="margin-bottom:6px;">TV NAVIGATION</div>
                <div class="dpad">
                  <div></div><button onclick="cmd('key','up')">▲</button><div></div>
                  <button onclick="cmd('key','left')">◀</button>
                  <button class="primary" onclick="cmd('key','enter')">OK</button>
                  <button onclick="cmd('key','right')">▶</button>
                  <button onclick="cmd('key','back')">Back</button>
                  <button onclick="cmd('key','down')">▼</button>
                  <div></div>
                </div>
              </div>
              <script>
                function cmd(action, value) {
                  fetch('/api/command', {
                    method:'POST',
                    headers:{'Content-Type':'application/json'},
                    body:JSON.stringify({action:action, value:value})
                  });
                }
                function sendSearch() {
                  var q = document.getElementById('query').value.trim();
                  if (q) cmd('search', q);
                }
                function sendPlay() {
                  var q = document.getElementById('query').value.trim();
                  if (q) cmd('play', q);
                }
                function sendQueue() {
                  var q = document.getElementById('query').value.trim();
                  if (q) cmd('queue', q);
                }
                function poll() {
                  fetch('/api/status').then(r=>r.json()).then(d=>{
                    document.getElementById('nowTitle').textContent = d.title || 'CleanTube Ready';
                    document.getElementById('nowMeta').textContent = (d.channel || 'YouTube TV') + ' • Queue: ' + d.queueCount;
                    document.getElementById('adsBadge').textContent = d.adsBlocked + ' Ads Blocked';
                  }).catch(()=>{});
                }
                poll();
                setInterval(poll, 2500);
              </script>
            </body>
            </html>
        """.trimIndent()
    }
}
