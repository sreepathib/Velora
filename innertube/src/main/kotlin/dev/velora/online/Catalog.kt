package dev.velora.online

import com.google.gson.JsonElement
import com.google.gson.JsonObject

internal fun JsonObject.obj(key: String) = get(key)?.takeIf { it.isJsonObject }?.asJsonObject
private fun JsonObject.array(key: String) = get(key)?.takeIf { it.isJsonArray }?.asJsonArray
private fun JsonElement.asObject() = takeIf { isJsonObject }?.asJsonObject
internal fun JsonObject.string(key: String) = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

private fun JsonObject.text(): String =
    string("simpleText") ?: array("runs")?.joinToString("") { it.asObject()?.string("text").orEmpty() }.orEmpty()

private fun entry(renderer: JsonObject): MusicEntry? {
    fun column(index: Int) = renderer.array("flexColumns")?.elementAtOrNull(index)?.asObject()
        ?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text")
    val first = column(0)
    val title = renderer.obj("title")?.text().orEmpty().ifEmpty { first?.text().orEmpty() }
    if (title.isEmpty()) return null

    val endpoint = renderer.obj("navigationEndpoint")
    val endpoints = listOfNotNull(endpoint, first?.array("runs")?.firstOrNull()?.asObject()?.obj("navigationEndpoint"))
    val track = (listOf(renderer.string("videoId"), renderer.obj("playlistItemData")?.string("videoId")) +
        endpoints.map { it.obj("watchEndpoint")?.string("videoId") })
        .filterNotNull().firstOrNull(videoIdPattern::matches)
    val playlist = endpoints.mapNotNull { it.obj("browseEndpoint")?.string("browseId") }
        .firstOrNull { it.startsWith("VL") && catalogIdPattern.matches(it) }
        ?: endpoint?.obj("watchPlaylistEndpoint")?.string("playlistId")?.let { "VL$it" }?.takeIf(catalogIdPattern::matches)
    val id = track ?: playlist ?: return null
    val subtitle = listOfNotNull(renderer.obj("shortBylineText"), renderer.obj("subtitle"), column(1))
        .map { it.text() }.firstOrNull { it.isNotEmpty() }.orEmpty()
    return MusicEntry(id, title, subtitle, track == null)
}

internal fun parseCatalog(root: JsonObject): MusicPage {
    val entries = linkedMapOf<String, MusicEntry>()
    var next = ""
    // Keep provider order without recursive calls on provider-controlled nesting.
    val pending = ArrayDeque<Pair<String, JsonElement>>()
    pending.addLast("" to root)
    while (pending.isNotEmpty()) {
        val (name, node) = pending.removeLast()
        when (name) {
            "musicResponsiveListItemRenderer", "musicTwoRowItemRenderer", "playlistPanelVideoRenderer" -> {
                if (entries.size < 100) node.asObject()?.let(::entry)?.let { entries.putIfAbsent(it.id, it) }
            }
            "nextContinuationData", "nextRadioContinuationData", "continuationCommand" -> {
                val data = node.asObject() ?: continue
                if (next.isEmpty()) next = (data.string("continuation") ?: data.string("token"))
                    ?.takeIf { it.length <= 8192 }.orEmpty()
            }
            else -> when {
                node.isJsonArray -> for (i in node.asJsonArray.size() - 1 downTo 0) pending.addLast("" to node.asJsonArray[i])
                node.isJsonObject -> node.asJsonObject.entrySet().toList().asReversed().forEach { pending.addLast(it.key to it.value) }
            }
        }
    }
    return MusicPage(entries.values.toList(), next)
}
