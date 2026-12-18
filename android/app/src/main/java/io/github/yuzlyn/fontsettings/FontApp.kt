package io.github.yuzlyn.fontsettings

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiTitleBar
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.*
import ui.feice.mochi.basic.*
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.theme.MochiTheme
import kotlin.math.*

private val colors @Composable get() = MochiTheme.colorScheme
private val styles @Composable get() = MochiTheme.textStyles

@Composable
private fun Action(icon: String, title: Int, enabled: Boolean = true, click: () -> Unit) {
    MochiIconButton(onClick = click, enabled = enabled, style = MochiButtonStyle.Text) {
        MochiIonicon(name = icon, contentDescription = label(title), optical = false)
    }
}

@Composable
fun FontApp(model: FontModel = viewModel()) {
    var page by rememberSaveable { mutableStateOf("home") }
    var role by rememberSaveable { mutableStateOf("") }
    var slot by rememberSaveable { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Pair<String, String>?>(null) }
    val single = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) model.upload(role, slot, listOf(uri))
    }
    val multiple = rememberLauncherForActivityResult(OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) model.upload(role, null, uris)
    }
    val pick: (String, String?) -> Unit = { target, replace ->
        role = target
        slot = replace
        // DocumentsUI providers often report fonts as octet-stream. Validate bytes after selection.
        if (replace == null && target != "emoji") multiple.launch(arrayOf("*/*"))
        else single.launch(arrayOf("*/*"))
    }
    val back = { page = when (page) { "support" -> "about"; "diagnose" -> "core"; else -> "home" } }
    BackHandler(page != "home", back)
    val v = model.values
    val prompt = label(R.string.restart_prompt)
    val titles = mapOf("home" to label(R.string.app_name), "chinese" to label(R.string.chinese),
        "western" to label(R.string.western), "emoji" to "Emoji", "about" to label(R.string.about),
        "support" to label(R.string.support), "help" to label(R.string.help), "sample" to label(R.string.sample),
        "core" to label(R.string.core), "diagnose" to label(R.string.diagnose))
    Box(Modifier.fillMaxSize().background(colors.surface)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 56.dp
        Column(Modifier.align(Alignment.TopCenter).widthIn(max = 720.dp).fillMaxSize().padding(top = top)) {
            model.error?.let {
                Text("${label(R.string.error)} · $it", Modifier.padding(horizontal = 16.dp), color = colors.error)
            }
            Pages(page, v.isNotEmpty()) { route ->
                val scroll = rememberScrollState()
                val viewportTop = remember { mutableFloatStateOf(0f) }
                Column(Modifier.fillMaxSize().onGloballyPositioned { viewportTop.floatValue = it.positionInRoot().y }
                    .verticalScroll(scroll).navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (route == "home") 32.dp else 24.dp)) {
                    when (route) {
                        "home" -> Home(model, titles, { page = it }, { confirm = prompt to "reboot" })
                        "chinese", "western" -> Family(model, route, scroll, viewportTop, pick) { name, command -> confirm = name to command }
                        "core" -> CorePage(model, { title, cmd -> confirm = title to cmd }) {
                            page = "diagnose"
                            model.refresh("diagnose")
                        }
                        "diagnose" -> if (!model.busy) DetailSection(label(R.string.diagnostic_hint)) {
                            SelectionContainer { Text(model.report, Modifier.padding(12.dp), style = styles.bodySmall, color = colors.onSurface) }
                        }
                        "emoji" -> Appear(0) {
                            DetailSection(label(R.string.library)) {
                                Toggle("happy", label(R.string.custom),
                                    decode(v["emoji_name_b64"]).ifBlank { label(R.string.system) },
                                    v["emoji_mode"] == "custom", !model.busy && v.editable) {
                                    if (it && v["emoji_custom_size"] == "0") pick("emoji", null)
                                    else model.refresh("emoji-set ${if (it) "custom" else "default"}")
                                }
                                ImportRow("TTF · OTF", !model.busy && v.editable) { pick("emoji", null) }
                                Text("😀 🫠 🥹 🐈 🌱", Modifier.padding(16.dp), style = styles.headlineMedium)
                            }
                        }
                        "sample" -> Appear(0) {
                            DetailSection(label(R.string.preview)) {
                                Text("字裡行間  Aa", Modifier.padding(16.dp), style = styles.displaySmall, color = colors.onSurface)
                                Text("山川異域，風月同天。\nThe quick brown fox jumps over the lazy dog.\n0123456789  !?  😀 🫠 🐈 🌱",
                                    Modifier.padding(horizontal = 16.dp), color = colors.onSurface, style = styles.bodyLarge)
                            }
                        }
                        "help" -> Appear(0) {
                            DetailSection(label(R.string.fonts)) {
                                Text(label(R.string.guide), Modifier.padding(16.dp), color = colors.onSurface, style = styles.bodyLarge)
                            }
                        }
                        "about" -> Appear(0) {
                            val links = LocalUriHandler.current
                            MochiListSection(header = "Font Settings  ·  ${BuildConfig.VERSION_NAME}") {
                                Setting("logo-github", "yuzlyn", "GitHub · font-settings") { links.openUri("https://github.com/yuzlyn/font-settings") }
                                Setting("heart", label(R.string.support)) { page = "support" }
                            }
                        }
                        "support" -> Artwork()
                    }
                }
            }
        }
        MochiTitleBar(title = titles.getValue(page), barHeight = 56.dp, background = colors.surface,
            navigationIcon = if (page == "home") null else ({ ToolbarAction("chevron-back", R.string.back, back) }),
            actions = {
                if (model.busy) Busy(model) else ToolbarAction("refresh", R.string.refresh) { model.refresh(if (page == "diagnose") "diagnose" else null) }
            })
    }
    val request = confirm
    val action = when (request?.second) {
        "reboot" -> R.string.restart
        "install" -> if (v.needsUpgrade) R.string.upgrade else R.string.install
        "restore" -> R.string.restore
        "enable" -> R.string.enable
        else -> R.string.remove
    }
    MochiDialog(visible = request != null, onDismissRequest = { confirm = null }, title = request?.first.orEmpty(),
        actions = persistentListOf(MochiDialogAction(label(R.string.cancel), MochiDialogActionRole.Cancel),
            MochiDialogAction(label(action), MochiDialogActionRole.Destructive,
                onClick = { request?.let { model.refresh(it.second) }; confirm = null }))) {}
}

@Composable
private fun Home(model: FontModel, titles: Map<String, String>, open: (String) -> Unit, reboot: () -> Unit) {
    val v = model.values
    val ready = v.editable
    val enabled = ready && !model.busy
    Appear(0) {
        MochiListSection(header = label(R.string.core)) {
            val update = v.needsUpgrade
            val title = when {
                v["state"] == "missing" -> label(R.string.install)
                update -> label(R.string.upgrade)
                else -> listOfNotNull(v["manager"]?.substringBefore('-'), v["staged_version"] ?: v["active_version"]).joinToString("  ·  ").ifBlank { label(R.string.core) }
            }
            val detail = when {
                v.isEmpty() && model.busy -> label(R.string.working)
                update -> "${v["active_version"]} → v${BuildConfig.VERSION_NAME}"
                else -> coreSummary(v)
            }
            Setting("layers", title, detail, !model.busy) { open("core") }
        }
    }
    Appear(1) {
        MochiListSection(header = label(R.string.fonts)) {
            for ((role, icon) in listOf("chinese" to "language", "western" to "text", "emoji" to "happy")) {
                val name = decode(v[if (role == "emoji") "emoji_name_b64" else "${role}_font_1_name_b64"])
                val detail = when {
                    !ready -> null
                    name.isBlank() || role == "emoji" && v["emoji_mode"] != "custom" -> label(R.string.system)
                    else -> name.substringBeforeLast('.').substringBefore("-VariableFont")
                }
                Setting(icon, titles.getValue(role), detail, ready) { open(role) }
            }
            Setting("eye", label(R.string.sample), label(R.string.preview)) { open("sample") }
        }
    }
    Appear(2) {
        MochiListSection(header = label(R.string.general)) {
            Toggle("layers", label(R.string.fallback), label(R.string.fallback_hint),
                v["fallback"] == "1", enabled) { model.refresh("fallback-set ${if (it) 1 else 0}") }
            Setting("power", label(R.string.restart), if (v["pending_reboot"] == "1" || v["state"] == "staged") label(R.string.pending) else null,
                !model.busy && v.isNotEmpty(), onClick = reboot)
        }
    }
    v["conflicts"]?.takeIf { it.isNotBlank() }?.let {
        Text("${label(R.string.conflict)} · $it", color = colors.error)
    }
    Appear(3) {
        MochiListSection(header = label(R.string.information)) {
            Setting("book", label(R.string.help), label(R.string.guide_hint)) { open("help") }
            Setting("information-circle", label(R.string.about), "Font Settings  ·  ${BuildConfig.VERSION_NAME}") { open("about") }
        }
    }
}

@Composable
private fun ImportRow(hint: String, enabled: Boolean, pick: () -> Unit) {
    MochiListRow(title = label(R.string.add), subtitle = hint, enabled = enabled,
        onClick = pick.takeIf { enabled }, leading = {
            MochiIonicon(name = "add", modifier = Modifier.size(20.dp), tint = colors.primary)
        })
}

@Composable
private fun Busy(model: FontModel) {
    val progress = model.progress
    Text(if (progress == null) label(R.string.working) else "${(progress * 100).roundToInt()}%", color = colors.primary)
}

@Composable
private fun Artwork() {
    val assets = LocalContext.current.assets
    listOf("alipay.jpg", "wechat.png").forEach { path ->
        val image by produceState<ImageBitmap?>(null, path) {
            value = withContext(Dispatchers.IO) { assets.open("assets/$path").use { BitmapFactory.decodeStream(it).asImageBitmap() } }
        }
        image?.let { Image(it, path, Modifier.fillMaxWidth().heightIn(max = 420.dp)) }
    }
}

@Composable
private fun Family(model: FontModel, role: String, scroll: ScrollState, viewportTop: FloatState,
                   pick: (String, String?) -> Unit, remove: (String, String) -> Unit) {
    val v = model.values
    val count = v["${role}_font_count"]?.toIntOrNull()?.coerceIn(0, 8) ?: 0
    val keys = (1..count).map { "${role}_font_$it" }
    val slots = keys.map { v.getValue(it) }
    val enabled = !model.busy && v.editable
    var expanded by remember(slots) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val drag = remember(slots) { FontDrag(count, scroll, scope) }
    val edge = with(LocalDensity.current) { 56.dp.toPx() }
    val visible = LocalPageVisible.current
    LaunchedEffect(drag, drag.active, visible) {
        if (visible && drag.active) drag.scrollAtEdges(edge)
    }
    fun move(from: Int, to: Int): Job? {
        if (to == from || to !in slots.indices) return null
        val order = slots.toMutableList()
        order.add(to, order.removeAt(from))
        return model.refresh("reorder $role ${order.joinToString(" ")}")
    }
    Appear(0) {
        DetailSection("${label(R.string.library)}   $count / 8") {
            if (count == 0) Text(label(R.string.system), Modifier.padding(16.dp), color = colors.onSurfaceVariant)
            key(slots) {
                keys.forEachIndexed { index, key ->
                    val slot = slots[index]
                    val name = decode(v["${key}_name_b64"]).ifBlank { slot }
                    var handleTop by remember { mutableFloatStateOf(0f) }
                    val showActions = expanded == slot
                    val toggle = { expanded = if (showActions) null else slot }
                    Column(Modifier.fillMaxWidth().then(drag.row(index))) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.size(48.dp).onGloballyPositioned { handleTop = it.positionInRoot().y }
                                .then(drag.handle(index, enabled && visible, { handleTop - viewportTop.floatValue }, ::move)),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text("${drag.position(index) + 1}", style = styles.titleMedium, color = colors.primary)
                                if (count > 1) MochiIonicon(name = "reorder-two", modifier = Modifier.size(18.dp))
                            }
                            Column(Modifier.weight(1f).semantics { contentDescription = name }) {
                                Text(name.substringBeforeLast('.').substringBefore("-VariableFont"),
                                    style = styles.bodyLarge, color = colors.onSurface,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val bytes = v["${key}_size"]?.toLongOrNull() ?: 0
                                val format = name.substringAfterLast('.', "").uppercase()
                                val axis = if (v["${key}_variable"] == "1") "  ·  wght" else ""
                                Text("%s  ·  %.2f MiB".format(format, bytes / 1048576.0) + axis,
                                    style = styles.bodySmall, color = colors.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Action(if (showActions) "chevron-up" else "ellipsis-horizontal", R.string.more, enabled, toggle)
                            Action("trash", R.string.remove, enabled) { remove(name, "remove $role $slot") }
                        }
                        if (showActions) {
                            Text(name, Modifier.padding(horizontal = 16.dp), style = styles.bodySmall, color = colors.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                Action("arrow-up", R.string.up, enabled && index > 0) { move(index, index - 1) }
                                Action("arrow-down", R.string.down, enabled && index < count - 1) { move(index, index + 1) }
                                MochiButton(onClick = { pick(role, slot) }, enabled = enabled, style = MochiButtonStyle.Text) {
                                    Text(label(R.string.replace))
                                }
                            }
                        }
                    }
                }
            }
            ImportRow("TTF · OTF · TTC", enabled && count < 8) { pick(role, null) }
        }
    }
    if (keys.any { v["${it}_variable"] == "1" }) {
        Adjustment(label(R.string.weight), v["${role}_weight"]?.toIntOrNull() ?: 400, 100..900, 50, enabled) {
            model.refresh("weight-set $role $it")
        }
    }
    if (role == "western") {
        Adjustment(label(R.string.scale), v["western_scale"]?.toIntOrNull() ?: 100, 20..100, 1, enabled) {
            model.refresh("western-size $it")
        }
    }
}

@Composable
private fun Adjustment(title: String, initial: Int, range: IntRange, step: Int, enabled: Boolean, save: (Int) -> Unit) {
    var current by remember(initial, enabled) { mutableIntStateOf(initial) }
    Appear(if (step == 1) 2 else 1) {
        DetailSection("$title   $current${if (step == 1) "%" else ""}") {
            MochiSlider(value = current.toFloat(), onValueChange = { current = (it / step).roundToInt() * step },
                modifier = Modifier.fillMaxWidth().padding(16.dp), valueRange = range.first.toFloat()..range.last.toFloat(), enabled = enabled,
                onValueChangeFinished = { if (current != initial) save(current) })
        }
    }
}

// Keep the three bounded, frequently visited lists measured. An unplaced page cannot
// intercept taps or draw. Each section animates independently.
@Composable
private fun Pages(page: String, ready: Boolean, content: @Composable (String) -> Unit) {
    val cached = remember { mutableStateListOf("home") }
    LaunchedEffect(ready) {
        if (ready) for (route in listOf("chinese", "western")) {
            delay(300)
            if (route !in cached) cached.add(route)
        }
    }
    Box(Modifier.fillMaxSize()) {
        for (route in (cached + page).distinct()) key(route) {
            val visible = route == page

            Layout(content = { CompositionLocalProvider(LocalPageVisible provides visible) { content(route) } }) { children, constraints ->
                val child = children.single().measure(constraints)
                layout(child.width, child.height) {
                    if (visible) child.place(0, 0)
                }
            }
        }
    }
}

private val Map<String, String>.needsUpgrade get() = this["state"] == "active" &&
    (this["active_code"]?.toIntOrNull() ?: 0) < BuildConfig.VERSION_CODE

@Composable
private fun coreSummary(v: Map<String, String>): String = label(when (v["state"]) {
    "missing" -> R.string.missing
    "staged" -> R.string.staged
    "disabled" -> R.string.disabled
    "broken" -> R.string.broken
    "removing" -> R.string.removing
    "active" -> when {
        v["pending_reboot"] == "1" -> R.string.pending
        v["mount"] == "matched" -> R.string.matched
        v["mount"] == "mismatch" -> R.string.mismatch
        else -> R.string.unverified
    }
    else -> R.string.no_root
})

@Composable
private fun CorePage(model: FontModel, confirm: (String, String) -> Unit, diagnose: () -> Unit) {
    val v = model.values
    val state = v["state"]
    val manager = v["manager"].orEmpty().substringBefore('-')
    val available = !model.busy && state != null
    val version = "v${BuildConfig.VERSION_NAME}"
    val install = label(R.string.install_prompt, manager, version)
    val restore = label(R.string.restore_prompt)
    val enable = label(R.string.enable_prompt)
    val restart = label(R.string.restart_prompt)
    Appear(0) {
        MochiListSection(header = listOfNotNull(manager, v["active_version"], v["staged_version"]).joinToString("  ·  ")) {
            if (state in listOf("active", "missing", "broken") && (v["active_code"]?.toIntOrNull() ?: 0) <= BuildConfig.VERSION_CODE) {
                val title = when {
                    state == "missing" -> R.string.install
                    v.needsUpgrade -> R.string.upgrade
                    else -> R.string.repair
                }
                Setting("download", label(title), if (manager == "unknown") label(R.string.no_manager) else version,
                    available && manager != "unknown") { confirm(install, "install") }
            }
            if (state == "active" || state == "broken") {
                Setting("refresh", label(R.string.restore), enabled = available) { confirm(restore, "restore") }
            }
            if (state == "disabled") Setting("power", label(R.string.enable), enabled = available) { confirm(enable, "enable") }
            if (state != "missing" && state != null) {
                Setting("pulse", label(R.string.diagnose), enabled = available, onClick = diagnose)
                Setting("power", label(R.string.restart), enabled = available) { confirm(restart, "reboot") }
            }
            if (state == null) Setting("refresh", label(R.string.refresh), enabled = !model.busy) { model.refresh() }
        }
    }
    Appear(1) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(coreSummary(v), style = styles.bodyLarge, color = colors.primary)
            if (state == "active" && v["mount"] == "mismatch" && v["pending_reboot"] == "1")
                Text(label(R.string.mismatch), style = styles.bodyMedium, color = colors.onSurfaceVariant)
            if (v["protected"] == "1") Text(label(R.string.protected_mount), color = colors.error)
            Text(label(R.string.core_hint), style = styles.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}
