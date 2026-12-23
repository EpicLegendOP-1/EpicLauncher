package com.epicstudios.epicclient

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.kdt.pojavlaunch.value.MinecraftAccount
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class EpicSkin(val bitmap: Bitmap, val slim: Boolean)

/** A skin the player saved, kept like src/main/skins.js on PC. */
data class EpicSavedSkin(val id: String, val name: String, val slim: Boolean, val file: File)

object EpicSkins {
    private const val PROFILE = "https://api.minecraftservices.com/minecraft/profile"

    /** What a player without a skin of their own looks like here: a purple hoodie in Epic Client's colors. */
    val default: EpicSkin by lazy {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        fun fill(x: Int, y: Int, w: Int, h: Int, color: Long) {
            for (i in x until x + w) for (j in y until y + h) {
                val shade = if ((i * 7 + j * 13) % 5 == 0) 0.94f else 1f
                fun part(shift: Int) = ((color shr shift and 0xFF) * shade).toInt() shl shift
                bitmap.setPixel(i, j, 0xFF000000.toInt() or part(16) or part(8) or part(0))
            }
        }
        val skin = 0xD9A07AL; val hair = 0x3B2A20L; val hoodie = 0x7C4DEBL; val dark = 0x5B34B8L; val jeans = 0x2B3142L; val shoes = 0xF59E0BL
        fill(0, 0, 32, 16, skin); fill(8, 0, 8, 8, hair); fill(0, 8, 32, 2, hair); fill(24, 8, 8, 6, hair); fill(0, 10, 3, 2, hair); fill(21, 10, 3, 2, hair)
        fill(9, 12, 1, 1, 0xFFFFFF); fill(10, 12, 1, 1, dark); fill(13, 12, 1, 1, dark); fill(14, 12, 1, 1, 0xFFFFFF); fill(11, 14, 2, 1, 0xA66A4AL)
        fill(16, 16, 24, 16, hoodie); fill(22, 20, 4, 1, skin); fill(23, 21, 2, 5, dark); fill(16, 30, 24, 2, dark)
        for ((x, y) in listOf(40 to 16, 32 to 48)) { fill(x, y, 16, 16, hoodie); fill(x, y + 13, 16, 3, skin); fill(x + 8, y, 4, 4, skin) }
        for ((x, y) in listOf(0 to 16, 16 to 48)) { fill(x, y, 16, 16, jeans); fill(x, y + 13, 16, 3, shoes); fill(x + 8, y, 4, 4, shoes) }
        EpicSkin(bitmap, false)
    }

    private val current = HashMap<String, EpicSkin>()

    fun forget() = current.clear()

    /** The skin an account wears. Local accounts have none, so they get the default. */
    suspend fun of(context: Context, account: MinecraftAccount?): EpicSkin {
        if (account == null || !account.isMicrosoft) return default
        current[account.profileId]?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val profile = EpicNet.json("https://sessionserver.mojang.com/session/minecraft/profile/" + account.profileId.replace("-", ""))
                val textures = profile.getJSONArray("properties").objects().first { it.getString("name") == "textures" }.getString("value")
                val skin = JSONObject(Base64.decode(textures, Base64.DEFAULT).decodeToString()).getJSONObject("textures").getJSONObject("SKIN")
                val bytes = EpicNet.bytes(skin.getString("url").replace("http:", "https:"))
                EpicSkin(decode(bytes), skin.optJSONObject("metadata")?.optString("model") == "slim").also { current[account.profileId] = it }
            }.getOrDefault(default)
        }
    }

    fun decode(bytes: ByteArray): Bitmap {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inScaled = false })
            ?: throw IllegalArgumentException("Skins must be PNG images")
        require(bitmap.width == 64 && (bitmap.height == 64 || bitmap.height == 32)) { "A skin is 64x64 or 64x32 pixels, this picture is ${bitmap.width}x${bitmap.height}" }
        return bitmap
    }

    private fun folder(context: Context) = File(context.filesDir, "epic-skins").apply { mkdirs() }
    private fun index(context: Context) = File(folder(context), "skins.json")

    fun saved(context: Context): List<EpicSavedSkin> = runCatching {
        JSONArray(index(context).readText()).objects().map { EpicSavedSkin(it.getString("id"), it.getString("name"), it.getBoolean("slim"), File(folder(context), it.getString("id") + ".png")) }.filter { it.file.isFile }
    }.getOrDefault(emptyList())

    private fun write(context: Context, skins: List<EpicSavedSkin>) =
        index(context).writeText(JSONArray(skins.map { JSONObject().put("id", it.id).put("name", it.name).put("slim", it.slim) }).toString())

    fun add(context: Context, bytes: ByteArray, name: String) {
        val bitmap = decode(bytes)
        val id = MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }.take(16)
        // the arms of a slim skin are 3 pixels wide, so the fourth column is empty
        val slim = bitmap.height == 64 && android.graphics.Color.alpha(bitmap.getPixel(54, 24)) == 0
        val file = File(folder(context), "$id.png").apply { writeBytes(bytes) }
        write(context, listOf(EpicSavedSkin(id, name, slim, file)) + saved(context).filter { it.id != id })
    }

    fun update(context: Context, skin: EpicSavedSkin) = write(context, saved(context).map { if (it.id == skin.id) skin else it })

    fun remove(context: Context, skin: EpicSavedSkin) {
        write(context, saved(context).filter { it.id != skin.id })
        skin.file.delete()
    }

    /** Changes the skin of a Microsoft account for every server and launcher. */
    fun wear(token: String, skin: EpicSavedSkin) {
        val line = "\r\n"
        val border = "epic" + System.nanoTime()
        val connection = EpicNet.open("$PROFILE/skins")
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$border")
        connection.outputStream.use {
            it.write(("--$border${line}Content-Disposition: form-data; name=\"variant\"$line$line${if (skin.slim) "slim" else "classic"}$line" +
                    "--$border${line}Content-Disposition: form-data; name=\"file\"; filename=\"skin.png\"${line}Content-Type: image/png$line$line").toByteArray())
            it.write(skin.file.readBytes())
            it.write("$line--$border--$line".toByteArray())
        }
        val code = connection.responseCode
        connection.disconnect()
        if (code == 429) throw IllegalStateException("Too many skin changes. Wait a minute and try again.")
        if (code !in 200..299) throw IllegalStateException("Could not change the skin ($code)")
        forget()
    }
}

private class Face(val source: Rect, val points: FloatArray, val depth: Float)

/** Turns the boxes of a player model into flat pictures, seen from [yaw] and a little from above. */
private fun faces(skin: EpicSkin, yaw: Float): List<Face> {
    val old = skin.bitmap.height == 32
    val cy = cos(yaw); val sy = sin(yaw)
    val cp = cos(0.18f); val sp = sin(0.18f)
    val out = ArrayList<Face>()

    fun box(x: Float, y: Float, w: Int, h: Int, d: Int, u: Int, v: Int, grow: Float = 0f, swing: Float = 0f) {
        val x0 = x - grow; val x1 = x + w + grow; val y0 = y - grow; val y1 = y + h + grow; val z0 = -d / 2f - grow; val z1 = d / 2f + grow
        val cs = cos(swing); val ss = sin(swing)
        fun point(px: Float, py: Float, pz: Float): FloatArray {
            // arms and legs swing around their top
            val ry = y0 + (py - y0) * cs - pz * ss; val rz = (py - y0) * ss + pz * cs
            val qx = px * cy + rz * sy; val qz = -px * sy + rz * cy
            return floatArrayOf(qx, ry * cp + qz * sp, qz * cp - ry * sp)
        }
        fun face(su: Int, sv: Int, sw: Int, sh: Int, a: FloatArray, b: FloatArray, c: FloatArray) {
            // a is the top left corner, b the top right one, c the bottom left one
            if ((b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]) <= 0) return
            out += Face(Rect(su, sv, su + sw, sv + sh), floatArrayOf(a[0], a[1], b[0], b[1], c[0], c[1]), (b[2] + c[2]) / 2)
        }
        face(u + d, v + d, w, h, point(x0, y0, z1), point(x1, y0, z1), point(x0, y1, z1))
        face(u + 2 * d + w, v + d, w, h, point(x1, y0, z0), point(x0, y0, z0), point(x1, y1, z0))
        face(u, v + d, d, h, point(x0, y0, z0), point(x0, y0, z1), point(x0, y1, z0))
        face(u + d + w, v + d, d, h, point(x1, y0, z1), point(x1, y0, z0), point(x1, y1, z1))
        face(u + d, v, w, d, point(x0, y0, z0), point(x1, y0, z0), point(x0, y0, z1))
    }

    val arm = if (skin.slim) 3 else 4
    box(-4f, 0f, 8, 8, 8, 0, 0)
    box(-4f, 8f, 8, 12, 4, 16, 16)
    box(-4f - arm, 8f, arm, 12, 4, 40, 16, swing = 0.22f)
    if (old) box(4f, 8f, arm, 12, 4, 40, 16, swing = -0.22f) else box(4f, 8f, arm, 12, 4, 32, 48, swing = -0.22f)
    box(-4f, 20f, 4, 12, 4, 0, 16, swing = -0.2f)
    if (old) box(0f, 20f, 4, 12, 4, 0, 16, swing = 0.2f) else box(0f, 20f, 4, 12, 4, 16, 48, swing = 0.2f)
    out.sortBy { it.depth }
    val inner = ArrayList(out)
    out.clear()
    box(-4f, 0f, 8, 8, 8, 32, 0, 0.5f)
    if (!old) {
        box(-4f, 8f, 8, 12, 4, 16, 32, 0.3f)
        box(-4f - arm, 8f, arm, 12, 4, 40, 32, 0.3f, 0.22f)
        box(4f, 8f, arm, 12, 4, 48, 48, 0.3f, -0.22f)
        box(-4f, 20f, 4, 12, 4, 0, 32, 0.3f, -0.2f)
        box(0f, 20f, 4, 12, 4, 0, 48, 0.3f, 0.2f)
    }
    out.sortBy { it.depth }
    return (inner + out).sortedBy { it.depth }
}

/** The player in 3D. Drag to turn. It's only drawn again when it turns, so it costs nothing while it stands still. */
@Composable
internal fun EpicPlayerModel(skin: EpicSkin, modifier: Modifier = Modifier) {
    var yaw by remember { mutableFloatStateOf(-0.5f) }
    val turning = remember(skin) { androidx.compose.animation.core.Animatable(if (EpicPrefs.animations.value) -2.6f else 0f) }
    LaunchedEffect(skin) { turning.animateTo(0f, androidx.compose.animation.core.tween(900)) }
    val paint = remember { Paint().apply { isFilterBitmap = false; isAntiAlias = false } }
    Canvas(modifier.pointerInput(Unit) { detectHorizontalDragGestures { _, amount -> yaw += amount / 160f } }) {
        val scale = min(size.height / 37f, size.width / 20f)
        val base = Matrix().apply {
            setScale(scale, scale)
            postTranslate(size.width / 2, (size.height - 33 * scale) / 2)
        }
        drawIntoCanvas { canvas ->
            val matrix = Matrix()
            for (face in faces(skin, yaw + turning.value)) {
                val s = RectF(face.source)
                matrix.setPolyToPoly(floatArrayOf(s.left, s.top, s.right, s.top, s.left, s.bottom), 0, face.points, 0, 3)
                matrix.postConcat(base)
                canvas.nativeCanvas.save()
                canvas.nativeCanvas.concat(matrix)
                canvas.nativeCanvas.drawBitmap(skin.bitmap, face.source, s, paint)
                canvas.nativeCanvas.restore()
            }
        }
    }
}

@Composable
internal fun rememberSkin(account: MinecraftAccount?, refresh: Any? = null): EpicSkin {
    val context = LocalContext.current
    val skin by produceState(EpicSkins.default, account?.username, refresh) { value = EpicSkins.of(context, account) }
    return skin
}

/** The head from the front, with the hat on. */
@Composable
internal fun EpicFace(account: MinecraftAccount, modifier: Modifier = Modifier) {
    val skin = rememberSkin(account)
    val paint = remember { Paint().apply { isFilterBitmap = false } }
    Canvas(modifier) {
        val target = RectF(0f, 0f, size.width, size.height)
        drawIntoCanvas {
            it.nativeCanvas.drawBitmap(skin.bitmap, Rect(8, 8, 16, 16), target, paint)
            it.nativeCanvas.drawBitmap(skin.bitmap, Rect(40, 8, 48, 16), target, paint)
        }
    }
}
