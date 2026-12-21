package com.example.player

import org.json.JSONObject

data class HudControlTransform(
    val scale: Float = 1.0f,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val widthFactor: Float = 1.0f
) {
    fun normalized(): HudControlTransform = copy(
        scale = scale.coerceIn(0.65f, 1.50f),
        offsetXDp = offsetXDp.coerceIn(-120f, 120f),
        offsetYDp = offsetYDp.coerceIn(-120f, 120f),
        widthFactor = widthFactor.coerceIn(0.50f, 1.00f)
    )

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("s", scale.toDouble())
        put("x", offsetXDp.toDouble())
        put("y", offsetYDp.toDouble())
        put("w", widthFactor.toDouble())
    }

    companion object {
        val DEFAULT = HudControlTransform()

        fun fromJsonObject(obj: JSONObject?): HudControlTransform {
            if (obj == null) return DEFAULT
            return HudControlTransform(
                scale = obj.optDouble("s", 1.0).toFloat(),
                offsetXDp = obj.optDouble("x", 0.0).toFloat(),
                offsetYDp = obj.optDouble("y", 0.0).toFloat(),
                widthFactor = obj.optDouble("w", 1.0).toFloat()
            ).normalized()
        }
    }
}

enum class HudControlGroup(
    val label: String,
    val supportsWidth: Boolean = false
) {
    TOP_TITLE("Title & Back"),
    TOP_ACTIONS("Top Icons"),
    TOOL_ROW("Above-Bar Icons"),
    PROGRESS_BAR("Progress Bar", supportsWidth = true),
    TRANSPORT("Play / Prev / Next"),
    LOCK("Lock Button"),
    ASPECT("Aspect Ratio")
}

data class PlayerHudLayout(
    val topTitle: HudControlTransform = HudControlTransform.DEFAULT,
    val topActions: HudControlTransform = HudControlTransform.DEFAULT,
    val toolRow: HudControlTransform = HudControlTransform.DEFAULT,
    val progressBar: HudControlTransform = HudControlTransform.DEFAULT,
    val transport: HudControlTransform = HudControlTransform.DEFAULT,
    val lock: HudControlTransform = HudControlTransform.DEFAULT,
    val aspect: HudControlTransform = HudControlTransform.DEFAULT
) {
    fun get(group: HudControlGroup): HudControlTransform = when (group) {
        HudControlGroup.TOP_TITLE -> topTitle
        HudControlGroup.TOP_ACTIONS -> topActions
        HudControlGroup.TOOL_ROW -> toolRow
        HudControlGroup.PROGRESS_BAR -> progressBar
        HudControlGroup.TRANSPORT -> transport
        HudControlGroup.LOCK -> lock
        HudControlGroup.ASPECT -> aspect
    }

    fun update(group: HudControlGroup, transform: HudControlTransform): PlayerHudLayout {
        val safe = transform.normalized()
        return when (group) {
            HudControlGroup.TOP_TITLE -> copy(topTitle = safe)
            HudControlGroup.TOP_ACTIONS -> copy(topActions = safe)
            HudControlGroup.TOOL_ROW -> copy(toolRow = safe)
            HudControlGroup.PROGRESS_BAR -> copy(progressBar = safe)
            HudControlGroup.TRANSPORT -> copy(transport = safe)
            HudControlGroup.LOCK -> copy(lock = safe)
            HudControlGroup.ASPECT -> copy(aspect = safe)
        }
    }

    fun toJson(): String = JSONObject().apply {
        put("topTitle", topTitle.toJsonObject())
        put("topActions", topActions.toJsonObject())
        put("toolRow", toolRow.toJsonObject())
        put("progressBar", progressBar.toJsonObject())
        put("transport", transport.toJsonObject())
        put("lock", lock.toJsonObject())
        put("aspect", aspect.toJsonObject())
    }.toString()

    companion object {
        val DEFAULT = PlayerHudLayout()

        fun fromJson(json: String?): PlayerHudLayout {
            if (json.isNullOrBlank()) return DEFAULT
            return runCatching {
                val obj = JSONObject(json)
                PlayerHudLayout(
                    topTitle = HudControlTransform.fromJsonObject(obj.optJSONObject("topTitle")),
                    topActions = HudControlTransform.fromJsonObject(obj.optJSONObject("topActions")),
                    toolRow = HudControlTransform.fromJsonObject(obj.optJSONObject("toolRow")),
                    progressBar = HudControlTransform.fromJsonObject(obj.optJSONObject("progressBar")),
                    transport = HudControlTransform.fromJsonObject(obj.optJSONObject("transport")),
                    lock = HudControlTransform.fromJsonObject(obj.optJSONObject("lock")),
                    aspect = HudControlTransform.fromJsonObject(obj.optJSONObject("aspect"))
                )
            }.getOrDefault(DEFAULT)
        }
    }
}
