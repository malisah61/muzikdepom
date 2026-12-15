package com.mehmetalisahin.muzikdepom.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Uygulamanın tamamı: sayfa, mini oynatıcı, alt çubuk ve üste açılan oynatıcı. */
@Composable
fun DepoScreen(model: DepoModel, inPip: Boolean, onShrink: () -> Unit) {
    DepoTheme {
        val now by model.now.collectAsStateWithLifecycle()
        val stage by model.stagePlace.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }

        LaunchedEffect(Unit) {
            model.hub.messages.collect { message ->
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(message, duration = SnackbarDuration.Short)
            }
        }
        // Bildirimden açılınca sıra bir an sonra gelir; oynatıcı o zaman görünür.
        val playerShown = model.playerOpen && now.track != null
        // Sayfalarda gezinirken video yalnızca çalıyorken altta yer kaplar; duraklayınca mini oynatıcı yeter.
        val docked = stage.open && stage.wanted && !playerShown

        BackHandler(enabled = model.canGoBack && !playerShown) { model.back() }
        // YouTube çalarken uygulamadan geri tuşuyla çıkılırsa da video küçük pencerede sürsün.
        BackHandler(enabled = !model.canGoBack && docked) { onShrink() }

        // Video çalarken ekran kendiliğinden kapanmasın: kapanırsa YouTube susar.
        val view = LocalView.current
        val awake = stage.open && stage.wanted
        DisposableEffect(awake) {
            view.keepScreenOn = awake
            onDispose { view.keepScreenOn = false }
        }

        CompositionLocalProvider(LocalContentColor provides Ink.Cream) {
        Box(Modifier.fillMaxSize().background(Ink.Ground)) {
            // Oynatıcı açıkken arkada kalan sayfa ekran okuyucuya okunmaz.
            Column(Modifier.fillMaxSize().statusBarsPadding().then(if (playerShown) Modifier.clearAndSetSemantics {} else Modifier)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    CurrentScreen(model)
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter)) { data ->
                        Snackbar(data, containerColor = Ink.Cream, contentColor = Ink.Ground)
                    }
                }
                // YouTube çalarken sayfalar arasında gezinilebilsin diye videoya altta yer ayrılır.
                if (docked) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black)
                            .onGloballyPositioned { if (!playerShown) model.stageBounds = it.boundsInRoot() },
                    )
                }
                if (now.track != null) MiniPlayer(model, now)
                BottomBar(model)
            }

            AnimatedVisibility(
                visible = playerShown,
                enter = slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it },
                exit = slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { it },
            ) {
                BackHandler(enabled = playerShown) { model.closePlayer() }
                PlayerScreen(model)
            }

            // Karartılmış ekran: video görünür kalır, geri kalan her yer siyah. Oynatıcının üstüne bir şey çizilmez.
            if (model.dimmed) {
                Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {}, contentAlignment = Alignment.BottomCenter) {
                    Text(
                        "Dokununca ekran açılır",
                        style = Type.meta,
                        color = Ink.Muted,
                        modifier = Modifier.navigationBarsPadding().padding(bottom = 40.dp),
                    )
                }
            }

            if (stage.open) StageView(model.stage, model.stageBounds, fill = inPip, shown = docked || playerShown)
            if (!inPip) Sheets(model)
            BackHandler(enabled = model.dimmed) { model.dimmed = false }
        }
        }
    }
}

@Composable
private fun CurrentScreen(model: DepoModel) {
    val saved = rememberSaveableStateHolder()
    val screen = model.screen
    saved.SaveableStateProvider(screen.key) {
        when (screen) {
            Screen.Home -> HomeScreen(model)
            Screen.Search -> SearchScreen(model)
            Screen.Shelf -> ShelfScreen(model)
            Screen.Liked -> LikedPage(model)
            Screen.Stations -> StationsPage(model)
            Screen.History -> HistoryPage(model)
            Screen.Records -> RecordsPage(model)
            Screen.Settings -> SettingsScreen(model)
            is Screen.Radios -> RadiosPage(model, screen.genre)
            is Screen.ListPage -> PlaylistPage(model, screen.id)
            is Screen.AlbumPage -> AlbumPage(model, screen.album)
            is Screen.GenrePage -> GenrePage(model, screen.genre)
            is Screen.YouTubePage -> YouTubePage(model, screen.query)
        }
    }
}

@Composable
private fun MiniPlayer(model: DepoModel, now: Now) {
    val track = now.track ?: return
    val position = rememberPosition(model, track.id)
    val fraction = if (now.durationMs > 0 && !track.isLive) (position.toFloat() / now.durationMs).coerceIn(0f, 1f) else 0f
    Row(
        Modifier
            .fillMaxWidth()
            .height(66.dp)
            .background(Ink.Shelf)
            .drawBehind {
                drawRect(Ink.ShelfHigh, size = Size(size.width, 2.dp.toPx()))
                drawRect(Ink.Mustard, size = Size(size.width * fraction, 2.dp.toPx()))
            }
            .clickable(onClickLabel = "Oynatıcıyı aç", onClick = model::openPlayer)
            .padding(start = Edge, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackCover(track, 44.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(now.onAir ?: track.title, style = Type.card, color = Ink.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (now.onAir != null) track.title else track.artist.ifEmpty { track.source.label },
                style = Type.meta,
                color = Ink.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PlayButton(now, 44.dp, model.hub::toggle)
        IconButton(onClick = model.hub::next) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Sonraki", tint = Ink.Cream, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun BottomBar(model: DepoModel) {
    Row(
        Modifier.fillMaxWidth().background(Ink.Ground).navigationBarsPadding().height(60.dp).selectableGroup(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        BarItem(Icons.Rounded.Home, "Ana sayfa", model.tab == Screen.Home, Modifier.weight(1f)) { model.openTab(Screen.Home) }
        BarItem(Icons.Rounded.Search, "Ara", model.tab == Screen.Search, Modifier.weight(1f)) { model.openTab(Screen.Search) }
        BarItem(Icons.Rounded.Album, "Depom", model.tab == Screen.Shelf, Modifier.weight(1f)) { model.openTab(Screen.Shelf) }
    }
}

@Composable
private fun BarItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (selected) Ink.Mustard else Ink.Muted
    Column(
        modifier.fillMaxHeight().selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(25.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, style = Type.tab, color = ink)
    }
}
