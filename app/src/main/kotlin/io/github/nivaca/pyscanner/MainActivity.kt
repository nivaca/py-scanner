// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La ventana: carga OpenCV, muestra la pantalla que toque (cámara,
 * revisión, páginas, esquinas o ajustes) y hace de las teclas de volumen un
 * disparador mientras se ve la cámara.
 */
package io.github.nivaca.pyscanner

import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import org.opencv.android.OpenCVLoader

class MainActivity : ComponentActivity() {

    private val vm: ScannerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // OpenCV's native library is inside the APK; it must load before anything else
        val openCv = OpenCVLoader.initLocal()
        setContent {
            ScannerTheme {
                Surface(Modifier.fillMaxSize()) {
                    if (!openCv) {
                        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.opencv_missing))
                        }
                        return@Surface
                    }
                    // Sobre las pantallas oscuras, la hora y los iconos del sistema van en claro
                    val darkScreen = vm.screen.let { it == Screen.Camera || it is Screen.Review || it is Screen.Corners }
                    val lightBars = !darkScreen && !isSystemInDarkTheme()
                    SideEffect {
                        WindowCompat.getInsetsController(window, window.decorView).apply {
                            isAppearanceLightStatusBars = lightBars
                            isAppearanceLightNavigationBars = lightBars
                        }
                    }
                    when (val screen = vm.screen) {
                        Screen.Camera -> CameraScreen(vm)
                        Screen.Pages -> PagesScreen(vm)
                        is Screen.Review -> ScannerTheme(dark = true) { ReviewScreen(vm, screen.id) }
                        is Screen.Corners -> CornerEditor(vm, screen.id)
                        Screen.Settings -> SettingsScreen(vm)
                        Screen.Languages -> LanguagesScreen(vm)
                    }
                    // Los mensajes cortos, una vez
                    val message = vm.message
                    LaunchedEffect(message) {
                        if (message != null) {
                            Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                            vm.message = null
                        }
                    }
                }
            }
        }
    }

    // Volume keys take the photo, as on most camera apps
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (vm.screen == Screen.Camera && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            if (event?.repeatCount == 0) vm.shoot()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
