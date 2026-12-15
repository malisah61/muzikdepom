package com.mehmetalisahin.muzikdepom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mehmetalisahin.muzikdepom.data.Track

private enum class Filter(val label: String) { ALL("Hepsi"), YOUTUBE("YouTube"), SONGS("Şarkılar"), RADIOS("Radyolar"), ALBUMS("Albümler") }

@Composable
fun SearchScreen(model: DepoModel) {
    val state by model.search.collectAsStateWithLifecycle()
    val now by model.now.collectAsStateWithLifecycle()
    val shelf by model.shelf.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    val list = rememberLazyListState()
    val focus = LocalFocusManager.current

    // Sonuçlarda gezinirken klavye yer kaplamasın.
    LaunchedEffect(list.isScrollInProgress) { if (list.isScrollInProgress) focus.clearFocus() }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Ara",
            style = Type.screen,
            color = Ink.Cream,
            modifier = Modifier.padding(start = Edge, top = 10.dp).semantics { heading() },
        )
        SearchField(
            text = state.text,
            onChange = model::type,
            onSubmit = {
                focus.clearFocus()
                model.submitSearch()
            },
        )
        when {
            state.ran.isEmpty() -> Suggestions(model, shelf.searches) { query ->
                focus.clearFocus()
                model.submitSearch(query)
            }
            state.linked != null -> LinkResult(state, model)
            else -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Edge, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(Filter.entries) { option -> Chip(option.label, filter == option, { filter = option }) }
                }
                LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 28.dp)) {
                    results(state, filter, now, model)
                }
            }
        }
    }
}

@Composable
private fun SearchField(text: String, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = Edge, vertical = 10.dp)
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Ink.Cream)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = Ink.Ground)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = text,
            onValueChange = onChange,
            singleLine = true,
            textStyle = Type.title.copy(color = Ink.Ground),
            cursorBrush = SolidColor(Ink.Ground),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            modifier = Modifier.weight(1f),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) {
                        Text("Şarkı, sanatçı, radyo ya da YouTube linki", style = Type.body, color = Ink.Ground.copy(alpha = 0.72f), maxLines = 1)
                    }
                    field()
                }
            },
        )
        if (text.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Aramayı temizle", tint = Ink.Ground)
            }
        } else {
            Spacer(Modifier.width(14.dp))
        }
    }
}

@Composable
private fun Suggestions(model: DepoModel, searches: List<String>, onPick: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            YouTubeDoor("YouTube’da gez", "Videoya dokun, çal ya da depona ekle") { model.open(Screen.YouTubePage("")) }
        }
        if (searches.isNotEmpty()) {
            item { SectionTitle("Son aramaların") }
            items(searches, key = { it }) { query ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(query) }.padding(start = Edge, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = Ink.Muted)
                    Text(query, style = Type.title, color = Ink.Cream, modifier = Modifier.weight(1f).padding(horizontal = 14.dp), maxLines = 1)
                    IconButton(onClick = { model.forgetSearch(query) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "“$query” aramasını sil", tint = Ink.Muted)
                    }
                }
            }
        }
        item { SectionTitle("Türler") }
        item {
            FlowRow(
                Modifier.padding(horizontal = Edge),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Genres.forEach { genre -> Chip(genre.name, selected = false, onClick = { model.open(Screen.GenrePage(genre)) }) }
            }
        }
    }
}

/** Uygulama içi YouTube'a açılan kapı. */
@Composable
private fun YouTubeDoor(title: String, hint: String, icon: ImageVector = Icons.Rounded.SmartDisplay, onOpen: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = Edge, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Ink.Shelf)
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Ink.Cream, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = Type.title, color = Ink.Cream, maxLines = 2)
            Text(hint, style = Type.meta, color = Ink.Muted)
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Ink.Muted)
    }
}

@Composable
private fun LinkResult(state: SearchState, model: DepoModel) {
    when (val link = state.linked) {
        null -> Unit
        Load.Busy -> RowSkeleton(1)
        is Load.Failed -> Trouble("Bu bağlantıdan müzik çıkmadı. Herkese açık bir YouTube videosu ya da doğrudan ses dosyası bağlantısı olmalı.", { model.submitSearch() })
        is Load.Ready -> {
            val track = link.value
            Column(Modifier.padding(top = 12.dp)) {
                TrackRow(track, false, { model.play(listOf(track), 0, "Bağlantı") }, { model.sheet = Sheet.ForTrack(track) })
                Spacer(Modifier.height(12.dp))
                Row(Modifier.padding(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledButton("Çal", { model.play(listOf(track), 0, "Bağlantı") })
                    QuietButton("Listeye ekle", { model.sheet = Sheet.AddToList(track) })
                }
            }
        }
    }
}

private fun LazyListScope.results(state: SearchState, filter: Filter, now: Now, model: DepoModel) {
    fun wants(section: Filter) = filter == Filter.ALL || filter == section
    val short = filter == Filter.ALL

    if (wants(Filter.YOUTUBE)) {
        val found = state.youtube
        if (model.playsByName) {
            item(key = "yt-adiyla") {
                YouTubeDoor("“${state.ran}” YouTube Music’te çal", "En uygun şarkı hemen başlar, arka planda da sürer", Icons.Rounded.PlayArrow) {
                    model.playByName(state.ran)
                }
            }
        }
        if (found == null) {
            item(key = "yt-kapi") {
                if (model.hasYouTubeKey) {
                    YouTubeDoor("YouTube’da “${state.ran}” ara", "Sonuçlar burada listelenir") { model.submitSearch(state.ran) }
                } else {
                    YouTubeDoor("YouTube’da “${state.ran}” ara", "Videoya dokun, çal ya da depona ekle") {
                        model.open(Screen.YouTubePage(state.ran))
                    }
                }
            }
        } else {
            trackSection("YouTube", "yt", found, short, now, model) { model.submitSearch(state.ran) }
        }
    }
    if (wants(Filter.SONGS)) {
        trackSection("Arka planda çalan şarkılar", "sarki", state.songs, short, now, model) { model.submitSearch(state.ran) }
    }
    if (wants(Filter.RADIOS)) {
        val quiet = short && (state.radios as? Load.Ready)?.value?.isEmpty() == true
        if (!quiet) trackSection("Radyolar", "radyo", state.radios, short, now, model) { model.submitSearch(state.ran) }
    }
    if (wants(Filter.ALBUMS)) {
        when (val albums = state.albums) {
            null -> Unit
            Load.Busy -> item(key = "album-bekle") { SectionTitle("Albümler ve arşiv"); RowSkeleton(3) }
            is Load.Failed -> if (!short) item(key = "album-hata") { Trouble(albums.reason, { model.submitSearch(state.ran) }) }
            is Load.Ready -> {
                if (albums.value.isNotEmpty()) {
                    item(key = "album-baslik") { SectionTitle("Albümler ve arşiv") }
                    items(albums.value, key = { "album:" + it.id }) { album ->
                        AlbumRow(album, { model.open(Screen.AlbumPage(album)) })
                    }
                } else if (!short) {
                    item(key = "album-yok") { Empty("Albüm bulunamadı", "Başka bir sanatçı ya da grup adı dene.") }
                }
            }
        }
    }
}

private fun LazyListScope.trackSection(
    title: String,
    key: String,
    load: Load<List<Track>>?,
    short: Boolean,
    now: Now,
    model: DepoModel,
    onRetry: () -> Unit,
) {
    when (load) {
        null -> Unit
        Load.Busy -> item(key = "$key-bekle") {
            SectionTitle(title)
            RowSkeleton(if (short) 3 else 6)
        }
        is Load.Failed -> item(key = "$key-hata") {
            SectionTitle(title)
            Trouble(load.reason, onRetry)
        }
        is Load.Ready -> {
            val tracks = load.value
            if (tracks.isEmpty()) {
                item(key = "$key-yok") {
                    SectionTitle(title)
                    Trouble("Burada sonuç çıkmadı. YouTube’da aramayı dene.", null)
                }
                return
            }
            item(key = "$key-baslik") { SectionTitle(title) }
            itemsIndexed(if (short) tracks.take(8) else tracks, key = { _, it -> "$key:" + it.id }) { index, track ->
                TrackRow(
                    track = track,
                    current = now.track?.id == track.id,
                    playing = now.playing,
                    onClick = { model.play(tracks, index, title) },
                    onMore = { model.sheet = Sheet.ForTrack(track) },
                )
            }
        }
    }
}
