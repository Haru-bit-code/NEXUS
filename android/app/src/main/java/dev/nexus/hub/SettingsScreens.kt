package dev.nexus.hub

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val categoryNames = listOf("security","jobs","work","finance","ai-tech","other")

fun LazyListScope.settings(activity: ComponentActivity, feed: Feed, section: String, mailSession: MailSession,
    select: (String)->Unit, open: (String)->Unit, showIntro: ()->Unit) {
    when (section) {
        "" -> {
            item { Card { Title("Inbox source"); Segments(listOf("demo","device"), feed.mode, { if (it == "demo") "Mock data" else "This phone" }, select) } }
            item { LinkRow(Icons.Filled.AccountCircle, "Connected account", mailSession.email ?: "Google sign-in and read-only Gmail") { open("Connected account") } }
            item { LinkRow(Glyphs.route, "Notification router", "Choose which apps NEXUS manages") { open("Notification router") } }
            item { LinkRow(Icons.Filled.Star, "AI & prioritization", "Learning, categories and words") { open("AI & prioritization") } }
            item { LinkRow(Icons.Filled.Refresh, "Background service", "Review interval and run history") { open("Background service") } }
            item { LinkRow(Icons.Filled.Lock, "Permissions", "Capture, notification access and alerts") { open("Permissions") } }
            item { LinkRow(Icons.Filled.Build, "Laptop pairing", "Share category totals with the web app") { open("Laptop pairing") } }
            item { LinkRow(Icons.Filled.Delete, "Storage & data", "What is kept, and how to clear it") { open("Storage & data") } }
            item { LinkRow(Icons.Filled.Info, "About NEXUS", "Version " + BuildConfig.VERSION_NAME) { open("About NEXUS") } }
        }
        "Connected account" -> item { Card { Title("Google account"); GoogleControls(activity, mailSession); Note("Access is read-only. Sign-in is optional.") } }
        "Notification router" -> router(activity)
        "AI & prioritization" -> {
            item { Learning(activity) }
            item { Priorities(activity) }
        }
        "Background service" -> {
            item { Interval(activity) }
            item { WorkerHistory(feed.history) }
        }
        "Permissions" -> {
            item { Capture(activity, select) }
            item { CaptureStatus(activity, feed.mode) }
        }
        "Laptop pairing" -> item { Pairing(activity) }
        "Storage & data" -> item { Storage(activity) }
        else -> item {
            Card {
                NexusMark(56.dp); Title("NEXUS ${BuildConfig.VERSION_NAME}")
                Note("Notifications are scored on this phone by rules, a small offline category model and the choices you make. Originals stay where Android put them.")
                TextButton(onClick = showIntro) { Text("View the introduction again") }
            }
        }
    }
}

private fun LazyListScope.router(context: Context) {
    item { Router(context) }
}

@Composable private fun Router(context: Context) {
    var apps by remember { mutableStateOf(emptyList<String>()) }
    var excluded by remember { mutableStateOf(context.prefs().getStringSet("excluded", emptySet()).orEmpty().toSet()) }
    var profile by remember { mutableStateOf(Profile.load(context)) }
    LaunchedEffect(Unit) { while (true) { apps = withContext(Dispatchers.IO) { Store.get(context).apps() }; delay(3000) } }
    val all = (apps + excluded).distinct()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card {
            Text("${all.count { it !in excluded }} / ${all.size}", fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Note("apps managed by NEXUS. Switching one off stops NEXUS saving or learning from it. Its own notifications are unaffected.")
        }
        if (all.isEmpty()) Card { Note("Apps appear here after their first captured notification.") }
        all.forEach { app ->
            Card {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(app, 36.dp)
                    Column(Modifier.weight(1f)) { OneLine(app, FontWeight.Medium); Note(if (app in excluded) "Ignored" else "Routed and scored") }
                    Switch(checked = app !in excluded, onCheckedChange = { on ->
                        excluded = if (on) excluded - app else excluded + app
                        context.prefs().edit().putStringSet("excluded", excluded).apply()
                    })
                }
                if (app !in excluded) Segments(Level.values().map { it.name }, (profile.apps[app] ?: Level.Normal).name) {
                    profile = Profile.load(context).let { p -> p.copy(apps = p.apps + (app to Level.valueOf(it))) }; profile.save(context)
                }
            }
        }
    }
}

@Composable fun Capture(context: Context, select: (String)->Unit) {
    val prefs = context.prefs()
    var mirror by remember { mutableStateOf(prefs.getBoolean("mirror",false)) }
    val permit = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted -> mirror=granted; prefs.edit().putBoolean("mirror",granted).apply() }
    var capture by remember { mutableStateOf(prefs.getBoolean("capture",false)) }
    var content by remember { mutableStateOf(prefs.getBoolean("content",false)) }
    val scope = rememberCoroutineScope()
    // Access is granted in Android's own screen, so it is re-read while this page is open.
    var systemAccess by remember { mutableStateOf(context.hasNotificationAccess()) }
    LaunchedEffect(Unit) { while(true) { systemAccess = context.hasNotificationAccess(); delay(1000) } }
    Card {
        Title("Capture")
        Toggle("Local capture", capture, "Saves the app name, category, score and time on this phone.") {
            capture=it;prefs.edit().putBoolean("capture",it).apply()
            if(it) { select("device"); NexusListener.live?.importActive() }
        }
        Toggle("Show sender and message", content, "Off by default. Kept 7 days, never synced. Long numbers are masked and detected one-time codes are skipped.") { on ->
            content=on;prefs.edit().putBoolean("content",on).apply()
            if(!on) scope.launch(Dispatchers.IO) { Store.get(context).redact() }
        }
        Toggle("NEXUS notifications", mirror, "NEXUS posts its own alert for what you choose below, and says when a sign-in code arrives.") { enabled ->
            if(enabled && android.os.Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                permit.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else { mirror=enabled; prefs.edit().putBoolean("mirror",enabled).apply() }
        }
        if (mirror) {
            var level by remember { mutableStateOf(AlertLevel.of(prefs.getString("alertLevel",null))) }
            Segments(AlertLevel.values().map { it.name }, level.name, { AlertLevel.valueOf(it).label }) {
                level=AlertLevel.valueOf(it); prefs.edit().putString("alertLevel",it).apply()
            }
            Note(when (level) {
                AlertLevel.Important -> "Alerts for scores of 80 or more, and calls and alarms."
                AlertLevel.Grouped -> "Alerts for scores of 50 or more, and calls and alarms."
                AlertLevel.Everything -> "Alerts for every captured notification."
            })
            Note("Set other apps to Silent, not off. NEXUS cannot see a notification Android never shows.")
            var ready by remember { mutableStateOf(PriorityAlert.ready(context)) }
            LaunchedEffect(Unit) { while(true) { ready = PriorityAlert.ready(context); delay(1000) } }
            Check(ready, if (ready) "Android allows NEXUS alerts" else "NEXUS alerts are blocked in Android settings")
            OutlinedButton(onClick={ PriorityAlert.test(context) }) { Text("Send test alert") }
        }
        OutlinedButton(onClick={context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}) { Text("Android notification access ↗") }
        Note(if(systemAccess) "System access granted" else "System access required")
    }
}

@Composable private fun CaptureStatus(context: Context, mode: String) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while(true) { delay(2000); tick++ } }
    key(tick) {
        val prefs = context.prefs()
        val savedAt = prefs.getLong("savedAt",0)
        Card {
            Title("Capture status")
            Check(context.hasNotificationAccess(), "Android notification access")
            Check(prefs.getBoolean("capture",false), "Local capture")
            Check(NexusListener.live != null, "Listener connected")
            Check(mode == "device", "Showing this phone")
            Note("Saved ${prefs.getInt("saved",0)}  ·  Skipped as codes ${prefs.getInt("skippedCodes",0)}")
            if(savedAt>0) Note("Last saved "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(savedAt)))
            prefs.getString("captureError",null)?.let { Note(it) }
            if(context.hasNotificationAccess() && NexusListener.live==null)
                Note("Not connected: turn notification access off and on again, and allow NEXUS to run in the background.")
        }
    }
}

@Composable fun Learning(context: Context) {
    val prefs = context.prefs()
    var learn by remember { mutableStateOf(prefs.getBoolean("learn",false)) }
    val scope = rememberCoroutineScope()
    Card {
        Title("Learning")
        Toggle("Learn my priorities", learn, "Remembers sender names and how often you open or swipe away their alerts, and from Gmail if connected. No message text. Kept until unused for 90 days.") { on ->
            learn=on;prefs.edit().putBoolean("learn",on).apply()
            if(on) scope.launch(Dispatchers.IO) { NexusListener.live?.importActive() }
        }
        TextButton(onClick={ scope.launch(Dispatchers.IO) { Store.get(context).forget(); prefs.edit().remove("learnedSeen").apply() } }) { Text("Forget what was learned") }
    }
}

@Composable private fun Priorities(context: Context) {
    var profile by remember { mutableStateOf(Profile.load(context)) }
    var important by rememberSaveable { mutableStateOf(profile.important.joinToString(", ")) }
    var quiet by rememberSaveable { mutableStateOf(profile.quiet.joinToString(", ")) }
    var saved by remember { mutableStateOf(false) }
    fun update(next: Profile) { profile=next; next.save(context) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card {
            Title("Words and names")
            OutlinedTextField(value=important,onValueChange={important=it.take(1000);saved=false},label={Text("Always priority, comma separated")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(value=quiet,onValueChange={quiet=it.take(1000);saved=false},label={Text("Keep quiet, comma separated")},modifier=Modifier.fillMaxWidth())
            Button(onClick={update(Profile.load(context).copy(important=Profile.words(important),quiet=Profile.words(quiet)));saved=true}) { Text(if(saved) "Words saved" else "Save words") }
        }
        Card {
            Title("Categories")
            Note("Your choices stay on this phone and apply to new notifications. Calls and alarms always stay priority. Priority begins at 80 / 100.")
            categoryNames.forEach { name ->
                Choice(name,profile.categories[name] ?: Level.Normal) { update(Profile.load(context).let { p -> p.copy(categories=p.categories+(name to it)) }) }
            }
        }
    }
}

@Composable private fun Interval(context: Context) {
    var interval by remember { mutableIntStateOf(context.prefs().getInt("interval",30)) }
    Card {
        Title("Review interval")
        Segments(listOf("15","30","60"), "$interval", { "$it min" }) { ReviewWorker.schedule(context,it.toInt()); interval=it.toInt() }
        Button(onClick={ReviewWorker.now(context)}) { Text("Run review now") }
        Note("Android decides the exact time of background runs.")
    }
}

@Composable private fun Pairing(context: Context) {
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var paired by remember { mutableStateOf(context.prefs().contains("pair")) }
    Card {
        Title("Laptop pairing")
        Note("Share encrypted category totals from this phone. Pairing lasts 24 hours.")
        if(!paired) {
            OutlinedTextField(value=code,onValueChange={code=it.take(2048)},label={Text("Pairing code from laptop")},modifier=Modifier.fillMaxWidth())
            Button(onClick={
                runCatching { Sync.pair(context,code.trim()) }.onSuccess { paired=true;code="";status="Paired";ReviewWorker.now(context) }
                    .onFailure { status="Check the complete pairing code." }
            },enabled=code.isNotBlank()) { Text("Pair and share counts") }
        } else OutlinedButton(onClick={Sync.forget(context);paired=false;status="Sync stopped on this phone"}) { Text("Forget laptop") }
        if(status.isNotEmpty()) Note(status)
    }
}

@Composable private fun Storage(context: Context) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    Card {
        Title("Storage & data")
        Note("Alerts are kept on this phone for 7 days. Learned senders are kept until unused for 90 days. Cloud backup and device transfer are excluded.")
        OutlinedButton(onClick = { scope.launch(Dispatchers.IO) { Store.get(context).redact() }; message = "Stored sender and message text removed." }) { Text("Remove stored message text") }
        OutlinedButton(onClick = { scope.launch(Dispatchers.IO) { Store.get(context).forget(); context.prefs().edit().remove("learnedSeen").apply() }; message = "Learned senders cleared." }) { Text("Forget what was learned") }
        if (message.isNotEmpty()) Note(message)
    }
}
