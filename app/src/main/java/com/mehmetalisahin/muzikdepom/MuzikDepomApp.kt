package com.mehmetalisahin.muzikdepom

import android.app.Application
import android.content.Context
import com.mehmetalisahin.muzikdepom.data.Archive
import com.mehmetalisahin.muzikdepom.data.Audius
import com.mehmetalisahin.muzikdepom.data.Charts
import com.mehmetalisahin.muzikdepom.data.Http
import com.mehmetalisahin.muzikdepom.data.Kept
import com.mehmetalisahin.muzikdepom.data.Library
import com.mehmetalisahin.muzikdepom.data.Openverse
import com.mehmetalisahin.muzikdepom.data.QueueStore
import com.mehmetalisahin.muzikdepom.data.RadioBrowser
import com.mehmetalisahin.muzikdepom.data.Settings
import com.mehmetalisahin.muzikdepom.data.USER_AGENT
import com.mehmetalisahin.muzikdepom.data.YouTube
import com.mehmetalisahin.muzikdepom.player.PlayerHub
import com.mehmetalisahin.muzikdepom.player.QueuePlayer
import com.mehmetalisahin.muzikdepom.player.YouTubeApps
import com.mehmetalisahin.muzikdepom.player.YouTubeStage
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

class MuzikDepomApp : Application() {
    lateinit var depo: Depo
        private set

    override fun onCreate() {
        super.onCreate()
        depo = Depo(this)
    }
}

val Context.depo: Depo get() = (applicationContext as MuzikDepomApp).depo

/** Uygulamanın tek örnekli parçaları: kaynaklar, kütüphane ve oynatıcı. */
class Depo(app: Application) {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
        }
        .build()

    val streamClient: OkHttpClient = client.newBuilder().readTimeout(30, TimeUnit.SECONDS).build()

    val http = Http(client)
    val settings = Settings(app)
    val audius = Audius(http)
    val openverse = Openverse(http)
    val archive = Archive(http)
    val radio = RadioBrowser(http)
    val charts = Charts(http)
    val youtube = YouTube(http) { settings.youtubeKey.value }
    val kept = Kept(File(app.cacheDir, "raflar"))

    val library = Library(File(app.filesDir, "depo.json"), scope)
    val queueStore = QueueStore(File(app.filesDir, "sira.json"), scope)

    val stage = YouTubeStage()
    val youtubeApps = YouTubeApps(app)
    val hub = PlayerHub(app, this)

    /** Servis ayaktayken dolu; arayüz YouTube ile arka plan arasındaki geçişi buradan yönetir. */
    var queue: QueuePlayer? = null
}
