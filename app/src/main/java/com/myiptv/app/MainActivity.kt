package com.myiptv.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val LocalPal = compositionLocalOf { Pals[0] }

sealed class Scr {
    object Home : Scr()
    object Settings : Scr()
    data class Sec(val k: Kind) : Scr()
    data class Cat(val k: Kind, val c: String) : Scr()
    data class Play(val i: Item, val back: Scr) : Scr()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        setContent { App() }
    }
}

@Composable
fun App() {
    var ver by remember { mutableIntStateOf(0) }
    var themeIdx by remember { mutableIntStateOf(Store.theme.coerceIn(0, Pals.size - 1)) }
    var scr by remember { mutableStateOf<Scr>(Scr.Home) }
    val pal = Pals[themeIdx]
    val data = remember(ver) { Kind.values().associateWith { Store.load(it) } }

    BackHandler(scr !is Scr.Home) {
        scr = when (val s = scr) {
            is Scr.Cat -> Scr.Sec(s.k)
            is Scr.Play -> s.back
            else -> Scr.Home
        }
    }
    CompositionLocalProvider(LocalPal provides pal) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(pal.bg, pal.bg2)))) {
            when (val s = scr) {
                is Scr.Home -> Home { scr = it }
                is Scr.Sec -> Section(s.k, data[s.k] ?: emptyList(), { scr = Scr.Home }, { scr = Scr.Cat(s.k, it) }) { scr = Scr.Play(it, s) }
                is Scr.Cat -> Category(s, data[s.k] ?: emptyList(), { scr = Scr.Sec(s.k) }) { scr = Scr.Play(it, s) }
                is Scr.Play -> Player(s.i)
                is Scr.Settings -> SettingsScreen(themeIdx, { themeIdx = it; Store.theme = it }, { ver++ }) { scr = Scr.Home }
            }
        }
    }
}

@Composable
fun T(s: String, size: Int = 16, bold: Boolean = false, align: TextAlign = TextAlign.Center, max: Int = 2) {
    Text(s, color = LocalPal.current.text, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = align, maxLines = max, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Tile(modifier: Modifier = Modifier, selected: Boolean = false, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    var f by remember { mutableStateOf(false) }
    val sh = RoundedCornerShape(16.dp)
    val hi = f || selected
    Column(
        modifier.onFocusChanged { f = it.isFocused }.clip(sh)
            .background(if (hi) p.accent.copy(alpha = .28f) else p.card)
            .border(if (f) 4.dp else 1.dp, if (hi) p.accent else p.accent.copy(alpha = .3f), sh)
            .clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, content = content
    )
}

@Composable
fun Btn(text: String, onClick: () -> Unit) {
    val p = LocalPal.current
    var f by remember { mutableStateOf(false) }
    val fg = if (p.accent.luminance() > .5f) Color.Black else Color.White
    Box(
        Modifier.onFocusChanged { f = it.isFocused }.clip(RoundedCornerShape(12.dp))
            .background(p.accent).border(if (f) 4.dp else 0.dp, p.text, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp)
    ) { Text(text, color = fg, fontWeight = FontWeight.Bold) }
}

@Composable
fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Btn("◀", onBack); Spacer(Modifier.width(16.dp)); T(title, 26, true, TextAlign.Start, 1)
    }
}

@Composable
fun Clock() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); kotlinx.coroutines.delay(15000) } }
    Column(horizontalAlignment = Alignment.End) {
        T(SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now), 34, true, max = 1)
        T(SimpleDateFormat("EEEE d MMM", Locale.getDefault()).format(now).uppercase(), 12, max = 1)
    }
}

@Composable
fun Brand() { Row(verticalAlignment = Alignment.CenterVertically) { Text("📺", fontSize = 28.sp); Spacer(Modifier.width(8.dp)); T("MyIPTV", 24, true, max = 1) } }

@Composable
fun Panel(modifier: Modifier, icon: String, label: String, onClick: () -> Unit) {
    val p = LocalPal.current
    var f by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (f) 1.07f else 1f)
    Box(
        modifier.zIndex(if (f) 1f else 0f).graphicsLayer { scaleX = sc; scaleY = sc }.onFocusChanged { f = it.isFocused }
            .clip(RoundedCornerShape(6.dp)).background(Brush.verticalGradient(listOf(p.accent, p.card)))
            .border(if (f) 4.dp else 0.dp, Color.White, RoundedCornerShape(6.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(Modifier.padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 60.sp)
            Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1)
        }
    }
}

@Composable
fun Home(go: (Scr) -> Unit) {
    val e = listOf(Triple("📡", "Live", Scr.Sec(Kind.LIVE) as Scr), Triple("📺", "Series", Scr.Sec(Kind.SERIES) as Scr),
        Triple("🎬", "Movies", Scr.Sec(Kind.MOVIE) as Scr), Triple("⚙️", "Settings", Scr.Settings as Scr))
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) { Brand(); Spacer(Modifier.weight(1f)); Clock() }
        Row(Modifier.fillMaxWidth().weight(1f).padding(vertical = 24.dp, horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            e.forEach { (ic, n, s) -> Panel(Modifier.weight(1f).fillMaxHeight(), ic, n) { go(s) } }
        }
    }
}

@Composable
fun Bubble(label: String, icon: String, logo: String, onClick: () -> Unit) {
    val p = LocalPal.current
    var f by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (f) 1.25f else 1f)
    Box(
        Modifier.zIndex(if (f) 1f else 0f).size(130.dp).graphicsLayer { scaleX = sc; scaleY = sc }.onFocusChanged { f = it.isFocused }
            .clip(CircleShape).background(Brush.linearGradient(listOf(p.accent, p.card)))
            .border(if (f) 4.dp else 2.dp, Color.White.copy(alpha = if (f) 1f else .6f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (logo.isNotBlank()) AsyncImage(logo, null, Modifier.fillMaxSize().alpha(.45f), contentScale = ContentScale.Crop)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 32.sp)
            Text(label.uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(horizontal = 10.dp))
        }
    }
}

private val epRx = Regex("[Ss](\\d{1,2})\\s*[Ee](\\d{1,3})")
private val yrRx = Regex("\\b(19|20)\\d{2}\\b")

@Composable
fun Poster(i: Item, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    var f by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (f) 1.08f else 1f)
    val ep = epRx.find(i.name)
    val yr = yrRx.find(i.name)?.value
    val title = i.name.replace(epRx, "").replace(Regex("[\\[(]?\\b(19|20)\\d{2}\\b[\\])]?"), "").trim(' ', '-', '|')
    Column(
        modifier.zIndex(if (f) 1f else 0f).graphicsLayer { scaleX = sc; scaleY = sc }.onFocusChanged { f = it.isFocused }
            .border(if (f) 3.dp else 0.dp, p.accent).background(Color.White).clickable(onClick = onClick)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(.68f).background(Color(0xFF222222)), contentAlignment = Alignment.Center) {
            if (i.logo.isNotBlank()) AsyncImage(i.logo, i.name, Modifier.fillMaxSize(), contentScale = if (Store.fit == 0) ContentScale.Crop else ContentScale.Fit)
            else Text("▶", color = Color.White, fontSize = 34.sp)
            if (ep != null) Box(Modifier.align(Alignment.BottomEnd).background(Color(0xFFD50000)).padding(4.dp)) {
                Text("E:${ep.groupValues[2].padStart(2, '0')}\nS:${ep.groupValues[1].padStart(2, '0')}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
        }
        Column(Modifier.padding(5.dp)) {
            Text(title.ifEmpty { i.name }, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (yr != null) Text(yr, color = Color.Gray, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
fun Section(k: Kind, list: List<Item>, onBack: () -> Unit, open: (String) -> Unit, play: (Item) -> Unit) {
    val p = LocalPal.current
    val groups = remember(list) {
        list.groupBy { classify(k, it) }.toList().filter { it.first != "Local / Storage" }
            .sortedWith(compareBy({ CatOrder.indexOf(it.first).let { i -> if (i < 0) 99 else i } }, { it.first }))
    }
    val recent = remember(list) { list.takeLast(14).reversed() }
    val recentTitle = when (k) { Kind.SERIES -> "NEW EPISODES"; Kind.MOVIE -> "MOST RECENT"; else -> "LATEST CHANNELS" }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Btn("◀", onBack); Spacer(Modifier.width(14.dp)); Brand(); Spacer(Modifier.width(14.dp)); T(k.title, 20, true, max = 1) }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 30.dp, vertical = 30.dp)) {
            item { Bubble("My list", "➕", "") { open("Local / Storage") } }
            items(groups) { (name, l) -> Bubble(name, Flags[name] ?: "📁", l.firstOrNull { it.logo.isNotBlank() }?.logo ?: "") { open(name) } }
        }
        if (list.isEmpty()) T("Nothing here yet. Open Settings to add an M3U link/file or videos from storage.", 18)
        else {
            T(recentTitle, 14, true, TextAlign.Start, 1); Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(2.dp).background(p.text)); Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)) {
                items(recent) { i -> Poster(i, Modifier.width(110.dp)) { play(i) } }
            }
        }
    }
}

@Composable
fun Category(s: Scr.Cat, list: List<Item>, onBack: () -> Unit, play: (Item) -> Unit) {
    val p = LocalPal.current
    val base = remember(list, s) { list.filter { classify(s.k, it) == s.c } }
    val genres = remember(base) { listOf("All") + base.map { it.group.ifBlank { "Other" } }.distinct().sorted() }
    var gi by remember { mutableIntStateOf(0) }
    var sort by remember { mutableIntStateOf(0) }
    var q by remember { mutableStateOf("") }
    var showQ by remember { mutableStateOf(false) }
    val shown = remember(base, gi, sort, q) {
        var r = base
        if (gi in 1 until genres.size) r = r.filter { it.group.ifBlank { "Other" } == genres[gi] }
        if (q.isNotBlank()) r = r.filter { it.name.contains(q, true) }
        when (sort) { 1 -> r.sortedBy { it.name.lowercase() }; 2 -> r.reversed(); else -> r }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn("◀", onBack); Spacer(Modifier.width(14.dp))
            T(s.c.uppercase(), 22, true, TextAlign.Start, 1); Spacer(Modifier.width(14.dp)); T(s.k.title, 18, false, TextAlign.Start, 1)
            Spacer(Modifier.weight(1f))
            Btn("🔍 Search") { showQ = !showQ; if (!showQ) q = "" }; Spacer(Modifier.width(8.dp))
            Btn("🎭 ${genres[gi].take(14)}") { gi = (gi + 1) % genres.size }; Spacer(Modifier.width(8.dp))
            Btn("⇅ " + listOf("Default", "A-Z", "Newest")[sort]) { sort = (sort + 1) % 3 }
        }
        if (showQ) OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, label = { Text("Search") },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = p.text, unfocusedTextColor = p.text, focusedBorderColor = p.accent,
                unfocusedBorderColor = p.text.copy(alpha = .5f), focusedLabelColor = p.text, unfocusedLabelColor = p.text.copy(alpha = .7f), cursorColor = p.accent))
        Spacer(Modifier.height(14.dp))
        if (shown.isEmpty()) T("No items. Add content in Settings.", 18)
        else LazyVerticalGrid(GridCells.Adaptive(120.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(6.dp)) {
            items(shown) { i -> Poster(i, Modifier.fillMaxWidth()) { play(i) } }
        }
    }
}

@Composable
fun Player(item: Item) {
    val ctx = LocalContext.current
    val p = remember { ExoPlayer.Builder(ctx).build().apply { setMediaItem(MediaItem.fromUri(Uri.parse(item.url))); prepare(); playWhenReady = true } }
    DisposableEffect(Unit) { onDispose { p.release() } }
    AndroidView({ PlayerView(it).apply { player = p; keepScreenOn = true } }, Modifier.fillMaxSize())
}

@Composable
fun SettingsScreen(themeIdx: Int, setTheme: (Int) -> Unit, changed: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current; val p = LocalPal.current; val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var target by remember { mutableStateOf(Kind.LIVE) }
    var vTarget by remember { mutableStateOf(Kind.MOVIE) }
    var status by remember { mutableStateOf("") }
    var exts by remember { mutableStateOf(Store.exts) }
    var fit by remember { mutableIntStateOf(Store.fit) }

    fun addItems(k: Kind, l: List<Item>) { Store.add(k, l); changed(); status = "Added ${l.size} item(s) to ${k.title}" }

    val m3uPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) scope.launch {
            try {
                val t = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(u)!!.bufferedReader().readText() }
                addItems(target, parseM3u(t))
            } catch (e: Exception) { status = "Error: ${e.message}" }
        }
    }
    val vidPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { us ->
        val out = ArrayList<Item>()
        for (u in us) {
            try { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            var name = u.lastPathSegment ?: "Video"
            ctx.contentResolver.query(u, null, null, null, null)?.use { c ->
                val ix = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && ix >= 0) name = c.getString(ix)
            }
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext.isEmpty() || ext in exts) out.add(Item(name.substringBeforeLast('.'), u.toString(), "", "Local"))
        }
        if (out.isNotEmpty()) addItems(vTarget, out) else status = "No file matched the enabled video formats"
    }

    @Composable fun Chip(t: String, sel: Boolean, click: () -> Unit) = Tile(selected = sel, onClick = click) { T(t, 14, sel, max = 1) }
    @Composable fun Label(t: String) { Spacer(Modifier.height(18.dp)); T(t, 20, true, TextAlign.Start); Spacer(Modifier.height(8.dp)) }

    LazyColumn(Modifier.fillMaxSize().padding(24.dp)) {
        item { Header("Settings", onBack) }
        item {
            Label("Theme color")
            LazyVerticalGrid(GridCells.Adaptive(120.dp), Modifier.height(((Pals.size / 3 + 1) * 70).dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(Pals.indices.toList()) { i ->
                    val q = Pals[i]
                    Tile(Modifier.height(60.dp), selected = i == themeIdx, onClick = { setTheme(i) }) {
                        Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).background(Brush.horizontalGradient(listOf(q.bg, q.bg2, q.accent))).border(1.dp, p.text.copy(alpha = .4f), RoundedCornerShape(8.dp)))
                        T(q.name, 12, max = 1)
                    }
                }
            }
        }
        item {
            Label("Add M3U (link or file) to:")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Kind.values().forEach { k -> Chip(k.title, target == k) { target = k } } }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("M3U link (http://...)") },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = p.text, unfocusedTextColor = p.text, focusedBorderColor = p.accent,
                    unfocusedBorderColor = p.text.copy(alpha = .5f), focusedLabelColor = p.text, unfocusedLabelColor = p.text.copy(alpha = .7f), cursorColor = p.accent))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("Add link") {
                    val u = url.trim()
                    if (u.isNotEmpty()) { status = "Downloading..."; scope.launch {
                        try { val t = withContext(Dispatchers.IO) { URL(u).openStream().bufferedReader().readText() }; addItems(target, parseM3u(t)) }
                        catch (e: Exception) { status = "Error: ${e.message}" } } }
                }
                Btn("Import M3U file") { m3uPicker.launch(arrayOf("*/*")) }
            }
        }
        item {
            Label("Add movie / series from storage (phone, USB, SD)")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip("Movies", vTarget == Kind.MOVIE) { vTarget = Kind.MOVIE }
                Chip("Series", vTarget == Kind.SERIES) { vTarget = Kind.SERIES }
            }
            Spacer(Modifier.height(10.dp))
            Btn("Choose video files") { vidPicker.launch(arrayOf("video/*", "application/octet-stream")) }
        }
        item {
            Label("Video formats accepted")
            LazyVerticalGrid(GridCells.Adaptive(80.dp), Modifier.height(130.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("mp4", "mkv", "avi", "ts", "m3u8", "mov", "webm", "flv", "wmv", "3gp")) { e ->
                    Chip(e, e in exts) { exts = if (e in exts) exts - e else exts + e; Store.exts = exts }
                }
            }
            Label("Image (logo / poster) mode")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip("Fit", fit == 1) { fit = 1; Store.fit = 1; changed() }
                Chip("Crop", fit == 0) { fit = 0; Store.fit = 0; changed() }
            }
        }
        item {
            Label("Clear content")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Kind.values().forEach { k -> Btn("Clear ${k.title}") { Store.clear(k); changed(); status = "${k.title} cleared" } }
            }
            Spacer(Modifier.height(14.dp)); T(status, 15)
        }
    }
}
