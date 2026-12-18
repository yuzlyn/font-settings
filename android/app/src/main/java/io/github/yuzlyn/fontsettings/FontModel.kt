package io.github.yuzlyn.fontsettings

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.File

class FontModel(private val app: Application) : AndroidViewModel(app) {
    private val module = Module(app)
    private val operations = Mutex()
    var values by mutableStateOf(emptyMap<String, String>())
        private set
    var busy by mutableStateOf(false)
        private set
    var progress by mutableStateOf<Float?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    var report by mutableStateOf("")
        private set

    init { refresh() }

    fun refresh(args: String? = null) = perform(reloadOnFailure = args != null) {
        when (args) {
            null -> Unit
            "reboot" -> module.reboot()
            "install" -> module.install()
            "restore" -> module.enable(false)
            "enable" -> module.enable(true)
            "diagnose" -> report = module.diagnose()
            else -> { check(values.editable); module.run(args) }
        }
    }

    private fun perform(queue: Boolean = false, reloadOnFailure: Boolean = true, action: suspend () -> Unit): Job? {
        if (busy && !queue) return null
        return viewModelScope.launch {
            operations.withLock {
                busy = true
                error = null
                try {
                    values = withContext(Dispatchers.IO) {
                        action()
                        module.status()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    values = if (reloadOnFailure) withContext(Dispatchers.IO) { runCatching { module.status() }.getOrDefault(emptyMap()) } else emptyMap()
                    error = when {
                        values.isEmpty() -> app.getString(R.string.no_root)
                        e.message?.contains("no_han") == true -> app.getString(R.string.no_han)
                        e.message?.contains("no_latin") == true -> app.getString(R.string.no_latin)
                        else -> (e.message ?: e.javaClass.simpleName).take(300)
                    }
                } finally {
                    busy = false
                    progress = null
                }
            }
        }
    }

    fun upload(role: String, slot: String?, uris: List<Uri>) = perform(queue = true) {
        // The system can recreate us while DocumentsUI is open. Wait for status first.
        check(values.editable) { "status_failed" }
        if (slot == null && role != "emoji") {
            val count = values["${role}_font_count"]?.toIntOrNull() ?: 0
            require(count + uris.distinct().size <= 8) { "too_many_fonts" }
        }
        val resolver = app.contentResolver
        for (uri in uris.distinct()) {
            require(uri.scheme == "content")
            val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }.orEmpty().ifBlank { "font.ttf" }.take(512)
            val source = File.createTempFile("original", ".font", app.cacheDir)
            val output = File.createTempFile("isolated", ".font", app.cacheDir)
            try {
                progress = null
                resolver.openInputStream(uri)!!.use { input ->
                    source.outputStream().use { out ->
                        val buffer = ByteArray(128 * 1024)
                        var total = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            require(total <= LIMIT) { "512 MiB" }
                            out.write(buffer, 0, n)
                        }
                        require(total >= 12) { "invalid_font" }
                    }
                }
                val variable = prepareFont(app, source, output, role)
                module.upload(role, slot, name, output, variable) { progress = it }
                if (uris.size > 1) values = module.status()
            } finally {
                source.delete()
                output.delete()
            }
        }
    }
}
