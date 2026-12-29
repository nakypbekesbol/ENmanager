package com.enmanager.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.enmanager.app.ui.theme.ENColors
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors

/** Разбирает строку вида WIFI:T:WPA;S:имя;P:пароль;; */
private fun parseWifi(text: String): Pair<String, String>? {
    if (!text.startsWith("WIFI:")) return null
    fun field(name: String): String? =
        Regex("(?:^|;)$name:((?:\\\\.|[^;\\\\])*)").find(text.removePrefix("WIFI:"))
            ?.groupValues?.get(1)?.replace(Regex("\\\\(.)"), "$1")
    val ssid = field("S") ?: return null
    return ssid to (field("P") ?: "")
}

internal class HotspotLink(context: Context) {
    private val manager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var callback: ConnectivityManager.NetworkCallback? = null
    private val main = Handler(Looper.getMainLooper())

    var connected by mutableStateOf(false)
        private set
    var receiverIp by mutableStateOf<String?>(null)
        private set
    var status by mutableStateOf("")
        private set

    fun connect(text: String) {
        if (callback != null) return
        val wifi = parseWifi(text)
        if (wifi == null) {
            status = "Это не QR-код получателя"
            return
        }
        if (Build.VERSION.SDK_INT < 29) {
            status = "Подключитесь вручную: ${wifi.first}, пароль ${wifi.second}"
            return
        }
        status = "Подключение к ${wifi.first}…"
        val specifier = WifiNetworkSpecifier.Builder().setSsid(wifi.first)
        if (wifi.second.isNotEmpty()) specifier.setWpa2Passphrase(wifi.second)
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(specifier.build())
            .build()
        val listener = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                // Все соединения приложения идут через точку получателя
                manager.bindProcessToNetwork(network)
                main.post { connected = true; status = "Подключено" }
            }

            override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
                val ip = (if (Build.VERSION.SDK_INT >= 30) properties.dhcpServerAddress?.hostAddress else null)
                    ?: properties.routes.firstNotNullOfOrNull { it.gateway?.takeIf { g -> !g.isAnyLocalAddress }?.hostAddress }
                main.post { receiverIp = ip }
            }

            override fun onUnavailable() {
                main.post { status = "Не удалось подключиться. Отсканируйте ещё раз"; release() }
            }

            override fun onLost(network: Network) {
                main.post { status = "Связь потеряна"; release() }
            }
        }
        callback = listener
        runCatching { manager.requestNetwork(request, listener) }
            .onFailure { status = "Ошибка подключения: ${it.message}"; callback = null }
    }

    fun release() {
        callback?.let { runCatching { manager.unregisterNetworkCallback(it) } }
        callback = null
        connected = false
        receiverIp = null
        manager.bindProcessToNetwork(null)
    }
}

@Composable
internal fun rememberHotspotLink(): HotspotLink {
    val context = LocalContext.current
    val link = remember { HotspotLink(context) }
    DisposableEffect(link) { onDispose { link.release() } }
    return link
}

private fun decode(image: ImageProxy): String? = runCatching {
    val plane = image.planes[0]
    val buffer = plane.buffer
    val data = ByteArray(plane.rowStride * image.height)
    buffer.get(data, 0, minOf(buffer.remaining(), data.size))
    val source = PlanarYUVLuminanceSource(data, plane.rowStride, image.height, 0, 0, image.width, image.height, false)
    MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text
}.getOrNull()

@Composable
internal fun QrScanner(onCode: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val callback by rememberUpdatedState(onCode)
    val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    if (!allowed) {
        Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            Text("Нет доступа к камере. Разрешите его в настройках приложения.", color = ENColors.Text2, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        return
    }

    val view = remember {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }
    DisposableEffect(owner) {
        val executor = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(context)
        var disposed = false
        var provider: ProcessCameraProvider? = null
        val preview = Preview.Builder().build()
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        var last = ""
        var lastTime = 0L
        future.addListener({
            if (!disposed) runCatching {
                preview.setSurfaceProvider(view.surfaceProvider)
                analysis.setAnalyzer(executor) { image ->
                    val text = decode(image)
                    image.close()
                    val now = System.currentTimeMillis()
                    if (text != null && (text != last || now - lastTime > 4000)) {
                        last = text
                        lastTime = now
                        view.post { if (!disposed) callback(text) }
                    }
                }
                provider = future.get()
                provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            analysis.clearAnalyzer()
            provider?.unbind(preview, analysis)
            executor.shutdown()
        }
    }
    AndroidView({ view }, Modifier.size(240.dp).clip(RoundedCornerShape(28.dp)))
}
