package com.mehmetalisahin.muzikdepom.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import com.mehmetalisahin.muzikdepom.data.Track
import com.mehmetalisahin.muzikdepom.player.Sleep
import com.mehmetalisahin.muzikdepom.player.YouTubeStage
import kotlinx.coroutines.delay

/** [read] değerini aralıklarla yeniler; uygulama ekranda değilken durur, pil harcamaz. */
@Composable
private fun rememberTicking(every: Long, key: Any?, read: () -> Long): Long {
    val owner = LocalLifecycleOwner.current
    val value by produceState(read(), key) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = read()
                delay(every)
            }
        }
    }
    return value
}

@Composable
fun rememberPosition(model: DepoModel, trackId: String?): Long = rememberTicking(400, trackId, model.hub::positionMs)

@Composable
fun PlayerScreen(model: DepoModel) {
    val now by model.now.collectAsStateWithLifecycle()
    val sleep by model.hub.sleep.collectAsStateWithLifecycle()
    val track = now.track ?: return
    val focus = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.clearFocus() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink.Ground)
            // Arkadaki sayfaya dokunuş geçmesin.
            .pointerInput(Unit) {}
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = model::closePlayer) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Oynatıcıyı küçült", tint = Ink.Cream, modifier = Modifier.size(30.dp))
            }
            Text(
                now.from.ifEmpty { track.source.label },
                style = Type.card,
                color = Ink.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            )
            IconButton(onClick = { model.sheet = Sheet.ForTrack(track) }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Seçenekler", tint = Ink.Cream)
            }
        }

        if (track.isYouTube) {
            VideoPlace(model, now, track)
            Spacer(Modifier.weight(0.4f))
        } else {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                if (track.isLive) RadioFace(track) else Sleeve(track, spinning = now.playing)
            }
        }

        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    now.onAir ?: track.title,
                    style = Type.playing,
                    color = Ink.Cream,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (now.onAir != null) track.title else track.artist.ifEmpty { track.source.label },
                    style = Type.title,
                    color = Ink.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { model.toggleLike(track) }) {
                Icon(
                    if (now.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (now.liked) "Beğenilenlerden çıkar" else "Beğen",
                    tint = if (now.liked) Ink.Coral else Ink.Cream,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        if (track.isLive) LiveLine(now) else SeekLine(model, now, track)
        Controls(model, now, track)

        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            FootButton(Icons.Rounded.Bedtime, sleepLabel(sleep), active = sleep != null) { model.sheet = Sheet.SleepTimer }
            if (track.isYouTube) FootButton(Icons.Rounded.BrightnessLow, "Karart", active = false) { model.dimmed = true }
            FootButton(Icons.AutoMirrored.Rounded.QueueMusic, if (now.upcoming.isEmpty()) "Sıra" else "Sırada ${now.upcoming.size}", active = false) {
                model.sheet = Sheet.Queue
            }
        }
    }
}

@Composable
private fun sleepLabel(sleep: Sleep?): String = when (sleep) {
    null -> "Uyku"
    Sleep.EndOfTrack -> "Parça bitince"
    is Sleep.At -> clock(rememberTicking(1_000, sleep) { sleepLeft(sleep) })
}

private fun sleepLeft(sleep: Sleep.At): Long =
    (sleep.elapsedRealtime - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)

/**
 * Kılıf ve plak. Müzik başlayınca plak kılıftan çıkar ve döner, duraklayınca kılıfına girer:
 * çalıp çalmadığı uzaktan da belli olur.
 */
@Composable
private fun Sleeve(track: Track, spinning: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
        val side: Dp = minOf(maxWidth * 0.78f, maxHeight)
        val disc = side * 0.95f
        val out by animateDpAsState(
            targetValue = if (spinning) side * 0.27f else side * 0.04f,
            animationSpec = tween(650, easing = FastOutSlowInEasing),
            label = "plak",
        )
        val angle = remember { Animatable(0f) }
        LaunchedEffect(spinning) {
            // Sistemde animasyonlar kapalıysa plak dönmez.
            val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
            if (!spinning || scale == 0f) return@LaunchedEffect
            while (true) {
                angle.animateTo(angle.value + 360f, tween(3600, easing = LinearEasing))
                angle.snapTo(angle.value % 360f)
            }
        }
        Box(Modifier.size(width = side * 1.28f, height = side)) {
            Disc(
                label = track.source.ink,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = side - disc + out)
                    .size(disc)
                    .graphicsLayer { rotationZ = angle.value },
            )
            Cover(track.artwork, track.title, track.source.ink, Modifier.size(side), letter = Type.screen, spares = track.spareArtwork)
        }
    }
}

@Composable
private fun Disc(label: Color, modifier: Modifier) {
    Canvas(modifier) {
        val radius = size.minDimension / 2f
        drawCircle(Color(0xFF0E0812), radius)
        // Oluklar
        for (step in 0..7) {
            drawCircle(Color.White.copy(alpha = 0.07f), radius * (0.95f - step * 0.07f), style = Stroke(width = 1.dp.toPx()))
        }
        // Dönüşü belli eden ışık
        rotate(28f) {
            drawArc(
                Color.White.copy(alpha = 0.10f), startAngle = -9f, sweepAngle = 18f, useCenter = true,
                topLeft = Offset(center.x - radius * 0.95f, center.y - radius * 0.95f), size = Size(radius * 1.9f, radius * 1.9f),
            )
        }
        drawCircle(label, radius * 0.34f)
        drawCircle(Ink.Ground, radius * 0.25f, center.copy(y = center.y), style = Stroke(width = 1.5.dp.toPx()))
        drawRect(Ink.Ground, Offset(center.x - radius * 0.12f, center.y - radius * 0.19f), Size(radius * 0.24f, radius * 0.045f))
        drawCircle(Ink.Ground, radius * 0.035f)
    }
}

@Composable
private fun RadioFace(track: Track) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
        val side = minOf(maxWidth * 0.78f, maxHeight)
        TrackCover(track, side, letter = Type.screen)
    }
}

/** YouTube oynatıcısının yeri. Oynatıcının kendisi [DepoScreen] içinde, bu kutunun üstüne oturur. */
@Composable
private fun VideoPlace(model: DepoModel, now: Now, track: Track) {
    val video by model.stage.state.collectAsStateWithLifecycle()
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
            .onGloballyPositioned { if (model.playerOpen) model.stageBounds = it.boundsInRoot() },
        contentAlignment = Alignment.Center,
    ) {
        if (video.track?.id != track.id || video.problem != null) {
            Cover(track.artwork, track.title, track.source.ink, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
        }
    }
    if (now.problem != null) VideoProblem(model, now.problem, track)
}

@Composable
private fun VideoProblem(model: DepoModel, problem: YouTubeStage.Problem, track: Track) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(
            when (problem) {
                YouTubeStage.Problem.NOT_ALLOWED -> "YouTube bu videonun uygulama içinde çalmasına izin vermedi."
                YouTubeStage.Problem.NOT_FOUND -> "Video kaldırılmış ya da gizlenmiş."
                YouTubeStage.Problem.OTHER -> "YouTube oynatıcısı açılamadı. Bağlantını kontrol edip yeniden dene."
            },
            style = Type.body,
            color = Ink.Cream,
        )
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (problem != YouTubeStage.Problem.NOT_FOUND) FilledButton("Yeniden dene", { model.stage.play(track) })
            QuietButton("YouTube’da aç", { openPage(context, track.page) })
        }
    }
}

@Composable
private fun LiveLine(now: Now) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(if (now.playing) Ink.Coral else Ink.Muted))
        Text(
            when {
                now.loading -> "Yayına bağlanıyor"
                now.playing -> "Canlı yayın"
                else -> "Duraklatıldı"
            },
            style = Type.title,
            color = if (now.playing) Ink.Coral else Ink.Muted,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

@Composable
private fun SeekLine(model: DepoModel, now: Now, track: Track) {
    val position = rememberPosition(model, track.id)
    var drag by remember(track.id) { mutableStateOf<Float?>(null) }
    val length = now.durationMs.coerceAtLeast(1L)
    val fraction = drag ?: (position.toFloat() / length).coerceIn(0f, 1f)

    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Slider(
            value = fraction,
            onValueChange = { drag = it },
            onValueChangeFinished = {
                drag?.let { model.hub.seekTo((it * length).toLong()) }
                drag = null
            },
            enabled = now.durationMs > 0,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Parçanın neresinde" },
            thumb = { Box(Modifier.size(16.dp).clip(CircleShape).background(Ink.Mustard)) },
            track = {
                Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                    val y = size.height / 2
                    drawLine(Ink.ShelfHigh, Offset(0f, y), Offset(size.width, y), strokeWidth = size.height)
                    drawLine(Ink.Mustard, Offset(0f, y), Offset(size.width * fraction, y), strokeWidth = size.height)
                }
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(clock((fraction * length).toLong().takeIf { now.durationMs > 0 } ?: position), style = Type.time, color = Ink.Muted)
            Text(if (now.durationMs > 0) clock(now.durationMs) else "", style = Type.time, color = Ink.Muted)
        }
    }
}

@Composable
private fun Controls(model: DepoModel, now: Now, track: Track) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = model.hub::toggleShuffle) {
            Icon(Icons.Rounded.Shuffle, contentDescription = if (now.shuffle) "Karışık çalmayı kapat" else "Karışık çal", tint = if (now.shuffle) Ink.Mustard else Ink.Muted)
        }
        IconButton(onClick = model.hub::previous, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Önceki", tint = Ink.Cream, modifier = Modifier.size(38.dp))
        }
        PlayButton(now, 72.dp, model.hub::toggle)
        IconButton(onClick = model.hub::next, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Sonraki", tint = Ink.Cream, modifier = Modifier.size(38.dp))
        }
        IconButton(onClick = model.hub::cycleRepeat) {
            Icon(
                if (now.repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = when (now.repeat) {
                    Player.REPEAT_MODE_OFF -> "Listeyi tekrarla"
                    Player.REPEAT_MODE_ALL -> "Bu parçayı tekrarla"
                    else -> "Tekrarı kapat"
                },
                tint = if (now.repeat == Player.REPEAT_MODE_OFF) Ink.Muted else Ink.Mustard,
            )
        }
    }
}

@Composable
fun PlayButton(now: Now, size: Dp, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Ink.Mustard)
            .clickable(role = Role.Button, onClickLabel = if (now.playing) "Duraklat" else "Çal", onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        if (now.loading) {
            CircularProgressIndicator(Modifier.size(size * 0.42f), color = Ink.Ground, strokeWidth = 3.dp)
        } else {
            Icon(
                if (now.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (now.playing) "Duraklat" else "Çal",
                tint = Ink.Ground,
                modifier = Modifier.size(size * 0.56f),
            )
        }
    }
}

@Composable
private fun FootButton(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (active) Ink.Mustard else Ink.Muted, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = Type.card, color = if (active) Ink.Mustard else Ink.Muted)
    }
}
