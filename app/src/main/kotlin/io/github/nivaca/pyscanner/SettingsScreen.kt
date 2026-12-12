// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Los ajustes: el modo de limpieza de las páginas nuevas y el tamaño del
 * papel del PDF. El reconocimiento del texto tiene su pantalla, TextScreen;
 * aquí solo se dice si se hace y con qué idiomas. Al final, «Acerca de».
 */
package io.github.nivaca.pyscanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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
    // La ventana «Acerca de», y la versión que dice la línea que la abre
    var about by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" }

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
            // El reconocimiento del texto tiene su pantalla; aquí, si está y con qué idiomas
            val names = settings.languages.map { languageName(it, locale) }
            val collator = remember(locale) { Collator.getInstance(locale) }
            ListItem(
                supportingContent = {
                    Text(if (settings.recognise) stringResource(R.string.recognition_on, names.sortedWith(collator).joinToString(", "))
                    else stringResource(R.string.recognition_off))
                },
                leadingContent = { Icon(Icons.Outlined.TextFields, null) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
                modifier = Modifier.clickable { vm.screen = Screen.Text },
            ) { Text(stringResource(R.string.text_recognition)) }
            HorizontalDivider()
            // About the app, with its version under the name
            ListItem(
                supportingContent = { Text(stringResource(R.string.version, version)) },
                leadingContent = { Icon(Icons.Outlined.Info, null) },
                modifier = Modifier.clickable { about = true },
            ) { Text(stringResource(R.string.about)) }
        }
    }
    if (about) AboutDialog(onDismiss = { about = false })
}

