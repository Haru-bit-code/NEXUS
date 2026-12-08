package dev.nexus.hub

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable private fun Stat(modifier: Modifier, icon: ImageVector, value: String, label: String, detail: String, onClick: (()->Unit)? = null) {
    Glass(modifier, onClick, 13.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(icon, 38.dp)
            Column { Text(value, fontSize = 23.sp, fontWeight = FontWeight.Bold); Text(label, fontSize = 12.sp, maxLines = 1) }
        }
        Text(detail, fontSize = 11.sp, color = Nx.mint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable private fun Greeting(feed: Feed) {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    Column {
        Text(if (hour < 12) "Good morning" else if (hour < 17) "Good afternoon" else "Good evening", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Note(if (feed.mode == "demo") "Sample data. Choose This phone in Settings for your own." else "Your communications over the last 24 hours")
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.home(context: Context, feed: Feed, alerts: (String)->Unit, settings: (String)->Unit) {
    val day = Insights.summarize(feed.points, feed.now, Span.Day)
    val important = feed.items.filter { it.decision.lane == "priority" }
    item { Greeting(feed) }
    item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(Modifier.weight(1f), Icons.Filled.Email, "${day.total}", "Total alerts", day.change?.let { (if (it >= 0) "+" else "") + "$it% vs previous day" } ?: "last 24 hours") { alerts("All") }
                Stat(Modifier.weight(1f), Glyphs.shield, "${day.important}", "Important", "scored 80 or above") { alerts("Priority") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(Modifier.weight(1f), Glyphs.layers, "${day.filtered}", "Filtered", "${day.filteredPercent}% below priority")
                Stat(Modifier.weight(1f), Icons.Filled.Refresh, "${feed.history.size}", "Background runs",
                    feed.history.firstOrNull()?.let { "latest " + Insights.ago(it.time, System.currentTimeMillis()) } ?: "none yet") { settings("Background service") }
            }
        }
    }
    item { Card { Title("Notification activity"); AreaChart(day.buckets) } }
    item { Card { Title("By platform"); Donut(day.platforms, "total") } }
    item {
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Title("Top priority alerts") }; TextButton(onClick = { alerts("Priority") }) { Text("View all →") } }
            if (important.isEmpty()) Note("Nothing has reached priority yet.")
            important.sortedByDescending { it.decision.score }.distinctBy { it.thread }.take(3).forEach { item ->
                Row(Modifier.fillMaxWidth().combinedClickable(onClick = { alerts("Priority") }, onDoubleClick = { Source.open(context, item.thread, item.source) }),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(item.source, 36.dp)
                    Column(Modifier.weight(1f)) { OneLine(item.title, FontWeight.Medium); Note(item.source + " · " + Insights.ago(item.time, feed.now)) }
                    Score(item.decision.score)
                }
            }
        }
    }
    item {
        Glass(Modifier.fillMaxWidth(), { alerts("Priority") }) {
            Title("Summary")
            Text("${day.important} important ${if (day.important == 1) "update" else "updates"} from ${day.importantPlatforms} ${if (day.importantPlatforms == 1) "platform" else "platforms"}")
            if (day.importantCategories.isNotEmpty()) Segments(day.importantCategories.map { it.first }, "", { name -> "${day.importantCategories.first { it.first == name }.second} $name" }) { alerts("Priority") }
        }
    }
    if (feed.mode == "device") {
        item { PriorityList(context) }
        item {
            val ready = context.hasNotificationAccess() && context.prefs().getBoolean("capture",false) && NexusListener.live != null
            Glass(Modifier.fillMaxWidth(), { settings("Permissions") }) {
                Title("Capture")
                Check(ready, if (ready) "Receiving notifications" else "Not receiving. Tap to check permissions.")
            }
        }
    }
}

@Composable private fun SearchField(query: String, label: String, change: (String)->Unit) {
    OutlinedTextField(value = query, onValueChange = { change(it.take(80)) }, placeholder = { Text(label) }, singleLine = true,
        leadingIcon = { Icon(Icons.Filled.Search, null) }, shape = CircleShape, modifier = Modifier.fillMaxWidth())
}

private fun List<Item>.matching(query: String) = if (query.isBlank()) this else filter {
    "${it.title} ${it.source} ${it.body} ${it.decision.category}".contains(query.trim(), ignoreCase = true) }

private fun LazyListScope.threads(items: List<Item>, now: Long, empty: String) {
    if (items.isEmpty()) item { Card { Note(empty) } }
    else item { Note("Double-tap a message to open it in its app.") }
    items(items.groupBy { it.thread }.toList(), key = { it.first }) { (thread, messages) -> Thread(thread, messages, now) }
}

@Composable private fun Thread(thread: String, messages: List<Item>, now: Long) {
    var expanded by rememberSaveable(thread) { mutableStateOf(false) }
    val first = messages.first()
    val highest = messages.maxBy { it.decision.score }
    val context = LocalContext.current
    Glass(Modifier.fillMaxWidth(), if (messages.size > 1) ({ expanded = !expanded }) else null, 14.dp,
        onDoubleClick = { Source.open(context, thread, first.source) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(first.source)
            Column(Modifier.weight(1f)) {
                OneLine(first.title, FontWeight.SemiBold)
                Note(first.source + " · " + Insights.ago(first.time, now))
                if (first.body.isNotBlank()) Text(first.body, maxLines = 3, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                Note(highest.decision.category + if (first.channel == "sms") " · SMS" else "")
            }
            Score(highest.decision.score)
        }
        if (messages.size > 1) {
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Collapse conversation" else "Open conversation (${messages.size})") }
            if (expanded) messages.drop(1).forEach { Text(if (it.body.isBlank()) it.title else it.title + "  ·  " + it.body, fontSize = 13.sp) }
        }
    }
}

private fun emptyText(feed: Feed) = if (feed.mode == "device" && feed.items.isEmpty()) "Nothing captured yet. Open Settings, then Permissions, to check capture." else "No matching alerts."

fun LazyListScope.alerts(feed: Feed, filter: String, query: String, choose: (String)->Unit, search: (String)->Unit) {
    val counts = feed.points.groupingBy { it.category }.eachCount()
    val options = listOf("All", "Priority", "SMS") + counts.entries.sortedByDescending { it.value }.map { it.key }
    item { SearchField(query, "Search alerts", search) }
    item {
        Segments(options, filter, { when (it) { "All" -> "All (${feed.points.size})"; "Priority" -> "Priority (${feed.points.count { p -> p.score >= 80 }})"
            "SMS" -> "SMS"; else -> "$it (${counts[it] ?: 0})" } }, choose)
    }
    val visible = feed.items.filter { when (filter) { "All" -> true; "Priority" -> it.decision.lane == "priority"; "SMS" -> it.channel == "sms"; else -> it.decision.category == filter } }
    if (feed.points.size > feed.items.size) item { Note("Listing and search cover the latest ${feed.items.size} alerts.") }
    threads(visible.matching(query), feed.now, emptyText(feed))
}

fun LazyListScope.mail(context: Context, feed: Feed, session: MailSession, query: String, search: (String)->Unit, connect: ()->Unit) {
    val mails = feed.items.filter { it.channel == "mail" || it.source.contains("mail", ignoreCase = true) }
    if (feed.mode == "device") item {
        LinkRow(Icons.Filled.Email, session.email ?: "Gmail", session.summary ?: "Connect read-only Gmail to see inbox counts", connect)
    }
    item { SearchField(query, "Search mail alerts", search) }
    if (session.recent.isNotEmpty()) {
        item { Segments(listOf("Primary", "Promotions", "Updates"), session.folder) { session.folder = it } }
        val shown = session.recent.filter { it.folder == session.folder && (it.sender + " " + it.subject).contains(query, ignoreCase = true) }
        if (shown.isEmpty()) item { Note("No recent Gmail in this folder.") }
        items(shown.size) { index ->
            val row = shown[index]
            Glass(Modifier.fillMaxWidth(), padding = 12.dp, onDoubleClick = { Source.open(context, null, "Gmail") }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(row.sender)
                    Column(Modifier.weight(1f)) {
                        OneLine((if (row.unread) "● " else "") + row.sender, FontWeight.SemiBold)
                        Note(row.subject)
                    }
                    Score(row.decision.score)
                }
            }
        }
        item { Title("Mail notifications") }
    }
    threads(mails.matching(query), feed.now, if (feed.mode == "device") "No mail notifications captured yet." else "No matching mail.")
}

fun LazyListScope.analytics(feed: Feed, span: Span, choose: (Span)->Unit) {
    val summary = Insights.summarize(feed.points, feed.now, span)
    item { Segments(Span.values().map { it.name }, span.name, { Span.valueOf(it).title }) { choose(Span.valueOf(it)) } }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat(Modifier.weight(1f), Glyphs.chart, summary.change?.let { (if (it >= 0) "+" else "") + "$it%" } ?: "${summary.total}",
                if (summary.change == null) "Alerts" else "Change", if (summary.change == null) "no earlier period yet" else "vs previous ${span.title}")
            Stat(Modifier.weight(1f), Glyphs.layers, "${summary.filteredPercent}%", "Filtered", "${summary.filtered} below priority")
        }
    }
    item { Card { Title("Notification trend"); Bars(summary.buckets) } }
    item { Card { Title("By category"); Donut(summary.categories, "alerts") } }
    item {
        Card {
            Title("Routing")
            listOf("priority" to "Priority (80+)", "grouped" to "Grouped (50–79)", "quiet" to "Quiet (below 50)").forEach { (lane, label) ->
                val count = feed.points.count { it.time > feed.now - span.bucket * span.count && Decision("", it.score).lane == lane }
                Row { Text(label, Modifier.weight(1f)); Text("$count") }
                LinearProgressIndicator(progress = { count.toFloat() / maxOf(summary.total, 1) }, modifier = Modifier.fillMaxWidth(), trackColor = Nx.dark)
            }
        }
    }
    item {
        Card {
            Title("Router history")
            feed.items.take(10).forEach { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.weight(1f)) { OneLine(it.title) }; Note("${it.decision.score} · ${it.decision.lane}") } }
        }
    }
    item { WorkerHistory(feed.history) }
}

@Composable fun WorkerHistory(history: List<Run>) {
    Card {
        Title("Worker history")
        if (history.isEmpty()) Note("No device runs yet.")
        history.take(10).forEach { Note(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.time)) + "  ·  " + it.status) }
    }
}

@Composable fun Choice(label: String, selected: Level, choose: (Level)->Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label)
        Segments(Level.values().map { it.name }, selected.name) { choose(Level.valueOf(it)) }
    }
}

@Composable fun PriorityList(context: Context) {
    var profile by remember { mutableStateOf(Profile.load(context)) }
    var people by remember { mutableStateOf(emptyList<Person>()) }
    var all by rememberSaveable { mutableStateOf(false) }
    val learning = context.prefs().getBoolean("learn",false)
    LaunchedEffect(Unit) { while(true) { people = withContext(Dispatchers.IO) { Memory.people(Store.get(context).facts()) }; delay(2000) } }
    Card {
        Title("Your priority list")
        if (people.isEmpty()) Note(if (learning) "Senders appear here as alerts arrive." else "Turn on Learn my priorities in Settings, under AI & prioritization.")
        // A sender you set yourself is ranked by that choice.
        val ranked = people.map { it to Profile(people=profile.people).apply(Decision(it.category,it.rank),"","",false,it.who).score }
            .sortedByDescending { it.second }
        ranked.take(if(all) 50 else 5).forEach { (person,score) ->
            var editing by rememberSaveable(person.who) { mutableStateOf(false) }
            Glass(Modifier.fillMaxWidth(), { editing = !editing }, 10.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(person.name, 34.dp)
                    Column(Modifier.weight(1f)) { OneLine(person.name, FontWeight.Medium); Note(person.sources.joinToString(", ") + " · " + person.reason) }
                    Score(score)
                }
                if (editing) Choice("Your choice", profile.people[person.who] ?: Level.Normal) {
                    profile = Profile.load(context).let { p -> p.copy(people = p.people + (person.who to it)) }; profile.save(context)
                }
            }
        }
        if (ranked.size > 5) TextButton(onClick={all=!all}) { Text(if(all) "Show top 5" else "Show more (${ranked.size})") }
        if (people.isNotEmpty()) Note("Tap a sender to set High or Low. Normal follows what was learned.")
    }
}
