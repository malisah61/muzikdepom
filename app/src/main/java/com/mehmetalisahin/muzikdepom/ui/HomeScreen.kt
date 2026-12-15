package com.mehmetalisahin.muzikdepom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyHorizontalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mehmetalisahin.muzikdepom.data.Album
import com.mehmetalisahin.muzikdepom.data.ChartSong
import com.mehmetalisahin.muzikdepom.data.RadioGenre
import com.mehmetalisahin.muzikdepom.data.Track

@Composable
fun HomeScreen(model: DepoModel) {
    val now by model.now.collectAsStateWithLifecycle()
    val shelf by model.shelf.collectAsStateWithLifecycle()
    val charts by model.charts.state.collectAsStateWithLifecycle()
    val radios by model.radios.state.collectAsStateWithLifecycle()
    val trending by model.trending.state.collectAsStateWithLifecycle()
    val lists by model.readyLists.state.collectAsStateWithLifecycle()
    val records by model.records.state.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
        item(key = "baslik") {
            Row(
                Modifier.fillMaxWidth().padding(start = Edge, end = 6.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Müzik Depom",
                    style = Type.screen,
                    color = Ink.Cream,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = { model.open(Screen.Settings) }) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Ayarlar", tint = Ink.Muted)
                }
            }
        }

        item(key = "turkce-baslik") { SectionTitle("Türkçe müzik") }
        item(key = "turkce") { TurkishShelf(model) }

        if (shelf.history.isNotEmpty()) {
            item(key = "gecmis-baslik") {
                SectionTitle("Son çaldıkların", action = "Tümü", onAction = { model.open(Screen.History) })
            }
            item(key = "gecmis") {
                RecentShelf(shelf.history.take(12), now) { index -> model.play(shelf.history, index, "Son çaldıkların") }
            }
        }

        item(key = "radyo-baslik") {
            SectionTitle("Türkiye radyoları", action = "Tümü", onAction = { model.open(Screen.Radios()) })
        }
        item(key = "radyo") {
            LoadedShelf(radios, model.radios::load, round = true) { stations ->
                LazyRow(contentPadding = ShelfPadding, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(stations.take(24), key = { _, it -> it.id }) { index, station ->
                        RadioDial(station, now.track?.id == station.id, { model.play(stations, index, "Türkiye radyoları") })
                    }
                }
            }
        }

        item(key = "liste-baslik") { SectionTitle("Türkiye’de en çok dinlenenler") }
        item(key = "liste") {
            LoadedShelf(charts, model.charts::load) { songs -> ChartShelf(songs, model::findOnYouTube) }
        }

        item(key = "plak-baslik") {
            SectionTitle("Taş plaklar", action = "Tümü", onAction = { model.open(Screen.Records) })
        }
        item(key = "plak") {
            LoadedShelf(records, model.records::load) { tracks ->
                TrackShelf(tracks.take(24), now) { index -> model.play(tracks, index, "Taş plaklar") }
            }
        }

        item(key = "haftalik-baslik") { SectionTitle("Dünyada bu hafta") }
        item(key = "haftalik") {
            LoadedShelf(trending, model.trending::load) { tracks ->
                TrackShelf(tracks.take(24), now) { index -> model.play(tracks, index, "Dünyada bu hafta") }
            }
        }

        item(key = "hazir-baslik") { SectionTitle("Hazır listeler") }
        item(key = "hazir") {
            LoadedShelf(lists, model.readyLists::load) { AlbumShelf(it, model) }
        }
    }
}

/** Türkçe müziğin türleri, raftaki plak sırtları gibi. Hepsi ekran kapalıyken de çalar. */
@Composable
private fun TurkishShelf(model: DepoModel) {
    val genres = RadioGenre.music
    LazyHorizontalStaggeredGrid(
        rows = StaggeredGridCells.Fixed(2),
        contentPadding = ShelfPadding,
        horizontalItemSpacing = 6.dp,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.height(126.dp),
    ) {
        items(genres.size + 1) { index ->
            val genre = genres.getOrNull(index)
            Box(
                Modifier
                    .fillMaxHeight()
                    .widthIn(min = 92.dp)
                    .clip(SleeveShape)
                    .background(GenreInks[index % GenreInks.size])
                    .clickable { model.open(if (genre == null) Screen.Records else Screen.Radios(genre)) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(genre?.label ?: "Taş plak", style = Type.rank, color = Ink.Ground, maxLines = 1)
            }
        }
    }
}

private val GenreInks = listOf(Ink.Mustard, Ink.Coral, Ink.Teal, Ink.Sand, Ink.Lilac, Ink.Pistachio, Ink.Coral, Ink.Mustard, Ink.Sand, Ink.Teal, Ink.Pistachio, Ink.Lilac)

@Composable
private fun <T> LoadedShelf(
    state: Load<List<T>>,
    onRetry: () -> Unit,
    round: Boolean = false,
    content: @Composable (List<T>) -> Unit,
) {
    when (state) {
        Load.Busy -> SleeveSkeleton(round)
        is Load.Failed -> Trouble(state.reason, onRetry)
        is Load.Ready -> if (state.value.isEmpty()) Trouble("Şu an burada bir şey yok.", null) else content(state.value)
    }
}

@Composable
private fun RecentShelf(tracks: List<Track>, now: Now, onPlay: (Int) -> Unit) {
    LazyRow(contentPadding = ShelfPadding, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(tracks, key = { _, it -> it.id }) { index, track ->
            Column(Modifier.width(if (track.isYouTube) 142.dp else 88.dp).clickable(onClickLabel = "Çal") { onPlay(index) }) {
                TrackCover(track, 80.dp, letter = Type.screen)
                Spacer(Modifier.height(8.dp))
                Text(
                    track.title,
                    style = Type.meta,
                    color = if (now.track?.id == track.id) Ink.Mustard else Ink.Cream,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TrackShelf(tracks: List<Track>, now: Now, onPlay: (Int) -> Unit) {
    LazyRow(contentPadding = ShelfPadding, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(tracks, key = { _, it -> it.id }) { index, track ->
            SleeveCard(
                title = track.title,
                subtitle = if (now.track?.id == track.id) "Şu an çalıyor" else track.artist,
                artwork = track.artwork,
                ink = track.source.ink,
                onClick = { onPlay(index) },
                spares = track.spareArtwork,
            )
        }
    }
}

@Composable
private fun AlbumShelf(albums: List<Album>, model: DepoModel) {
    LazyRow(contentPadding = ShelfPadding, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(albums, key = { it.id }) { album ->
            SleeveCard(
                title = album.title,
                subtitle = album.artist,
                artwork = album.artwork,
                ink = album.source.ink,
                onClick = { model.open(Screen.AlbumPage(album)) },
                spares = album.spareArtwork,
            )
        }
    }
}

/** Sıralama gerçekten bir sıra olduğu için numaralı. Şarkıya dokununca YouTube'da bulunur. */
@Composable
private fun ChartShelf(songs: List<ChartSong>, onPick: (ChartSong) -> Unit) {
    LazyHorizontalGrid(
        rows = GridCells.Fixed(4),
        contentPadding = ShelfPadding,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.height(256.dp),
    ) {
        items(songs, key = { it.rank }) { song ->
            Row(
                Modifier.width(288.dp).clickable(onClickLabel = "YouTube’da bul") { onPick(song) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(song.artwork, song.title, Ink.Sand, Modifier.size(52.dp))
                Box(Modifier.width(42.dp), contentAlignment = Alignment.Center) {
                    Text("${song.rank}", style = Type.rank, color = Ink.Mustard, textAlign = TextAlign.Center)
                }
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(song.title, style = Type.title, color = Ink.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, style = Type.meta, color = Ink.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
