package com.enmanager.app.ui

import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.Manifest
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enmanager.app.data.FileCategory
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.*
import java.io.*
import java.net.*

private const val BEACON_PORT = 8987
private const val FILE_PORT = 8988

private data class Peer(val ip: String, val name: String, val seen: Long)
private data class Progress(val name: String, val part: Float, val failed: Boolean = false)

private fun copyExact(input: InputStream, output: OutputStream, size: Long, onPart: (Float) -> Unit) {
    val buffer = ByteArray(64 * 1024)
    var done = 0L
    var shown = -1
    while (done < size) {
        val n = input.read(buffer, 0, minOf(buffer.size.toLong(), size - done).toInt())
        if (n < 0) throw EOFException()
        output.write(buffer, 0, n)
        done += n
        val percent = (done * 100 / size).toInt()
        if (percent != shown) { shown = percent; onPart(percent / 100f) }
    }
    output.flush()
}

private fun sendFile(ip: String, entry: FileEntry, onPart: (Float) -> Unit) {
    Socket().use { socket ->
        socket.connect(InetSocketAddress(ip, FILE_PORT), 5000)
        socket.soTimeout = 30000
        val out = DataOutputStream(socket.getOutputStream())
        val file = File(entry.path)
        out.writeUTF(entry.name)
        out.writeLong(file.length())
        file.inputStream().use { copyExact(it, out, file.length()) { p -> onPart(p * 0.99f) } }
        check(socket.getInputStream().read() == 1)
        onPart(1f)
    }
}

private fun receiveFile(socket: Socket, onProgress: (String, Progress) -> Unit) {
    socket.use {
        it.soTimeout = 30000
        val input = DataInputStream(it.getInputStream())
        val name = File(input.readUTF()).name.takeUnless { n -> n.isBlank() || n == ".." } ?: "file"
        val size = input.readLong()
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ENmanager")
        dir.mkdirs()
        val key = "${System.nanoTime()}"
        val part = File(dir, "$key.part")
        try {
            part.outputStream().use { out -> copyExact(input, out, size) { p -> onProgress(key, Progress(name, p)) } }
            // Бар файлдың үстіне жазбаймыз
            var target = File(dir, name)
            var i = 1
            while (target.exists()) target = File(dir, "(${i++}) $name")
            check(part.renameTo(target))
            onProgress(key, Progress(target.name, 1f))
            it.getOutputStream().write(1)
        } catch (e: Exception) {
            part.delete()
            onProgress(key, Progress(name, 0f, failed = true))
        }
    }
}

@Composable
fun RadarTransferScreen(repo: StorageRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // null = басты бет, false = жіберу, true = қабылдау
    var mode by remember { mutableStateOf<Boolean?>(null) }
    val receiving = mode == true
    var searching by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("Фото") }
    var files by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    val selected = remember { mutableStateMapOf<String, FileEntry>() }
    val progress = remember { mutableStateMapOf<String, Progress>() }
    val peers = remember { mutableStateMapOf<String, Peer>() }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(tab) {
        files = when (tab) {
            "Фото" -> repo.loadCategoryFiles(FileCategory.PHOTO)
            "Видео" -> repo.loadCategoryFiles(FileCategory.VIDEO)
            "Аудио" -> repo.loadCategoryFiles(FileCategory.AUDIO)
            "Документы" -> repo.loadCategoryFiles(FileCategory.DOC)
            "Архивы" -> repo.loadCategoryFiles(FileCategory.ARCHIVE)
            else -> repo.loadApkFiles()
        }
    }

    // Жіберуші: маңайдағы қабылдаушыларды іздейді
    LaunchedEffect(searching) {
        if (!searching) return@LaunchedEffect
        peers.clear()
        withContext(Dispatchers.IO) {
            runCatching {
                DatagramSocket(null).use { socket ->
                    socket.reuseAddress = true
                    socket.bind(InetSocketAddress(BEACON_PORT))
                    socket.soTimeout = 1000
                    val buffer = ByteArray(256)
                    while (isActive) {
                        val packet = DatagramPacket(buffer, buffer.size)
                        try {
                            socket.receive(packet)
                            val text = String(packet.data, 0, packet.length)
                            val ip = packet.address.hostAddress
                            if (ip != null && text.startsWith("ENM|")) peers[ip] = Peer(ip, text.drop(4), System.currentTimeMillis())
                        } catch (_: SocketTimeoutException) {
                        }
                        peers.values.filter { System.currentTimeMillis() - it.seen > 4000 }.forEach { peers.remove(it.ip) }
                    }
                }
            }.onFailure { error = "Іздеу қосылмады: ${it.message}" }
        }
    }

    // Қабылдаушы: өзін жариялап, файлдарды күтеді
    LaunchedEffect(receiving) {
        if (!receiving) return@LaunchedEffect
        progress.clear()
        withContext(Dispatchers.IO) {
            launch {
                val data = "ENM|${Build.MODEL}".toByteArray()
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    while (isActive) {
                        runCatching {
                            NetworkInterface.getNetworkInterfaces().asSequence()
                                .filter { it.isUp && !it.isLoopback }
                                .flatMap { it.interfaceAddresses.asSequence() }
                                .mapNotNull { it.broadcast }
                                .forEach { socket.send(DatagramPacket(data, data.size, it, BEACON_PORT)) }
                        }
                        delay(1000)
                    }
                }
            }
            runCatching {
                ServerSocket(FILE_PORT).use { server ->
                    server.soTimeout = 1000
                    while (isActive) {
                        try {
                            val socket = server.accept()
                            launch { runCatching { receiveFile(socket) { k, p -> progress[k] = p } } }
                        } catch (_: SocketTimeoutException) {
                        }
                    }
                }
            }.onFailure { error = "Қабылдау қосылмады: ${it.message}" }
        }
    }

    // Алдымен кішілері, бір уақытта 3 файлдан
    fun send(peer: Peer) {
        if (sending) return
        sending = true
        searching = false
        progress.clear()
        val queue = selected.values.sortedBy { it.sizeBytes }
        queue.forEach { progress[it.path] = Progress(it.name, 0f) }
        scope.launch {
            val iterator = queue.iterator()
            coroutineScope {
                repeat(3) {
                    launch {
                        while (iterator.hasNext()) {
                            val entry = iterator.next()
                            withContext(Dispatchers.IO) {
                                runCatching { sendFile(peer.ip, entry) { p -> progress[entry.path] = Progress(entry.name, p) } }
                                    .onFailure { progress[entry.path] = Progress(entry.name, 0f, failed = true) }
                            }
                        }
                    }
                }
            }
            sending = false
            selected.clear()
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (mode == null) {
            Spacer(Modifier.height(24.dp))
            BigCard("Отправить", "Файлдарды таңдап жіберу", Icons.Rounded.ArrowUpward, ENColors.Blue, Modifier.weight(1f)) { mode = false }
            Spacer(Modifier.height(14.dp))
            BigCard("Получить", "QR көрсетіп қабылдау", Icons.Rounded.ArrowDownward, ENColors.Success, Modifier.weight(1f)) { mode = true }
            Spacer(Modifier.height(24.dp))
            return@Column
        }
        BackHandler(enabled = !sending) { mode = null; searching = false; progress.clear(); error = "" }
        if (error.isNotEmpty()) Text(error, color = ENColors.Danger, fontSize = 12.sp)
        if (receiving || searching) ConnectionChecks(receiving)

        if (receiving) {
            HotspotQr(showCode = progress.isEmpty())
            Text("Күтіңіз… ${Build.MODEL}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            TransferList(progress, Modifier.weight(1f))
        } else if (searching) {
            Radar(ENColors.Success)
            Text("Қабылдаушының QR кодын камерамен сканерлеп, оның желісіне қосыл да осында қайт", color = ENColors.Text2, fontSize = 12.sp)
            Pill("Камераны ашу", ENColors.Blue) { open(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
            Text(if (peers.isEmpty()) "Смартфон ізделуде…" else "Кімге жіберу керек?", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            LazyColumn(Modifier.weight(1f)) {
                items(peers.values.toList(), key = { it.ip }) { peer ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass(22).clickable { send(peer) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PhoneAndroid, null, tint = ENColors.Success, modifier = Modifier.size(30.dp))
                        Text(peer.name, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
            Pill("Артқа", ENColors.Input) { searching = false }
        } else if (progress.isNotEmpty()) {
            TransferList(progress, Modifier.weight(1f))
            if (!sending) Pill("Дайын", ENColors.Blue) { progress.clear() }
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Фото", "Видео", "Аудио", "Документы", "Архивы", "APK").forEach {
                    Pill(it, if (it == tab) ENColors.Blue else ENColors.Input) { tab = it }
                }
            }
            Pill("Бәрін белгілеу (${files.size})", ENColors.Input) { files.forEach { selected[it.path] = it } }
            LazyColumn(Modifier.weight(1f)) {
                items(files, key = { it.path }) { entry ->
                    val on = entry.path in selected
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).glass(18)
                            .clickable { if (on) selected.remove(entry.path) else selected[entry.path] = entry }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.name, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(StorageRepository.formatSize(entry.sizeBytes), color = ENColors.Text2, fontSize = 11.sp)
                        }
                        Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (on) ENColors.Blue else ENColors.Text3)
                    }
                }
            }
            if (selected.isNotEmpty()) Pill("Жіберу (${selected.size})", ENColors.Blue) { searching = true }
        }
    }
}

private fun Modifier.glass(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.coerceAtMost(100).dp)
    return clip(shape).background(ENColors.GlassFill).border(0.8.dp, ENColors.GlassRim, shape)
}

private fun open(context: Context, vararg intents: Intent) {
    // Бірінші ашылатын баптау бетін қолданамыз
    intents.firstOrNull { runCatching { context.startActivity(it) }.isSuccess }
}

@Composable
private fun ConnectionChecks(receiving: Boolean) {
    val context = LocalContext.current
    fun hasLocation() = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(hasLocation()) }
    var wifi by remember { mutableStateOf(false) }
    var gps by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { allowed = hasLocation() }
    val permissions = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) add("android.permission.NEARBY_WIFI_DEVICES")
    }.toTypedArray()

    LaunchedEffect(Unit) { if (!allowed) ask.launch(permissions) }
    // Баптаудан қайтқанда күйі өзі жаңарады
    LaunchedEffect(Unit) {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        while (true) {
            allowed = hasLocation()
            wifi = wm.isWifiEnabled
            gps = runCatching {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
            delay(1000)
        }
    }

    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(if (allowed) "✓ Рұқсат" else "Рұқсат беру", if (allowed) ENColors.Input else ENColors.Blue) {
            if (!allowed) ask.launch(permissions)
        }
        Pill(if (wifi) "✓ Wi-Fi" else "Wi-Fi қосу", if (wifi) ENColors.Input else ENColors.Blue) {
            val panel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
            open(context, Intent(panel), Intent(Settings.ACTION_WIFI_SETTINGS))
        }
        Pill(if (gps) "✓ GPS" else "GPS қосу", if (gps) ENColors.Input else ENColors.Blue) {
            open(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }
    }
}

@Composable
private fun BigCard(title: String, hint: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxWidth().glass(34).clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(96.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(48.dp))
        }
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        Text(hint, color = ENColors.Text2, fontSize = 13.sp)
    }
}

/** Уақытша точка ашып, оған қосылатын QR кодты көрсетеді. */
@Composable
private fun HotspotQr(showCode: Boolean) {
    val context = LocalContext.current
    var reservation by remember { mutableStateOf<WifiManager.LocalOnlyHotspotReservation?>(null) }
    var network by remember { mutableStateOf<Pair<String, String>?>(null) }
    var status by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        onDispose {
            active = false
            reservation?.close()
        }
    }

    @Suppress("DEPRECATION")
    fun start() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            status = "Точканы баптаудан қос"
            open(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))
            return
        }
        status = "Точка қосылуда…"
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        runCatching {
            wm.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(r: WifiManager.LocalOnlyHotspotReservation) {
                    if (!active) { r.close(); return }
                    reservation = r
                    network = if (Build.VERSION.SDK_INT >= 30) {
                        r.softApConfiguration.let { (it.ssid ?: "") to (it.passphrase ?: "") }
                    } else {
                        (r.wifiConfiguration?.SSID ?: "") to (r.wifiConfiguration?.preSharedKey ?: "")
                    }
                    status = ""
                }

                override fun onFailed(reason: Int) {
                    status = "Точка қосылмады. Кәдімгі точка мен Wi-Fi-ды өшіріп, қайта бас"
                }
            }, null)
        }.onFailure { status = "Алдымен рұқсат беріп, GPS қос" }
    }

    // Қабылдау кезінде код жасырылады, бірақ точка жабылмайды
    if (!showCode) return
    val current = network
    if (current == null) {
        Radar(ENColors.BlueBright)
        Pill("Точканы қосу", ENColors.Blue) { if (reservation == null) start() }
        if (status.isNotEmpty()) Text(status, color = ENColors.Text2, fontSize = 12.sp)
    } else {
        fun escape(v: String) = v.replace(Regex("([\\\\;,:\"])"), "\\\\$1")
        val matrix = remember(current) {
            QRCodeWriter().encode("WIFI:T:WPA;S:${escape(current.first)};P:${escape(current.second)};;", BarcodeFormat.QR_CODE, 0, 0)
        }
        Canvas(Modifier.size(220.dp).clip(RoundedCornerShape(24.dp)).background(Color.White).padding(8.dp)) {
            val cell = size.width / matrix.width
            for (x in 0 until matrix.width) for (y in 0 until matrix.height) {
                if (matrix.get(x, y)) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
        Text("${current.first}  •  ${current.second}", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(8.dp))
    }
}

@Composable
private fun Pill(text: String, color: Color, onClick: () -> Unit) {
    Box(Modifier.padding(vertical = 8.dp).clip(CircleShape).background(color).clickable { onClick() }.padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Radar(color: Color) {
    val wave by rememberInfiniteTransition(label = "radar").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "wave"
    )
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            repeat(3) {
                val p = (wave + it / 3f) % 1f
                drawCircle(color.copy(alpha = (1f - p) * 0.18f), size.minDimension / 2 * p)
                drawCircle(color.copy(alpha = 1f - p), size.minDimension / 2 * p, style = Stroke(2.dp.toPx()))
            }
            drawArc(color.copy(alpha = 0.25f), wave * 360f, 55f, useCenter = true)
        }
        Icon(Icons.Rounded.WifiTethering, null, tint = Color.White, modifier = Modifier.size(44.dp))
    }
}

@Composable
private fun TransferList(progress: Map<String, Progress>, modifier: Modifier) {
    LazyColumn(modifier.fillMaxWidth()) {
        items(progress.entries.toList(), key = { it.key }) { (_, item) ->
            val bar by animateFloatAsState(item.part, tween(300), label = "bar")
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass(18).padding(14.dp)) {
                Text(item.name, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                LinearProgressIndicator(progress = { bar }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Text(
                    if (item.failed) "Қате" else if (item.part >= 1f) "✓ Дайын" else if (item.part > 0f) "${(item.part * 100).toInt()}%" else "Кезекте",
                    color = if (item.failed) ENColors.Danger else ENColors.Text2, fontSize = 11.sp
                )
            }
        }
    }
}
