package com.mehmetalisahin.muzikdepom.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mehmetalisahin.muzikdepom.data.YouTube
import com.mehmetalisahin.muzikdepom.player.YouTubeStage
import kotlin.math.roundToInt

/** Resmî YouTube oynatıcısını ekranda kendisine ayrılan yere oturtur. Üstüne hiçbir şey çizilmez. */
@Composable
fun StageView(stage: YouTubeStage, bounds: Rect?, fill: Boolean, shown: Boolean) {
    if (bounds == null && !fill) return
    val density = LocalDensity.current
    val place = if (fill || bounds == null) {
        Modifier.fillMaxSize()
    } else {
        with(density) {
            Modifier
                // Duraklatılmış video kaldığı yeri unutmasın diye silinmez, ekranın dışında bekler.
                .offset { if (shown) IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt()) else IntOffset(-20_000, 0) }
                .size(bounds.width.toDp(), bounds.height.toDp())
        }
    }
    AndroidView(factory = stage::createView, modifier = place, onRelease = stage::releaseView)
}

/**
 * Uygulama içi YouTube: sitenin kendisi. Videoya dokununca video burada açılmaz,
 * çal ya da depona ekle seçenekleri çıkar.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePage(model: DepoModel, query: String) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }

    BackHandler(enabled = !model.playerOpen) {
        val view = web
        if (view != null && view.canGoBack()) view.goBack() else model.back()
    }

    Column(Modifier.fillMaxSize()) {
        PageTitle("YouTube", model::back)
        Text(
            "Şarkıya dokun, çal ya da depona ekle.",
            style = Type.meta,
            color = Ink.Muted,
            modifier = Modifier.padding(start = Edge, end = Edge, bottom = 8.dp),
        )
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = Ink.Mustard,
                    trackColor = Ink.Shelf,
                )
            }
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(AndroidColor.parseColor("#22152A"))
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView, newProgress: Int) {
                            progress = newProgress
                        }
                    }
                    webViewClient = PickVideo { link -> model.openShared(link) }
                    // Oturum açılmamış YouTube ana sayfası boş gelir; gezmek için yeni şarkılarla başla.
                    loadUrl(YouTube.searchPage(query.ifBlank { "yeni çıkan türkçe şarkılar" }))
                    web = this
                }
            },
            onRelease = {
                web = null
                it.stopLoading()
                it.destroy()
            },
        )
    }
}

/** Sitede bir videoya gidildiğini fark eder, sayfayı geri alır ve videoyu uygulamaya verir. */
private class PickVideo(private val onPick: (String) -> Unit) : WebViewClient() {

    private var last = ""

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        if (!request.isForMainFrame) return false
        val url = request.url
        if (url.scheme != "https" && url.scheme != "http") return true
        if (YouTube.parse(url.toString())?.videoId != null) {
            onPick(url.toString())
            return true
        }
        val host = url.host.orEmpty()
        val inside = host.endsWith("youtube.com") || host.endsWith("google.com") || host.endsWith("google.com.tr") || host.endsWith("gstatic.com")
        if (inside) return false
        runCatching { view.context.startActivity(Intent(Intent.ACTION_VIEW, url)) }
        return true
    }

    // YouTube sayfa yenilemeden gezdirdiği için tıklanan video burada görünür.
    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        val picked = YouTube.parse(url)?.videoId
        if (picked == null) {
            last = ""
            return
        }
        if (picked == last) return
        last = picked
        view.stopLoading()
        if (view.canGoBack()) view.goBack()
        onPick("https://www.youtube.com/watch?v=$picked")
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean = true
}
