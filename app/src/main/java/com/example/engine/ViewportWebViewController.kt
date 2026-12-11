package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import com.example.mods.ModRepository

/**
 * Builds and configures the offline Three.js WebGL2 WebView backed by WebViewAssetLoader
 * serving local assets from https://appassets.androidplatform.net/assets/ and external user mods
 * from https://appassets.androidplatform.net/user_mods/.
 */
class ViewportWebViewController(
    private val bridge: ViewportBridge
) {
    @SuppressLint("SetJavaScriptEnabled")
    fun createWebView(context: Context): WebView {
        val userModsDir = ModRepository.getExternalModsRoot(context)
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .addPathHandler(
                "/user_mods/",
                WebViewAssetLoader.InternalStoragePathHandler(context, userModsDir)
            )
            .build()

        return WebView(context).apply {
            setBackgroundColor(Color.parseColor("#14161A"))
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            overScrollMode = View.OVER_SCROLL_NEVER
            isHorizontalScrollBarEnabled = false
            isVerticalScrollBarEnabled = false

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_NO_CACHE
                builtInZoomControls = false
                displayZoomControls = false
                useWideViewPort = true
                loadWithOverviewMode = true
                mediaPlaybackRequiresUserGesture = false
            }

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    return assetLoader.shouldInterceptRequest(request.url)
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean {
                    val host = request.url.host
                    return host != ASSET_DOMAIN
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                    Log.d(
                        TAG,
                        "[WebGL:${consoleMessage.messageLevel()}] ${consoleMessage.message()} (${consoleMessage.lineNumber()})"
                    )
                    return true
                }
            }

            addJavascriptInterface(bridge, ViewportBridge.JS_INTERFACE_NAME)
            bridge.attachWebView(this)
            loadUrl(VIEWPORT_ENTRY_URL)
        }
    }

    fun release(webView: WebView) {
        bridge.detachWebView()
        webView.removeJavascriptInterface(ViewportBridge.JS_INTERFACE_NAME)
        webView.stopLoading()
        webView.destroy()
    }

    companion object {
        private const val TAG = "MeshForgeViewport"
        private const val ASSET_DOMAIN = "appassets.androidplatform.net"
        const val VIEWPORT_ENTRY_URL = "https://appassets.androidplatform.net/assets/engine/index.html"
    }
}
