package com.enmanager.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.LruCache
import android.util.Size
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class DataObbMode(val title: String, val subtitle: String) {
    SAF("Обычный (SAF)", "Блокируется Android 13–17"),
    SHIZUKU("Shizuku", "ADB-доступ без Root"),
    ROOT("Root", "Полный доступ (su)")
}

enum class FileCategory(val label: String) {
    PHOTO("Фото"),
    AUDIO("Аудио"),
    VIDEO("Видео"),
    DOC("Документы"),
    ARCHIVE("Архивы")
}

enum class SortMode(val label: String) {
    NAME("По имени"),
    SIZE("По размеру"),
    DATE("По дате")
}

data class AccessCheckResult(
    val rootGranted: Boolean,
    val shizukuInstalled: Boolean
)

data class StorageStats(
    val usedBytes: Long,
    val totalBytes: Long,
    val freeBytes: Long,
    val percent: Int,
    val sdCardPath: String?,
    val sdUsedBytes: Long,
    val sdTotalBytes: Long,
    val photoBytes: Long,
    val audioBytes: Long,
    val videoBytes: Long,
    val docBytes: Long,
    val archiveBytes: Long
)

data class FileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val childCount: Int = 0,
    val safUri: Uri? = null,
    val mimeType: String? = null,
    val isRootEntry: Boolean = false
)

class StorageRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("enmanager_prefs", Context.MODE_PRIVATE)
    private val thumbCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md", "rtf", "json", "xml", "kt", "java", "html", "js", "css", "log")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp")
    private val audioExts = setOf("mp3", "wav", "m4a", "flac", "ogg", "aac", "opus")
    private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp")

    fun hasAllFilesPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun buildManageAllFilesIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun getDataObbMode(): DataObbMode {
        val raw = prefs.getString("data_obb_mode", DataObbMode.SAF.name)
        return runCatching { DataObbMode.valueOf(raw ?: DataObbMode.SAF.name) }
            .getOrDefault(DataObbMode.SAF)
    }

    fun setDataObbMode(mode: DataObbMode) {
        prefs.edit().putString("data_obb_mode", mode.name).apply()
    }

    fun getShowHidden(): Boolean = prefs.getBoolean("show_hidden", false)

    fun setShowHidden(show: Boolean) {
        prefs.edit().putBoolean("show_hidden", show).apply()
    }

    fun getGridView(): Boolean = prefs.getBoolean("grid_view", false)

    fun setGridView(grid: Boolean) {
        prefs.edit().putBoolean("grid_view", grid).apply()
    }

    fun saveSafTreeUri(key: String, uri: Uri) {
        prefs.edit().putString("saf_$key", uri.toString()).apply()
    }

    fun getSafTreeUri(key: String): Uri? {
        val raw = prefs.getString("saf_$key", null) ?: return null
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    suspend fun checkSpecialAccess(): AccessCheckResult = withContext(Dispatchers.IO) {
        val rootOk = runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val out = p.inputStream.bufferedReader().readText()
            val code = p.waitFor()
            code == 0 && out.contains("uid=0")
        }.getOrDefault(false)

        val shizukuInstalled = runCatching {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)

        AccessCheckResult(rootGranted = rootOk, shizukuInstalled = shizukuInstalled)
    }

    fun isRestrictedAndroidFolder(path: String): Boolean {
        val norm = path.replace('\\', '/').trimEnd('/')
        return norm.endsWith("/Android/data") ||
            norm.endsWith("/Android/obb") ||
            norm.contains("/Android/data/") ||
            norm.contains("/Android/obb/")
    }

    fun safKeyForPath(path: String): String {
        return if (path.contains("/Android/obb")) "obb" else "data"
    }

    fun buildSafFolderIntent(key: String): Intent {
        val sub = if (key == "obb") "primary%3AAndroid%2Fobb" else "primary%3AAndroid%2Fdata"
        val initialUri = Uri.parse("content://com.android.externalstorage.documents/document/$sub")
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
            }
        }
    }

    suspend fun loadStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        val stat = StatFs(root.path)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val used = (total - free).coerceAtLeast(0L)
        val pct = if (total > 0L) ((used * 100L) / total).toInt().coerceIn(0, 100) else 0

        val sdPath = findRemovableSdCardPath()
        var sdTotal = 0L
        var sdUsed = 0L
        if (sdPath != null) {
            runCatching {
                val sdStat = StatFs(sdPath)
                sdTotal = sdStat.totalBytes
                sdUsed = (sdTotal - sdStat.availableBytes).coerceAtLeast(0L)
            }
        }

        StorageStats(
            usedBytes = used,
            totalBytes = total,
            freeBytes = free,
            percent = pct,
            sdCardPath = sdPath,
            sdUsedBytes = sdUsed,
            sdTotalBytes = sdTotal,
            photoBytes = sumMediaStore(MediaStore.Images.Media.EXTERNAL_CONTENT_URI),
            audioBytes = sumMediaStore(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI),
            videoBytes = sumMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI),
            docBytes = sumByExtensions(docExts),
            archiveBytes = sumByExtensions(archiveExts)
        )
    }

    private fun findRemovableSdCardPath(): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
            sm.storageVolumes.firstOrNull {
                it.isRemovable && it.state == Environment.MEDIA_MOUNTED && it.directory != null
            }?.directory?.absolutePath?.let { return it }
        }
        val dirs = context.getExternalFilesDirs(null)
        for (dir in dirs) {
            if (dir != null && Environment.isExternalStorageRemovable(dir)) {
                val marker = "/Android/data/"
                val idx = dir.absolutePath.indexOf(marker)
                if (idx > 0) return dir.absolutePath.substring(0, idx)
            }
        }
        return null
    }

    private fun sumMediaStore(uri: Uri): Long {
        var total = 0L
        val projection = arrayOf(MediaStore.MediaColumns.SIZE)
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                while (c.moveToNext()) {
                    if (idx >= 0) total += c.getLong(idx).coerceAtLeast(0L)
                }
            }
        }
        return total
    }

    private fun sumByExtensions(exts: Set<String>): Long {
        var total = 0L
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(MediaStore.Files.FileColumns.DISPLAY_NAME, MediaStore.Files.FileColumns.SIZE)
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                while (c.moveToNext()) {
                    val name = if (nameIdx >= 0) c.getString(nameIdx) ?: "" else ""
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext in exts && sizeIdx >= 0) {
                        total += c.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        }
        return total
    }

    suspend fun loadCategoryFiles(category: FileCategory): List<FileEntry> = withContext(Dispatchers.IO) {
        val result = mutableListOf<FileEntry>()
        val uri = when (category) {
            FileCategory.PHOTO -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            FileCategory.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            FileCategory.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            FileCategory.DOC, FileCategory.ARCHIVE -> MediaStore.Files.getContentUri("external")
        }
        val projection = arrayOf(
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { c ->
                val nameIdx = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataIdx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeIdx = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = c.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                while (c.moveToNext()) {
                    val name = if (nameIdx >= 0) c.getString(nameIdx) ?: continue else continue
                    val path = if (dataIdx >= 0) c.getString(dataIdx) ?: continue else continue
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (category == FileCategory.DOC && ext !in docExts) continue
                    if (category == FileCategory.ARCHIVE && ext !in archiveExts) continue
                    result.add(
                        FileEntry(
                            name = name,
                            path = path,
                            isDirectory = false,
                            sizeBytes = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L,
                            lastModified = if (modIdx >= 0) c.getLong(modIdx) * 1000L else 0L,
                            mimeType = if (mimeIdx >= 0) c.getString(mimeIdx) else null
                        )
                    )
                }
            }
        }
        result
    }

    suspend fun loadLargeFiles(minBytes: Long = 10L * 1024L * 1024L): List<FileEntry> = withContext(Dispatchers.IO) {
        val result = mutableListOf<FileEntry>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED
        )
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                "${MediaStore.Files.FileColumns.SIZE} >= ?",
                arrayOf(minBytes.toString()),
                "${MediaStore.Files.FileColumns.SIZE} DESC"
            )?.use { c ->
                val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val sizeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val modIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                while (c.moveToNext()) {
                    val name = if (nameIdx >= 0) c.getString(nameIdx) ?: continue else continue
                    val path = if (dataIdx >= 0) c.getString(dataIdx) ?: continue else continue
                    val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                    if (size >= minBytes && File(path).isFile) {
                        result.add(
                            FileEntry(
                                name = name,
                                path = path,
                                isDirectory = false,
                                sizeBytes = size,
                                lastModified = if (modIdx >= 0) c.getLong(modIdx) * 1000L else 0L
                            )
                        )
                    }
                }
            }
        }
        result
    }

    suspend fun loadThumbnail(path: String): Bitmap? = withContext(Dispatchers.IO) {
        thumbCache.get(path)?.let { return@withContext it }
        val ext = path.substringAfterLast('.', "").lowercase()
        val bmp = runCatching {
            when {
                ext in imageExts -> {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(path, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 240 || bounds.outHeight / sample > 240) {
                        sample *= 2
                    }
                    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                }
                ext in videoExts -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ThumbnailUtils.createVideoThumbnail(File(path), Size(180, 180), null)
                    } else {
                        @Suppress("DEPRECATION")
                        ThumbnailUtils.createVideoThumbnail(path, MediaStore.Images.Thumbnails.MINI_KIND)
                    }
                }
                ext in audioExts -> {
                    val mmr = MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(path)
                        val art = mmr.embeddedPicture
                        if (art != null) BitmapFactory.decodeByteArray(art, 0, art.size) else null
                    } finally {
                        mmr.release()
                    }
                }
                else -> null
            }
        }.getOrNull()

        if (bmp != null) thumbCache.put(path, bmp)
        bmp
    }

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortMode: SortMode
    ): Pair<List<FileEntry>, Boolean> = withContext(Dispatchers.IO) {
        val dir = File(path)
        val direct = runCatching { dir.listFiles() }.getOrNull()
        if (direct != null && (direct.isNotEmpty() || !isRestrictedAndroidFolder(path))) {
            val filtered = if (showHidden) direct.toList() else direct.filter { !it.name.startsWith(".") }
            val entries = filtered.map { f ->
                FileEntry(
                    name = f.name,
                    path = f.absolutePath,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isFile) f.length() else 0L,
                    lastModified = f.lastModified(),
                    childCount = if (f.isDirectory) (runCatching { f.list()?.size }.getOrNull() ?: 0) else 0
                )
            }
            return@withContext sortEntries(entries, sortMode) to false
        }

        if (isRestrictedAndroidFolder(path)) {
            if (getDataObbMode() == DataObbMode.ROOT) {
                val rootEntries = listViaRoot(path, showHidden)
                if (rootEntries != null) {
                    return@withContext sortEntries(rootEntries, sortMode) to false
                }
            }
            val key = safKeyForPath(path)
            val treeUri = getSafTreeUri(key)
            if (treeUri != null) {
                val doc = DocumentFile.fromTreeUri(context, treeUri)
                if (doc != null && doc.canRead()) {
                    val entries = doc.listFiles().mapNotNull { d ->
                        val name = d.name ?: return@mapNotNull null
                        if (!showHidden && name.startsWith(".")) return@mapNotNull null
                        FileEntry(
                            name = name,
                            path = "$path/$name",
                            isDirectory = d.isDirectory,
                            sizeBytes = if (d.isFile) d.length() else 0L,
                            lastModified = d.lastModified(),
                            safUri = d.uri,
                            mimeType = d.type
                        )
                    }
                    return@withContext sortEntries(entries, sortMode) to false
                }
            }
            return@withContext emptyList<FileEntry>() to true
        }

        emptyList<FileEntry>() to false
    }

    private fun listViaRoot(path: String, showHidden: Boolean): List<FileEntry>? {
        return runCatching {
            val escaped = path.replace("'", "'\\''")
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "ls -la '$escaped'"))
            val out = p.inputStream.bufferedReader().readLines()
            val code = p.waitFor()
            if (code != 0) return null
            out.mapNotNull { line ->
                if (line.startsWith("total") || line.isBlank()) return@mapNotNull null
                val isDir = line.startsWith("d")
                val parts = line.trim().split(Regex("\\s+"), limit = 8)
                val name = parts.lastOrNull() ?: return@mapNotNull null
                if (name == "." || name == "..") return@mapNotNull null
                if (!showHidden && name.startsWith(".")) return@mapNotNull null
                val size = parts.getOrNull(4)?.toLongOrNull() ?: 0L
                FileEntry(
                    name = name,
                    path = "$path/$name",
                    isDirectory = isDir,
                    sizeBytes = if (isDir) 0L else size,
                    lastModified = 0L,
                    isRootEntry = true
                )
            }
        }.getOrNull()
    }

    private fun sortEntries(entries: List<FileEntry>, mode: SortMode): List<FileEntry> {
        return when (mode) {
            SortMode.NAME -> entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            SortMode.SIZE -> entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenByDescending { it.sizeBytes })
            SortMode.DATE -> entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenByDescending { it.lastModified })
        }
    }

    fun isImageFile(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in imageExts
    fun isAudioFile(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in audioExts
    fun isVideoFile(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in videoExts
    fun isArchiveFile(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in archiveExts
    fun isTextFile(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("txt", "md", "kt", "java", "html", "js", "css", "json", "xml", "csv", "log", "ini", "cfg", "properties", "yml", "yaml")
    }

    fun createFolder(parentPath: String, name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        return runCatching { File(parentPath, clean).mkdirs() }.getOrDefault(false)
    }

    fun createEmptyFile(parentPath: String, name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        return runCatching { File(parentPath, clean).createNewFile() }.getOrDefault(false)
    }

    fun renameEntry(entry: FileEntry, newName: String): Boolean {
        val clean = newName.trim()
        if (clean.isEmpty()) return false
        return runCatching {
            val src = File(entry.path)
            src.renameTo(File(src.parentFile, clean))
        }.getOrDefault(false)
    }

    fun deleteEntry(entry: FileEntry): Boolean {
        return runCatching { File(entry.path).deleteRecursively() }.getOrDefault(false)
    }

    suspend fun compressToZip(entry: FileEntry): File? = withContext(Dispatchers.IO) {
        val src = File(entry.path)
        if (!src.exists()) return@withContext null
        val outFile = File(src.parentFile, "${src.nameWithoutExtension}.zip")
        runCatching {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                fun addFile(file: File, base: String) {
                    if (file.isDirectory) {
                        val children = file.listFiles() ?: return
                        for (c in children) addFile(c, "$base/${c.name}")
                    } else {
                        FileInputStream(file).use { fis ->
                            BufferedInputStream(fis).use { bis ->
                                zos.putNextEntry(ZipEntry(base))
                                bis.copyTo(zos)
                                zos.closeEntry()
                            }
                        }
                    }
                }
                addFile(src, src.name)
            }
            outFile
        }.getOrNull()
    }

    suspend fun listZipContents(path: String): List<Pair<String, Long>> = withContext(Dispatchers.IO) {
        val items = mutableListOf<Pair<String, Long>>()
        runCatching {
            ZipInputStream(BufferedInputStream(FileInputStream(path))).use { zis ->
                var e = zis.nextEntry
                while (e != null && items.size < 200) {
                    items.add(e.name to e.size.coerceAtLeast(0L))
                    e = zis.nextEntry
                }
            }
        }
        items
    }

    suspend fun extractZip(zipPath: String): Boolean = withContext(Dispatchers.IO) {
        val zipFile = File(zipPath)
        val targetDir = File(zipFile.parentFile, zipFile.nameWithoutExtension)
        runCatching {
            targetDir.mkdirs()
            val canonicalTarget = targetDir.canonicalPath
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    val out = File(targetDir, e.name)
                    if (!out.canonicalPath.startsWith(canonicalTarget)) {
                        e = zis.nextEntry
                        continue
                    }
                    if (e.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { fos -> zis.copyTo(fos) }
                    }
                    e = zis.nextEntry
                }
            }
            true
        }.getOrDefault(false)
    }

    fun openExternal(entry: FileEntry) {
        val uri = entry.safUri ?: runCatching {
            val file = File(entry.path)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()

        if (uri == null) {
            Toast.makeText(context, "Не удалось получить доступ к файлу", Toast.LENGTH_SHORT).show()
            return
        }

        val ext = entry.name.substringAfterLast('.', "").lowercase()
        val mime = entry.mimeType
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "*/*"

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(Intent.createChooser(intent, entry.name))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Нет приложения для открытия этого файла", Toast.LENGTH_SHORT).show()
        }
    }

    fun openUrl(url: String) {
        runCatching {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(i)
        }
    }

    companion object {
        fun formatSize(bytes: Long): String {
            if (bytes <= 0L) return "0 Б"
            val units = arrayOf("Б", "КБ", "МБ", "ГБ", "ТБ")
            var value = bytes.toDouble()
            var idx = 0
            while (value >= 1024.0 && idx < units.lastIndex) {
                value /= 1024.0
                idx++
            }
            val df = if (idx == 0) DecimalFormat("0") else DecimalFormat("0.#")
            return "${df.format(value)} ${units[idx]}"
        }
    }
}
