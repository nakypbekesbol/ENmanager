package com.enmanager.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DecimalFormat

enum class DataObbMode(val title: String, val subtitle: String) {
    SAF("Обычный (SAF)", "Стандартный доступ Android"),
    SHIZUKU("Shizuku", "Обход ограничений Android 13+"),
    ROOT("Root", "Полный доступ (su)")
}

enum class FileCategory(val label: String) {
    PHOTO("Фото"),
    AUDIO("Аудио"),
    VIDEO("Видео"),
    DOC("Документы")
}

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
    val docBytes: Long
)

data class FileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val childCount: Int = 0,
    val safUri: Uri? = null,
    val mimeType: String? = null
)

class StorageRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("enmanager_prefs", Context.MODE_PRIVATE)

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

    fun saveSafTreeUri(key: String, uri: Uri) {
        prefs.edit().putString("saf_$key", uri.toString()).apply()
    }

    fun getSafTreeUri(key: String): Uri? {
        val raw = prefs.getString("saf_$key", null) ?: return null
        return runCatching { Uri.parse(raw) }.getOrNull()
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
            docBytes = sumDocumentBytes()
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

    private fun sumDocumentBytes(): Long {
        val docExts = listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md", "rtf")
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
                    if (ext in docExts && sizeIdx >= 0) {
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
            FileCategory.DOC -> MediaStore.Files.getContentUri("external")
        }
        val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md", "rtf")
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
                    if (category == FileCategory.DOC) {
                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext !in docExts) continue
                    }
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

    suspend fun listDirectory(path: String): Pair<List<FileEntry>, Boolean> = withContext(Dispatchers.IO) {
        val dir = File(path)
        val direct = runCatching { dir.listFiles() }.getOrNull()
        if (direct != null && (direct.isNotEmpty() || !isRestrictedAndroidFolder(path))) {
            val entries = direct.map { f ->
                FileEntry(
                    name = f.name,
                    path = f.absolutePath,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isFile) f.length() else 0L,
                    lastModified = f.lastModified(),
                    childCount = if (f.isDirectory) (runCatching { f.list()?.size }.getOrNull() ?: 0) else 0
                )
            }.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            return@withContext entries to false
        }

        if (isRestrictedAndroidFolder(path)) {
            val key = safKeyForPath(path)
            val treeUri = getSafTreeUri(key)
            if (treeUri != null) {
                val doc = DocumentFile.fromTreeUri(context, treeUri)
                if (doc != null && doc.canRead()) {
                    val entries = doc.listFiles().mapNotNull { d ->
                        val name = d.name ?: return@mapNotNull null
                        FileEntry(
                            name = name,
                            path = "$path/$name",
                            isDirectory = d.isDirectory,
                            sizeBytes = if (d.isFile) d.length() else 0L,
                            lastModified = d.lastModified(),
                            safUri = d.uri,
                            mimeType = d.type
                        )
                    }.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
                    return@withContext entries to false
                }
            }
            return@withContext emptyList<FileEntry>() to true
        }

        emptyList<FileEntry>() to false
    }

    fun openEntry(entry: FileEntry) {
        val uri = entry.safUri ?: runCatching {
            val file = File(entry.path)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()

        if (uri == null) {
            Toast.makeText(context, "Не удалось открыть файл", Toast.LENGTH_SHORT).show()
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
