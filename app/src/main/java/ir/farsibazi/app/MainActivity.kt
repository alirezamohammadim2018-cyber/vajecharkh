package ir.farsibazi.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.farsibazi.app.audio.DownloadWorker
import ir.farsibazi.app.data.Settings
import ir.farsibazi.app.ui.FarsiTheme
import ir.farsibazi.app.ui.GameScreen
import ir.farsibazi.app.ui.GameViewModel
import ir.farsibazi.app.ui.HomeScreen
import ir.farsibazi.app.ui.SettingsScreen

private enum class Screen { HOME, GAME, SETTINGS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as FarsiApp
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle(Settings())
            var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
            val model: GameViewModel = viewModel()

            // Asked once per process start, only for the download progress notification.
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= 33 && DownloadWorker.isConfigured) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            FarsiTheme(settings) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        BackHandler(screen != Screen.HOME) { screen = Screen.HOME }
                        when (screen) {
                            Screen.HOME -> HomeScreen({ screen = Screen.GAME }, { screen = Screen.SETTINGS })
                            Screen.GAME -> GameScreen(model, settings.fontScale) { screen = Screen.HOME }
                            Screen.SETTINGS -> SettingsScreen(settings, model::reset) { screen = Screen.HOME }
                        }
                    }
                }
            }
        }
    }
}
