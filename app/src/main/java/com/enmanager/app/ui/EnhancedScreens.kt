package com.enmanager.app.ui

import android.content.Intent
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.io.OutputStream
import java.net.URLDecoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import androidx.compose.foundation.lazy.grid.items as gridItems
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.enmanager.app.data.TrashItem
import com.enmanager.app.ui.theme.ENColors

private data class CloudItem(val name: String, val brand: CloudBrand, val iconRes: String, val url: String)

private val cloudServices = listOf(
    CloudItem("Google Диск", CloudBrand.GOOGLE_DRIVE, "cloud_gdrive", "https://drive.google.com"),
    CloudItem("Яндекс Диск", CloudBrand.YANDEX_DISK, "cloud_yandex", "https://disk.yandex.ru"),
    CloudItem("Microsoft OneDrive", CloudBrand.ONEDRIVE, "cloud_onedrive", "https://onedrive.live.com"),
    CloudItem("Dropbox", CloudBrand.DROPBOX, "cloud_dropbox", "https://www.dropbox.com"),
    CloudItem("Облако Mail.ru", CloudBrand.MAIL_RU, "cloud_mailru", "https://cloud.mail.ru"),
    CloudItem("iCloud Drive", CloudBrand.ICLOUD, "cloud_icloud", "https://www.icloud.com/iclouddrive")
)

private val MatteBackground = Brush.verticalGradient(listOf(Color(0xFF161A26), Color(0xFF0E1118), Color(0xFF0B0D12)))
private val MatteCardBrush = Brush.verticalGradient(listOf(Color(0x3DFFFFFF), Color(0x22D6DCE8), Color(0x1A9CA6B8)))
private val MatteCard = Color(0xFF1F232D)
private val MatteRim = Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x18FFFFFF)))

@Composable
fun CloudScreenEnhanced(repo: StorageRepository) {
    var opened by remember { mutableStateOf<CloudItem?>(null) }

    Box(Modifier.fillMaxSize().background(MatteBackground)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            gridItems(cloudServices, key = { it.url }) { service ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(MatteCardBrush)
                        .border(0.9.dp, MatteRim, RoundedCornerShape(26.dp))
                        .clickable { opened = service }
                        .padding(horizontal = 8.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CloudServiceIcon(service)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        service.name,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        DownloadPanel(Modifier.align(Alignment.BottomCenter))
    }

    opened?.let { service ->
        CloudBrowser(service, repo) { opened = null }
    }
}

/** Shows the official icon from res/drawable-nodpi; without the file the previous icon stays */
@Composable
private fun CloudServiceIcon(service: CloudItem) {
    val context = LocalContext.current
    val resId = remember(service.iconRes) {
        context.resources.getIdentifier(service.iconRes, "drawable", context.packageName)
    }
    val shape = RoundedCornerShape(18.dp)
    if (resId != 0) {
        Image(
            painterResource(resId),
            service.name,
            modifier = Modifier.size(72.dp).clip(shape),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
    } else {
        Box(Modifier.size(72.dp).clip(shape).background(Color(0xFF15171E)), contentAlignment = Alignment.Center) {
            CloudBrandIcon(brand = service.brand, modifier = Modifier.size(42.dp))
        }
    }
}

// Built-in browser

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CloudBrowser(service: CloudItem, repo: StorageRepository, onClose: () -> Unit) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageUrl by remember { mutableStateOf(service.url) }
    var progress by remember { mutableIntStateOf(0) }
    var fileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var waitingDownload by remember { mutableStateOf<(() -> Unit)?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        val clip = data?.clipData
        val uris = if (result.resultCode == Activity.RESULT_OK && clip != null) {
            Array(clip.itemCount) { clip.getItemAt(it).uri }
        } else {
            WebChromeClient.FileChooserParams.parseResult(result.resultCode, data)
        }
        fileCallback?.onReceiveValue(uris)
        fileCallback = null
    }
    // Android 9 and older need the storage permission to write into Download
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) waitingDownload?.invoke()
        else Toast.makeText(context, "Без доступа к памяти файл не сохранить", Toast.LENGTH_LONG).show()
        waitingDownload = null
    }

    fun withStorageAccess(action: () -> Unit) {
        val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
        if (Build.VERSION.SDK_INT >= 29 || context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else {
            waitingDownload = action
            storagePermission.launch(permission)
        }
    }

    // Insets of the main window: the browser hides the system bars, so they are read here
    val screenView = LocalView.current
    val density = LocalDensity.current
    val insets = ViewCompat.getRootWindowInsets(screenView)
    val cutout = insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.displayCutout())
    val navigation = insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
    val bars = insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
    val topStrip = with(density) { maxOf(cutout?.top ?: 0, bars?.top ?: 0).toDp() }.coerceAtLeast(28.dp)
    val sideLeft = with(density) { (cutout?.left ?: 0).toDp() }
    val sideRight = with(density) { (cutout?.right ?: 0).toDp() }
    val bottomInset = with(density) { (navigation?.bottom ?: 0).toDp() }

    var panelVisible by remember { mutableStateOf(false) }
    var videoView by remember { mutableStateOf<View?>(null) }
    var videoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // The panel hides itself after a few seconds
    LaunchedEffect(panelVisible) {
        if (panelVisible) {
            delay(6000)
            panelVisible = false
        }
    }

    fun back() {
        val web = webView
        when {
            videoView != null -> videoCallback?.onCustomViewHidden()
            panelVisible -> panelVisible = false
            web != null && web.canGoBack() -> web.goBack()
            else -> onClose()
        }
    }

    Dialog(
        onDismissRequest = { back() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false)
    ) {
        // Full screen window: nothing goes past the edges, system bars appear only after a swipe
        val dialogView = LocalView.current
        val window = (dialogView.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.let {
                it.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                it.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
                it.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                it.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                it.attributes = it.attributes.apply {
                    if (Build.VERSION.SDK_INT >= 28) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                    if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
                }
                WindowCompat.setDecorFitsSystemWindows(it, false)
                WindowInsetsControllerCompat(it, dialogView).apply {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Column(Modifier.fillMaxSize().imePadding().padding(start = sideLeft, end = sideRight)) {
                // Thin strip at the top: a tap opens or closes the hidden panel
                Box(
                    Modifier.fillMaxWidth().height(topStrip).clickable { panelVisible = !panelVisible },
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(Modifier.padding(end = 24.dp).size(44.dp, 5.dp).clip(CircleShape).background(Color(0x80FFFFFF)))
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.allowFileAccess = false
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            addJavascriptInterface(CloudDownloads.BlobBridge(ctx.applicationContext), "ENDownload")

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val uri = request.url
                                    if (uri.scheme == "http" || uri.scheme == "https") return false
                                    if (uri.scheme == "mailto" || uri.scheme == "tel" || uri.scheme == "market") {
                                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    }
                                    return true
                                }

                                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                    pageUrl = url
                                    CloudDownloads.abortBlobs(ctx.applicationContext)
                                    view.evaluateJavascript(BLOB_HELPER, null)
                                }

                                override fun onPageFinished(view: WebView, url: String) {
                                    view.evaluateJavascript(BLOB_HELPER, null)
                                    CookieManager.getInstance().flush()
                                }

                                override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                                    pageUrl = url
                                }

                                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                                    onClose()
                                    return true
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView, newProgress: Int) {
                                    progress = newProgress
                                }

                                // Full screen video inside the page
                                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                                    videoView = view
                                    videoCallback = callback
                                }

                                override fun onHideCustomView() {
                                    videoView = null
                                    videoCallback = null
                                }

                                override fun onShowFileChooser(
                                    view: WebView,
                                    callback: ValueCallback<Array<Uri>>,
                                    params: FileChooserParams
                                ): Boolean {
                                    fileCallback?.onReceiveValue(null)
                                    fileCallback = callback
                                    val intent = params.createIntent()
                                    intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params.mode == FileChooserParams.MODE_OPEN_MULTIPLE)
                                    return runCatching { filePicker.launch(intent) }.map { true }.getOrElse {
                                        fileCallback = null
                                        false
                                    }
                                }
                            }
                            setDownloadListener { url, userAgent, disposition, mime, _ ->
                                val view = this
                                withStorageAccess {
                                    CloudDownloads.start(view, url, userAgent, disposition, mime)
                                }
                            }
                            loadUrl(service.url)
                            webView = this
                        }
                    },
                    onRelease = { web ->
                        CloudDownloads.abortBlobs(web.context.applicationContext)
                        CookieManager.getInstance().flush()
                        web.destroy()
                    }
                )
                    if (progress in 1..99) {
                        LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().height(2.dp), color = ENColors.BlueBright)
                    }
                    if (panelVisible) {
                        Column(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(8.dp)
                                .widthIn(max = 480.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xF514161D))
                                .border(1.dp, MatteRim, RoundedCornerShape(24.dp))
                                .clickable { }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BrowserButton(Icons.Outlined.Close, "Закрыть", onClose)
                                Spacer(Modifier.width(8.dp))
                                BrowserButton(Icons.AutoMirrored.Outlined.ArrowBack, "Назад") {
                                    webView?.let { if (it.canGoBack()) it.goBack() }
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                    Text(service.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    // The real host is visible so the person knows where the password goes
                                    Text(Uri.parse(pageUrl).host.orEmpty(), color = ENColors.Text2, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                BrowserButton(Icons.Outlined.Refresh, "Обновить") { webView?.reload() }
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MatteCard)
                                    .clickable {
                                        panelVisible = false
                                        repo.openUrl(if (pageUrl.startsWith("http")) pageUrl else service.url)
                                    }
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.OpenInBrowser, null, tint = ENColors.BlueBright, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Открыть через браузер", color = ENColors.BlueBright, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (Uri.parse(pageUrl).host == "accounts.google.com") {
                                Text("Google может не разрешить вход внутри приложения. Тогда откройте через браузер.", color = ENColors.Text2, fontSize = 11.5.sp)
                            }
                        }
                    }
                    DownloadPanel(Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset))
                }
            }
            videoView?.let { video ->
                key(video) {
                    AndroidView(modifier = Modifier.fillMaxSize().background(Color.Black), factory = { video })
                }
            }
        }
    }
}

@Composable
private fun BrowserButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(MatteCard).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

// Downloads

@Composable
private fun DownloadPanel(modifier: Modifier) {
    val context = LocalContext.current
    Column(modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CloudDownloads.items.takeLast(3).forEach { item ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xF7252A36))
                    .border(1.dp, MatteRim, RoundedCornerShape(18.dp))
                    .clickable(enabled = item.state == DownloadState.DONE) { CloudDownloads.showDownloads(context) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val percent = item.progress?.let { " ${(it * 100).toInt()}%" }.orEmpty()
                        Text(
                            when (item.state) {
                                DownloadState.RUNNING -> "Загрузка$percent"
                                DownloadState.DONE -> "Сохранено в Download. Нажмите, чтобы открыть"
                                DownloadState.FAILED -> "Не удалось скачать. Попробуйте через браузер"
                            },
                            color = if (item.state == DownloadState.FAILED) ENColors.Danger else ENColors.Text2,
                            fontSize = 11.sp
                        )
                    }
                    Icon(
                        Icons.Outlined.Close,
                        if (item.state == DownloadState.RUNNING) "Отменить" else "Скрыть",
                        tint = ENColors.Text2,
                        modifier = Modifier.size(30.dp).clip(CircleShape).clickable { CloudDownloads.dismiss(context, item) }.padding(5.dp)
                    )
                }
                if (item.state == DownloadState.RUNNING) {
                    Spacer(Modifier.height(8.dp))
                    val bar = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                    val value = item.progress
                    if (value != null) LinearProgressIndicator(progress = { value }, modifier = bar, color = ENColors.BlueBright)
                    else LinearProgressIndicator(modifier = bar, color = ENColors.BlueBright)
                }
            }
        }
    }
}

private enum class DownloadState { RUNNING, DONE, FAILED }

private data class DownloadItem(
    val key: String,
    val name: String,
    val progress: Float?,
    val state: DownloadState,
    val systemId: Long? = null
)

/** Keeps the file names of blob links and keeps blob URLs alive long enough to read them */
private const val BLOB_HELPER = """
(function () {
  if (window.__enNames) return;
  window.__enNames = {};
  var remember = function (a) { if (a && a.href && a.download) window.__enNames[a.href] = a.download; };
  var click = HTMLAnchorElement.prototype.click;
  HTMLAnchorElement.prototype.click = function () { remember(this); return click.apply(this, arguments); };
  document.addEventListener('click', function (e) {
    remember(e.target && e.target.closest ? e.target.closest('a[download]') : null);
  }, true);
  var revoke = URL.revokeObjectURL;
  URL.revokeObjectURL = function (u) { setTimeout(function () { revoke.call(URL, u); }, 60000); };
})();
"""

private object CloudDownloads {
    val items = mutableStateListOf<DownloadItem>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val blobs = ConcurrentHashMap<String, BlobJob>()
    private const val CHANNEL = "cloud_downloads"

    private class BlobJob(val fallbackName: String, val mime: String) {
        var name = fallbackName
        var out: OutputStream? = null
        var uri: Uri? = null
        var file: File? = null
        var size = 0L
        var written = 0L
    }

    fun start(web: WebView, url: String, userAgent: String, disposition: String?, mime: String?) {
        val context = web.context.applicationContext
        when {
            url.startsWith("http") -> startSystem(context, url, userAgent, disposition, mime, web.url)
            url.startsWith("data:") -> saveData(context, url)
            url.startsWith("blob:") -> readBlob(web, url, mime.orEmpty())
            else -> Toast.makeText(context, "Этот файл скачайте через браузер", Toast.LENGTH_LONG).show()
        }
    }

    // Ordinary links: the system downloader shows its own notification and works in the background
    private fun startSystem(context: Context, url: String, userAgent: String, disposition: String?, mime: String?, referer: String?) {
        val name = fileName(url, disposition, mime)
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = runCatching {
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(name)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                .addRequestHeader("User-Agent", userAgent)
            CookieManager.getInstance().getCookie(url)?.let { request.addRequestHeader("Cookie", it) }
            referer?.let { request.addRequestHeader("Referer", it) }
            request.setMimeType(mimeOf(name, mime.orEmpty()))
            manager.enqueue(request)
        }.getOrNull()
        val key = UUID.randomUUID().toString()
        if (id == null) {
            items.add(DownloadItem(key, name, null, DownloadState.FAILED))
            return
        }
        items.add(DownloadItem(key, name, null, DownloadState.RUNNING, id))
        scope.launch {
            while (items.any { it.key == key && it.state == DownloadState.RUNNING }) {
                val status = withContext(Dispatchers.IO) { query(manager, id) }
                if (status == null) {
                    items.removeAll { it.key == key }
                } else {
                    update(key) { it.copy(progress = status.second, state = status.first) }
                    if (status.first == DownloadState.DONE) {
                        Toast.makeText(context, "Скачано: $name", Toast.LENGTH_SHORT).show()
                    }
                }
                delay(400)
            }
        }
    }

    private fun query(manager: DownloadManager, id: Long): Pair<DownloadState, Float?>? =
        manager.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (!c.moveToFirst()) return@use null
            val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val state = when (c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL -> DownloadState.DONE
                DownloadManager.STATUS_FAILED -> DownloadState.FAILED
                else -> DownloadState.RUNNING
            }
            state to if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else null
        }

    // Blob links exist only inside the page, so the page passes the bytes in small parts
    private fun readBlob(web: WebView, url: String, mime: String) {
        val token = UUID.randomUUID().toString()
        val job = BlobJob(defaultName(mime), mime)
        blobs[token] = job
        items.add(DownloadItem(token, job.name, null, DownloadState.RUNNING))
        val link = JSONObject.quote(url)
        val id = JSONObject.quote(token)
        web.evaluateJavascript(
            """
            (function () {
              var url = $link, token = $id;
              var name = (window.__enNames || {})[url] || '';
              fetch(url).then(function (r) { return r.blob(); }).then(function (blob) {
                if (!ENDownload.begin(token, name, String(blob.size))) return;
                var offset = 0, step = 393216;
                (function next() {
                  if (offset >= blob.size) { ENDownload.finish(token); return; }
                  var reader = new FileReader();
                  reader.onerror = function () { ENDownload.fail(token); };
                  reader.onload = function () {
                    var data = String(reader.result);
                    if (!ENDownload.chunk(token, data.substring(data.indexOf(',') + 1))) return;
                    offset += step;
                    next();
                  };
                  reader.readAsDataURL(blob.slice(offset, offset + step));
                })();
              }).catch(function () { ENDownload.fail(token); });
            })();
            """.trimIndent(),
            null
        )
    }

    /** Accepts data only for a token that the app created for a started download */
    class BlobBridge(private val context: Context) {
        @JavascriptInterface
        fun begin(token: String, name: String, size: String): Boolean {
            val job = blobs[token] ?: return false
            synchronized(job) {
                if (job.out != null) return false
                if (name.isNotBlank()) job.name = clean(name)
                job.size = size.toLongOrNull() ?: 0L
                if (!open(context, job)) {
                    failBlob(context, token)
                    return false
                }
            }
            onMain { update(token) { it.copy(name = job.name, progress = 0f) } }
            return true
        }

        @JavascriptInterface
        fun chunk(token: String, data: String): Boolean {
            val job = blobs[token] ?: return false
            val ok = synchronized(job) {
                runCatching {
                    val bytes = Base64.decode(data, Base64.DEFAULT)
                    job.out!!.write(bytes)
                    job.written += bytes.size
                }.isSuccess
            }
            if (!ok) {
                failBlob(context, token)
                return false
            }
            if (job.size > 0) {
                val value = (job.written.toFloat() / job.size).coerceIn(0f, 1f)
                onMain { update(token) { it.copy(progress = value) } }
            }
            return true
        }

        @JavascriptInterface
        fun finish(token: String) {
            val job = blobs[token] ?: return
            if (job.written != job.size) failBlob(context, token) else finishBlob(context, token)
        }

        @JavascriptInterface
        fun fail(token: String) = failBlob(context, token)
    }

    private fun saveData(context: Context, url: String) {
        val mime = url.substringAfter("data:").substringBefore(',').substringBefore(';')
        val token = UUID.randomUUID().toString()
        val job = BlobJob(defaultName(mime), mime)
        blobs[token] = job
        items.add(DownloadItem(token, job.name, null, DownloadState.RUNNING))
        scope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val body = url.substringAfter(',')
                val bytes = if (url.substringBefore(',').endsWith(";base64")) {
                    Base64.decode(body, Base64.DEFAULT)
                } else {
                    Uri.decode(body).toByteArray()
                }
                check(open(context, job))
                job.out!!.write(bytes)
            }.isSuccess
            if (ok) finishBlob(context, token) else failBlob(context, token)
        }
    }

    private fun open(context: Context, job: BlobJob): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, job.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeOf(job.name, job.mime))
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
            job.uri = uri
            job.out = context.contentResolver.openOutputStream(uri)!!
        } else {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            dir.mkdirs()
            var file = File(dir, job.name)
            var index = 1
            while (file.exists()) {
                val ext = job.name.substringAfterLast('.', "")
                val suffix = if (ext.isEmpty()) "" else ".$ext"
                file = File(dir, "${job.name.removeSuffix(suffix)} ($index)$suffix")
                index++
            }
            job.file = file
            job.name = file.name
            job.out = file.outputStream()
        }
    }.isSuccess

    private fun finishBlob(context: Context, token: String) {
        val job = blobs.remove(token) ?: return
        val ok = synchronized(job) {
            runCatching {
                job.out!!.close()
                job.uri?.let {
                    val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    context.contentResolver.update(it, values, null, null)
                }
                job.file?.let { MediaScannerConnection.scanFile(context, arrayOf(it.path), null, null) }
            }.isSuccess
        }
        onMain {
            update(token) { it.copy(name = job.name, progress = 1f, state = if (ok) DownloadState.DONE else DownloadState.FAILED) }
            if (ok) {
                Toast.makeText(context, "Скачано: ${job.name}", Toast.LENGTH_SHORT).show()
                notifyDone(context, job.name)
            }
        }
    }

    private fun failBlob(context: Context, token: String) {
        val job = blobs.remove(token) ?: return
        discard(context, job)
        onMain { update(token) { it.copy(state = DownloadState.FAILED) } }
    }

    private fun discard(context: Context, job: BlobJob) {
        synchronized(job) {
            runCatching { job.out?.close() }
            runCatching { job.uri?.let { context.contentResolver.delete(it, null, null) } }
            runCatching { job.file?.delete() }
        }
    }

    /** A page reload or closing the browser stops the page script, so unfinished parts are removed */
    fun abortBlobs(context: Context) {
        blobs.keys.toList().forEach { failBlob(context, it) }
    }

    fun dismiss(context: Context, item: DownloadItem) {
        if (item.state == DownloadState.RUNNING) {
            item.systemId?.let { (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(it) }
            blobs.remove(item.key)?.let { discard(context.applicationContext, it) }
        }
        items.removeAll { it.key == item.key }
    }

    fun showDownloads(context: Context) {
        runCatching {
            context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun notifyDone(context: Context, name: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Загрузки из облака", NotificationManager.IMPORTANCE_DEFAULT))
            Notification.Builder(context, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(DownloadManager.ACTION_VIEW_DOWNLOADS), PendingIntent.FLAG_IMMUTABLE
        )
        manager.notify(
            name.hashCode(),
            builder.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Загрузка завершена")
                .setContentText(name)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
    }

    private fun update(key: String, change: (DownloadItem) -> DownloadItem) {
        val index = items.indexOfFirst { it.key == key }
        if (index >= 0) items[index] = change(items[index])
    }

    private fun onMain(action: () -> Unit) {
        scope.launch { action() }
    }

    private fun fileName(url: String, disposition: String?, mime: String?): String {
        // URLUtil loses non-Latin names, so the UTF-8 form of the header is read first
        val encoded = disposition?.let { Regex("filename\\*\\s*=\\s*UTF-8''([^;]+)", RegexOption.IGNORE_CASE).find(it) }
        val decoded = encoded?.let {
            runCatching { URLDecoder.decode(it.groupValues[1].trim().replace("+", "%2B"), "UTF-8") }.getOrNull()
        }
        val plain = disposition?.let {
            Regex("filename\\s*=\\s*(?:\"([^\"]+)\"|([^;]+))", RegexOption.IGNORE_CASE).find(it)
        }?.let { match -> match.groupValues[1].ifEmpty { match.groupValues[2].trim() } }?.let { raw ->
            // Header text often arrives as UTF-8 bytes read as Latin-1
            val repaired = if (raw.all { it.code < 256 }) String(raw.toByteArray(Charsets.ISO_8859_1), Charsets.UTF_8) else raw
            if ('\uFFFD' in repaired) raw else repaired
        }
        val knownMime = mime?.takeUnless { it == "application/octet-stream" }
        return clean(decoded ?: plain ?: URLUtil.guessFileName(url, disposition, knownMime))
    }

    private fun clean(name: String): String {
        val safe = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trimStart('.')
        if (safe.isEmpty()) return defaultName("")
        if (safe.length <= 80) return safe
        val ext = safe.substringAfterLast('.', "").take(10)
        return if (ext.isEmpty()) safe.take(80) else safe.take(70) + "." + ext
    }

    private fun defaultName(mime: String): String {
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
        return "cloud_${System.currentTimeMillis()}.$ext"
    }

    private fun mimeOf(name: String, fallback: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: fallback.ifBlank { "application/octet-stream" }
}

@Composable
fun TrashScreenEnhanced(
    items: List<TrashItem>,
    onRestore: (TrashItem) -> Unit,
    onRestoreAll: () -> Unit,
    onDeleteForever: (TrashItem) -> Unit,
    onEmpty: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (items.isNotEmpty()) {
            val totalBytes = items.sumOf { it.sizeBytes }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("${items.size} объектов", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(StorageRepository.formatSize(totalBytes), color = ENColors.Text2, fontSize = 11.5.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x280A84FF))
                            .border(0.5.dp, Color(0x44409CFF), RoundedCornerShape(999.dp))
                            .clickable { onRestoreAll() }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.RestoreFromTrash, null, tint = ENColors.BlueBright, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Восстановить всё", color = ENColors.BlueBright, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x28FF453A))
                            .border(0.5.dp, Color(0x44FF453A), RoundedCornerShape(999.dp))
                            .clickable { onEmpty() }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, null, tint = ENColors.Danger, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Очистить", color = ENColors.Danger, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.DeleteSweep, null, tint = ENColors.Text3, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Корзина пуста", color = ENColors.Text2, fontSize = 14.sp)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ENColors.Card)
                            .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            item.originalName,
                            color = ENColors.Text,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${StorageRepository.formatSize(item.sizeBytes)} • ${item.originalPath}",
                            color = ENColors.Text3,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x260A84FF))
                                    .clickable { onRestore(item) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.RestoreFromTrash, null, tint = ENColors.BlueBright, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Восстановить", color = ENColors.BlueBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x26FF453A))
                                    .clickable { onDeleteForever(item) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Delete, null, tint = ENColors.Danger, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Удалить", color = ENColors.Danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransferScreenEnhanced(repo: StorageRepository) {
    val context = LocalContext.current
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Отправить, 1 = Получить
    val tabs = listOf("Фото", "Видео", "Аудио", "Документы", "Архивы", "APK")
    var activeTab by remember { mutableStateOf("Фото") }
    var items by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var sentCount by remember { mutableIntStateOf(0) }
    var sentBytes by remember { mutableStateOf(0L) }

    LaunchedEffect(activeTab) {
        items = when (activeTab) {
            "Фото" -> repo.loadCategoryFiles(FileCategory.PHOTO)
            "Видео" -> repo.loadCategoryFiles(FileCategory.VIDEO)
            "Аудио" -> repo.loadCategoryFiles(FileCategory.AUDIO)
            "Документы" -> repo.loadCategoryFiles(FileCategory.DOC)
            "Архивы" -> repo.loadCategoryFiles(FileCategory.ARCHIVE)
            else -> repo.loadApkFiles()
        }
    }

    val openWifiPanel = {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Не удалось открыть настройки Wi-Fi", Toast.LENGTH_SHORT).show()
        }
    }

    val openHotspotSettings = {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            setClassName("com.android.settings", "com.android.settings.TetherSettings")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }.onFailure {
                Toast.makeText(context, "Откройте «Точка доступа» в настройках телефона", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Переключатель Отправить / Получить
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Отправить", "Получить").forEachIndexed { idx, label ->
                val active = modeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) ENColors.QTransfer.copy(alpha = 0.22f) else ENColors.Card)
                        .border(0.5.dp, if (active) ENColors.QTransferBorder else ENColors.Border, RoundedCornerShape(12.dp))
                        .clickable { modeTab = idx }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (active) ENColors.QTransfer else ENColors.Text2,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Карточка анализа и быстрого включения Wi-Fi / Точки доступа
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ENColors.Card)
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(20.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RadarPulseBadge(isHotspot = modeTab == 1)
            Spacer(Modifier.height(8.dp))
            Text(
                if (modeTab == 0) "Отправка по Wi-Fi" else "Приём через точку доступа",
                color = Color.White,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (modeTab == 0) {
                    "Включите Wi-Fi и выберите файл для передачи"
                } else {
                    "Включите точку доступа, чтобы принять файлы рядом"
                },
                color = ENColors.Text2,
                fontSize = 11.5.sp
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(ENColors.QTransferBottom)
                        .border(0.5.dp, ENColors.QTransferBorder, RoundedCornerShape(11.dp))
                        .clickable { openWifiPanel() }
                        .padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Wifi, null, tint = ENColors.QTransfer, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Wi-Fi", color = ENColors.QTransfer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(0x260A84FF))
                        .border(0.5.dp, Color(0x44409CFF), RoundedCornerShape(11.dp))
                        .clickable { openHotspotSettings() }
                        .padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.WifiTethering, null, tint = ENColors.BlueBright, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Точка доступа", color = ENColors.BlueBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(10.dp))

            // Анализ передачи
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatPill("Отправлено", "$sentCount шт.", Modifier.weight(1f))
                StatPill("Объём", StorageRepository.formatSize(sentBytes), Modifier.weight(1f))
                StatPill("В списке", "${items.size}", Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(10.dp))

        if (modeTab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEach { tab ->
                    val active = tab == activeTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) ENColors.Blue else ENColors.Input)
                            .clickable { activeTab = tab }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(tab, color = if (active) Color.White else ENColors.Text2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items, key = { it.path }) { entry ->
                    val icon = when (activeTab) {
                        "Фото" -> Icons.Outlined.Image
                        "Видео" -> Icons.Outlined.Movie
                        "Аудио" -> Icons.Outlined.MusicNote
                        "Архивы" -> Icons.Outlined.FolderZip
                        "APK" -> Icons.Outlined.Android
                        else -> Icons.Outlined.Description
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ENColors.Card)
                            .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
                            .clickable {
                                sentCount += 1
                                sentBytes += entry.sizeBytes
                                repo.shareEntry(entry)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, null, tint = ENColors.QTransfer, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, color = ENColors.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(StorageRepository.formatSize(entry.sizeBytes), color = ENColors.Text2, fontSize = 11.sp)
                        }
                        Icon(Icons.Outlined.Share, null, tint = ENColors.BlueBright, modifier = Modifier.size(18.dp))
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Android 10+ не позволяет приложениям включать точку доступа без участия пользователя. Нажмите «Точка доступа» выше, чтобы открыть системный переключатель.",
                    color = ENColors.Text2,
                    fontSize = 12.5.sp
                )
            }
        }
    }
}

@Composable
private fun RadarPulseBadge(isHotspot: Boolean) {
    val transition = rememberInfiniteTransition(label = "radar")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )
    val accent = if (isHotspot) ENColors.BlueBright else ENColors.QTransfer
    Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = accent.copy(alpha = (1f - pulse) * 0.65f),
                radius = (size.minDimension / 2f) * pulse,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = accent.copy(alpha = 0.16f),
                radius = size.minDimension * 0.34f
            )
        }
        Icon(
            if (isHotspot) Icons.Outlined.WifiTethering else Icons.Outlined.Wifi,
            null,
            tint = accent,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x14FFFFFF))
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(10.dp))
            .padding(vertical = 7.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = ENColors.Text3, fontSize = 10.sp, maxLines = 1)
    }
}
