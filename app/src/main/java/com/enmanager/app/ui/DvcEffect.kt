package com.enmanager.app.ui

import android.content.Context
import android.media.audiofx.DynamicsProcessing
import android.os.Build
import androidx.compose.runtime.mutableStateOf

/** Переключатель «DVC (эксперимент)». По умолчанию выключен. Не действует при «Без DVC». */
internal object DvcMode {
    private const val PREFS = "dvc_experiment"
    private const val KEY = "enabled"

    private val state = mutableStateOf(false)
    val enabled: Boolean get() = state.value
    val active: Boolean get() = state.value && !NoDvcMode.enabled

    fun load(ctx: Context) {
        state.value = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun set(ctx: Context, value: Boolean) {
        state.value = value
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }
}

/**
 * Эффект Android с флагом управления громкостью. Все ступени обработки выключены:
 * звук он не усиливает и не красит, а только принимает на себя системную громкость.
 */
internal class DvcEffect {
    private var effect: DynamicsProcessing? = null
    private var session = 0
    private var wanted = false

    var status: String = ""
        private set

    /** Возвращает true, если состояние изменилось и подпись формата надо обновить. */
    fun sync(sessionId: Int, channels: Int): Boolean {
        val want = DvcMode.active
        if (want == wanted && sessionId == session) return false
        release()
        wanted = want
        session = sessionId
        if (!want) return true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            status = "DVC: нужен Android 9 или новее"
            return true
        }
        if (channels !in 1..2) {
            status = "DVC: только моно и стерео"
            return true
        }
        status = try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                channels,
                false, 0,
                false, 0,
                false, 0,
                false
            ).build()
            val created = DynamicsProcessing(0, sessionId, config)
            effect = created
            created.enabled = true
            if (created.enabled && created.hasControl()) "DVC: эффект подключён"
            else "DVC: эффект не получил управление"
        } catch (error: Exception) {
            runCatching { effect?.release() }
            effect = null
            "DVC: недоступно (${error.javaClass.simpleName})"
        }
        return true
    }

    fun release() {
        runCatching { effect?.release() }
        effect = null
        session = 0
        wanted = false
        status = ""
    }
}
