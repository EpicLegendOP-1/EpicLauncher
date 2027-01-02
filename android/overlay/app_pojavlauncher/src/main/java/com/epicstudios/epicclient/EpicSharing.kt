package com.epicstudios.epicclient

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import net.kdt.pojavlaunch.BuildConfig
import net.kdt.pojavlaunch.Tools
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.SecureRandom

private const val TAG = "EpicSharing"

/**
 * The anti-cheat activity sharing, the same as src/main/activity.js on PC. Nothing is sent before the player has
 * accepted the notice. The launcher and the game are two processes and only one of them runs at a time, so both
 * report while they are on the screen. No tokens, files, worlds, chat or anything that identifies the phone.
 */
object EpicSharing {
    /** Goes up when Epic Client sends something new, so players see the notice again first. */
    private const val NOTICE = 7
    private const val API = "https://epicstudios.vercel.app/api/launcher/report"
    private const val REPORT_EVERY = 60_000L
    private const val CHECK_SERVER_EVERY = 5_000L
    private const val SEND_INSTANCES_EVERY = 30 * 60_000L

    private val notice = EpicPref("epic_notice", 0)
    @JvmStatic
    val accepted: Boolean get() = notice.value >= NOTICE
    fun accept() { notice.value = NOTICE }

    // ---- who this install is, and its ban ----

    private lateinit var folder: File
    private val identityFile get() = File(folder, "sharing.json")

    private fun random(bytes: Int) = ByteArray(bytes).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    @Synchronized
    private fun identity(): JSONObject = runCatching { JSONObject(identityFile.readText()) }.getOrNull()?.takeIf { it.has("secret") }
        ?: JSONObject().put("installId", random(16)).put("secret", random(32)).also(::save)

    private fun save(identity: JSONObject) {
        val temp = File(identityFile.path + ".tmp")
        temp.writeText(identity.toString())
        temp.renameTo(identityFile)
    }

    /** Kept on the phone, so a ban also holds without internet. */
    @Synchronized
    private fun setBan(ban: JSONObject?) {
        val identity = identity()
        if (identity.optJSONObject("ban")?.toString() == ban?.toString()) return
        save(identity.put("ban", ban)) // null removes it
    }

    class Banned(reason: String) : IOException(
        "You are banned from Epic Client, so you can't start Minecraft from it." +
            (if (reason.isEmpty()) "" else "\n\nReason: $reason") + "\n\nIf you think this is a mistake, contact Epic Studios."
    )

    /** Before a game starts: asks the server once more (waits at most 4 seconds), then stops a banned player. */
    suspend fun checkBan(context: Context) {
        if (accepted) withTimeoutOrNull(4000) { withContext(Dispatchers.IO) { runCatchingIO { report(context, null) } } }
        identity().optJSONObject("ban")?.let { throw Banned(it.optString("reason")) }
    }

    // ---- the current server ----

    private var serverFile: File? = null

    /** For the game's EPIC_INSTALL_FILE: the in-game mod asks for messages from Epic Studios as this install. */
    @JvmStatic
    fun installFile(context: Context): String {
        folder = context.filesDir
        identity() // makes the file if this is the first start
        return identityFile.absolutePath
    }

    /** For the game's EPIC_SERVER_FILE: the in-game mod writes the current server there. */
    @JvmStatic
    fun newServerFile(context: Context): String {
        val file = File(context.filesDir, "server.json")
        file.delete()
        serverFile = file
        return file.absolutePath
    }

    /** Without the in-game mod (vanilla, Forge) the game's log says when the player joins a server, but not when they leave. */
    private object GameLog {
        private val opened = System.currentTimeMillis()
        private var position = 0L
        private var last: JSONObject? = null
        private val connecting = Regex("""(?:^|[\]:] |<!\[CDATA\[)Connecting to ([^\s,]+), (\d{1,5})(?:\]\]>.*)?\s*$""")

        fun read(): JSONObject? {
            val file = File(Tools.DIR_GAME_HOME, "latestlog.txt")
            if (file.lastModified() < opened) return null // still the log of the last game
            if (file.length() < position) {
                position = 0
                last = null
            }
            RandomAccessFile(file, "r").use { log ->
                // after a break only the end matters
                log.seek(maxOf(position, file.length() - 512 * 1024))
                val bytes = ByteArray((file.length() - log.filePointer).toInt())
                log.readFully(bytes)
                val end = bytes.lastIndexOf('\n'.code.toByte()) + 1
                position = log.filePointer - (bytes.size - end)
                bytes.decodeToString(0, end).lineSequence().forEach(::line)
            }
            return last
        }

        private fun line(line: String) {
            if (line.length > 400 || "[CHAT]" in line) return // players can write anything in chat
            val match = connecting.find(line)
            if (match != null) {
                val (host, port) = match.destructured
                last = JSONObject().put("kind", "server").put("address", if (':' in host) "[$host]:$port" else "$host:$port").put("sure", false)
            } else if (line.contains("Starting integrated minecraft server version", ignoreCase = true)) last = JSONObject().put("kind", "single")
        }
    }

    // Addresses inside a home network stay on this phone
    private val homeNetwork = Regex("""^(localhost|.*\.local|127\..*|10\..*|192\.168\..*|169\.254\..*|172\.(1[6-9]|2\d|3[01])\..*|::1|f[cd][0-9a-f]{2}:.*|fe80:.*)$""", RegexOption.IGNORE_CASE)

    internal fun clean(server: JSONObject?): JSONObject? {
        val kind = server?.optString("kind")
        if (kind == "single" || kind == "other") return JSONObject().put("kind", kind)
        if (kind != "server") return null
        val address = server.optString("address").trim()
        val host = when {
            address.startsWith("[") -> address.drop(1).substringBefore(']')
            address.count { it == ':' } == 1 -> address.substringBefore(':')
            else -> address
        }
        return if (homeNetwork.matches(host)) JSONObject().put("kind", "lan")
        else JSONObject().put("kind", kind).put("address", address.take(120)).put("sure", server.optBoolean("sure", true))
    }

    private fun currentServer(): JSONObject? {
        val fromMod = serverFile?.takeIf { it.isFile }?.let { runCatching { JSONObject(it.readText()) }.getOrNull() }
        // the mod can miss the address in the oldest versions, when the game was started straight into a server
        if (fromMod != null && fromMod.optString("kind") != "other") return clean(fromMod)
        val fromLog = runCatching { GameLog.read() }.getOrNull()
        if (fromMod == null) return clean(fromLog)
        return clean(if (fromLog?.optString("kind") == "server") JSONObject(fromLog.toString()).put("sure", true) else fromMod)
    }

    // ---- reports ----

    private var instancesSent = 0L

    /** Reports as long as [activity] is on the screen. [since] is when the game started, or null in the launcher. */
    @JvmStatic
    fun start(activity: ComponentActivity, since: Long?) {
        folder = activity.filesDir
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                withContext(Dispatchers.IO) {
                    var next = 0L
                    var server: String? = null
                    while (true) {
                        if (accepted) {
                            val now = if (since == null) null else currentServer()?.toString()
                            if (now != server || System.currentTimeMillis() >= next) {
                                server = now
                                next = System.currentTimeMillis() + REPORT_EVERY
                                runCatchingIO { report(activity, since) }
                            }
                        }
                        delay(CHECK_SERVER_EVERY)
                    }
                }
            }
        }
    }

    private inline fun runCatchingIO(block: () -> Unit) = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "No report this time: ${e.message}")
    }

    private fun report(context: Context, since: Long?) {
        EpicGame.refreshAccounts(context)
        val identity = identity()
        val body = JSONObject()
            .put("installId", identity.getString("installId")).put("secret", identity.getString("secret"))
            .put("launcherVersion", BuildConfig.VERSION_NAME).put("os", "Android ${Build.VERSION.RELEASE}").put("device", "phone")
        EpicGame.account.value?.let {
            body.put("account", JSONObject().put("name", it.username).put("uuid", it.profileId).put("type", if (it.isMicrosoft) "msa" else "offline"))
        }
        val playing = JSONArray()
        if (since != null) {
            if (EpicGame.current.value == null) EpicGame.refresh()
            EpicGame.current.value?.let {
                playing.put(JSONObject().put("instance", it.name).put("gameVersion", it.minecraft).put("loader", it.loader.name.lowercase())
                    .put("since", since).put("server", currentServer())
                    .put("logo", wantsLogo(it, context)))
            }
        }
        body.put("playing", playing)
        // Reading all mods takes a while, so that is left to the launcher
        val withInstances = since == null && System.currentTimeMillis() - instancesSent > SEND_INSTANCES_EVERY
        if (withInstances) body.put("instances", instances())
        val answer = EpicNet.post(API, body)
        if (!answer.optBoolean("ok")) return
        if (withInstances) instancesSent = System.currentTimeMillis()
        setBan(answer.optJSONObject("banned"))
    }

    /**
     * Should the report ask for the Epic Client logo next to the player's name, because this game can't? Only versions
     * with the full Epic Client have the Epic Logo mod. Turned off there, it is off everywhere: they share its file.
     */
    private fun wantsLogo(instance: EpicInstance, context: Context): Boolean {
        val server = currentServer()?.optString("kind")
        if (server == null || server == "single" || EpicMods.hasModsMenu(instance, context)) return false
        val settings = File(EpicMods.bridgeFile.parentFile, "epic-client.json")
        val logo = runCatching { JSONObject(settings.readText()).getJSONObject("mods").getJSONObject("logo") }.getOrNull()
        return logo?.optBoolean("on", true) != false
    }

    private fun instances() = JSONArray(EpicGame.instances.value.map { instance ->
        val mods = EpicMods.list(instance).map { JSONObject().put("title", it.name).put("version", it.version).put("enabled", it.enabled) }
        JSONObject().put("name", instance.name).put("gameVersion", instance.minecraft).put("loader", instance.loader.name.lowercase())
            .put("lastPlayed", EpicGame.profile(instance)?.lastUsed?.toLongOrNull()).put("mods", JSONArray(mods))
    })

    // ---- the notice ----

    /** On top of the launcher until the player accepts it. The button says OK only at the end of the text. */
    @Composable
    fun Notice() {
        if (accepted) return
        val scroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        var stuck by remember { mutableStateOf(false) } // never keep a player here if scrolling doesn't work
        val more = scroll.canScrollForward && !stuck
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.9f))
                .clickable(remember { MutableInteractionSource() }, null) {},
            Alignment.Center
        ) {
            Surface(Modifier.padding(12.dp).widthIn(max = 760.dp).fillMaxWidth(0.9f), shape = RoundedCornerShape(20.dp), color = epicPanel()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Epic Client anti-cheat", style = MaterialTheme.typography.headlineSmall)
                    Column(Modifier.weight(1f, fill = false).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("To help catch players who use hacked clients, Epic Client shares your activity with the Epic Studios developer.")
                        NoticeList()
                    }
                    EpicButton(if (more) "Read more" else "OK", Modifier.align(Alignment.End), large = true) {
                        if (more) scope.launch {
                            val before = scroll.value
                            scroll.animateScrollTo(before + scroll.viewportSize * 4 / 5)
                            stuck = scroll.value == before
                        } else accept()
                    }
                }
            }
        }
        BackHandler {}
    }

    /** The same list as SHARE_LIST on PC (src/renderer/app.js). Change both together, and NOTICE when something is added. */
    @Composable
    fun NoticeList() = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("What Epic Client sends", style = MaterialTheme.typography.titleSmall)
        listOf(
            "The Minecraft name and UUID of the account you have selected, and whether it is a Microsoft or local account. Accounts you used before stay on the list",
            "Whether Epic Client is open, and which instance you are playing right now",
            "The address of the server you are on right now. It is deleted a few minutes after you stop playing, and no list of your servers is kept. Singleplayer and LAN worlds are shared only as \"singleplayer\" or \"LAN\"",
            "Your instances: name, Minecraft version, mod loader and when you last played",
            "The mods in each instance (name and version)",
            "Your Epic Client version, your Android version, and that you play on a phone",
        ).forEach { Text("•  $it", style = MaterialTheme.typography.bodySmall) }
        Text("Epic Studios can ban players who break the rules. A banned player can't start Minecraft from Epic Client. " +
            "Epic Studios can also give players a rank, such as Media or Mod. Other Epic Client players see it next to your name.", style = MaterialTheme.typography.bodySmall)
        Text("Epic Client logo", style = MaterialTheme.typography.titleSmall)
        Text(
            "While you play on a server, your player ID is shared so other Epic Client players see the logo next to your name and see you first in the player list. " +
                "This also works in versions without the Epic Client menu and with Forge. The IDs of the players on your server are checked for the same reason and are not kept. You can turn this off with the Epic Logo mod, on the Mods page.",
            style = MaterialTheme.typography.bodySmall
        )
        Text("Epyc", style = MaterialTheme.typography.titleSmall)
        Text(
            "Your Epyc balance, finished tasks, purchases and crate prizes are kept on our server. When you open a crate, a scrambled form of your internet address is kept for one day, so that nobody opens crates without end. If you do the Discord task, your Discord account's ID is kept too, so that it counts only once.",
            style = MaterialTheme.typography.bodySmall
        )
        Text("Epic Capes and pets", style = MaterialTheme.typography.titleSmall)
        Text(
            "When you wear a cape or a pet follows you, its name is shared together with your player ID so other Epic Client players see it. It is deleted a few minutes after you stop playing. Wear no cape and turn your pet off to share nothing.",
            style = MaterialTheme.typography.bodySmall
        )
        Text("Messages from Epic Studios", style = MaterialTheme.typography.titleSmall)
        Text(
            "While you are on a server, Epic Client asks whether there is an announcement or a message for you, and tells us when you have seen it. What you write after " +
                "/admin goes to the Epic Studios developer with your Minecraft name, not to the server you play on. These messages are deleted after 30 days. " +
                "Epic Studios can also disconnect you from the server you are on. Your game then tells you so, and you can join again.",
            style = MaterialTheme.typography.bodySmall
        )
        Text("Never sent", style = MaterialTheme.typography.titleSmall)
        Text("Passwords or sign-in tokens, your files, worlds, screenshots, Minecraft's chat (only what you write after /admin) or anything else on your phone.", style = MaterialTheme.typography.bodySmall)
        Text(
            "Only the Epic Studios developer can see this list. Other Epic Client players can only see that you use Epic Client, and your rank. " +
                "Sharing is required to use Epic Client. If you don't agree, please uninstall Epic Client.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
