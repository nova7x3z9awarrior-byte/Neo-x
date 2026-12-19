package com.example.player

import `is`.xyz.mpv.MPVNode

internal fun parseMpvTrackList(node: MPVNode?): List<TrackItem> {
    val arr = node?.asArray() ?: return emptyList()
    return arr.mapNotNull { entry ->
        val id = entry["id"]?.asInt()?.toInt() ?: return@mapNotNull null
        val type = entry["type"]?.asString() ?: return@mapNotNull null
        val title = entry["title"]?.asString().orEmpty()
        val lang = entry["lang"]?.asString().orEmpty()
        val codec = entry["codec"]?.asString().orEmpty()
        val selected = entry["selected"]?.asBoolean() ?: false
        val external = entry["external"]?.asBoolean() ?: false
        val displayLabel = buildString {
            if (title.isNotBlank()) append(title)
            if (lang.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(lang.uppercase())
            }
            if (isEmpty()) append("Track #$id")
            if (codec.isNotBlank()) append(" ($codec)")
        }
        TrackItem(
            id = id,
            type = type,
            title = displayLabel,
            lang = lang,
            codec = codec,
            isSelected = selected,
            isExternal = external
        )
    }
}
