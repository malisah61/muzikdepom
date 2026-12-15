package com.mehmetalisahin.muzikdepom.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mehmetalisahin.muzikdepom.data.Source
import com.mehmetalisahin.muzikdepom.data.Track
import com.mehmetalisahin.muzikdepom.data.YouTubePlace
import com.mehmetalisahin.muzikdepom.player.Sleep

fun openPage(context: Context, page: String?) {
    if (page == null) return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, page.toUri())) }
}

/** Alttan açılan bütün pencereler ve ad soran kutu. */
@Composable
fun Sheets(model: DepoModel) {
    val sheet = model.sheet
    if (sheet != null) {
        ModalBottomSheet(
            onDismissRequest = { model.sheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Ink.Shelf,
            contentColor = Ink.Cream,
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            dragHandle = { Box(Modifier.padding(vertical = 12.dp).size(36.dp, 4.dp).background(Ink.Muted, CircleShape)) },
        ) {
            when (sheet) {
                is Sheet.ForTrack -> TrackSheet(model, sheet)
                is Sheet.AddToList -> AddToListSheet(model, sheet.track)
                Sheet.Queue -> QueueSheet(model)
                Sheet.SleepTimer -> SleepSheet(model)
            }
        }
    }
    model.nameDialog?.let { NameBox(model, it) }
    if (model.youtubeQuestion != null) YouTubePlaceBox(model)
}

@Composable
private fun TrackSheet(model: DepoModel, sheet: Sheet.ForTrack) {
    val track = sheet.track
    val shelf by model.shelf.collectAsStateWithLifecycle()
    val place by model.settings.youtubePlace.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val liked = shelf.isLiked(track.id)
    val elsewhere = track.isYouTube && place != null && place != YouTubePlace.HERE
    val close = { model.sheet = null }

    Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        Row(Modifier.padding(start = Edge, end = Edge, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TrackCover(track, 56.dp)
            Column(Modifier.padding(start = 14.dp)) {
                Text(track.title, style = Type.title, color = Ink.Cream, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    track.artist.ifEmpty { track.source.label },
                    style = Type.meta, color = Ink.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Action(Icons.Rounded.PlayArrow, if (track.isLive) "Dinle" else "Çal") { close(); model.play(listOf(track), 0, track.source.label) }
        if (elsewhere) {
            Action(Icons.Rounded.SmartDisplay, "Burada izle") { close(); model.playHere(listOf(track), 0, track.source.label) }
        }
        Action(
            if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            when {
                track.isLive -> if (liked) "Radyolarımdan çıkar" else "Radyolarıma ekle"
                else -> if (liked) "Beğenilenlerden çıkar" else "Beğen"
            },
            tint = if (liked) Ink.Coral else Ink.Cream,
        ) { close(); model.toggleLike(track) }
        Action(Icons.AutoMirrored.Rounded.PlaylistAdd, "Listeye ekle") { model.sheet = Sheet.AddToList(track) }
        if (!track.isLive && !elsewhere) {
            Action(Icons.Rounded.SkipNext, "Sıradaki yap") { close(); model.hub.playNext(track) }
            Action(Icons.AutoMirrored.Rounded.QueueMusic, "Sıranın sonuna ekle") { close(); model.hub.addToQueue(track) }
        }
        sheet.listId?.let { listId ->
            Action(Icons.Rounded.KeyboardArrowUp, "Listede yukarı taşı") { model.moveInList(listId, track, -1) }
            Action(Icons.Rounded.KeyboardArrowDown, "Listede aşağı taşı") { model.moveInList(listId, track, 1) }
            Action(Icons.Rounded.PlaylistRemove, "Listeden çıkar") { close(); model.removeFromList(listId, track) }
        }
        if (track.page != null) {
            val place = if (track.isLive) "Radyonun sitesini aç" else if (track.source == Source.LINK) "Tarayıcıda aç" else "${track.source.label}’da aç"
            Action(Icons.AutoMirrored.Rounded.OpenInNew, place) { close(); openPage(context, track.page) }
            Action(Icons.Rounded.Share, "Paylaş") { close(); model.share(track)?.let { runCatching { context.startActivity(it) } } }
        }
        if (track.isYouTube && place != null) {
            Text(
                "Çal’a basınca ${place!!.label} çalar. Yerini Ayarlar’dan değiştirebilirsin.",
                style = Type.meta, color = Ink.Muted, modifier = Modifier.padding(horizontal = Edge, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun AddToListSheet(model: DepoModel, track: Track) {
    val shelf by model.shelf.collectAsStateWithLifecycle()
    LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 12.dp)) {
        item { SheetTitle("Listeye ekle") }
        item {
            Action(Icons.Rounded.Add, "Yeni liste") {
                model.sheet = null
                model.nameDialog = NameDialog(track = track)
            }
        }
        itemsIndexed(shelf.playlists, key = { _, it -> it.id }) { index, list ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        model.sheet = null
                        model.addToList(list.id, track)
                    }
                    .heightIn(min = 54.dp)
                    .padding(horizontal = Edge),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(null, list.name, Ink.Spines[index % Ink.Spines.size], Modifier.size(width = 24.dp, height = 36.dp), letter = Type.card)
                Text(list.name, style = Type.title, color = Ink.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
                Text("${list.tracks.size}", style = Type.time, color = Ink.Muted)
            }
        }
    }
}

@Composable
private fun QueueSheet(model: DepoModel) {
    val now by model.now.collectAsStateWithLifecycle()
    LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 12.dp)) {
        item { SheetTitle("Sırada") }
        if (now.upcoming.isEmpty()) {
            item {
                Text(
                    "Sırada başka parça yok. Bir şarkının yanındaki üç noktadan ekleyebilirsin.",
                    style = Type.body, color = Ink.Muted, modifier = Modifier.padding(horizontal = Edge, vertical = 8.dp),
                )
            }
        }
        items(now.upcoming, key = { "${it.first}:${it.second.id}" }) { (index, track) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        model.sheet = null
                        model.hub.jumpTo(index)
                    }
                    .padding(start = Edge, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackCover(track, 42.dp)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(track.title, style = Type.title, color = Ink.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        track.artist.ifEmpty { track.source.label },
                        style = Type.meta, color = Ink.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { model.hub.removeFromQueue(index) }) {
                    Icon(Icons.Rounded.Close, contentDescription = "${track.title} parçasını sıradan çıkar", tint = Ink.Muted)
                }
            }
        }
    }
}

@Composable
private fun SleepSheet(model: DepoModel) {
    val sleep by model.hub.sleep.collectAsStateWithLifecycle()
    val now by model.now.collectAsStateWithLifecycle()
    val close = { model.sheet = null }
    Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        SheetTitle("Müzik ne zaman sussun?")
        for (minutes in listOf(15, 30, 45, 60, 90)) {
            PlainAction("$minutes dakika sonra") { close(); model.hub.sleepIn(minutes) }
        }
        if (now.track?.isLive != true) {
            PlainAction("Bu parça bitince", selected = sleep == Sleep.EndOfTrack) { close(); model.hub.sleepAtEndOfTrack() }
        }
        if (sleep != null) PlainAction("Zamanlayıcıyı kapat", tint = Ink.Coral) { close(); model.hub.cancelSleep() }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, style = Type.section, color = Ink.Cream, modifier = Modifier.padding(start = Edge, end = Edge, bottom = 10.dp))
}

@Composable
private fun Action(icon: ImageVector, text: String, tint: Color = Ink.Cream, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = Edge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(18.dp))
        Text(text, style = Type.title, color = Ink.Cream)
    }
}

@Composable
private fun PlainAction(text: String, selected: Boolean = false, tint: Color = Ink.Cream, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = Edge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Type.title, color = if (selected) Ink.Mustard else tint)
    }
}

@Composable
private fun NameBox(model: DepoModel, dialog: NameDialog) {
    var name by remember(dialog) { mutableStateOf(TextFieldValue(dialog.current, TextRange(dialog.current.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val save = {
        val text = name.text.trim()
        if (text.isNotEmpty()) {
            model.nameDialog = null
            if (dialog.listId == null) model.createList(text, dialog.track) else model.renameList(dialog.listId, text)
        }
    }
    AlertDialog(
        onDismissRequest = { model.nameDialog = null },
        containerColor = Ink.Shelf,
        title = { Text(if (dialog.listId == null) "Yeni liste" else "Listenin adı") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Gece nöbeti", color = Ink.Muted) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = { save() }, enabled = name.text.isNotBlank()) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = { model.nameDialog = null }) { Text("Vazgeç") } },
    )
}

/** İlk YouTube parçasında bir kez sorulur. */
@Composable
private fun YouTubePlaceBox(model: DepoModel) {
    AlertDialog(
        onDismissRequest = { model.answerYouTubePlace(null) },
        containerColor = Ink.Shelf,
        title = { Text("YouTube şarkıları nerede çalsın?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                YouTubePlaceChoices(model.youtubePlaces, chosen = null, onChoose = model::answerYouTubePlace)
                Text("Sonra Ayarlar’dan değiştirebilirsin.", style = Type.meta, color = Ink.Muted, modifier = Modifier.padding(top = 10.dp))
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { model.answerYouTubePlace(null) }) { Text("Vazgeç") } },
    )
}

@Composable
fun YouTubePlaceChoices(places: List<YouTubePlace>, chosen: YouTubePlace?, onChoose: (YouTubePlace) -> Unit) {
    Column(Modifier.selectableGroup()) {
        for (place in places) {
            val selected = place == chosen
            Row(
                Modifier
                    .padding(vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) Ink.Mustard else Ink.ShelfHigh)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onChoose(place) })
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column {
                    Text(place.label, style = Type.title, color = if (selected) Ink.Ground else Ink.Cream)
                    Text(place.hint, style = Type.meta, color = if (selected) Ink.Ground else Ink.Muted)
                }
            }
        }
    }
}
