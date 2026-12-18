package io.github.yuzlyn.fontsettings

import android.annotation.SuppressLint
import android.content.Context
import android.util.Base64
import android.webkit.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.*

const val LIMIT = 512L * 1024 * 1024

private class FontIO(private val source: File, private val output: OutputStream) : Closeable {
    val result = CompletableDeferred<Pair<Int, Boolean>>()
    private val input = source.inputStream().buffered()
    private val buffer = ByteArray(96 * 1024)
    @JavascriptInterface fun length() = source.length().toInt()
    @JavascriptInterface fun read(): String {
        val n = input.read(buffer)
        return if (n <= 0) "" else Base64.encodeToString(buffer, 0, n, Base64.NO_WRAP)
    }
    @JavascriptInterface fun write(chunk: String) = output.write(Base64.decode(chunk, Base64.DEFAULT))
    @JavascriptInterface fun finish(size: Int, variable: Boolean, error: String) {
        if (error.isEmpty()) result.complete(size to variable)
        else result.completeExceptionally(IOException(error))
    }
    override fun close() = input.close()
}

// Select a TTC face, filter cmap by role and rebuild SFNT checksums offline.
// This transient JS runtime never attaches to the activity or receives root access.
@SuppressLint("SetJavaScriptEnabled")
suspend fun prepareFont(context: Context, source: File, output: File, role: String): Boolean {
    val scripts = listOf("font-isolation.js", "prepare.js").joinToString("\n") { name ->
        context.assets.open(name).bufferedReader().use { it.readText() }
    }
    val language = context.resources.configuration.locales[0].toLanguageTag()
    val call = "prepare(${JSONObject.quote(role)},${JSONObject.quote(language)})"
    val (size, variable) = output.outputStream().buffered().use { stream ->
        FontIO(source, stream).use { io ->
            withContext(Dispatchers.Main) {
                val engine = WebView(context)
                try {
                    engine.settings.apply {
                        allowFileAccess = false
                        allowContentAccess = false
                        blockNetworkLoads = true
                        javaScriptEnabled = true
                    }
                    engine.addJavascriptInterface(io, "FontIO")
                    engine.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            view.evaluateJavascript("$scripts\n$call", null)
                        }
                        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                            io.result.completeExceptionally(IOException("font_processor_stopped"))
                            return true
                        }
                    }
                    engine.loadUrl("about:blank")
                    withTimeout(180000) { io.result.await() }
                } finally {
                    engine.destroy()
                }
            }
        }
    }
    check(output.length() == size.toLong() && output.length() in 1..LIMIT) { "size_mismatch" }
    return variable
}
