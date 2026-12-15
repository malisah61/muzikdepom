package com.mehmetalisahin.muzikdepom

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mehmetalisahin.muzikdepom.ui.DepoModel
import com.mehmetalisahin.muzikdepom.ui.DepoScreen
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val model: DepoModel by viewModels()
    private var inPip by mutableStateOf(false)

    private val pipButtons = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getIntExtra(PIP_BUTTON, 0)) {
                PIP_TOGGLE -> depo.stage.toggle()
                PIP_NEXT -> depo.hub.next()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clear = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(clear, clear)
        setContent { DepoScreen(model, inPip) }

        ContextCompat.registerReceiver(this, pipButtons, IntentFilter(PIP_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        if (savedInstanceState == null) handle(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                depo.stage.state.map { it.playing to (it.track != null) }
                    .distinctUntilChanged()
                    .collect { updatePip() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let(model::openShared)
        } else if (intent.getBooleanExtra(OPEN_PLAYER, false)) {
            model.openPlayer()
        }
    }

    override fun onStart() {
        super.onStart()
        depo.hub.connect()
        // Servis henüz bağlanmamış olabilir; sahne görünürlüğü ondan bağımsız bilinsin.
        depo.stage.visible = true
        depo.queue?.backOnScreen()
    }

    override fun onStop() {
        val screenOff = getSystemService<PowerManager>()?.isInteractive == false
        depo.queue?.leftScreen(screenOff)
        depo.stage.visible = false
        depo.stage.pause()
        depo.hub.disconnectSoon()
        super.onStop()
    }

    override fun onDestroy() {
        unregisterReceiver(pipButtons)
        super.onDestroy()
    }

    // ---- Küçük pencere: YouTube çalarken başka uygulamaya geçilince video köşede sürer.

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && depo.stage.isPlaying) {
            runCatching { enterPictureInPictureMode(pipParams()) }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    private fun updatePip() {
        runCatching { setPictureInPictureParams(pipParams()) }
    }

    private fun pipParams(): PictureInPictureParams {
        val playing = depo.stage.isPlaying
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(
                listOf(
                    if (playing) pipButton(PIP_TOGGLE, R.drawable.ic_duraklat, "Duraklat")
                    else pipButton(PIP_TOGGLE, R.drawable.ic_cal, "Çal"),
                    pipButton(PIP_NEXT, R.drawable.ic_sonraki, "Sonraki"),
                ),
            )
        model.stageBounds?.let { area ->
            builder.setSourceRectHint(Rect(area.left.toInt(), area.top.toInt(), area.right.toInt(), area.bottom.toInt()))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(playing)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun pipButton(code: Int, icon: Int, label: String): RemoteAction {
        val intent = Intent(PIP_ACTION).setPackage(packageName).putExtra(PIP_BUTTON, code)
        val pending = PendingIntent.getBroadcast(
            this, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return RemoteAction(Icon.createWithResource(this, icon), label, label, pending)
    }

    companion object {
        const val OPEN_PLAYER = "oynaticiyi_ac"
        private const val PIP_ACTION = "com.mehmetalisahin.muzikdepom.KUCUK_PENCERE"
        private const val PIP_BUTTON = "dugme"
        private const val PIP_TOGGLE = 1
        private const val PIP_NEXT = 2
    }
}
