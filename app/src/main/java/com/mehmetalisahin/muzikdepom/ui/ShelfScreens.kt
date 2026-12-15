package com.mehmetalisahin.muzikdepom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mehmetalisahin.muzikdepom.data.Album
import com.mehmetalisahin.muzikdepom.data.RadioGenre
import com.mehmetalisahin.muzikdepom.data.Track

/** Depom: her liste üst üste duran bir plağın sırtı. Parça arttıkça sırt kalınlaşır. */
@Composable
fun ShelfScreen(model: DepoModel) {
    val shelf by model.shelf.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = Edge, end = 6.dp, top = 10.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Depom", style = Type.screen, color = Ink.Cream, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton(onClick = { model.nameDialog = NameDialog() }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Yeni liste", tint = Ink.Cream)
                }
            }
        }
        item { Spine("Beğenilenler", shelf.likedSongs.size, Ink.Mustard) { model.open(Screen.Liked) } }
        item { Spine("Radyolarım", shelf.stations.size, Ink.Coral) { model.open(Screen.Stations) } }
        itemsIndexed(shelf.playlists, key = { _, it -> it.id }) { index, list ->
            Spine(list.name, list.tracks.size, Ink.Spines[index % Ink.Spines.size]) { model.open(Screen.ListPage(list.id)) }
        }
        if (shelf.history.isNotEmpty()) {
            item { Spine("Son çaldıkların", shelf.history.size, Ink.ShelfHigh, Ink.Cream) { model.open(Screen.History) } }
        }
        item {
            Column(Modifier.padding(horizontal = Edge, vertical = 24.dp)) {
                Text(
                    if (shelf.playlists.isEmpty()) "Kendi listeni yap. Bir şarkının yanındaki üç noktadan ekleyebilirsin."
                    else "YouTube’da bir videoda Paylaş’a basıp Müzik Depom’u seçersen o şarkı da buraya eklenir.",
                    style = Type.body,
                    color = Ink.Muted,
                )
                Spacer(Modifier.height(16.dp))
                QuietButton("Yeni liste", { model.nameDialog = NameDialog() }, icon = {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Ink.Cream, modifier = Modifier.size(20.dp))
                })
            }
        }
    }
}

@Composable
private fun Spine(name: String, count: Int, ink: Color, text: Color = Ink.Ground, onClick: () -> Unit) {
    val thickness = (58 + minOf(count, 40) * 0.8f).dp
    Row(
        Modifier
            .padding(bottom = 3.dp)
            .fillMaxWidth()
            .heightIn(min = thickness)
            .background(ink)
            .clickable(onClick = onClick, onClickLabel = "Aç")
            .padding(horizontal = Edge, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = Type.spine, color = text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(if (count == 0) "boş" else "$count", style = Type.title, color = text)
    }
}

@Composable
fun LikedPage(model: DepoModel) {
    val shelf by model.shelf.collectAsStateWithLifecycle()
    TrackPage(
        model = model,
        title = "Beğenilenler",
        tracks = shelf.likedSongs,
        empty = { Empty("Henüz beğendiğin şarkı yok", "Çalan şarkıda kalbe dokun, burada birikir.") { QuietButton("Şarkı ara", { model.openTab(Screen.Search) }) } },
    )
}

@Composable
fun StationsPage(model: DepoModel) {
    val shelf by model.shelf.collectAsStateWithLifecycle()
    TrackPage(
        model = model,
        title = "Radyolarım",
        tracks = shelf.stations,
        shuffle = false,
        empty = { Empty("Henüz radyo eklemedin", "Dinlediğin radyoda kalbe dokun, burada birikir.") { QuietButton("Radyolara bak", { model.open(Screen.Radios()) }) } },
    )
}

@Composable
fun HistoryPage(model: DepoModel) {
    val shelf by model.shelf.collectAsStateWithLifecycle()
    TrackPage(
        model = model,
        title = "Son çaldıkların",
        tracks = shelf.history,
        shuffle = false,
        actions = {
            if (shelf.history.isNotEmpty()) {
                IconButton(onClick = model::clearHistory) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Geçmişi temizle", tint = Ink.Muted)
                }
            }
        },
        empty = { Empty("Henüz bir şey çalmadın", "Çaldıkların burada sıralanır.") },
    )
}

@Composable
fun PlaylistPage(model: DepoModel, listId: String) {
    val shelf by model.shelf.collectAsStateWithLifecycle()
    val list = shelf.playlist(listId) ?: return
    var confirm by remember { mutableStateOf(false) }

    TrackPage(
        model = model,
        title = list.name,
        tracks = list.tracks,
        listId = list.id,
        actions = {
            IconButton(onClick = { model.nameDialog = NameDialog(list.id, list.name) }) {
                Icon(Icons.Rounded.Edit, contentDescription = "Listenin adını değiştir", tint = Ink.Muted)
            }
            IconButton(onClick = { confirm = true }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Listeyi sil", tint = Ink.Muted)
            }
        },
        empty = { Empty("Bu liste boş", "Bir şarkının yanındaki üç noktaya dokunup “Listeye ekle”yi seç.") { QuietButton("Şarkı ara", { model.openTab(Screen.Search) }) } },
    )

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("“${list.name}” silinsin mi?") },
            text = { Text("Listedeki ${list.tracks.size} parça listeyle birlikte gider. Beğenilenlerin etkilenmez.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    model.deleteList(list.id)
                }) { Text("Sil", color = Ink.Coral) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Vazgeç") } },
        )
    }
}

/** Parça listesi sayfası: başlık, Çal ve Karıştır, parçalar. */
@Composable
fun TrackPage(
    model: DepoModel,
    title: String,
    tracks: List<Track>,
    listId: String? = null,
    shuffle: Boolean = true,
    actions: @Composable () -> Unit = {},
    header: @Composable () -> Unit = {},
    empty: @Composable () -> Unit,
) {
    val now by model.now.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        PageTitle(title, model::back, actions = actions)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item(key = "ust") { header() }
            if (tracks.isEmpty()) {
                item(key = "bos") { empty() }
                return@LazyColumn
            }
            if (shuffle) {
                item(key = "dugmeler") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledButton("Çal", { model.play(tracks, 0, title) }, Modifier.weight(1f), icon = {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Ink.Ground)
                        })
                        QuietButton("Karıştır", { model.shuffle(tracks, title) }, Modifier.weight(1f), icon = {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Ink.Cream, modifier = Modifier.size(20.dp))
                        })
                    }
                }
            }
            itemsIndexed(tracks, key = { _, it -> it.id }) { index, track ->
                TrackRow(
                    track = track,
                    current = now.track?.id == track.id,
                    playing = now.playing,
                    onClick = { model.play(tracks, index, title) },
                    onMore = { model.sheet = Sheet.ForTrack(track, listId) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
fun AlbumPage(model: DepoModel, album: Album) {
    val loader = remember(album.id) { model.album(album) }
    LaunchedEffect(loader) { loader.load() }
    val state by loader.state.collectAsStateWithLifecycle()
    LoadedTrackPage(model, album.title, state, loader::load) {
        Row(Modifier.padding(start = Edge, end = Edge, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(album.artwork, album.title, album.source.ink, Modifier.size(112.dp), letter = Type.screen, spares = album.spareArtwork)
            Column(Modifier.padding(start = 16.dp)) {
                Text(album.title, style = Type.title, color = Ink.Cream, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (album.artist.isNotEmpty()) {
                    Text(album.artist, style = Type.meta, color = Ink.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text(album.source.label, style = Type.meta, color = album.source.ink)
            }
        }
    }
}

@Composable
fun GenrePage(model: DepoModel, genre: Genre) {
    val loader = remember(genre.code) { model.genre(genre) }
    LaunchedEffect(loader) { loader.load() }
    val state by loader.state.collectAsStateWithLifecycle()
    LoadedTrackPage(model, genre.name, state, loader::load)
}

@Composable
private fun LoadedTrackPage(
    model: DepoModel,
    title: String,
    state: Load<List<Track>>,
    onRetry: () -> Unit,
    header: @Composable () -> Unit = {},
) {
    TrackPage(
        model = model,
        title = title,
        tracks = (state as? Load.Ready)?.value.orEmpty(),
        header = header,
        empty = {
            when (state) {
                Load.Busy -> RowSkeleton(7)
                is Load.Failed -> Trouble(state.reason, onRetry)
                is Load.Ready -> Empty("Burada çalınacak parça yok", "Bu kayıtta dinlenebilir ses dosyası bulunamadı.")
            }
        },
    )
}

@Composable
fun RadiosPage(model: DepoModel, start: RadioGenre?) {
    var chosen by rememberSaveable { mutableStateOf(start?.name) }
    val state by model.radios.state.collectAsStateWithLifecycle()
    val now by model.now.collectAsStateWithLifecycle()
    val genre = RadioGenre.entries.find { it.name == chosen }
    val title = genre?.label ?: "Türkiye radyoları"

    Column(Modifier.fillMaxSize()) {
        PageTitle(title, model::back)
        val chips = rememberLazyListState(initialFirstVisibleItemIndex = start?.let { it.ordinal + 1 } ?: 0)
        LazyRow(
            state = chips,
            contentPadding = PaddingValues(horizontal = Edge, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Chip("Hepsi", genre == null, { chosen = null }) }
            items(RadioGenre.entries) { option -> Chip(option.label, genre == option, { chosen = option.name }) }
        }
        when (val radios = state) {
            Load.Busy -> RowSkeleton(8)
            is Load.Failed -> Trouble(radios.reason, model.radios::load)
            is Load.Ready -> {
                val shown = remember(radios, genre) { if (genre == null) radios.value else radios.value.filter { genre.name in it.genres } }
                val list = remember(genre) { LazyListState() }
                LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 28.dp)) {
                    if (shown.isEmpty()) item { Empty("Bu türde radyo yok", "Başka bir tür seç.") }
                    itemsIndexed(shown, key = { _, it -> it.id }) { index, station ->
                        TrackRow(
                            track = station,
                            current = now.track?.id == station.id,
                            playing = now.playing,
                            onClick = { model.play(shown, index, title) },
                            onMore = { model.sheet = Sheet.ForTrack(station) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecordsPage(model: DepoModel) {
    val state by model.records.state.collectAsStateWithLifecycle()
    LoadedTrackPage(model, "Taş plaklar", state, model.records::load) {
        Text(
            "Safiye Ayla’dan Hafız Burhan’a, Internet Archive’daki Türkçe taş plak kayıtları.",
            style = Type.body,
            color = Ink.Muted,
            modifier = Modifier.padding(horizontal = Edge, vertical = 4.dp),
        )
    }
}
