package com.enmanager.app

import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.enmanager.app.ui.InstallHost
import com.enmanager.app.ui.InstallRequest
import java.io.File

/** Открывает APK из других приложений в собственном окне установки. */
class InstallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data ?: return finish()
        setContent { InstallHost(onClose = { finish() }) }
        Thread {
            val file = runCatching {
                var name = "package.apk"
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) name = it.getString(0) ?: name
                }
                val out = File(cacheDir, "open_" + name.replace('/', '_'))
                contentResolver.openInputStream(uri)!!.use { i -> out.outputStream().use { i.copyTo(it) } }
                out
            }.getOrNull()
            runOnUiThread { if (file != null) InstallRequest.file = file else finish() }
        }.start()
    }
}
