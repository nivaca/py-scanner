// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El reconocimiento del texto, en una pantalla propia: arriba si se hace
 * o no; debajo sus idiomas, primero los que se usan, luego los que ya
 * están en el teléfono y, al final, los que se pueden bajar, con un
 * buscador. Cada idioma con su nombre en el idioma del teléfono, no con el
 * código de Tesseract.
 */
package io.github.nivaca.pyscanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.text.Collator
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextScreen(vm: ScannerViewModel) {
    val settings = vm.settings
    val ocr = vm.ocr
    val locale = LocalConfiguration.current.locales[0]
    var search by remember { mutableStateOf("") }
    // El idioma que se va a bajar, mientras se pregunta
    var asking by remember { mutableStateOf<Language?>(null) }
    val leave = { vm.screen = Screen.Settings }
    BackHandler(onBack = leave)

    // Los nombres, una vez por pantalla, y el orden de la lengua del teléfono
    val names = ocr.available.associate { it.code to languageName(it.code, locale) }
    val collator = remember(locale) { Collator.getInstance(locale) }
    val all = ocr.available.sortedWith { a, b -> collator.compare(names[a.code], names[b.code]) }
    val inUse = all.filter { it.code in settings.languages }
    val onPhone = all.filter { it.code !in settings.languages && ocr.installed(it.code) }
    val toDownload = all.filter { !ocr.installed(it.code) }
        .filter { search.isBlank() || names.getValue(it.code).contains(search.trim(), ignoreCase = true) || it.code.startsWith(search.trim(), ignoreCase = true) }

    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.text_recognition)) },
            navigationIcon = { TextButton(onClick = leave) { IconLabel(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } })
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            // Si se reconoce el texto o no
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.recognise_text)) },
                    supportingContent = { Text(stringResource(R.string.recognise_text_why)) },
                    trailingContent = { Switch(settings.recognise, null) },
                    modifier = Modifier.toggleable(settings.recognise, role = Role.Switch) { settings.recognise(it) },
                )
                HorizontalDivider()
                Text(stringResource(R.string.languages), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                Text(stringResource(R.string.languages_why), style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }

            // Los que se usan: al menos uno queda siempre
            item { Heading(stringResource(R.string.languages_in_use)) }
            items(inUse, key = { "use-" + it.code }) { lang ->
                ListItem(
                    headlineContent = { Text(names.getValue(lang.code)) },
                    supportingContent = { Text(detail(lang)) },
                    leadingContent = { Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                    trailingContent = {
                        IconButton(enabled = inUse.size > 1, onClick = { vm.useLanguages(settings.languages - lang.code) }) {
                            Icon(Icons.Outlined.RemoveCircleOutline, stringResource(R.string.language_stop))
                        }
                    },
                )
            }
            if (inUse.size == 1) item {
                Text(stringResource(R.string.languages_one), style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp))
            }

            // Ya en el teléfono, sin usar: un toque los pone en uso
            if (onPhone.isNotEmpty()) {
                item { Heading(stringResource(R.string.languages_on_phone)) }
                items(onPhone, key = { "phone-" + it.code }) { lang ->
                    ListItem(
                        headlineContent = { Text(names.getValue(lang.code)) },
                        supportingContent = { Text(detail(lang)) },
                        trailingContent = {
                            if (lang.code !in Ocr.BUNDLED) IconButton(onClick = { ocr.remove(lang.code) }) {
                                Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
                            }
                        },
                        modifier = Modifier.clickable { vm.useLanguages(settings.languages + lang.code) },
                    )
                }
            }

            // Para bajar, con el buscador
            item {
                Heading(stringResource(R.string.languages_to_download))
                OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = { if (search.isNotEmpty()) IconButton({ search = "" }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear)) } },
                    label = { Text(stringResource(R.string.search_language)) })
            }
            if (toDownload.isEmpty()) item {
                Text(stringResource(R.string.languages_none_found), style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp))
            }
            items(toDownload, key = { "get-" + it.code }) { lang ->
                val progress = ocr.downloads[lang.code]
                ListItem(
                    headlineContent = { Text(names.getValue(lang.code)) },
                    supportingContent = {
                        Text(if (progress != null) stringResource(R.string.language_downloading, (progress * 100).toInt())
                        else stringResource(R.string.language_size, lang.size / 1_000_000.0))
                    },
                    trailingContent = {
                        if (progress != null) Box(contentAlignment = Alignment.Center) {
                            // El avance, y en medio la cruz que lo detiene
                            CircularProgressIndicator({ progress }, Modifier.size(40.dp), strokeWidth = 3.dp)
                            IconButton({ vm.cancelDownload(lang.code) }) { Icon(Icons.Outlined.Close, stringResource(R.string.cancel)) }
                        } else Icon(Icons.Outlined.Download, stringResource(R.string.download))
                    },
                    modifier = Modifier.clickable(enabled = progress == null) { asking = lang },
                )
            }
        }
    }

    asking?.let { lang ->
        AlertDialog(
            onDismissRequest = { asking = null },
            icon = { Icon(Icons.Outlined.Download, null) },
            title = { Text(stringResource(R.string.download_title, names.getValue(lang.code))) },
            text = { Text(stringResource(R.string.download_text, lang.size / 1_000_000.0)) },
            confirmButton = { TextButton({ asking = null; vm.download(lang) }) { Text(stringResource(R.string.download)) } },
            dismissButton = { TextButton({ asking = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

// El título de un grupo de idiomas
@Composable
private fun Heading(text: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp))
}

// Where a language in use, or on the phone, comes from
@Composable
private fun detail(lang: Language) = if (lang.code in Ocr.BUNDLED) stringResource(R.string.language_bundled)
else stringResource(R.string.language_installed, lang.size / 1_000_000.0)

/**
 * A language's name in the phone's language: the name of [code] (with its
 * script, if Tesseract gives one), and what sets its variants apart.
 */
@Composable
fun languageName(code: String, locale: Locale): String {
    val base = displayName(code, locale)
    return when {
        code.endsWith("_vert") -> stringResource(R.string.language_vertical, base)
        code.endsWith("_old") -> stringResource(R.string.language_old, base)
        else -> base
    }
}

// Los códigos de Tesseract que no son un idioma tal cual, como etiquetas
// BCP 47 que el teléfono sabe nombrar (con la escritura)
private val TAGS = mapOf(
    "chi_sim" to "zh-Hans", "chi_tra" to "zh-Hant", "aze_cyrl" to "az-Cyrl", "srp_latn" to "sr-Latn",
    "uzb_cyrl" to "uz-Cyrl", "deu_latf" to "de-Latf",
    // Kurmanji, the Kurdish of the north, has no name of its own on every phone
    "kmr" to "ku",
)

// De tres letras a dos (eng → en), donde hay código de dos: con él el
// teléfono da el nombre en su idioma, y no siempre con el de tres
private val TWO_LETTERS: Map<String, String> by lazy {
    Locale.getISOLanguages().mapNotNull { two -> runCatching { Locale.forLanguageTag(two).isO3Language to two }.getOrNull() }.toMap()
}

/** The name of Tesseract's [code] in [locale], without the marks of its variants; the code itself if unknown. */
fun displayName(code: String, locale: Locale): String {
    val bare = code.removeSuffix("_vert").removeSuffix("_old")
    val language = bare.substringBefore('_')
    val tag = TAGS[bare] ?: TWO_LETTERS[language] ?: language
    val shown = Locale.forLanguageTag(tag).getDisplayName(locale)
    // Sin nombre conocido, el código tal cual, antes que nada
    if (shown.isBlank() || shown == tag) return code
    return shown.replaceFirstChar { it.titlecase(locale) }
}
