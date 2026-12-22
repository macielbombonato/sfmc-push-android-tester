package net.bombonato.mcpushtester

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Log em memória (exibido na aba "Recursos") com espelho no Logcat (tag `MCTester`). */
object AppLog {
    data class Entry(val time: String, val tag: String, val message: String)

    val entries = mutableStateListOf<Entry>()

    private const val MAX_ENTRIES = 300
    private val main = Handler(Looper.getMainLooper())
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun i(tag: String, message: String) {
        Log.i("MCTester", "[$tag] $message")
        add(tag, message)
    }

    fun e(tag: String, message: String, t: Throwable? = null) {
        Log.e("MCTester", "[$tag] $message", t)
        val detail = t?.let { " (${it.javaClass.simpleName}: ${it.message})" }.orEmpty()
        add(tag, "ERRO: $message$detail")
    }

    fun clear() {
        main.post { entries.clear() }
    }

    private fun add(tag: String, message: String) {
        val entry = Entry(fmt.format(Date()), tag, message)
        main.post {
            entries.add(0, entry)
            while (entries.size > MAX_ENTRIES) entries.removeAt(entries.lastIndex)
        }
    }
}

/** Estado compartilhado entre o Application/serviços e a UI. */
object AppState {
    /** Resumo da última confirmação de registro devolvida pelo Marketing Cloud. */
    val lastRegistration = mutableStateOf<String?>(null)

    /** Quando true, a próxima in-app message é suprimida (útil para testar `showMessage(id)`). */
    val suppressNextInApp = mutableStateOf(false)
    val lastInAppEvent = mutableStateOf<String?>(null)
}
