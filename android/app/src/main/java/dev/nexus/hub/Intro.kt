package dev.nexus.hub

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

/** First run: welcome, two explanations, optional sign-in, then the permissions that matter. */
@Composable fun Intro(activity: ComponentActivity, mailSession: MailSession, done: ()->Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = step > 1) { step-- }
    LaunchedEffect(step) { if (step == 0) { delay(1600); step = 1 } }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (step in 1..3) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = { step = 4 }) { Text("Skip") } }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally) {
            when (step) {
                0 -> { NexusMark(112.dp); Text("NEXUS", fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp); Note("Intelligent Communication Hub") }
                1 -> Page(Icons.Filled.Notifications, "All your communications, smarter", "Messages, mail and app notifications in one hub.")
                2 -> Page(Icons.Filled.Star, "Priorities that learn from you", "NEXUS filters the noise and highlights what matters, scored on this phone.")
                3 -> {
                    Page(Icons.Filled.AccountCircle, "Sign in with Google", "Optional. Connect read-only Gmail to include mail in your priorities.")
                    Card { GoogleControls(activity, mailSession) }
                }
                else -> {
                    Page(Icons.Filled.Lock, "Set up NEXUS", "Turn on what you want. Everything can be changed later in Settings.")
                    Capture(activity) { activity.prefs().edit().putString("mode", it).apply() }
                    Learning(activity)
                }
            }
        }
        if (step > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                (1..4).forEach { Box(Modifier.size(width = if (it == step) 20.dp else 7.dp, height = 7.dp).background(if (it == step) Nx.mint else Nx.pine, androidx.compose.foundation.shape.CircleShape)) }
            }
            Button(onClick = { if (step < 4) step++ else done() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(when (step) { 3 -> if (mailSession.email == null) "Use without sign-in" else "Continue"; 4 -> "Open NEXUS"; else -> "Next" })
            }
        }
    }
}

@Composable private fun Page(icon: ImageVector, title: String, text: String) {
    Tile(icon, 104.dp, Nx.mint)
    Text(title, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Text(text, textAlign = TextAlign.Center, color = Nx.sage)
}
