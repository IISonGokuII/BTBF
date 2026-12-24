package com.btbf.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Message
import android.view.View
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream

/** Der WebView samt Einstellungen, Blockern und Zoom. Kennt weder Tasten noch Menüs. */
@SuppressLint("SetJavaScriptEnabled")
class Browser(context: Context, private val store: Store, private val events: Events) {

    interface Events {
        fun onProgress(percent: Int)
        fun onPopupBlocked()
        fun onEnterFullscreen(view: View)
        fun onExitFullscreen()
        fun onCrashed()
    }

    // Wird auch im Netzwerk-Thread gelesen.
    @Volatile private var blockAds = store.blockAds
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    val view = WebView(context).apply {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            setSupportMultipleWindows(true) // neue Fenster landen in onCreateWindow
        }
        webViewClient = Client()
        webChromeClient = Chrome()
    }

    val url: String? get() = view.url?.takeIf { it.startsWith("http") }
    val title: String get() = view.title?.takeIf { it.isNotBlank() } ?: url.orEmpty()

    fun load(url: String) = view.loadUrl(url)

    fun settingsChanged() {
        blockAds = store.blockAds
    }

    fun applyZoom() {
        view.evaluateJavascript("document.documentElement.style.zoom='${store.zoom}%'", null)
    }

    fun exitFullscreen() {
        fullscreenCallback?.onCustomViewHidden()
    }

    /** Hält das laufende Video an oder setzt es fort, auch in iframes derselben Domain. */
    fun togglePlayback() = view.evaluateJavascript(
        """(function(){
            function find(doc){
                var all=[].slice.call(doc.querySelectorAll('video'));
                [].forEach.call(doc.querySelectorAll('iframe'),function(f){
                    try{ if(f.contentDocument) all=all.concat(find(f.contentDocument)); }catch(e){}
                });
                return all;
            }
            var videos=find(document), playing=videos.filter(function(v){return !v.paused;});
            if(playing.length) playing.forEach(function(v){v.pause();});
            else if(videos.length) videos.sort(function(a,b){return b.clientWidth-a.clientWidth;})[0].play();
        })()""", null
    )

    private inner class Client : WebViewClient() {
        // Nur Webadressen laden; intent:, market: usw. ignorieren.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
            request.url.scheme?.lowercase() !in setOf("http", "https", "about", "blob", "data")

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
            if (blockAds && !request.isForMainFrame && AdBlocker.isAd(request.url.host))
                WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            else null

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) = events.onProgress(0)
        override fun onPageCommitVisible(view: WebView, url: String?) = applyZoom()
        override fun onPageFinished(view: WebView, url: String?) {
            applyZoom()
            events.onProgress(100)
        }

        // Fire-TV-Sticks haben wenig Speicher: ohne das hier reißt ein Seitenabsturz die App mit.
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            events.onCrashed()
            return true
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) = events.onProgress(newProgress)

        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, result: Message): Boolean {
            if (store.blockPopups || !isUserGesture) {
                events.onPopupBlocked()
                return false
            }
            // Pop-ups erlaubt: Adresse des neuen Fensters abfangen und in derselben Ansicht öffnen.
            val catcher = WebView(view.context)
            catcher.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(popup: WebView, request: WebResourceRequest): Boolean {
                    if (request.url.scheme?.startsWith("http") == true) load(request.url.toString())
                    popup.post { popup.destroy() }
                    return true
                }
            }
            (result.obj as WebView.WebViewTransport).webView = catcher
            result.sendToTarget()
            return true
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            if (fullscreenCallback != null) return callback.onCustomViewHidden()
            fullscreenCallback = callback
            events.onEnterFullscreen(view)
        }

        override fun onHideCustomView() {
            fullscreenCallback = null
            events.onExitFullscreen()
        }
    }
}
