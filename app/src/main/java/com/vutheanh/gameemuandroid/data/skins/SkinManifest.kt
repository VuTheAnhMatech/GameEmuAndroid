package com.vutheanh.gameemuandroid.data.skins

import com.squareup.moshi.JsonReader
import com.vutheanh.gameemuandroid.domain.model.*
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.core.model.Key
import okio.Buffer
import java.io.IOException

private typealias Node = Map<*, *>
private fun Any?.node(): Node = this as? Node ?: throw IOException("Invalid skin object")
private fun Node.number(field: String, default: Float? = null): Float =
    (get(field) as? Number)?.toFloat()?.takeIf { it.isFinite() && it in -65536f..65536f }
        ?: default ?: throw IOException("Invalid skin coordinates")
private fun Node.text(field: String) = (get(field) as? String)?.trim()?.takeIf {
    it.length in 1..240 && it.none { c -> c.isISOControl() || c in '\u202a'..'\u202e' }
} ?: throw IOException("Invalid skin field")
private fun Node.list(field: String) = (get(field) as? List<*>).orEmpty().also { require(it.size <= 128) }
private fun parse(bytes: ByteArray): Node {
    require(bytes.size in 1..2_000_000)
    return JsonReader.of(Buffer().write(bytes)).use {
        val result = it.readJsonValue().node()
        require(it.peek() == JsonReader.Token.END_DOCUMENT)
        result
    }
}

internal fun skinKey(console: Console, name: String): Key? = when (name.lowercase()) {
    "a" -> if (console == Console.GENESIS) Key.Y else Key.A
    "b" -> Key.B
    "c" -> Key.A.takeIf { console == Console.GENESIS }
    "x" -> if (console == Console.GENESIS) Key.L else Key.X
    "y" -> if (console == Console.GENESIS) Key.X else Key.Y
    "z" -> if (console == Console.GENESIS) Key.R else Key.SELECT
    "l", "l1" -> Key.L
    "r", "r1" -> Key.R
    "cup" -> Key.X
    "cdown" -> Key.Y
    "cleft" -> Key.C_LEFT
    "cright" -> Key.C_RIGHT
    "select", "mode" -> Key.SELECT
    "start" -> Key.START
    "up" -> Key.UP
    "down" -> Key.DOWN
    "left" -> Key.LEFT
    "right" -> Key.RIGHT
    else -> null
}

internal fun parseSkin(info: ByteArray, folder: String, builtIn: Boolean, shared: ByteArray? = null,
                       expected: com.vutheanh.gameemuandroid.data.remote.CatalogSkin? = null): ControllerSkin {
    val root = parse(info)
    if (expected != null) {
        require(root["identifier"] == expected.id && root["name"] == expected.name &&
            root["gameTypeIdentifier"] == expected.gameTypeIdentifier)
    }
    val console = when (root.text("gameTypeIdentifier").substringAfterLast('.').lowercase()) {
        "gb", "gbc" -> Console.GB
        "ds", "nds" -> Console.DS
        "genesis", "gen", "md" -> Console.GENESIS
        "gba" -> Console.GBA
        "nes" -> Console.NES
        "snes" -> Console.SNES
        "n64" -> Console.N64
        else -> throw IOException("Unsupported system")
    }
    val reps = root["representations"].node()
    val sharedLayouts = if (root["sharedButtons"] != null) {
        val layers = parse(shared ?: throw IOException("Missing buttons"))
        require(layers["schema"] == "mt-shared-buttons-v1")
        layers["layouts"].node()
    } else null
    fun layout(wide: Boolean): SkinLayout? {
        val key = if (wide) "landscape" else "portrait"
        val view = sequenceOf("iphone", "ipad").mapNotNull { reps[it] as? Node }.firstNotNullOfOrNull { device ->
            sequenceOf("edgeToEdge", "standard").mapNotNull { device[it] as? Node }
                .mapNotNull { it[key] as? Node }.firstOrNull() ?: device[key] as? Node
        } ?: return null
        val layers = sharedLayouts?.get(view["sharedButtonLayout"])?.node() ?: view
        if (sharedLayouts != null) require(layers !== view && layers["mappingSize"] == view["mappingSize"])
        return parseLayout(view, layers.list("buttons"), console, wide)
    }
    val portrait = layout(false)
    val landscape = layout(true)
    require(portrait != null || landscape != null)
    return ControllerSkin(root.text("identifier"), root.text("name").take(80), console, folder, builtIn, portrait, landscape,
        version = if (builtIn) (root["sourceVersion"] as? Number)?.toInt() ?: 0 else 0,
        sourceHash = if (builtIn) root["sourceSHA256"] as? String ?: "" else "")
}

private fun parseLayout(view: Node, layers: List<*>, console: Console, wide: Boolean): SkinLayout {
    val assets = view["assets"].node()
    val background = listOf("resizable", "large", "medium", "small").firstNotNullOfOrNull { assets[it] as? String }
        ?: throw IOException("Missing artwork")
    val size = view["mappingSize"].node()
    val width = size.number("width")
    val height = size.number("height")
    require(width >= 1 && height >= 1 && width / height in .15f..6f)
    val outputs = view.list("screens").mapNotNull { it.node()["outputFrame"] as? Node }
        .ifEmpty { listOfNotNull(view["gameScreenFrame"] as? Node) }
    val overlay = outputs.isEmpty() && wide
    val top = if (outputs.isEmpty() && !wide) width / console.aspect else 0f
    val full = height + top
    val art = SkinFrame(0f, top / full, 1f, height / full)
    fun rect(raw: Any?): SkinFrame {
        val n = raw.node()
        val frame = SkinFrame(n.number("x") / width, (n.number("y") + top) / full,
            n.number("width") / width, n.number("height") / full)
        require(frame.x in -1f..2f && frame.y in -1f..2f && frame.width in .0001f..2f && frame.height in .0001f..2f)
        return frame
    }
    fun visible(frame: SkinFrame): SkinFrame {
        val x = frame.x.coerceAtLeast(0f)
        val y = frame.y.coerceAtLeast(0f)
        return SkinFrame(x, y, minOf(frame.x + frame.width, 1f) - x, minOf(frame.y + frame.height, 1f) - y)
            .also { require(it.width > .01f && it.height > .01f) }
    }
    val screens = when {
        overlay -> {
            val w = minOf(1f, height * console.aspect / width)
            val h = minOf(1f, width / console.aspect / height)
            listOf(SkinFrame((1 - w) / 2, (1 - h) / 2, w, h))
        }
        outputs.isEmpty() -> listOf(SkinFrame(0f, 0f, 1f, top / full))
        console == Console.DS -> outputs.take(2).map { visible(rect(it)) }
        // Some legacy CRT designs also describe a blurred background or bezel reflections.
        else -> listOf(visible(outputs.map(::rect).filter { it.width <= 1.02f && it.height <= 1.02f }
            .maxByOrNull { it.width * it.height } ?: rect(outputs.first())))
    }
    fun key(input: Any?) = (input as? String)?.let { skinKey(console, it) }
    val buttons = view.list("items").mapNotNull { raw ->
        val item = raw.node()
        val inputs = item["inputs"]
        val names = (inputs as? List<*>).orEmpty()
        val directional = inputs as? Node
        if (directional?.get("x") == "touchScreenX") return@mapNotNull null
        val analog = directional?.get("up") == "analogStickUp"
        val directions = listOf("up", "down", "left", "right").mapNotNull { dir ->
            key(directional?.get(dir))?.let { dir to it }
        }.toMap()
        val keys = names.mapNotNull(::key).toSet()
        val action = when (names.firstOrNull()) {
            "menu" -> SkinAction.Menu
            "toggleFastForward" -> SkinAction.Speed
            "fastForward" -> SkinAction.HoldSpeed
            "quickSave" -> SkinAction.QuickSave
            "quickLoad" -> SkinAction.QuickLoad
            else -> null
        }
        if (!analog && directions.isEmpty() && keys.isEmpty() && action == null) return@mapNotNull null
        val f = rect(item["frame"])
        val edges = item["extendedEdges"] as? Node ?: view["extendedEdges"] as? Node
        fun edge(name: String, scale: Float) = ((edges?.number(name, 0f) ?: 0f) / scale).coerceIn(0f, .08f)
        val l = edge("left", width)
        val t = edge("top", full)
        val hit = SkinFrame(f.x - l, f.y - t, f.width + l + edge("right", width), f.height + t + edge("bottom", full))
        val thumb = (item["thumbstick"] as? Node)?.let {
            val w = it.number("width") / width
            val h = it.number("height") / full
            require(w in .001f..1f && h in .001f..1f)
            SkinSprite(it.text("name"), SkinFrame(f.x + (f.width - w) / 2, f.y + (f.height - h) / 2, w, h))
        }
        SkinButton(f, hit, keys, directions, analog, action, thumb)
    }
    require(buttons.any { it.keys.isNotEmpty() || it.directions.isNotEmpty() || it.analog })
    fun sprite(raw: Any?) = SkinSprite(raw.node().text("image"), rect(raw.node()["frame"]))
    val sprites = layers.mapNotNull { raw ->
        val layer = raw.node()
        if (layer["renderer"] == "coreThumbstick" && buttons.any { it.thumb != null }) return@mapNotNull null
        val states = layer["pressedStates"] as? Node
        val pressed = layer.list("inputs").mapNotNull pressed@{ input ->
            val mapped = key(input) ?: return@pressed null
            (states?.get(input) ?: layer["pressed"])?.let { mapped to sprite(it) }
        }.toMap()
        SkinLayer(sprite(layer["normal"]), pressed)
    }
    return SkinLayout(wide, width / full, art, screens, buttons, overlay, background, sprites)
}
