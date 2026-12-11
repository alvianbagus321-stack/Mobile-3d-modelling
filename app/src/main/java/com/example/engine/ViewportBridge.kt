package com.example.engine

import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.example.data.CommandEnvelope
import java.nio.charset.StandardCharsets

/**
 * Safe Kotlin <-> JS bridge bound into WebView as window.MeshForgeBridge.
 * Outbound JSON envelopes are Base64-encoded UTF-8 to avoid JS string escaping issues.
 */
class ViewportBridge(
    private val commandBus: SceneCommandBus
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var attachedWebView: WebView? = null

    fun attachWebView(webView: WebView) {
        attachedWebView = webView
        commandBus.attachTransport { envelope ->
            sendEnvelopeToJs(envelope)
        }
    }

    fun detachWebView() {
        attachedWebView = null
        commandBus.detachTransport()
    }

    private fun sendEnvelopeToJs(envelope: CommandEnvelope) {
        val webView = attachedWebView ?: return
        val encoded = Base64.encodeToString(
            envelope.toJsonString().toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP
        )
        val script = "window.__meshforgeDispatchBase64 && window.__meshforgeDispatchBase64('$encoded');"
        mainHandler.post {
            if (attachedWebView === webView) {
                webView.evaluateJavascript(script, null)
            }
        }
    }

    @JavascriptInterface
    fun postCommandResult(jsonPayload: String) {
        commandBus.onJsCommandResult(jsonPayload)
    }

    @JavascriptInterface
    fun postEngineEvent(jsonPayload: String) {
        commandBus.onJsEngineEvent(jsonPayload)
    }

    companion object {
        const val JS_INTERFACE_NAME = "MeshForgeBridge"
    }
}
