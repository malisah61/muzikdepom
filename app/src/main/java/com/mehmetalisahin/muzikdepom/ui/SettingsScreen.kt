package com.mehmetalisahin.muzikdepom.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mehmetalisahin.muzikdepom.BuildConfig

private val KeySteps = listOf(
    "Aşağıdaki düğmeyle Google Cloud’u aç, Google hesabınla gir.",
    "Üstten yeni proje oluştur. Adı önemli değil.",
    "Açılan sayfada “YouTube Data API v3” için Etkinleştir’e bas.",
    "Soldan Kimlik bilgileri, sonra Kimlik bilgisi oluştur ve API anahtarı’nı seç.",
    "Çıkan anahtarı kopyala, buraya yapıştır.",
)

@Composable
fun SettingsScreen(model: DepoModel) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val saved by model.settings.youtubeKey.collectAsStateWithLifecycle()
    var draft by remember(saved) { mutableStateOf(saved) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(model::exportTo) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::importFrom) }

    fun saveKey() {
        focus.clearFocus()
        model.settings.setYoutubeKey(draft)
        model.hub.say(if (draft.isBlank()) "YouTube anahtarı silindi" else "YouTube anahtarı kaydedildi")
    }

    Column(Modifier.fillMaxSize()) {
        PageTitle("Ayarlar", model::back)
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {

            val place by model.settings.youtubePlace.collectAsStateWithLifecycle()
            SectionTitle("YouTube şarkıları nerede çalsın?")
            Column(Modifier.padding(horizontal = Edge)) {
                YouTubePlaceChoices(model.youtubePlaces, place, model.settings::setYoutubePlace)
            }

            SectionTitle("YouTube’u aramaya kat")
            Column(Modifier.padding(horizontal = Edge)) {
                Text(
                    "Kendi ücretsiz YouTube anahtarını eklersen arama sonuçları doğrudan uygulamada listelenir, YouTube listelerini de linkiyle aktarabilirsin. Günde 100 arama hakkın olur. Anahtar yalnızca bu telefonda durur.",
                    style = Type.body, color = Ink.Muted,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("API anahtarı") },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { saveKey() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledButton("Anahtarı kaydet", { saveKey() })
                    if (saved.isNotEmpty()) QuietButton("Sil", { draft = ""; saveKey() })
                }
                Spacer(Modifier.height(20.dp))
                Text("Anahtar nasıl alınır?", style = Type.title, color = Ink.Cream)
                Spacer(Modifier.height(8.dp))
                KeySteps.forEachIndexed { index, step ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text("${index + 1}.", style = Type.body, color = Ink.Mustard, modifier = Modifier.width(24.dp))
                        Text(step, style = Type.body, color = Ink.Muted)
                    }
                }
                Spacer(Modifier.height(10.dp))
                QuietButton("Google Cloud’u aç", { openPage(context, "https://console.cloud.google.com/apis/library/youtube.googleapis.com") })
            }

            SectionTitle("Yedek")
            Column(Modifier.padding(horizontal = Edge)) {
                Text(
                    "Beğenilenlerin ve listelerin tek dosyada saklanır. Yeni telefonda bu dosyayı yüklemen yeterli.",
                    style = Type.body, color = Ink.Muted,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuietButton("Yedeği kaydet", { export.launch("muzik-depom-yedek.json") })
                    QuietButton("Yedekten yükle", { import.launch(arrayOf("application/json", "text/*", "application/octet-stream")) })
                }
            }

            SectionTitle("Müzik nereden geliyor?")
            LinkRow("Audius", "Sanatçıların kendi yüklediği parçalar") { openPage(context, "https://audius.co") }
            LinkRow("Jamendo, Openverse üzerinden", "Creative Commons lisanslı parçalar") { openPage(context, "https://openverse.org") }
            LinkRow("Internet Archive", "Taş plaklar ve konser kayıtları") { openPage(context, "https://archive.org/details/audio") }
            LinkRow("Radio Browser", "Herkese açık radyo rehberi") { openPage(context, "https://www.radio-browser.info") }
            LinkRow("Apple Music", "En çok dinlenenler listesinin adları ve kapakları") { openPage(context, "https://music.apple.com/tr") }
            LinkRow("YouTube", "Videolar YouTube’un kendi oynatıcısında çalar") { openPage(context, "https://www.youtube.com") }

            SectionTitle("Koşullar")
            LinkRow("YouTube Hizmet Şartları", "") { openPage(context, "https://www.youtube.com/t/terms") }
            LinkRow("Google Gizlilik Politikası", "") { openPage(context, "https://policies.google.com/privacy") }

            Text(
                "Müzik Depom ${BuildConfig.VERSION_NAME}",
                style = Type.meta, color = Ink.Muted, modifier = Modifier.padding(horizontal = Edge, vertical = 24.dp),
            )
        }
    }
}

@Composable
private fun LinkRow(title: String, hint: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick, onClickLabel = "Siteyi aç").heightIn(min = 52.dp).padding(horizontal = Edge, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(title, style = Type.title, color = Ink.Cream)
            if (hint.isNotEmpty()) Text(hint, style = Type.meta, color = Ink.Muted)
        }
    }
}
