package com.mehmetalisahin.muzikdepom.player

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.mehmetalisahin.muzikdepom.BuildConfig
import com.mehmetalisahin.muzikdepom.data.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * YouTube'un resmî gömülü oynatıcısı (IFrame Player API).
 *
 * Kurallar: oynatıcı ekranda görünürken çalar, üstüne bir şey çizilmez, sesi ayrılmaz, reklamlarına dokunulmaz.
 */
class YouTubeStage {

    data class State(
        val track: Track? = null,
        /** Kullanıcı çalmasını istiyor; yüklenirken ve reklam sırasında da true. */
        val wanted: Boolean = false,
        val playing: Boolean = false,
        val loading: Boolean = false,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        val problem: Problem? = null,
    )

    enum class Problem { NOT_ALLOWED, NOT_FOUND, OTHER }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    var wanted: Boolean
        get() = _state.value.wanted
        private set(value) = _state.update { it.copy(wanted = value) }

    /** Uygulama (veya küçük penceresi) şu an ekranda mı? */
    var visible = false

    val isPlaying: Boolean get() = _state.value.playing

    var onEnded: () -> Unit = {}

    private val main = Handler(Looper.getMainLooper())
    private var web: WebView? = null
    private var pageReady = false

    fun play(track: Track) {
        val current = _state.value
        if (current.track?.id == track.id && current.problem == null) {
            wanted = true
            run("cal()")
            return
        }
        _state.value = State(track = track, wanted = true, loading = true, durationMs = track.durationMs)
        if (pageReady) run("yukle('${track.stream}', 0)")
    }

    fun resume() {
        if (_state.value.track == null) return
        wanted = true
        run("cal()")
    }

    fun pause() {
        wanted = false
        run("dur()")
    }

    fun toggle() = if (_state.value.playing) pause() else resume()

    fun restart() {
        seekTo(0L)
        resume()
    }

    fun seekTo(positionMs: Long) {
        _state.update { it.copy(positionMs = positionMs) }
        run("git(${positionMs / 1000.0})")
    }

    /** Sahneyi boşaltır; ekrandaki oynatıcı kalkar. */
    fun stop() {
        _state.value = State()
    }

    private fun fail(problem: Problem) =
        _state.update { it.copy(wanted = false, playing = false, loading = false, problem = problem) }

    private fun run(script: String) {
        if (pageReady) web?.evaluateJavascript(script, null)
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun createView(context: Context): WebView {
        val view = WebView(context)
        pageReady = false
        web = view
        view.setBackgroundColor(Color.BLACK)
        view.isVerticalScrollBarEnabled = false
        view.isHorizontalScrollBarEnabled = false
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
        view.webChromeClient = WebChromeClient()
        view.webViewClient = object : WebViewClient() {
            // Oynatıcıdaki "YouTube'da izle" gibi bağlantılar dışarıda açılır.
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                runCatching { view.context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                return true
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                if (web === view) {
                    pageReady = false
                    fail(Problem.OTHER)
                }
                return true
            }
        }
        view.addJavascriptInterface(Bridge(view), "Depo")
        val page = if (BuildConfig.SAHTE_YOUTUBE) {
            context.assets.open("sahte-oynatici.html").use { it.readBytes().decodeToString() }
        } else {
            PAGE
        }
        view.loadDataWithBaseURL(ORIGIN, page, "text/html", "utf-8", null)
        return view
    }

    fun releaseView(view: WebView) {
        if (web === view) {
            web = null
            pageReady = false
        }
        view.stopLoading()
        view.destroy()
    }

    /** Sayfadaki oynatıcıdan gelen haberler. Arka plan iş parçacığında çağrılır, ana iş parçacığına taşınır. */
    inner class Bridge(private val owner: WebView) {

        private fun post(action: () -> Unit) = main.post { if (web === owner) action() }

        @JavascriptInterface
        fun hazir() {
            post {
                pageReady = true
                val track = _state.value.track ?: return@post
                run(if (wanted) "yukle('${track.stream}', 0)" else "hazirla('${track.stream}', 0)")
            }
        }

        @JavascriptInterface
        fun durum(code: Int) {
            post {
                Log.i(TAG, "YouTube durumu: $code")
                when (code) {
                    ENDED -> {
                        _state.update { it.copy(playing = false, loading = false) }
                        if (wanted) onEnded()
                    }
                    PLAYING -> {
                        wanted = true
                        _state.update { it.copy(playing = true, loading = false, problem = null) }
                    }
                    PAUSED -> {
                        wanted = false
                        _state.update { it.copy(playing = false, loading = false) }
                    }
                    BUFFERING -> _state.update { it.copy(loading = true) }
                }
            }
        }

        @JavascriptInterface
        fun zaman(position: Double, duration: Double) {
            post {
                _state.update {
                    it.copy(
                        positionMs = (position * 1000).toLong(),
                        durationMs = if (duration > 0) (duration * 1000).toLong() else it.durationMs,
                    )
                }
            }
        }

        @JavascriptInterface
        fun hata(code: Int) {
            post {
                Log.w(TAG, "YouTube oynatıcısı hata verdi: $code")
                fail(
                    when (code) {
                        101, 150 -> Problem.NOT_ALLOWED
                        2, 100 -> Problem.NOT_FOUND
                        else -> Problem.OTHER
                    },
                )
            }
        }
    }

    private companion object {
        const val TAG = "MuzikDepom"
        const val ENDED = 0
        const val PLAYING = 1
        const val PAUSED = 2
        const val BUFFERING = 3

        /** YouTube gömülü oynatıcıdan uygulamanın kimliğini bu biçimde ister (Referer). */
        const val ORIGIN = "https://${BuildConfig.APPLICATION_ID}"

        val PAGE = """
            <!DOCTYPE html>
            <html lang="tr">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <meta name="referrer" content="strict-origin-when-cross-origin">
            <style>html,body{margin:0;height:100%;background:#000;overflow:hidden}#sahne{width:100%;height:100%;border:0}</style>
            </head>
            <body>
            <div id="sahne"></div>
            <script>
            var oynatici = null, saat = null;
            function onYouTubeIframeAPIReady() {
              oynatici = new YT.Player('sahne', {
                width: '100%', height: '100%',
                playerVars: { playsinline: 1, rel: 0, fs: 0, hl: 'tr', origin: '$ORIGIN', widget_referrer: '$ORIGIN' },
                events: {
                  onReady: function () { Depo.hazir(); },
                  onStateChange: function (e) {
                    Depo.durum(e.data);
                    if (e.data === 1) { if (!saat) saat = setInterval(bildir, 500); }
                    else { bildir(); clearInterval(saat); saat = null; }
                  },
                  onError: function (e) { Depo.hata(e.data); }
                }
              });
            }
            function bildir() {
              if (oynatici && oynatici.getCurrentTime) Depo.zaman(oynatici.getCurrentTime() || 0, oynatici.getDuration() || 0);
            }
            function yukle(id, saniye) { oynatici.loadVideoById(id, saniye); }
            function hazirla(id, saniye) { oynatici.cueVideoById(id, saniye); }
            function cal() { oynatici.playVideo(); }
            function dur() { oynatici.pauseVideo(); }
            function git(saniye) { oynatici.seekTo(saniye, true); setTimeout(bildir, 200); }
            </script>
            <script src="https://www.youtube.com/iframe_api"></script>
            </body>
            </html>
        """.trimIndent()
    }
}
