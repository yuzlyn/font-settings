package io.github.yuzlyn.fontsettings

import android.graphics.*
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.*
import java.util.Locale

private const val SAMPLE = "Aa中日文字體汉语设置測試"

// Compare fixed glyph rasters locally. Only equivalence groups leave the device.
private fun glyphs(locale: Locale): String {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 56f; textLocale = locale }
    val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val groups = mutableListOf<IntArray>()
    val result = SAMPLE.map { c ->
        bitmap.eraseColor(Color.TRANSPARENT)
        canvas.drawText(c.toString(), 10f, 68f, paint)
        val pixels = IntArray(96 * 96)
        bitmap.getPixels(pixels, 0, 96, 0, 0, 96, 96)
        val index = groups.indexOfFirst { it.contentEquals(pixels) }
        val group = if (index >= 0) index else groups.size.also { groups.add(pixels) }
        val status = when {
            pixels.all { it == 0 } -> "blank"
            !paint.hasGlyph(c.toString()) -> "missing"
            else -> "ok"
        }
        "U+${c.code.toString(16)}=$status/$group"
    }
    bitmap.recycle()
    return "${locale.language}-${locale.country} ${result.joinToString(" ")}"
}

class DiagnosticActivity : ComponentActivity() {
    private fun collectReport() = buildString {
        appendLine("Font Diagnostics ${BuildConfig.VERSION_NAME}")
        appendLine("${Build.MANUFACTURER} ${Build.MODEL} Android ${Build.VERSION.RELEASE} SDK ${Build.VERSION.SDK_INT}")
        appendLine("glyph=presence/rasterGroup")
        for (locale in listOf(Locale.getDefault(), Locale.SIMPLIFIED_CHINESE, Locale.TRADITIONAL_CHINESE).distinct()) {
            appendLine(glyphs(locale))
        }
        val script = assets.open("report.sh").bufferedReader().use { it.readText() }
        val root = RootShell.run("exec 2>/dev/null\n$script", 30000L)
        if (root.code == 0 && root.output.startsWith("root=ok")) append(root.output.take(16000))
        else appendLine("root=unavailable exit=${root.code}")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MochiTheme(colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(), textStyles = AppTypography) {
                val scope = rememberCoroutineScope()
                var report by rememberSaveable { mutableStateOf("") }
                var status by rememberSaveable { mutableStateOf("") }
                var busy by remember { mutableStateOf(false) }
                val save = rememberLauncherForActivityResult(CreateDocument("text/plain")) { uri ->
                    if (uri != null) scope.launch {
                        busy = true
                        status = try {
                            withContext(Dispatchers.IO) {
                                checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { it.write(report.toByteArray()) }
                            }
                            "Saved · 已儲存"
                        } catch (_: Exception) { "Save failed · 儲存失敗" }
                        busy = false
                    }
                }
                val colors = MochiTheme.colorScheme
                Column(Modifier.fillMaxSize().background(colors.surface).safeDrawingPadding()
                    .verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Font Diagnostics", style = MochiTheme.textStyles.headlineSmall, color = colors.onSurface)
                    Text(SAMPLE, style = MochiTheme.textStyles.titleLarge, color = colors.primary)
                    Text("Read-only · No auto-upload\n只讀檢查，請先預覽日誌再分享。", color = colors.onSurfaceVariant)
                    Setting("pulse-outline", "1. Collect · 收集日誌", "Root recommended", !busy) {
                        scope.launch {
                            busy = true
                            status = "Collecting…"
                            report = try { withContext(Dispatchers.IO) { collectReport() } } catch (_: Exception) { "" }
                            status = when {
                                report.isEmpty() -> "Failed · 收集失敗"
                                "root=ok" in report -> "Root OK · 收集完成"
                                else -> "Partial · Grant Root and retry · 請授權後重試"
                            }
                            busy = false
                        }
                    }
                    Setting("download-outline", "2. Save TXT · 儲存日誌", enabled = !busy && report.isNotEmpty()) {
                        save.launch("font-diagnostics.txt")
                    }
                    Text(status, color = colors.primary)
                    SelectionContainer { Text(report, style = MochiTheme.textStyles.bodySmall, color = colors.onSurface) }
                }
            }
        }
    }
}
