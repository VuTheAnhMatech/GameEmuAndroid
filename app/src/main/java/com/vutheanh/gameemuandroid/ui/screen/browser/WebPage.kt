package com.vutheanh.gameemuandroid.ui.screen.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.usecase.webHost
import com.vutheanh.gameemuandroid.ui.components.AppButton
import com.vutheanh.gameemuandroid.utils.downloadRequest

private class PageSession(private val model: BrowserViewModel) {
    var browser by mutableStateOf<WebView?>(null)
    var loading by mutableIntStateOf(0)
    var terminated by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var back by mutableStateOf(false)
    var forward by mutableStateOf(false)
    var navigation = -1L

    private val client = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()
            if (webHost(url) == null) return true
            if (!request.isForMainFrame || request.method != "GET") return false
            val file = downloadRequest(url, null, -1) ?: return false
            model.offer(file)
            return true
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            if (browser !== view) return
            if (webHost(url) == null) {
                view.stopLoading()
                failed = true
                return
            }
            failed = false
            model.current(url)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            if (browser !== view) return
            back = view.canGoBack()
            forward = view.canGoForward()
            model.current(url)
        }

        override fun onPageFinished(view: WebView, url: String) {
            if (browser !== view || view.url != url) return
            back = view.canGoBack()
            forward = view.canGoForward()
            if (!failed) model.record(url, view.title)
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) failed = true
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (request.isForMainFrame && response.statusCode >= 400) failed = true
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            if (browser === view) {
                browser = null
                navigation = -1L
                back = false
                forward = false
                terminated = true
                failed = true
            }
            return true
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun attach(view: WebView) {
        browser = view
        view.settings.apply {
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            safeBrowsingEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            // Modern sites require scripts. No native interface is exposed to pages.
            javaScriptEnabled = true
            domStorageEnabled = true
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, false)
        view.webViewClient = client
        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) { loading = newProgress }
        }
        view.setDownloadListener { url, _, disposition, _, size ->
            model.offer(downloadRequest(url, disposition, size))
        }
    }

    fun release(view: WebView) {
        if (browser === view) {
            browser = null
            view.stopLoading()
            view.setDownloadListener(null)
            view.webChromeClient = null
        }
        view.destroy()
    }
}

@Composable
internal fun WebPage(state: BrowserUiState, model: BrowserViewModel) {
    val session = remember(model) { PageSession(model) }
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val page = state.page ?: return
    fun back() {
        focus.clearFocus()
        if (session.back) session.browser?.goBack() else model.start()
    }
    fun reload() {
        session.failed = false
        if (session.terminated) session.terminated = false else session.browser?.reload()
    }
    BackHandler { back() }
    LifecycleResumeEffect(session.browser) {
        val view = session.browser
        view?.onResume()
        onPauseOrDispose { if (session.browser === view) view?.onPause() }
    }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(model::start) {
                Icon(painterResource(R.drawable.ic_home), stringResource(R.string.browser_home))
            }
            Box(Modifier.weight(1f)) {
                AddressField(state.query, model::edit, compact = true) { focus.clearFocus(); model.open(it) }
            }
            IconButton(::reload) {
                Icon(painterResource(R.drawable.ic_reload), stringResource(R.string.browser_reload))
            }
        }
        if (state.historyPaused) Text(stringResource(R.string.browser_paused),
            Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary)
        if (!session.failed && session.loading in 1..99) {
            LinearProgressIndicator({ session.loading / 100f }, Modifier.fillMaxWidth())
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (!session.terminated) AndroidView(
                factory = { WebView(it).also(session::attach) },
                modifier = Modifier.fillMaxSize(),
                onRelease = session::release,
                update = { view ->
                    if (session.navigation != state.navigation) {
                        session.navigation = state.navigation
                        view.loadUrl(page)
                    }
                }
            )
            if (session.failed) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                        Text(stringResource(R.string.browser_error))
                        AppButton(stringResource(R.string.browser_retry), ::reload, showArrow = false)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(::back) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
            IconButton({ session.browser?.goForward() }, enabled = session.forward) {
                Icon(painterResource(R.drawable.ic_forward), stringResource(R.string.browser_forward))
            }
            IconButton({
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText(null, page))
            }) { Icon(painterResource(R.drawable.ic_copy), stringResource(R.string.browser_copy)) }
            BrowserActions(state, model::panel)
        }
    }
}
