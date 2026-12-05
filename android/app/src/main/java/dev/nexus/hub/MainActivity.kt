package dev.nexus.hub

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.app.NotificationManagerCompat
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val mist = Color(0xffebf1ed)
private val sage = Color(0xffb9cabe)
private val moss = Color(0xff81938a)
private val pine = Color(0xff50605a)
private val dark = Color(0xff2d2e2b)
private val ink = Color(0xff121212)
private val sections = listOf("Home","Alerts","Mail","Analytics","Settings")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (!prefs().contains("interval")) ReviewWorker.schedule(this,30)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = pine, onPrimary = mist, surface = mist, onSurface = ink)) {
                Hub(this,intent.getBooleanExtra("deviceInbox",false))
            }
        }
    }
}
@Composable private fun Mark() {
    val transition = rememberInfiniteTransition(label="Liquid mark")
    val flow by transition.animateFloat(0f,1f,infiniteRepeatable(tween(3500),RepeatMode.Reverse),label="Flow")
    Canvas(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(dark)) {
        val w = size.width
        val path = Path().apply {
            moveTo(.23f*w,.69f*w)
            cubicTo(.37f*w,.12f*w,(.38f+flow*.03f)*w,.29f*w,.50f*w,.5f*w)
            cubicTo(.64f*w,.79f*w,.66f*w,.80f*w,.77f*w,.30f*w)
        }
        drawPath(path,sage,style=androidx.compose.ui.graphics.drawscope.Stroke(3.8.dp.toPx(),cap=StrokeCap.Round))
    }
}
@Composable private fun Panel(content: @Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Color.White.copy(.84f),mist)))
        .border(1.dp,Color.White,RoundedCornerShape(22.dp)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
}
@Composable private fun Heading(text: String) = Text(text,fontSize=24.sp,fontFamily=FontFamily.Serif,color=ink)
@Composable private fun Hub(context: Context, deviceInbox: Boolean) {
    var page by rememberSaveable { mutableStateOf(if(deviceInbox) "Alerts" else "Home") }
    var mode by rememberSaveable { mutableStateOf(if(deviceInbox) "device" else "demo") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var items by remember { mutableStateOf(emptyList<Item>()) }
    var history by remember { mutableStateOf(emptyList<Run>()) }
    val mailSession = remember { MailSession() }
    val store = remember { Store.get(context) }
    LaunchedEffect(mode) {
        items = emptyList()
        withContext(Dispatchers.IO) { if (mode=="demo") store.seed(context) }
        while(true) {
            val read = withContext(Dispatchers.IO) { store.items(mode) to store.history() }
            items = read.first; history = read.second
            delay(2000)
        }
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(sage,mist))).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            Mark(); Text("NEXUS",Modifier.weight(1f),letterSpacing=3.sp); Text(if(mode=="demo") "Mock data" else "On device",color=pine)
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Text(if(page=="Home") "Signal overview" else page,fontSize=38.sp,fontFamily=FontFamily.Serif,color=ink)
            when(page) {
                "Settings" -> Controls(context,mode,{ mode=it },history,mailSession)
                "Analytics" -> {
                    Panel { Heading("Routing breakdown"); items.groupingBy { it.decision.lane }.eachCount().forEach { (lane,count) -> Text("$lane  ·  $count") }; Text("${items.size} recent decisions") }
                    Panel { Heading("Router history"); items.take(20).forEach { Text("${it.title}  ·  ${it.decision.score}/100  ·  ${it.decision.lane}") } }
                    WorkerHistory(history)
                }
                else -> {
                    if(page=="Home") Panel {
                        Text("PRIORITY INBOX",letterSpacing=2.sp,color=pine)
                        Heading("${items.count { it.decision.lane=="priority" }} priority signals")
                        Text("Scored at 80 or above",color=pine)
                        TextButton(onClick={ page="Alerts"; filter="Priority" }) { Text("Review priority alerts →") }
                    }
                    if(page=="Alerts") Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        listOf("All","Priority","SMS").forEach { f -> FilterChip(selected=filter==f,onClick={filter=f},label={Text(f)}) }
                    }
                    val visible = items.filter { (page!="Mail" || it.channel=="mail") && (page!="Alerts" || when(filter) {
                        "SMS" -> it.channel=="sms"; "Priority" -> it.decision.lane=="priority"; else -> true
                    }) }
                    if(page=="Mail" && mode=="device") Panel { Text(mailSession.summary ?: "Connect read-only Gmail in Settings to see your inbox counts.") }
                    if(visible.isEmpty()) Text("No matching signals.",color=pine)
                    visible.groupBy { it.thread }.forEach { (thread,messages) ->
                        var expanded by rememberSaveable(thread) { mutableStateOf(false) }
                        val first = messages.first()
                        val highest = messages.maxBy { it.decision.score }
                        Panel {
                            Text(first.channel.uppercase()+"  /  "+first.source,color=pine,fontSize=12.sp)
                            Heading(first.title)
                            Text("${highest.decision.category}  ·  ${highest.decision.score}/100")
                            if(messages.size>1) {
                                TextButton(onClick={ expanded=!expanded }) { Text(if(expanded) "Collapse conversation" else "Open conversation (${messages.size})") }
                                if(expanded) messages.drop(1).forEach { Text(it.title) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(Modifier.fillMaxWidth().background(dark).padding(vertical=6.dp)) {
            sections.forEach { tab ->
                Box(Modifier.weight(1f).heightIn(min=48.dp).clickable { page=tab },contentAlignment=Alignment.Center) {
                    Text(tab,color=if(page==tab) Color.White else sage,fontSize=12.sp)
                }
            }
        }
    }
}
@Composable private fun WorkerHistory(history: List<Run>) {
    Panel {
        Heading("Worker history")
        if(history.isEmpty()) Text("No device runs yet.")
        history.forEach { Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.time))+"  ·  "+it.status) }
    }
}
@Composable private fun Controls(context: Context, mode: String, select: (String)->Unit, history: List<Run>, mailSession: MailSession) {
    val prefs = context.prefs()
    var mirror by remember { mutableStateOf(prefs.getBoolean("mirror",false)) }
    val permit = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted -> mirror=granted; prefs.edit().putBoolean("mirror",granted).apply() }
    var capture by remember { mutableStateOf(prefs.getBoolean("capture",false)) }
    var interval by remember { mutableIntStateOf(prefs.getInt("interval",30)) }
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var paired by remember { mutableStateOf(prefs.contains("pair")) }
    Panel {
        Heading("Inbox source")
        Row { listOf("demo","device").forEach { key -> TextButton(onClick={select(key)}) { Text((if(key==mode) "● " else "")+if(key=="demo") "Mock data" else "This phone") } } }
        Text("Save category, score and time for supported device alerts. Message text stays out of storage.")
        Row(verticalAlignment=Alignment.CenterVertically) { Text("Local capture",Modifier.weight(1f)); Switch(checked=capture,onCheckedChange={capture=it;prefs.edit().putBoolean("capture",it).apply()}) }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Also notify for priority signals",Modifier.weight(1f))
            Switch(checked=mirror,onCheckedChange={ enabled ->
                if(enabled && android.os.Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                    permit.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else { mirror=enabled; prefs.edit().putBoolean("mirror",enabled).apply() }
            })
        }
        TextButton(onClick={context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}) { Text("Android notification access ↗") }
        val access = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
        Text(if(access) "System access granted" else "System access required",color=pine)
    }
    Panel {
        Heading("Review interval")
        Row { listOf(15,30,60).forEach { n -> TextButton(onClick={ReviewWorker.schedule(context,n);interval=n}) { Text((if(n==interval) "● " else "")+"$n min") } } }
        TextButton(onClick={ReviewWorker.now(context)}) { Text("Run review now") }
    }
    Panel {
        Heading("Laptop pairing")
        Text("Share encrypted category totals from this phone. Pairing lasts 24 hours.")
        if(!paired) {
            OutlinedTextField(value=code,onValueChange={code=it.take(2048)},label={Text("Pairing code from laptop")})
            Button(onClick={
                runCatching { Sync.pair(context,code.trim()) }.onSuccess { paired=true;code="";status="Paired";ReviewWorker.now(context) }
                    .onFailure { status="Check the complete pairing code." }
            },enabled=code.isNotBlank()) { Text("Pair and share counts") }
        } else TextButton(onClick={Sync.forget(context);paired=false;status="Sync stopped on this phone"}) { Text("Forget laptop") }
        if(status.isNotEmpty()) Text(status)
    }
    Panel { Heading("Google account"); GoogleControls(context as ComponentActivity,mailSession) }
    WorkerHistory(history)
}
