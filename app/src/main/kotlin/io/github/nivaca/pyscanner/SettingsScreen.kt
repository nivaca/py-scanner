// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Los ajustes: el modo de limpieza de las páginas nuevas, el tamaño del
 * papel del PDF y el reconocimiento del texto. Los idiomas tienen su
 * pantalla, LanguagesScreen; aquí solo se dice cuáles se usan.
 */
package io.github.nivaca.pyscanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.nivaca.pyscanner.imageprocessing.Filter
import java.text.Collator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: ScannerViewModel) {
    val settings = vm.settings
    val locale = LocalConfiguration.current.locales[0]
    // Los ajustes se abren desde la cámara, y a ella vuelven
    val leave = { vm.screen = Screen.Camera }
    BackHandler(onBack = leave)

    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.settings)) },
            navigationIcon = { TextButton(onClick = leave) { IconLabel(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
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
            }
            HorizontalDivider()
            ListItem(
                headlineContent = { Text(stringResource(R.string.recognise_text)) },
                supportingContent = { Text(stringResource(R.string.recognise_text_why)) },
                trailingContent = { Switch(settings.recognise, null) },
                modifier = Modifier.toggleable(settings.recognise, role = Role.Switch) { settings.recognise(it) },
            )
            // Los idiomas en uso; un toque abre su pantalla
            val names = settings.languages.map { languageName(it, locale) }
            val collator = remember(locale) { Collator.getInstance(locale) }
            ListItem(
                headlineContent = { Text(stringResource(R.string.languages)) },
                supportingContent = { Text(names.sortedWith(collator).joinToString(", ")) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
                modifier = Modifier.clickable(enabled = settings.recognise) { vm.screen = Screen.Languages }
                    .alpha(if (settings.recognise) 1f else 0.38f),
            )
        }
    }
}

