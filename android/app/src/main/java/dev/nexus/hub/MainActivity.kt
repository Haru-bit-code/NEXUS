package dev.nexus.hub

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

fun Context.hasNotificationAccess() = packageName in NotificationManagerCompat.getEnabledListenerPackages(this)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.statusBarColor = android.graphics.Color.rgb(0x1f, 0x43, 0x33)
        window.navigationBarColor = android.graphics.Color.rgb(0x12, 0x12, 0x12)
        // Someone who already used an earlier version goes straight to the app.
        val returning = prefs().contains("onboarded") || prefs().contains("capture")
        if (!prefs().contains("interval")) ReviewWorker.schedule(this,30)
        setContent {
            NexusTheme {
                var intro by rememberSaveable { mutableStateOf(!returning) }
                val mailSession = remember { MailSession() }
                LiquidBackground {
                    if (intro) Intro(this@MainActivity, mailSession) { prefs().edit().putBoolean("onboarded",true).apply(); intro = false }
                    else Hub(this@MainActivity, intent.getBooleanExtra("deviceInbox",false), mailSession) { intro = true }
                }
            }
        }
    }
    override fun onResume() {
        super.onResume()
        // Some phones drop the listener after an install or battery cleanup. Ask Android to reconnect it.
        if (hasNotificationAccess() && NexusListener.live == null) {
            NotificationListenerService.requestRebind(ComponentName(this,NexusListener::class.java))
        }
    }
}

/** What the screens read, refreshed from the local database. */
data class Feed(val mode: String, val items: List<Item> = emptyList(), val points: List<Point> = emptyList(), val history: List<Run> = emptyList()) {
    /** Sample data is dated, so its periods end at its newest entry. */
    val now: Long get() = if (mode == "demo") points.maxOfOrNull { it.time } ?: System.currentTimeMillis() else System.currentTimeMillis()
}

private val tabs = listOf("Home" to Icons.Filled.Home, "Alerts" to Icons.Filled.Notifications, "Mail" to Icons.Filled.Email,
    "Analytics" to Glyphs.chart, "Settings" to Icons.Filled.Settings)

@Composable private fun Hub(activity: ComponentActivity, deviceInbox: Boolean, mailSession: MailSession, showIntro: ()->Unit) {
    var page by rememberSaveable { mutableStateOf(if(deviceInbox) "Alerts" else "Home") }
    var section by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(if(deviceInbox) "device" else activity.prefs().getString("mode","demo")!!) }
    var filter by rememberSaveable { mutableStateOf("All") }
    var query by rememberSaveable { mutableStateOf("") }
    var span by rememberSaveable { mutableStateOf(Span.Day) }
    var feed by remember { mutableStateOf(Feed(mode)) }
    val store = remember { Store.get(activity) }
    LaunchedEffect(mode) {
        feed = Feed(mode)
        withContext(Dispatchers.IO) { if (mode=="demo") store.seed(activity) }
        while(true) {
            feed = withContext(Dispatchers.IO) { Feed(mode, store.items(mode), store.points(mode), store.history()) }
            delay(2000)
        }
    }
    val select = { next: String -> mode = next; activity.prefs().edit().putString("mode",next).apply() }
    fun open(tab: String, sub: String = "") { page = tab; section = sub; query = "" }
    BackHandler(enabled = section.isNotEmpty() || page != "Home") { if (section.isNotEmpty()) section = "" else open("Home") }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Header(page, section, mode, back = { section = "" }, alerts = { filter = "Priority"; open("Alerts") })
        key(page, section) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth().imePadding(), rememberLazyListState(),
                PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (page) {
                    "Home" -> home(activity, feed, { filter = it; open("Alerts") }, { open("Settings", it) })
                    "Alerts" -> alerts(feed, filter, query, { filter = it }, { query = it })
                    "Mail" -> mail(activity, feed, mailSession, query, { query = it }, { open("Settings", "Connected account") })
                    "Analytics" -> analytics(feed, span) { span = it }
                    else -> settings(activity, feed, section, mailSession, select, { section = it }, showIntro)
                }
            }
        }
        BottomBar(page) { open(it) }
    }
}

@Composable private fun Header(page: String, section: String, mode: String, back: ()->Unit, alerts: ()->Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (section.isNotEmpty()) IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        else if (page == "Home") NexusMark() else Tile(tabs.first { it.first == page }.second)
        Column(Modifier.weight(1f)) {
            val title = when { section.isNotEmpty() -> section; page == "Home" -> "NEXUS"; else -> page }
            Text(title, fontSize = if (section.isNotEmpty()) 19.sp else 24.sp, fontWeight = FontWeight.Bold, letterSpacing = if (title == "NEXUS") 2.sp else 0.sp)
            Note(when { section.isNotEmpty() -> "Settings"; page == "Home" -> "Communication Hub"; page == "Alerts" -> "Unified notifications"
                page == "Mail" -> "Mail alerts and Gmail"; page == "Analytics" -> "Insights and trends"; else -> "Configure NEXUS" })
        }
        Text(if (mode == "demo") "Mock data" else "On device", Modifier.clip(CircleShape).background(Color.White.copy(.10f))
            .padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 12.sp, color = Nx.sage)
        if (page == "Home") IconButton(onClick = alerts) { Icon(Icons.Filled.Notifications, "Priority alerts") }
    }
}

@Composable private fun BottomBar(page: String, open: (String)->Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
        Glass(Modifier.fillMaxWidth(), padding = 6.dp) {
            Row {
                tabs.forEach { (name, icon) ->
                    val on = page == name
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) Nx.mint.copy(.20f) else Color.Transparent)
                        .clickable { open(name) }.heightIn(min = 52.dp).padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(icon, null, Modifier.size(21.dp), if (on) Nx.mint else Nx.sage)
                        Text(name, fontSize = 11.sp, color = if (on) Nx.mist else Nx.sage, maxLines = 1)
                    }
                }
            }
        }
    }
}
