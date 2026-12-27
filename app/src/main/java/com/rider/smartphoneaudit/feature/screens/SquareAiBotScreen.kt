package com.rider.smartphoneaudit.feature.screens

import android.graphics.Color as AndroidColor
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@Composable
fun SquareAiBotWidget(modifier: Modifier = Modifier) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var botWebView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    botWebView?.evaluateJavascript("window.pauseBot && window.pauseBot();", null)
                    botWebView?.onPause()
                    botWebView?.pauseTimers()
                }
                Lifecycle.Event.ON_RESUME -> {
                    botWebView?.onResume()
                    botWebView?.resumeTimers()
                    botWebView?.evaluateJavascript("window.resumeBot && window.resumeBot();", null)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            botWebView?.apply {
                evaluateJavascript("window.pauseBot && window.pauseBot();", null)
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            botWebView = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { webContext ->
            WebView(webContext).apply {
                botWebView = this
                setBackgroundColor(AndroidColor.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = android.view.View.OVER_SCROLL_NEVER
                settings.apply {
                    javaScriptEnabled = true
                    javaScriptCanOpenWindowsAutomatically = false
                    domStorageEnabled = false
                    allowFileAccess = true
                    allowContentAccess = false
                    blockNetworkLoads = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    setSupportMultipleWindows(false)
                }
                webViewClient = WebViewClient()
                setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                loadUrl("file:///android_asset/square_ai_bot.html")
            }
        },
        update = { webView ->
            if (botWebView !== webView) botWebView = webView
        }
    )
}
