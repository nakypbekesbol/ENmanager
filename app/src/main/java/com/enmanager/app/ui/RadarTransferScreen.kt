package com.enmanager.app.ui

import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.Manifest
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.rounded.Add
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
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

private fun sendFile(ip: String, name: String, file: File, onPart: (Float) -> Unit) {
    Socket().use { socket ->
        socket.connect(InetSocketAddress(ip, FILE_PORT), 5000)
        socket.soTimeout = 30000
        val out = DataOutputStream(socket.getOutputStream())
        out.writeUTF(name)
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
        // Из имени убираем всё, что может увести за пределы папки загрузок
        val segments = input.readUTF().split('/', '\\').filter { s -> s.isNotBlank() && s != "." && s != ".." }
        val name = segments.lastOrNull() ?: "file"
        val size = input.readLong()
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ENmanager")
        val folder = segments.dropLast(1).fold(dir) { parent, child -> File(parent, child) }
        folder.mkdirs()
        val key = "${System.nanoTime()}"
        val part = File(folder, "$key.part")
        try {
            part.outputStream().use { out -> copyExact(input, out, size) { p -> onProgress(key, Progress(name, p)) } }
            // Существующие файлы не перезаписываем
            var target = File(folder, name)
            var i = 1
            while (target.exists()) target = File(folder, "(${i++}) $name")
            check(part.renameTo(target))
            onProgress(key, Progress(target.name, 1f))
            it.getOutputStream().write(1)
        } catch (e: Exception) {
            part.delete()
            onProgress(key, Progress(name, 0f, failed = true))
        }
    }
}

/** Приложение из нескольких частей упаковываем в один файл .apks. */
private fun prepare(context: Context, item: SendItem): File {
    if (item.splits.isEmpty()) return File(item.path)
    val result = File(context.cacheDir, "send_${System.nanoTime()}.apks")
    ZipOutputStream(result.outputStream().buffered()).use { zip ->
        (listOf(item.path) + item.splits).forEach { path ->
            zip.putNextEntry(ZipEntry(File(path).name))
            File(path).inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }
    return result
}

/** Выбранную папку разворачиваем в список файлов с сохранением структуры. */
private fun expand(items: Collection<SendItem>): List<SendItem> = items.flatMap { item ->
    val root = File(item.path)
    if (!root.isDirectory) listOf(item)
    else root.walkTopDown().filter { it.isFile }.map {
        SendItem(it.path, it.relativeTo(root.parentFile ?: root).path, it.path, it.length())
    }.toList()
}

@Composable
fun RadarTransferScreen(repo: StorageRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // null = главный экран, false = отправка, true = получение
    var mode by remember { mutableStateOf<Boolean?>(null) }
    val receiving = mode == true
    var searching by remember { mutableStateOf(false) }
    var startTab by remember { mutableStateOf(PickerTab.FILES) }
    val selected = remember { mutableStateMapOf<String, SendItem>() }
    val progress = remember { mutableStateMapOf<String, Progress>() }
    val peers = remember { mutableStateMapOf<String, Peer>() }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    // При входе в «Отправить» просим камеру и геолокацию
    val askSend = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { mode = false }
    fun openPicker(tab: PickerTab) {
        startTab = tab
        askSend.launch(
            buildList {
                add(Manifest.permission.CAMERA)
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= 33) add("android.permission.NEARBY_WIFI_DEVICES")
            }.toTypedArray()
        )
    }

    // Отправитель ищет получателей поблизости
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
            }.onFailure { error = "Поиск не запустился: ${it.message}" }
        }
    }

    // Получатель объявляет о себе и ждёт файлы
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
            }.onFailure { error = "Приём не запустился: ${it.message}" }
        }
    }

    // Сначала маленькие файлы, одновременно по три
    fun send(ip: String) {
        if (sending) return
        sending = true
        progress.clear()
        scope.launch {
            val queue = withContext(Dispatchers.IO) { expand(selected.values.toList()).sortedBy { it.size } }
            queue.forEach { progress[it.key] = Progress(it.name, 0f) }
            val iterator = queue.iterator()
            coroutineScope {
                repeat(3) {
                    launch {
                        while (iterator.hasNext()) {
                            val item = iterator.next()
                            val ok = withContext(Dispatchers.IO) {
                                var file: File? = null
                                val result = runCatching {
                                    val ready = prepare(context, item)
                                    file = ready
                                    val name = if (item.splits.isEmpty()) item.name else item.name.removeSuffix(".apk") + ".apks"
                                    sendFile(ip, name, ready) { p -> progress[item.key] = Progress(item.name, p) }
                                }
                                if (item.splits.isNotEmpty()) file?.delete()
                                result.isSuccess
                            }
                            if (ok) SendHistory.add(context, item)
                            else progress[item.key] = Progress(item.name, 0f, failed = true)
                        }
                    }
                }
            }
            sending = false
            selected.clear()
        }
    }

    fun leave() {
        mode = null
        searching = false
        selected.clear()
        progress.clear()
        error = ""
    }

    if (mode == null) {
        TransferHome(repo, onOpen = { openPicker(it) }, onReceive = { mode = true })
        return
    }

    BackHandler {
        when {
            sending -> Unit
            searching -> { searching = false; progress.clear() }
            else -> leave()
        }
    }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (error.isNotEmpty()) Text(error, color = ENColors.Danger, fontSize = 12.sp)
        if (receiving) {
            ConnectionChecks()
            HotspotQr(showCode = progress.isEmpty())
            Text("Ожидание… ${Build.MODEL}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            TransferList(progress, Modifier.weight(1f).padding(horizontal = 14.dp))
        } else if (!searching) {
            TransferPicker(repo, startTab, selected, Modifier.weight(1f)) { searching = true }
        } else {
            // Подключение держится всё время, пока открыт этот шаг
            val link = rememberHotspotLink()
            if (progress.isEmpty()) {
                ConnectionChecks()
                if (link.connected) Radar(ENColors.Success) else QrScanner { link.connect(it) }
                Text(link.status.ifEmpty { "Наведите камеру на QR-код получателя" }, color = ENColors.Text2, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
                val found = peers.values.toList().ifEmpty {
                    link.receiverIp?.let { listOf(Peer(it, "Получатель", 0L)) } ?: emptyList()
                }
                Text(if (found.isEmpty()) "Поиск смартфона…" else "Кому отправить?", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                LazyColumn(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    items(found, key = { it.ip }) { peer ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass(22).clickable { send(peer.ip) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PhoneAndroid, null, tint = ENColors.Success, modifier = Modifier.size(30.dp))
                            Text(peer.name, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            } else {
                TransferList(progress, Modifier.weight(1f).padding(horizontal = 14.dp))
                if (!sending) Pill("Готово", ENColors.Blue) { searching = false; progress.clear() }
            }
        }
    }
}

private data class Shelf(val title: String, val tab: PickerTab, val color: Color, val items: List<SendItem>)

@Composable
private fun TransferHome(repo: StorageRepository, onOpen: (PickerTab) -> Unit, onReceive: () -> Unit) {
    var collections by remember { mutableStateOf<List<Shelf>>(emptyList()) }
    LaunchedEffect(Unit) {
        suspend fun load(category: FileCategory) = repo.loadCategoryFiles(category).map { it.toSendItem() }
        collections = listOf(
            Shelf("Фото", PickerTab.PHOTO, Color(0xFFFF6B6B), load(FileCategory.PHOTO)),
            Shelf("Видео", PickerTab.VIDEO, Color(0xFF5E7BFF), load(FileCategory.VIDEO)),
            Shelf("Музыка", PickerTab.MUSIC, Color(0xFFBF5AF2), load(FileCategory.AUDIO))
        )
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            collections.forEach { CollectionCard(it) { onOpen(it.tab) } }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionButton("Отправить", Icons.Rounded.ArrowUpward, ENColors.Blue, Modifier.weight(1f)) { onOpen(PickerTab.FILES) }
            ActionButton("Получить", Icons.Rounded.ArrowDownward, ENColors.Input, Modifier.weight(1f), onReceive)
        }
    }
}

@Composable
private fun CollectionCard(data: Shelf, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(132.dp).clip(shape).background(data.color.copy(alpha = 0.28f))) {
            Row(Modifier.align(Alignment.TopCenter).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                data.items.take(4).forEachIndexed { index, item ->
                    Thumb(item, Modifier.size(92.dp).rotate(if (index % 2 == 0) -5f else 5f).shadow(6.dp, RoundedCornerShape(18.dp)))
                }
            }
            // Полупрозрачная «матовая» полоса поверх карточек
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(66.dp).clip(shape)
                    .background(Brush.verticalGradient(listOf(data.color.copy(alpha = 0.72f), data.color.copy(alpha = 0.94f))))
                    .border(1.dp, Color(0x40FFFFFF), shape)
            ) {
                Box(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp).size(34.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, "Открыть", tint = Color.Black, modifier = Modifier.size(22.dp))
                }
            }
        }
        Text(data.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
        Text("${data.items.size} объектов  •  ${StorageRepository.formatSize(data.items.sumOf { it.size })}", color = ENColors.Text2, fontSize = 12.sp)
    }
}

@Composable
private fun ActionButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(50.dp).clip(CircleShape).background(color).clickable { onClick() },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
    }
}

private fun Modifier.glass(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.coerceAtMost(100).dp)
    return clip(shape).background(ENColors.GlassFill).border(0.8.dp, ENColors.GlassRim, shape)
}

private fun open(context: Context, vararg intents: Intent) {
    // Открываем первый доступный экран настроек
    intents.firstOrNull { runCatching { context.startActivity(it) }.isSuccess }
}

@Composable
private fun ConnectionChecks() {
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
    // После возврата из настроек состояние обновляется само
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
        Pill(if (allowed) "✓ Доступ" else "Дать доступ", if (allowed) ENColors.Input else ENColors.Blue) {
            if (!allowed) ask.launch(permissions)
        }
        Pill(if (wifi) "✓ Wi-Fi" else "Включить Wi-Fi", if (wifi) ENColors.Input else ENColors.Blue) {
            val panel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
            open(context, Intent(panel), Intent(Settings.ACTION_WIFI_SETTINGS))
        }
        Pill(if (gps) "✓ GPS" else "Включить GPS", if (gps) ENColors.Input else ENColors.Blue) {
            open(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }
    }
}

/** Открывает временную точку доступа и показывает QR-код для подключения. */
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
            status = "Включите точку доступа в настройках"
            open(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))
            return
        }
        status = "Запуск точки доступа…"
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
                    status = "Не удалось. Выключите обычную точку доступа и Wi-Fi, затем повторите"
                }
            }, null)
        }.onFailure { status = "Сначала дайте доступ и включите GPS" }
    }

    // Во время приёма код скрыт, но точка доступа остаётся
    if (!showCode) return
    val current = network
    if (current == null) {
        Radar(ENColors.BlueBright)
        Pill("Создать точку доступа", ENColors.Blue) { if (reservation == null) start() }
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
                    if (item.failed) "Ошибка" else if (item.part >= 1f) "✓ Готово" else if (item.part > 0f) "${(item.part * 100).toInt()}%" else "В очереди",
                    color = if (item.failed) ENColors.Danger else ENColors.Text2, fontSize = 11.sp
                )
            }
        }
    }
}
