// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Los ajustes: el modo de limpieza de las páginas nuevas, el tamaño del
 * papel del PDF, el reconocimiento del texto y sus idiomas (los del APK, y
 * los que se bajan cuando se piden).
 */
package io.github.nivaca.pyscanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.nivaca.pyscanner.imageprocessing.Filter
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: ScannerViewModel) {
    val settings = vm.settings
    val ocr = vm.ocr
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    // Los idiomas cambiados: al salir, el texto se reconoce otra vez
    var changed by remember { mutableStateOf(false) }
    val leave = {
        if (changed && settings.recognise) vm.recogniseAll()
        // Los ajustes se abren desde la cámara, y a ella vuelven
        vm.screen = Screen.Camera
    }
    BackHandler(onBack = leave)

    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.settings)) },
            navigationIcon = { TextButton(onClick = leave) { IconLabel(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } })
    }) { padding ->
        val languages = ocr.available.sortedBy { name(it.code) }
            .filter { search.isBlank() || name(it.code).contains(search, ignoreCase = true) || it.code.contains(search, ignoreCase = true) }
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.default_filter), style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (f in Filter.entries) FilterChip(settings.filter == f, { settings.filter(f) }, { Text(stringResource(filterName(f))) })
                    }
                    Text(stringResource(R.string.paper), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(settings.paper == Paper.A4, { settings.paper(Paper.A4) }, { Text("A4") })
                        FilterChip(settings.paper == Paper.LETTER, { settings.paper(Paper.LETTER) }, { Text(stringResource(R.string.letter)) })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.recognise_text), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.recognise_text_why), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(settings.recognise, { settings.recognise(it); changed = true })
                    }
                    Text(stringResource(R.string.languages), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.languages_why), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(stringResource(R.string.search_language)) })
                }
                HorizontalDivider()
            }
            items(languages, key = { it.code }) { lang ->
                val chosen = lang.code in settings.languages
                val installed = ocr.installed(lang.code)
                val progress = ocr.downloads[lang.code]
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = progress == null) {
                        if (chosen) {
                            settings.languages(settings.languages - lang.code); changed = true
                        } else if (installed) {
                            settings.languages(settings.languages + lang.code); changed = true
                        } else scope.launch {
                            // Bajar, comprobar, y entonces elegir
                            if (ocr.download(lang)) { settings.languages(settings.languages + lang.code); changed = true }
                            else vm.message = R.string.download_failed
                        }
                    }.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(chosen, null)
                    Column(Modifier.weight(1f)) {
                        Text(name(lang.code))
                        val detail = when {
                            lang.code in Ocr.BUNDLED -> stringResource(R.string.language_bundled)
                            installed -> stringResource(R.string.language_installed)
                            else -> stringResource(R.string.language_download, lang.size / 1_000_000.0)
                        }
                        Text(detail, style = MaterialTheme.typography.bodySmall)
                        if (progress != null) LinearProgressIndicator({ progress }, Modifier.width(160.dp))
                    }
                    if (installed && lang.code !in Ocr.BUNDLED) {
                        TextButton(onClick = {
                            ocr.remove(lang.code); settings.languages(settings.languages - lang.code); changed = true
                        }) { IconLabel(Icons.Outlined.Delete, stringResource(R.string.delete)) }
                    }
                }
            }
        }
    }
}

/**
 * A language's name in the phone's language, from Tesseract's code
 * (ISO 639-2 or 3, with suffixes such as _sim or _vert).
 */
fun name(code: String): String {
    val base = code.substringBefore('_')
    val shown = Locale.forLanguageTag(base).getDisplayLanguage(Locale.getDefault())
    val name = if (shown.isBlank() || shown == base) code else shown.replaceFirstChar { it.titlecase(Locale.getDefault()) }
    val variant = code.substringAfter('_', "")
    return if (variant.isEmpty()) name else "$name ($variant)"
}
