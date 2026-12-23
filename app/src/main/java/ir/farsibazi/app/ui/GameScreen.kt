package ir.farsibazi.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.farsibazi.app.R
import ir.farsibazi.core.CircleLayout
import ir.farsibazi.core.StageGenerator
import kotlin.math.min

@Composable
fun GameScreen(model: GameViewModel, fontScale: Float, onBack: () -> Unit) {
    val configuration = LocalConfiguration.current
    val diameter = min(configuration.screenWidthDp - 24f, configuration.screenHeightDp * 0.48f)
    val capacity = CircleLayout.capacity(diameter).coerceAtLeast(StageGenerator.MIN_TILES)
    val state = model.state
    val context = LocalContext.current
    LaunchedEffect(capacity, state == null) { model.load(capacity) }

    Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text(
                state?.let { "مرحله ${persianDigits(it.level)}" } ?: "",
                Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.width(48.dp))
        }
        if (state == null) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            state.words.forEach { word ->
                val solved = word in state.solved
                val shape = RoundedCornerShape(16.dp)
                Row(
                    Modifier
                        .fillMaxWidth(0.85f)
                        .background(if (solved) Color(0xFFDFF3E3) else Color.White, shape)
                        .border(if (solved) 3.dp else 1.dp, if (solved) Correct else Color(0xFFD9D2C5), shape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton({
                        if (!model.speak(word)) {
                            Toast.makeText(context, "صدای این کلمه هنوز دانلود نشده", Toast.LENGTH_SHORT).show()
                        }
                    }) { Icon(painterResource(R.drawable.ic_volume), "شنیدن تلفظ $word", tint = Teal) }
                    Text(
                        word, Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.headlineMedium,
                        fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        color = if (solved) Correct else Ink,
                    )
                    // The check mark marks a solved word without relying on colour.
                    if (solved) Icon(Icons.Filled.Check, "حل شد", Modifier.padding(12.dp), tint = Correct)
                    else Spacer(Modifier.size(48.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LetterCircle(
            state, model.path, model.trail, diameter.dp, fontScale,
            model::startPath, model::enter, model::release, model::cancelPath,
        )
        }
    }

    if (state != null && state.isComplete) {
        AlertDialog(
            onDismissRequest = {},
            title = {
                Text("آفرین! همه کلمات درست بودند.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            },
            text = {
                Text(state.words.joinToString("، "), Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
            },
            confirmButton = { Button(model::nextStage, Modifier.fillMaxWidth()) { Text("مرحله بعد") } },
        )
    }
}
