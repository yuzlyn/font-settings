package io.github.yuzlyn.fontsettings

import android.content.Context
import android.util.Base64
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

private const val ACTIVE = "/data/adb/modules/font-settings"
private const val CTL = "$ACTIVE/tools/fontctl.sh"
private val safeArgs = Regex("[a-zA-Z0-9._/+= -]+")

fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
fun decode(name: String?) = runCatching { Base64.decode(name.orEmpty(), Base64.DEFAULT).decodeToString() }.getOrDefault("")

internal val Map<String, String>.editable get() = this["module"] == "ok" && this["state"] == "active"

class Module(private val app: Context) {
    private fun script(name: String) = app.assets.open(name).bufferedReader().use { it.readText() }

    private fun exec(command: String, source: File? = null, progress: ((Float) -> Unit)? = null): String {
        val result = RootShell.run(command, 180000L, source) { sent ->
            if (source != null) progress?.invoke(sent.toFloat() / source.length())
        }
        check(result.code == 0) { result.output.trim().takeLast(300).ifBlank { "su ${result.code}" } }
        return result.output.trim()
    }

    fun run(args: String): String {
        require(safeArgs.matches(args))
        return exec("$CTL $args")
    }

    fun reboot() = exec("svc power reboot")

    private fun fields(output: String) = output.lineSequence().filter { '=' in it }.associate {
        it.substringBefore('=') to it.substringAfter('=')
    }

    private fun probe() = fields(exec(script("core-status.sh")))

    fun status(): Map<String, String> {
        val core = probe()
        if (core["state"] != "active") return core
        val values = runCatching { fields(run("status")) }.getOrNull()
        return if (values?.get("module") == "ok") values + core else core + ("state" to "broken")
    }

    private fun <T> withCore(block: (File) -> T): T {
        val zip = File.createTempFile("core", ".zip", app.cacheDir)
        try {
            app.assets.open("font-settings.zip").use { input -> zip.outputStream().use { input.copyTo(it) } }
            return block(zip)
        } finally { zip.delete() }
    }

    private fun sha256(zip: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        zip.inputStream().use { input ->
            val bytes = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(bytes)
                if (n < 0) break
                digest.update(bytes, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun diagnose() = withCore { file ->
        // Verify the exact same binary pipe as uploads without writing to the module.
        val transfer = runCatching { exec("sha256sum", file).substringBefore(' ') == sha256(file) }.getOrDefault(false)
        ZipFile(file).use { zip ->
            val source = zip.getInputStream(zip.getEntry("tools/diagnose.sh")).bufferedReader().use { it.readText() }
            "binary_transfer_ok=$transfer\n" + exec(source).take(24000)
        }
    }

    fun install() {
        val before = probe()
        check(before["state"] in listOf("missing", "active", "broken")) { "core_not_ready" }
        val manager = before.getValue("manager")
        check(manager.matches(Regex("[A-Za-z-]+")) && manager != "unknown") { "unsupported_manager" }
        check((before["active_code"]?.toIntOrNull() ?: 0) <= BuildConfig.VERSION_CODE) { "newer_core" }
        withCore { zip ->
            val hash = sha256(zip)
            val log = exec("set -- $manager ${zip.length()} $hash\n" + script("install-core.sh"), zip)
            val after = probe()
            check((after["staged_code"] ?: after["active_code"]) == BuildConfig.VERSION_CODE.toString()) {
                "install_unconfirmed ${log.takeLast(200)}"
            }
        }
    }

    // Preserve the library, including the custom emoji. Manager disable flags are reversible.
    fun enable(enabled: Boolean) {
        val current = probe()["state"]
        if (enabled) {
            check(current == "disabled")
            exec("touch $ACTIVE/data/pending_reboot && rm $ACTIVE/disable")
        } else {
            check(current == "active" || current == "broken")
            exec("touch $ACTIVE/disable")
        }
    }

    fun upload(role: String, slot: String?, name: String, file: File, variable: Boolean, progress: (Float) -> Unit) {
        require(role in listOf("chinese", "western", "emoji"))
        val size = file.length()
        check(run("begin $role $size") == "ok=begin")
        try {
            val path = "$ACTIVE/data/.$role.upload"
            exec("cat > '$path' && [ \"\$(stat -c %s '$path')\" = '$size' ]", file, progress)
            val action = if (slot == null) "commit $role" else "replace $role $slot"
            val result = run("$action $size ${if (variable) 1 else 0} ${encode(name.encodeToByteArray())}")
            check(result.lineSequence().any { it in listOf("ok=emoji", "ok=commit", "ok=replace") }) { result }
        } catch (e: Exception) {
            runCatching { run("abort $role") }
            throw e
        }
    }
}
