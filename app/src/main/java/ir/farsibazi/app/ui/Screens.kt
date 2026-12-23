package ir.farsibazi.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import ir.farsibazi.app.FarsiApp
import ir.farsibazi.app.audio.DownloadWorker
import ir.farsibazi.app.data.Settings
import ir.farsibazi.core.DownloadProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(onPlay: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("واژه‌چرخ", style = MaterialTheme.typography.headlineLarge, fontSize = 44.sp,
            fontWeight = FontWeight.Bold, color = Teal)
        Text("حرف‌ها را به هم وصل کن و فارسی یاد بگیر", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(48.dp))
        Button(onPlay, Modifier.fillMaxWidth().height(60.dp)) { Text("شروع بازی", fontSize = 20.sp) }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onSettings, Modifier.fillMaxWidth().height(60.dp)) { Text("تنظیمات", fontSize = 20.sp) }
    }
}

@Composable
fun SettingsScreen(settings: Settings, onReset: (deleteAudio: Boolean) -> Unit, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as FarsiApp
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var deleteAudio by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }

    // Counted from the files really stored on disk.
    val progress by produceState(DownloadProgress(0, 0, 0, 0), refresh) {
        suspend fun read() = withContext(Dispatchers.IO) { app.audioStore.progress() }
        value = read()
        WorkManager.getInstance(app).getWorkInfosForUniqueWorkFlow(DownloadWorker.WORK).collectLatest {
            value = read()
        }
    }
    val work by produceState<WorkInfo?>(null) {
        WorkManager.getInstance(app).getWorkInfosForUniqueWorkFlow(DownloadWorker.WORK)
            .collect { value = it.firstOrNull() }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("تنظیمات", style = MaterialTheme.typography.headlineSmall)
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("اندازه نوشته‌ها", style = MaterialTheme.typography.titleMedium)
                var scale by remember(settings.fontScale) { mutableStateOf(settings.fontScale) }
                Slider(
                    value = scale, onValueChange = { scale = it }, valueRange = 0.8f..1.4f, steps = 5,
                    onValueChangeFinished = { scope.launch { app.settings.setFontScale(scale) } },
                )
                Text("نمونه: دیوار، درخت، کتاب", style = MaterialTheme.typography.titleLarge)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("قلم", style = MaterialTheme.typography.titleMedium)
                fontNames.forEach { (key, name) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { scope.launch { app.settings.setFont(key) } },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(settings.font == key, { scope.launch { app.settings.setFont(key) } })
                        Text(name, fontFamily = fontFamily(key), fontSize = 20.sp)
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("فایل‌های صوتی", style = MaterialTheme.typography.titleMedium)
                if (!DownloadWorker.isConfigured) {
                    Text("آدرس دانلود صدا در این نسخه تنظیم نشده است.")
                } else {
                    // While running, show the worker's live count.
                    val running = work?.state == WorkInfo.State.RUNNING
                    val total = work?.progress?.getInt(DownloadWorker.KEY_TOTAL, 0) ?: 0
                    val live = running && total > 0
                    val done = if (live) work!!.progress.getInt(DownloadWorker.KEY_DONE, 0) else progress.done
                    val all = if (live) total else progress.total
                    val percent = if (all == 0) 0 else done * 100 / all
                    LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("${persianDigits(percent)}٪ — ${persianDigits(done)} از ${persianDigits(all)} فایل")
                    Text(
                        when {
                            all > 0 && done == all -> "دانلود کامل است"
                            running -> "در حال دانلود"
                            work?.state == WorkInfo.State.ENQUEUED -> "در انتظار اینترنت یا تلاش دوباره"
                            else -> "متوقف"
                        }
                    )
                    TextButton({ DownloadWorker.start(app); refresh++ }) { Text("بررسی و ادامه دانلود") }
                }
            }
        }

        OutlinedButton({ deleteAudio = false; confirm = true }, Modifier.fillMaxWidth()) {
            Text("شروع دوباره بازی", color = Wrong)
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("بازی از اول شروع شود؟") },
            text = {
                Column {
                    Text("پیشرفت مراحل پاک می‌شود و قابل بازگشت نیست.")
                    Row(
                        Modifier.fillMaxWidth().clickable { deleteAudio = !deleteAudio },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(deleteAudio, { deleteAudio = it })
                        Text("فایل‌های صوتی دانلودشده هم پاک شوند")
                    }
                }
            },
            confirmButton = { TextButton({ confirm = false; onReset(deleteAudio); refresh++ }) { Text("پاک کن", color = Wrong) } },
            dismissButton = { TextButton({ confirm = false }) { Text("انصراف") } },
        )
    }
}
