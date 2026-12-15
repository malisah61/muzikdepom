package com.mehmetalisahin.muzikdepom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mehmetalisahin.muzikdepom.data.Album
import com.mehmetalisahin.muzikdepom.data.Track
import java.util.Locale

/** Sayfanın sol ve sağ boşluğu. Her şey bu çizgiye yaslanır. */
val Edge = 20.dp

/** Kılıf köşesi: gerçek plak kılıfı gibi, neredeyse keskin. */
val SleeveShape: Shape = RoundedCornerShape(3.dp)

private val Turkish: Locale = Locale.forLanguageTag("tr")

fun clock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val hours = total / 3600
    val minutes = total % 3600 / 60
    val seconds = (total % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$seconds" else "$minutes:$seconds"
}

/**
 * Kapak resmi. Resim yoksa ya da hiçbir adresten açılmazsa kaynağın renginde baş harf görünür.
 * [logo] true ise kareye yakın olmayan resim kırpılmaz, açık zemine sığdırılır: radyo logoları genelde yataydır.
 */
@Composable
fun Cover(
    url: String?,
    name: String,
    ink: Color,
    modifier: Modifier = Modifier,
    shape: Shape = SleeveShape,
    letter: TextStyle = Type.section,
    logo: Boolean = false,
    spares: List<String> = emptyList(),
) {
    var attempt by remember(url) { mutableIntStateOf(0) }
    var shown by remember(url) { mutableStateOf(false) }
    var wide by remember(url) { mutableStateOf(false) }
    val source = if (attempt == 0) url else spares.getOrNull(attempt - 1)

    Box(modifier.clip(shape).background(if (shown && logo) Color.White else ink), contentAlignment = Alignment.Center) {
        if (!shown) {
            Text(
                text = name.firstOrNull { it.isLetterOrDigit() }?.toString()?.uppercase(Turkish).orEmpty(),
                style = letter,
                color = Ink.Ground,
            )
        }
        if (source != null) {
            AsyncImage(
                model = source,
                contentDescription = null,
                contentScale = if (wide) ContentScale.Fit else ContentScale.Crop,
                modifier = if (wide) Modifier.fillMaxSize(0.8f) else Modifier.matchParentSize(),
                onSuccess = { state ->
                    val image = state.result.image
                    wide = logo && image.height > 0 && image.width.toFloat() / image.height !in 0.85f..1.18f
                    shown = true
                },
                onError = { if (attempt <= spares.size) attempt++ },
            )
        }
    }
}

/** Biçim bilgi taşır: kare kılıf = parça ve albüm, daire = canlı radyo, yatay = YouTube videosu. */
@Composable
fun TrackCover(track: Track, height: Dp, modifier: Modifier = Modifier, letter: TextStyle = Type.section) {
    when {
        track.isLive -> Cover(track.artwork, track.title, track.source.ink, modifier.size(height), CircleShape, letter, logo = true)
        track.isYouTube -> Cover(track.artwork, track.title, track.source.ink, modifier.height(height).aspectRatio(16f / 9f), SleeveShape, letter)
        else -> Cover(track.artwork, track.title, track.source.ink, modifier.size(height), SleeveShape, letter, spares = track.spareArtwork)
    }
}

@Composable
fun TrackRow(
    track: Track,
    current: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
) {
    Row(
        modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onMore, onLongClickLabel = "Seçenekler")
            .padding(start = Edge, top = 7.dp, bottom = 7.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.height(50.dp)) {
            // Sırt: parçanın kaynağı
            if (!track.isLive) Box(Modifier.fillMaxHeight().width(4.dp).background(track.source.ink))
            TrackCover(track, 50.dp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = Type.title,
                color = if (current) Ink.Mustard else Ink.Cream,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(track.artist, if (track.isYouTube) "YouTube" else "").filter { it.isNotEmpty() }
                    .joinToString(", ").ifEmpty { track.source.label },
                style = Type.meta,
                color = Ink.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (current && playing) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = "Şu an çalıyor", tint = Ink.Mustard, modifier = Modifier.size(20.dp))
        } else if (track.durationMs > 0) {
            Text(clock(track.durationMs), style = Type.time, color = Ink.Muted)
        }
        IconButton(onClick = onMore) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "${track.title} için seçenekler", tint = Ink.Muted)
        }
    }
}

@Composable
fun AlbumRow(album: Album, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Edge, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.height(50.dp)) {
            Box(Modifier.fillMaxHeight().width(4.dp).background(album.source.ink))
            Cover(album.artwork, album.title, album.source.ink, Modifier.size(50.dp), spares = album.spareArtwork)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(album.title, style = Type.title, color = Ink.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(album.artist, if (album.trackCount > 0) "${album.trackCount} parça" else "")
                    .filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { album.source.label },
                style = Type.meta,
                color = Ink.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Yatay raflardaki kare kılıf. */
@Composable
fun SleeveCard(
    title: String,
    subtitle: String,
    artwork: String?,
    ink: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    spares: List<String> = emptyList(),
) {
    Column(modifier.width(140.dp).clickable(onClick = onClick, onClickLabel = "Aç")) {
        Cover(artwork, title, ink, Modifier.size(140.dp), letter = Type.screen, spares = spares)
        Spacer(Modifier.height(9.dp))
        Text(title, style = Type.card, color = Ink.Cream, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (subtitle.isNotEmpty()) {
            Text(subtitle, style = Type.meta, color = Ink.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun RadioDial(track: Track, current: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.width(88.dp).clickable(onClick = onClick, onClickLabel = "Dinle"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TrackCover(track, 80.dp, letter = Type.screen)
        Spacer(Modifier.height(8.dp))
        Text(
            track.title,
            style = Type.meta,
            color = if (current) Ink.Mustard else Ink.Cream,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(start = Edge, end = 8.dp, top = 30.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Type.section, color = Ink.Cream, modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null) {
            Text(
                action,
                style = Type.button,
                color = Ink.Mustard,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

/** Geri okuyla açılan alt sayfaların başlığı. */
@Composable
fun PageTitle(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, actions: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 6.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri", tint = Ink.Cream)
        }
        Text(
            title,
            style = Type.section,
            color = Ink.Cream,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
        )
        actions()
    }
}

@Composable
fun FilledButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, ink: Color = Ink.Mustard, icon: @Composable (() -> Unit)? = null) {
    Row(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ink)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        icon?.invoke()
        Text(text, style = Type.button, color = Ink.Ground, maxLines = 1)
    }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: @Composable (() -> Unit)? = null) {
    Row(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Ink.ShelfHigh)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        icon?.invoke()
        Text(text, style = Type.button, color = Ink.Cream, maxLines = 1)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Ink.Cream else Ink.Shelf)
            .clickable(role = Role.Tab, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Type.card, color = if (selected) Ink.Ground else Ink.Cream, maxLines = 1)
    }
}

/** Yüklenemeyen bölüm: ne oldu, ne yapılabilir. */
@Composable
fun Trouble(reason: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 8.dp)) {
        Text(reason, style = Type.body, color = Ink.Muted)
        if (onRetry != null) {
            Spacer(Modifier.height(10.dp))
            QuietButton("Yeniden dene", onRetry)
        }
    }
}

/** Boş ekran: burada ne olacağını ve nasıl doldurulacağını söyler. */
@Composable
fun Empty(title: String, hint: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 28.dp)) {
        Text(title, style = Type.section, color = Ink.Cream)
        Spacer(Modifier.height(6.dp))
        Text(hint, style = Type.body, color = Ink.Muted)
        Spacer(Modifier.height(18.dp))
        action()
    }
}

@Composable
fun RowSkeleton(count: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        repeat(count) {
            Row(Modifier.padding(horizontal = Edge, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp, 50.dp).background(Ink.Shelf))
                Spacer(Modifier.width(14.dp))
                Column {
                    Box(Modifier.size(190.dp, 13.dp).background(Ink.Shelf))
                    Spacer(Modifier.height(9.dp))
                    Box(Modifier.size(110.dp, 10.dp).background(Ink.Shelf))
                }
            }
        }
    }
}

@Composable
fun SleeveSkeleton(round: Boolean = false) {
    Row(Modifier.padding(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(4) {
            Box(Modifier.size(if (round) 80.dp else 140.dp).clip(if (round) CircleShape else SleeveShape).background(Ink.Shelf))
        }
    }
}

val ShelfPadding = PaddingValues(horizontal = Edge)
