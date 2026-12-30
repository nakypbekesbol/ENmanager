package com.enmanager.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.text.DecimalFormat
import java.util.zip.Deflater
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
    DATE("По дате"),
    TYPE("По типу")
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
    val archiveBytes: Long,
    val trashCount: Int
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

data class TrashItem(
    val id: String,
    val originalName: String,
    val originalPath: String,
    val trashPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val deletedAt: Long
)

data class InstalledAppInfo(
    val appName: String,
    val packageName: String,
    val sourceDir: String,
    val apkSizeBytes: Long,
    val isSystem: Boolean
)

class StorageRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("enmanager_prefs", Context.MODE_PRIVATE)
    private val thumbCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    // Отдельный кэш больших обложек плеера, чтобы они не вытесняли миниатюры списков
    private val coverCache = object : LruCache<String, Bitmap>(34 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md", "rtf", "json", "xml", "kt", "java", "html", "htm", "js", "css", "log")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp")
    private val audioExts = setOf("mp3", "wav", "m4a", "flac", "ogg", "aac", "opus")
    private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp")

    private fun trashDir(): File {
        val primary = File(Environment.getExternalStorageDirectory(), ".ENmanager_Trash")
        if ((primary.exists() && primary.canWrite()) || (primary.mkdirs() && primary.canWrite())) {
            return primary
        }
        val fallback = File(context.getExternalFilesDir(null) ?: context.filesDir, ".trash")
        if (!fallback.exists()) fallback.mkdirs()
        return fallback
    }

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
    fun setShowHidden(show: Boolean) { prefs.edit().putBoolean("show_hidden", show).apply() }

    fun getGridView(): Boolean = prefs.getBoolean("grid_view", false)
    fun setGridView(grid: Boolean) { prefs.edit().putBoolean("grid_view", grid).apply() }

    fun getDeleteImmediately(): Boolean = prefs.getBoolean("delete_immediately", false)
    fun setDeleteImmediately(value: Boolean) { prefs.edit().putBoolean("delete_immediately", value).apply() }

    fun saveSafTreeUri(key: String, uri: Uri) {
        prefs.edit().putString("saf_$key", uri.toString()).apply()
    }

    fun getSafTreeUri(key: String): Uri? {
        val raw = prefs.getString("saf_$key", null) ?: return null
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    private fun removeFromMediaStore(path: String) {
        runCatching {
            val uri = MediaStore.Files.getContentUri("external")
            context.contentResolver.delete(
                uri,
                "${MediaStore.Files.FileColumns.DATA} = ? OR ${MediaStore.Files.FileColumns.DATA} LIKE ?",
                arrayOf(path, "$path/%")
            )
        }
    }

    private fun scanPath(path: String) {
        runCatching {
            MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
        }
    }

    // ==================== ИЗБРАННОЕ ====================
    fun getStarredPaths(): Set<String> {
        return prefs.getStringSet("starred_paths", emptySet())?.toSet() ?: emptySet()
    }

    fun isStarred(path: String): Boolean {
        return path in getStarredPaths()
    }

    fun toggleStarred(path: String): Boolean {
        val current = getStarredPaths().toMutableSet()
        val added = if (path in current) {
            current.remove(path)
            false
        } else {
            current.add(path)
            true
        }
        prefs.edit().putStringSet("starred_paths", current).apply()
        return added
    }

    suspend fun loadStarredEntries(): List<FileEntry> {
        return withContext(Dispatchers.IO) {
            val validPaths = mutableSetOf<String>()
            val entries = getStarredPaths().mapNotNull { path ->
                val f = File(path)
                if (!f.exists()) return@mapNotNull null
                validPaths.add(path)
                FileEntry(
                    name = f.name,
                    path = f.absolutePath,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isFile) f.length() else 0L,
                    lastModified = f.lastModified(),
                    childCount = if (f.isDirectory) (runCatching { f.list()?.size }.getOrNull() ?: 0) else 0
                )
            }
            if (validPaths.size != getStarredPaths().size) {
                prefs.edit().putStringSet("starred_paths", validPaths).apply()
            }
            entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
        }
    }

    // ==================== КОРЗИНА ====================
    fun getTrashItems(): List<TrashItem> {
        val raw = prefs.getString("trash_items_json", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        val list = mutableListOf<TrashItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val trashPath = o.optString("trashPath")
            if (trashPath.isNotEmpty() && File(trashPath).exists()) {
                list.add(
                    TrashItem(
                        id = o.optString("id"),
                        originalName = o.optString("originalName"),
                        originalPath = o.optString("originalPath"),
                        trashPath = trashPath,
                        isDirectory = o.optBoolean("isDirectory"),
                        sizeBytes = o.optLong("sizeBytes"),
                        deletedAt = o.optLong("deletedAt")
                    )
                )
            }
        }
        return list.sortedByDescending { it.deletedAt }
    }

    private fun saveTrashItems(items: List<TrashItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("originalName", item.originalName)
                    put("originalPath", item.originalPath)
                    put("trashPath", item.trashPath)
                    put("isDirectory", item.isDirectory)
                    put("sizeBytes", item.sizeBytes)
                    put("deletedAt", item.deletedAt)
                }
            )
        }
        prefs.edit().putString("trash_items_json", arr.toString()).apply()
    }

    // Для пустых файлов (0 Б): терять нечего, поэтому удаляем любым доступным способом
    private fun forceRemoveEmptyFile(src: File, safUri: Uri?): Boolean {
        if (!src.isFile || src.length() != 0L) return false
        runCatching { src.delete() }
        if (src.exists()) {
            runCatching {
                context.contentResolver.delete(
                    MediaStore.Files.getContentUri("external"),
                    "${MediaStore.Files.FileColumns.DATA} = ?",
                    arrayOf(src.absolutePath)
                )
            }
        }
        if (src.exists() && safUri != null) {
            runCatching { DocumentFile.fromSingleUri(context, safUri)?.delete() }
        }
        return !src.exists()
    }

    fun deleteEntry(entry: FileEntry): Boolean = runCatching {
        val src = File(entry.path)

        // Если это «призрачная» запись в MediaStore (файла уже нет на диске) — просто убираем её
        if (!src.exists()) {
            removeFromMediaStore(entry.path)
            return@runCatching true
        }

        if (getDeleteImmediately()) {
            val deleted = runCatching { src.deleteRecursively() }.getOrDefault(false)
            if (deleted) {
                removeFromMediaStore(entry.path)
                return@runCatching true
            }
            val safUri = entry.safUri
            if (safUri != null) {
                val removed = runCatching { DocumentFile.fromSingleUri(context, safUri)?.delete() == true }.getOrDefault(false)
                if (removed) {
                    removeFromMediaStore(entry.path)
                    return@runCatching true
                }
            }
            if (forceRemoveEmptyFile(src, safUri)) {
                removeFromMediaStore(entry.path)
                return@runCatching true
            }
            return@runCatching false
        }

        val safeName = src.name.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(64).ifEmpty { "file" }
        val id = "${System.currentTimeMillis()}_$safeName"
        val destDir = runCatching { trashDir() }.getOrElse {
            File(context.filesDir, ".trash").apply { mkdirs() }
        }
        if (!destDir.exists()) runCatching { destDir.mkdirs() }

        // Защита от рекурсии: нельзя переместить папку внутрь самой себя
        val srcCanon = runCatching { src.canonicalPath }.getOrDefault(src.absolutePath)
        val destDirCanon = runCatching { destDir.canonicalPath }.getOrDefault(destDir.absolutePath)
        val effectiveDestDir = if (src.isDirectory && (destDirCanon == srcCanon || destDirCanon.startsWith("$srcCanon/"))) {
            File(context.filesDir, ".trash").apply { mkdirs() }
        } else {
            destDir
        }
        val dest = File(effectiveDestDir, id)

        var moved = runCatching {
            if (src.renameTo(dest)) {
                true
            } else if (src.isDirectory) {
                val copied = src.copyRecursively(dest, overwrite = true) { _, _ -> OnErrorAction.SKIP }
                if (copied) src.deleteRecursively() else false
            } else {
                src.copyTo(dest, overwrite = true)
                src.delete()
            }
        }.getOrDefault(false)

        if (!moved && forceRemoveEmptyFile(src, entry.safUri)) {
            runCatching { dest.createNewFile() }
            moved = true
        }

        // Не оставляем лишнюю копию в корзине, если оригинал удалить не удалось
        if (!moved && src.isFile) runCatching { dest.delete() }

        if (moved) {
            removeFromMediaStore(entry.path)
            val current = getTrashItems().toMutableList()
            current.add(
                TrashItem(
                    id = id,
                    originalName = entry.name,
                    originalPath = entry.path,
                    trashPath = dest.absolutePath,
                    isDirectory = entry.isDirectory,
                    sizeBytes = if (entry.sizeBytes > 0L) entry.sizeBytes else (if (dest.isFile) dest.length() else 0L),
                    deletedAt = System.currentTimeMillis()
                )
            )
            saveTrashItems(current)
            return@runCatching true
        }

        // Последний резерв: если SAF URI доступен
        val safUri = entry.safUri
        if (safUri != null) {
            val removed = runCatching { DocumentFile.fromSingleUri(context, safUri)?.delete() == true }.getOrDefault(false)
            if (removed) {
                removeFromMediaStore(entry.path)
                return@runCatching true
            }
        }
        false
    }.getOrDefault(false)

    fun restoreTrashItem(item: TrashItem): Boolean {
        val src = File(item.trashPath)
        if (!src.exists()) {
            saveTrashItems(getTrashItems().filterNot { it.id == item.id })
            return false
        }
        val dest = File(item.originalPath)
        val parent = dest.parentFile ?: Environment.getExternalStorageDirectory()
        if (!parent.exists()) parent.mkdirs()
        val finalDest = uniqueEntryFile(parent, dest.name)

        val ok = runCatching {
            if (src.renameTo(finalDest)) {
                true
            } else if (src.isDirectory) {
                val copied = src.copyRecursively(finalDest, overwrite = false)
                if (copied) src.deleteRecursively() else false
            } else {
                src.copyTo(finalDest, overwrite = false)
                src.delete()
            }
        }.getOrDefault(false)

        if (ok) {
            saveTrashItems(getTrashItems().filterNot { it.id == item.id })
            scanPath(finalDest.absolutePath)
        }
        return ok
    }

    fun restoreAllTrash(): Int {
        var restored = 0
        getTrashItems().forEach { item ->
            if (restoreTrashItem(item)) restored++
        }
        return restored
    }

    fun deleteTrashPermanently(item: TrashItem): Boolean {
        val f = File(item.trashPath)
        val ok = !f.exists() || runCatching { f.deleteRecursively() }.getOrDefault(false)
        if (ok) {
            saveTrashItems(getTrashItems().filterNot { it.id == item.id })
        }
        return ok
    }

    fun emptyTrash() {
        getTrashItems().forEach { runCatching { File(it.trashPath).deleteRecursively() } }
        val primary = File(Environment.getExternalStorageDirectory(), ".ENmanager_Trash")
        runCatching { primary.listFiles()?.forEach { it.deleteRecursively() } }
        val fallback = File(context.getExternalFilesDir(null) ?: context.filesDir, ".trash")
        runCatching { fallback.listFiles()?.forEach { it.deleteRecursively() } }
        saveTrashItems(emptyList())
    }

    // ==================== SHIZUKU / ROOT ====================
    suspend fun checkSpecialAccess(): AccessCheckResult {
        return withContext(Dispatchers.IO) {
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
    }

    fun isRestrictedAndroidFolder(path: String): Boolean {
        val norm = path.replace('\\', '/').trimEnd('/')
        return norm.endsWith("/Android/data") ||
            norm.endsWith("/Android/obb") ||
            norm.contains("/Android/data/") ||
            norm.contains("/Android/obb/")
    }

    fun safKeyForPath(path: String): String = if (path.contains("/Android/obb")) "obb" else "data"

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

    suspend fun loadStorageStats(): StorageStats {
        return withContext(Dispatchers.IO) {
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
                archiveBytes = sumByExtensions(archiveExts),
                trashCount = getTrashItems().size
            )
        }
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

    // ==================== APK И ПРИЛОЖЕНИЯ ====================
    suspend fun loadApkFiles(): List<FileEntry> {
        return withContext(Dispatchers.IO) {
            val map = LinkedHashMap<String, FileEntry>()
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
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?",
                    arrayOf("%.apk"),
                    "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                )?.use { c ->
                    val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val dataIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    val sizeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val modIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    while (c.moveToNext()) {
                        val name = if (nameIdx >= 0) c.getString(nameIdx) ?: continue else continue
                        val path = if (dataIdx >= 0) c.getString(dataIdx) ?: continue else continue
                        val f = File(path)
                        if (f.isFile) {
                            map[f.absolutePath] = FileEntry(
                                name = name,
                                path = f.absolutePath,
                                isDirectory = false,
                                sizeBytes = if (sizeIdx >= 0) c.getLong(sizeIdx).coerceAtLeast(f.length()) else f.length(),
                                lastModified = if (modIdx >= 0) c.getLong(modIdx) * 1000L else f.lastModified()
                            )
                        }
                    }
                }
            }
            val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            runCatching {
                dl.listFiles()?.forEach { f ->
                    if (f.isFile && f.extension.equals("apk", ignoreCase = true) && f.absolutePath !in map) {
                        map[f.absolutePath] = FileEntry(
                            name = f.name,
                            path = f.absolutePath,
                            isDirectory = false,
                            sizeBytes = f.length(),
                            lastModified = f.lastModified()
                        )
                    }
                }
            }
            map.values.sortedByDescending { it.lastModified }
        }
    }

    suspend fun loadInstalledAppsBySize(): List<InstalledAppInfo> {
        return withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val apps = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
            apps.mapNotNull { info ->
                val src = info.sourceDir ?: return@mapNotNull null
                val f = File(src)
                val size = if (f.exists()) f.length() else 0L
                val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                InstalledAppInfo(
                    appName = label,
                    packageName = info.packageName,
                    sourceDir = src,
                    apkSizeBytes = size,
                    isSystem = isSys
                )
            }.sortedByDescending { it.apkSizeBytes }
        }
    }

    suspend fun readZipEntryText(zipPath: String, entryName: String, maxBytes: Long = 256L * 1024L): String? {
        return withContext(Dispatchers.IO) {
            runCatching {
                ZipInputStream(BufferedInputStream(FileInputStream(zipPath))).use { zis ->
                    var e = zis.nextEntry
                    while (e != null) {
                        if (e.name == entryName && !e.isDirectory) {
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(4096)
                            var total = 0L
                            while (total < maxBytes) {
                                val read = zis.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                total += read
                            }
                            return@use out.toString(Charsets.UTF_8.name())
                        }
                        e = zis.nextEntry
                    }
                    null
                }
            }.getOrNull()
        }
    }

    suspend fun extractZipEntryToDownload(zipPath: String, entryName: String, folderName: String): File? {
        return withContext(Dispatchers.IO) {
            val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val safeFolder = folderName.replace(Regex("[^a-zA-Z0-9а-яА-ЯёЁ._ -]"), "_").trim().ifEmpty { "ENmanager_APK" }
            val targetDir = File(dl, safeFolder)
            targetDir.mkdirs()
            val canonicalTarget = targetDir.canonicalPath
            runCatching {
                ZipInputStream(BufferedInputStream(FileInputStream(zipPath))).use { zis ->
                    var e = zis.nextEntry
                    while (e != null) {
                        if (e.name == entryName && !e.isDirectory) {
                            val out = File(targetDir, e.name.replace('/', '_'))
                            if (!out.canonicalPath.startsWith(canonicalTarget)) return@use null
                            FileOutputStream(out).use { fos -> zis.copyTo(fos) }
                            scanPath(out.absolutePath)
                            return@use out
                        }
                        e = zis.nextEntry
                    }
                    null
                }
            }.getOrNull()
        }
    }

    suspend fun extractAllZipToDownload(zipPath: String, folderName: String): File? {
        return withContext(Dispatchers.IO) {
            val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val safeFolder = folderName.replace(Regex("[^a-zA-Z0-9а-яА-ЯёЁ._ -]"), "_").trim().ifEmpty { "ENmanager_APK" }
            val targetDir = File(dl, safeFolder)
            targetDir.mkdirs()
            val canonicalTarget = targetDir.canonicalPath
            val ok = runCatching {
                ZipInputStream(BufferedInputStream(FileInputStream(zipPath))).use { zis ->
                    var e = zis.nextEntry
                    while (e != null) {
                        val out = File(targetDir, e.name)
                        if (!out.canonicalPath.startsWith(canonicalTarget)) {
                            e = zis.nextEntry
                            continue
                        }
                        if (e.isDirectory) out.mkdirs()
                        else {
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).use { fos -> zis.copyTo(fos) }
                        }
                        e = zis.nextEntry
                    }
                }
                true
            }.getOrDefault(false)
            if (ok) targetDir else null
        }
    }

    suspend fun loadCategoryFiles(
        category: FileCategory,
        sortMode: SortMode = SortMode.DATE
    ): List<FileEntry> {
        return withContext(Dispatchers.IO) {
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
            sortEntries(result, sortMode)
        }
    }

    suspend fun searchFiles(
        query: String,
        showHidden: Boolean,
        limit: Int = 150
    ): List<FileEntry> {
        return withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.isEmpty()) return@withContext emptyList()
            val result = mutableListOf<FileEntry>()
            val uri = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_MODIFIED,
                MediaStore.Files.FileColumns.MIME_TYPE
            )
            runCatching {
                context.contentResolver.query(
                    uri,
                    projection,
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?",
                    arrayOf("%$clean%"),
                    "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                )?.use { c ->
                    val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val dataIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    val sizeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val modIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val mimeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    while (c.moveToNext() && result.size < limit) {
                        val name = if (nameIdx >= 0) c.getString(nameIdx) ?: continue else continue
                        val path = if (dataIdx >= 0) c.getString(dataIdx) ?: continue else continue
                        if (!showHidden && name.startsWith(".")) continue
                        val file = File(path)
                        if (!file.exists()) continue
                        result.add(
                            FileEntry(
                                name = name,
                                path = path,
                                isDirectory = file.isDirectory,
                                sizeBytes = if (file.isFile) {
                                    if (sizeIdx >= 0) c.getLong(sizeIdx) else file.length()
                                } else {
                                    0L
                                },
                                lastModified = if (modIdx >= 0) c.getLong(modIdx) * 1000L else file.lastModified(),
                                mimeType = if (mimeIdx >= 0) c.getString(mimeIdx) else null
                            )
                        )
                    }
                }
            }
            sortEntries(result, SortMode.NAME)
        }
    }

    suspend fun loadLargeFiles(minBytes: Long = 10L * 1024L * 1024L): List<FileEntry> {
        return withContext(Dispatchers.IO) {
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
    }

    // ==================== THUMBNAILS (ФОТО / ВИДЕО / FLAC / WAV ID3 APIC) ====================
    suspend fun loadThumbnail(path: String): Bitmap? {
        return withContext(Dispatchers.IO) {
            thumbCache.get(path)?.let { return@withContext it }
            val ext = path.substringAfterLast('.', "").lowercase()
            val bmp = runCatching {
                when {
                    ext in imageExts -> {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(path, bounds)
                        var sample = 1
                        while (bounds.outWidth / sample > 240 || bounds.outHeight / sample > 240) sample *= 2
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
                        val art = extractAudioArt(path, ext)
                        if (art != null) {
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(art, 0, art.size, bounds)
                            var sample = 1
                            while (bounds.outWidth / sample > 360 || bounds.outHeight / sample > 360) sample *= 2
                            BitmapFactory.decodeByteArray(art, 0, art.size, BitmapFactory.Options().apply { inSampleSize = sample })
                        } else null
                    }
                    ext == "apk" -> loadApkIcon(path)
                    ext == "xapk" -> java.util.zip.ZipFile(path).use { zip ->
                        zip.getEntry("icon.png")?.let { entry -> zip.getInputStream(entry).use { BitmapFactory.decodeStream(it) } }
                    }
                    else -> null
                }
            }.getOrNull()

            if (bmp != null) thumbCache.put(path, bmp)
            bmp
        }
    }

    /**
     * Обложка для аудиоплеера: до 2000×2000 пикселей с сохранением пропорций.
     * Маленькие обложки не растягиваются. Списки используют loadThumbnail().
     */
    suspend fun loadFullCover(path: String): Bitmap? = withContext(Dispatchers.IO) {
        coverCache.get(path)?.let { return@withContext it }
        val ext = path.substringAfterLast('.', "").lowercase()
        if (ext !in audioExts) return@withContext null
        val bmp = runCatching {
            extractAudioArt(path, ext)?.let { decodeCover(it, 2000) }
        }.getOrNull()
        if (bmp != null) coverCache.put(path, bmp)
        bmp
    }

    private fun decodeCover(art: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(art, 0, art.size, bounds)
        val side = maxOf(bounds.outWidth, bounds.outHeight)
        if (side <= 0) return null

        // Грубое уменьшение не опускается ниже целевого размера
        var sample = 1
        while (side / (sample * 2) >= maxSide) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(art, 0, art.size, options) ?: return null

        val largest = maxOf(decoded.width, decoded.height)
        if (largest <= maxSide) return decoded
        val scale = maxSide.toFloat() / largest
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    /** Значок самого приложения из ещё не установленного APK. */
    private fun loadApkIcon(path: String): Bitmap? {
        val pm = context.packageManager
        val info = pm.getPackageArchiveInfo(path, 0)?.applicationInfo ?: return null
        info.sourceDir = path
        info.publicSourceDir = path
        val icon = info.loadIcon(pm)
        val result = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, 192, 192)
        icon.draw(android.graphics.Canvas(result))
        return result
    }

    private fun extractAudioArt(path: String, ext: String): ByteArray? {
        runCatching {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(path)
                val pic = mmr.embeddedPicture
                if (pic != null && pic.isNotEmpty()) return pic
            } finally {
                mmr.release()
            }
        }
        if (ext == "wav") {
            return extractWavId3Apic(File(path)) ?: scanWavForArt(File(path))
        }
        return null
    }

    private fun extractWavId3Apic(file: File): ByteArray? {
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                if (raf.length() < 12) return@use null
                val header = ByteArray(12)
                raf.readFully(header)
                if (String(header, 0, 4) != "RIFF" || String(header, 8, 4) != "WAVE") return@use null
                var pos = 12L
                while (pos + 8L <= raf.length()) {
                    raf.seek(pos)
                    val idBytes = ByteArray(4)
                    raf.readFully(idBytes)
                    val id = String(idBytes)
                    val size = readLeInt(raf).toLong() and 0xFFFFFFFFL
                    if (id.equals("id3 ", ignoreCase = true)) {
                        if (size > 10 && size < 12L * 1024L * 1024L) {
                            val tagData = ByteArray(size.toInt())
                            raf.readFully(tagData)
                            return@use parseId3v2Apic(tagData)
                        }
                    }
                    pos += 8L + size + (size % 2L)
                }
                null
            }
        }.getOrNull()
    }

    /** Запасной поиск обложки: нестандартные теги в начале или в конце WAV. */
    private fun scanWavForArt(file: File): ByteArray? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val window = 8L * 1024L * 1024L
            listOf(maxOf(0L, raf.length() - window), 0L).distinct().firstNotNullOfOrNull { start ->
                val data = ByteArray(minOf(window, raf.length() - start).toInt())
                raf.seek(start)
                raf.readFully(data)
                findPicture(data)
            }
        }
    }.getOrNull()

    private fun findPicture(data: ByteArray): ByteArray? {
        fun matches(at: Int, vararg bytes: Int) =
            at + bytes.size <= data.size && bytes.indices.all { (data[at + it].toInt() and 0xFF) == bytes[it] }
        for (i in 0 until data.size - 8) {
            if (!matches(i, 0x41, 0x50, 0x49, 0x43)) continue
            for (j in i + 4 until minOf(i + 600, data.size - 4)) {
                if (matches(j, 0xFF, 0xD8, 0xFF) || matches(j, 0x89, 0x50, 0x4E, 0x47)) {
                    return data.copyOfRange(j, data.size)
                }
            }
        }
        return null
    }

    private fun readLeInt(raf: RandomAccessFile): Int {
        val b0 = raf.read()
        val b1 = raf.read()
        val b2 = raf.read()
        val b3 = raf.read()
        return (b0 and 0xFF) or ((b1 and 0xFF) shl 8) or ((b2 and 0xFF) shl 16) or ((b3 and 0xFF) shl 24)
    }

    private fun parseId3v2Apic(data: ByteArray): ByteArray? {
        if (data.size < 10 || String(data, 0, 3) != "ID3") return null
        val version = data[3].toInt() and 0xFF
        var pos = 10
        while (pos + 10 <= data.size) {
            val frameId = String(data, pos, 4)
            if (frameId.all { it.code == 0 }) break
            val frameSize = if (version >= 4) {
                ((data[pos + 4].toInt() and 0x7F) shl 21) or
                    ((data[pos + 5].toInt() and 0x7F) shl 14) or
                    ((data[pos + 6].toInt() and 0x7F) shl 7) or
                    (data[pos + 7].toInt() and 0x7F)
            } else {
                ((data[pos + 4].toInt() and 0xFF) shl 24) or
                    ((data[pos + 5].toInt() and 0xFF) shl 16) or
                    ((data[pos + 6].toInt() and 0xFF) shl 8) or
                    (data[pos + 7].toInt() and 0xFF)
            }
            val bodyStart = pos + 10
            val bodyEnd = bodyStart + frameSize
            if (frameSize <= 0 || bodyEnd > data.size) break
            if (frameId == "APIC") {
                val enc = data[bodyStart].toInt() and 0xFF
                var i = bodyStart + 1
                while (i < bodyEnd && data[i].toInt() != 0) i++
                i++
                if (i >= bodyEnd) return null
                i++
                if (enc == 1 || enc == 2) {
                    while (i + 1 < bodyEnd && !(data[i].toInt() == 0 && data[i + 1].toInt() == 0)) i += 2
                    i += 2
                } else {
                    while (i < bodyEnd && data[i].toInt() != 0) i++
                    i++
                }
                if (i < bodyEnd) return data.copyOfRange(i, bodyEnd)
            }
            pos = bodyEnd
        }
        return null
    }

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortMode: SortMode
    ): Pair<List<FileEntry>, Boolean> {
        return withContext(Dispatchers.IO) {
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
    }

    private fun listViaRoot(path: String, showHidden: Boolean): List<FileEntry>? {
        return runCatching {
            val escaped = path.replace("'", "'\\''")
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "ls -la '$escaped'"))
            val out = p.inputStream.bufferedReader().readLines()
            val code = p.waitFor()
            if (code != 0) return@runCatching null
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
            SortMode.TYPE -> entries.sortedWith(
                compareByDescending<FileEntry> { it.isDirectory }
                    .thenBy { it.name.substringAfterLast('.', "").lowercase() }
                    .thenBy { it.name.lowercase() }
            )
        }
    }

    fun isImageFile(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in imageExts
    fun isAudioFile(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in audioExts
    fun isVideoFile(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in videoExts
    fun isArchiveFile(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in archiveExts
    fun isApkFile(name: String): Boolean = name.substringAfterLast('.', "").lowercase() == "apk"
    fun isTextFile(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("txt", "md", "kt", "java", "html", "htm", "js", "css", "json", "xml", "csv", "log", "ini", "cfg", "properties", "yml", "yaml")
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
            val dst = File(src.parentFile, clean)
            val ok = src.renameTo(dst)
            if (ok) {
                removeFromMediaStore(entry.path)
                scanPath(dst.absolutePath)
            }
            ok
        }.getOrDefault(false)
    }

    private fun uniqueFile(parent: File, baseName: String, ext: String): File {
        val suffix = if (ext.isNotBlank()) ".$ext" else ""
        var candidate = File(parent, "$baseName$suffix")
        var counter = 1
        while (candidate.exists()) {
            candidate = File(parent, "$baseName ($counter)$suffix")
            counter++
        }
        return candidate
    }

    private fun uniqueEntryFile(targetDir: File, originalName: String): File {
        val candidate = File(targetDir, originalName)
        if (!candidate.exists()) return candidate
        val dotIdx = originalName.lastIndexOf('.')
        val base = if (dotIdx > 0) originalName.substring(0, dotIdx) else originalName
        val ext = if (dotIdx > 0) originalName.substring(dotIdx + 1) else ""
        return uniqueFile(targetDir, base, ext)
    }

    fun copyEntry(entry: FileEntry, targetDirPath: String): Boolean {
        val src = File(entry.path)
        val targetDir = File(targetDirPath)
        if (!src.exists() || !targetDir.isDirectory) return false
        val dest = uniqueEntryFile(targetDir, src.name)
        return runCatching {
            val srcCanon = src.canonicalPath
            val dstCanon = dest.canonicalPath
            if (src.isDirectory && (dstCanon == srcCanon || dstCanon.startsWith("$srcCanon${File.separator}"))) {
                return@runCatching false
            }
            val ok = if (src.isDirectory) {
                src.copyRecursively(dest, overwrite = false)
            } else {
                src.copyTo(dest, overwrite = false)
                true
            }
            if (ok) scanPath(dest.absolutePath)
            ok
        }.getOrDefault(false)
    }

    fun moveEntry(entry: FileEntry, targetDirPath: String): Boolean {
        val src = File(entry.path)
        val targetDir = File(targetDirPath)
        if (!src.exists() || !targetDir.isDirectory) return false
        if (src.parentFile?.canonicalPath == targetDir.canonicalPath) return true
        val dest = uniqueEntryFile(targetDir, src.name)
        return runCatching {
            val srcCanon = src.canonicalPath
            val dstCanon = dest.canonicalPath
            if (src.isDirectory && (dstCanon == srcCanon || dstCanon.startsWith("$srcCanon${File.separator}"))) {
                return@runCatching false
            }
            val ok = if (src.renameTo(dest)) {
                true
            } else if (src.isDirectory) {
                val copied = src.copyRecursively(dest, overwrite = false)
                if (copied) src.deleteRecursively() else false
            } else {
                src.copyTo(dest, overwrite = false)
                src.delete()
            }
            if (ok) {
                removeFromMediaStore(entry.path)
                scanPath(dest.absolutePath)
            }
            ok
        }.getOrDefault(false)
    }

    suspend fun compressToZip(
        entry: FileEntry,
        archiveName: String? = null,
        compressionLevel: Int = Deflater.DEFAULT_COMPRESSION
    ): File? {
        return withContext(Dispatchers.IO) {
            val src = File(entry.path)
            if (!src.exists()) return@withContext null
            val parent = src.parentFile ?: return@withContext null
            val trimmed = archiveName?.trim().orEmpty()
            val isTargetDir = trimmed.isNotEmpty() && File(trimmed).isDirectory
            val outDir = if (isTargetDir) File(trimmed) else parent
            val baseName = if (!isTargetDir && trimmed.isNotEmpty()) {
                trimmed.removeSuffix(".zip").ifEmpty { src.nameWithoutExtension }
            } else {
                src.nameWithoutExtension
            }
            val outFile = uniqueFile(outDir, baseName, "zip")
            runCatching {
                ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                    zos.setLevel(compressionLevel.coerceIn(Deflater.NO_COMPRESSION, Deflater.BEST_COMPRESSION))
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
                scanPath(outFile.absolutePath)
                outFile
            }.getOrNull()
        }
    }

    suspend fun compressEntriesToZip(
        entries: List<FileEntry>,
        targetDirPath: String,
        archiveName: String,
        compressionLevel: Int = Deflater.DEFAULT_COMPRESSION
    ): File? {
        return withContext(Dispatchers.IO) {
            if (entries.isEmpty()) return@withContext null
            val targetDir = File(targetDirPath)
            if (!targetDir.exists()) targetDir.mkdirs()
            val cleanBase = archiveName.trim().removeSuffix(".zip").ifEmpty { "archive" }
            val outFile = uniqueFile(targetDir, cleanBase, "zip")
            runCatching {
                ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                    zos.setLevel(compressionLevel.coerceIn(Deflater.NO_COMPRESSION, Deflater.BEST_COMPRESSION))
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
                    entries.forEach { entry ->
                        val f = File(entry.path)
                        if (f.exists()) addFile(f, f.name)
                    }
                }
                scanPath(outFile.absolutePath)
                outFile
            }.getOrNull()
        }
    }

    data class ZipEntryInfo(
        val name: String,
        val size: Long,
        val isDirectory: Boolean,
        val lastModified: Long = 0L
    )

    suspend fun listZipContents(path: String): List<Triple<String, Long, Boolean>> {
        return listZipEntriesDetailed(path).map { Triple(it.name, it.size, it.isDirectory) }
    }

    suspend fun listZipEntriesDetailed(path: String): List<ZipEntryInfo> {
        return withContext(Dispatchers.IO) {
            val items = mutableListOf<ZipEntryInfo>()
            val ok = runCatching {
                java.util.zip.ZipFile(path).use { zf ->
                    val en = zf.entries()
                    while (en.hasMoreElements() && items.size < 20000) {
                        val e = en.nextElement()
                        items.add(ZipEntryInfo(e.name, e.size.coerceAtLeast(0L), e.isDirectory, e.time.coerceAtLeast(0L)))
                    }
                }
                true
            }.getOrDefault(false)
            if (!ok) {
                runCatching {
                    ZipInputStream(BufferedInputStream(FileInputStream(path))).use { zis ->
                        var e = zis.nextEntry
                        while (e != null && items.size < 20000) {
                            items.add(ZipEntryInfo(e.name, e.size.coerceAtLeast(0L), e.isDirectory, e.time.coerceAtLeast(0L)))
                            e = zis.nextEntry
                        }
                    }
                }
            }
            items
        }
    }

    suspend fun loadZipEntryBitmap(zipPath: String, entryName: String, maxSize: Int = 256): android.graphics.Bitmap? {
        return withContext(Dispatchers.IO) {
            runCatching {
                java.util.zip.ZipFile(zipPath).use { zf ->
                    val entry = zf.getEntry(entryName) ?: return@runCatching null
                    val bytes = zf.getInputStream(entry).use { it.readBytes() }
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while ((bounds.outWidth / sample) > maxSize * 2 || (bounds.outHeight / sample) > maxSize * 2) {
                        sample *= 2
                    }
                    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                }
            }.getOrNull()
        }
    }

    /** Векторные и фигурные XML-ресурсы APK рисуем средствами самой системы. */
    suspend fun loadApkXmlDrawables(apkPath: String): ((String) -> Bitmap?)? {
        return withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val info = pm.getPackageArchiveInfo(apkPath, 0)?.applicationInfo ?: return@runCatching null
                info.sourceDir = apkPath
                info.publicSourceDir = apkPath
                val res = pm.getResourcesForApplication(info)
                val theme = res.newTheme()
                theme.applyStyle(android.R.style.Theme_Material, true)
                val render: (String) -> Bitmap? = { name ->
                    runCatching {
                        val parser = res.assets.openXmlResourceParser(name)
                        val drawable = android.graphics.drawable.Drawable.createFromXml(res, parser, theme)
                        parser.close()
                        drawable?.let {
                            val bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
                            it.setBounds(0, 0, 128, 128)
                            it.draw(android.graphics.Canvas(bitmap))
                            bitmap
                        }
                    }.getOrNull()
                }
                render
            }.getOrNull()
        }
    }

    suspend fun extractSingleZipEntry(zipPath: String, entryName: String): Boolean {
        return withContext(Dispatchers.IO) {
            val zipFile = File(zipPath)
            val targetDir = File(zipFile.parentFile, zipFile.nameWithoutExtension)
            runCatching {
                targetDir.mkdirs()
                val canonicalTarget = targetDir.canonicalPath
                ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                    var e = zis.nextEntry
                    while (e != null) {
                        if (e.name == entryName && !e.isDirectory) {
                            val out = File(targetDir, File(e.name).name)
                            if (!out.canonicalPath.startsWith(canonicalTarget)) return@runCatching false
                            FileOutputStream(out).use { fos -> zis.copyTo(fos) }
                            scanPath(out.absolutePath)
                            return@runCatching true
                        }
                        e = zis.nextEntry
                    }
                }
                false
            }.getOrDefault(false)
        }
    }

    suspend fun extractZip(zipPath: String): Boolean {
        return withContext(Dispatchers.IO) {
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
                        if (e.isDirectory) out.mkdirs()
                        else {
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).use { fos -> zis.copyTo(fos) }
                        }
                        e = zis.nextEntry
                    }
                }
                true
            }.getOrDefault(false)
        }
    }

    fun shareEntry(entry: FileEntry) {
        if (entry.isDirectory) {
            Toast.makeText(context, "Нельзя отправить папку напрямую", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = entry.safUri ?: runCatching {
            val file = File(entry.path)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()

        if (uri == null) {
            Toast.makeText(context, "Не удалось получить доступ к файлу", Toast.LENGTH_SHORT).show()
            return
        }

        val ext = entry.name.substringAfterLast('.', "").lowercase()
        val mime = entry.mimeType ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(Intent.createChooser(intent, "Поделиться: ${entry.name}"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Нет приложения для отправки этого файла", Toast.LENGTH_SHORT).show()
        }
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
        val mime = entry.mimeType ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"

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
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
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
