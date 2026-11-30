package com.mochy.music.player

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.webkit.*

/** Pemutar IFrame resmi YouTube di dalam satu WebView. */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class YouTubePlayer(
    context: Context,
    stateCb: (Int) -> Unit, timeCb: (Long, Long) -> Unit, errorCb: (Int) -> Unit
) : WebView(context) {
    init {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = false
        webChromeClient = WebChromeClient()
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                return true
            }
        }
        val main = Handler(Looper.getMainLooper())
        addJavascriptInterface(object {
            @JavascriptInterface fun onState(s: Int) { main.post { stateCb(s) } }
            @JavascriptInterface fun onError(code: Int) { main.post { errorCb(code) } }
            @JavascriptInterface fun onTime(p: Double, d: Double) {
                main.post { timeCb((p * 1000).toLong(), (d * 1000).toLong()) }
            }
        }, "Android")
        val html = context.assets.open("player.html").bufferedReader().use { it.readText() }
        loadDataWithBaseURL("https://com.mochy.music/", html, "text/html", "utf-8", null)
    }
    private fun js(code: String) = evaluateJavascript(code, null)
    fun load(id: String) { if (id.matches(Regex("[\\w-]+"))) js("loadSong('$id')") }
    fun toggle() = js("toggle()")
    fun pause() = js("pause()")
    fun seek(ms: Long) = js("seek(${ms / 1000.0})")
}
