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
        widthFactor = widthFactor.coerceIn(0.40f, 1.08f)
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
    ASPECT("Aspect Ratio"),
    START_OVER("Start Over Pill")
}

data class PlayerHudLayout(
    val topTitle: HudControlTransform = DEFAULT_TOP_TITLE,
    val topActions: HudControlTransform = DEFAULT_TOP_ACTIONS,
    val toolRow: HudControlTransform = DEFAULT_TOOL_ROW,
    val progressBar: HudControlTransform = DEFAULT_PROGRESS_BAR,
    val transport: HudControlTransform = HudControlTransform.DEFAULT,
    val lock: HudControlTransform = DEFAULT_LOCK,
    val aspect: HudControlTransform = DEFAULT_ASPECT,
    val startOver: HudControlTransform = DEFAULT_START_OVER
) {
    fun get(group: HudControlGroup): HudControlTransform = when (group) {
        HudControlGroup.TOP_TITLE -> topTitle
        HudControlGroup.TOP_ACTIONS -> topActions
        HudControlGroup.TOOL_ROW -> toolRow
        HudControlGroup.PROGRESS_BAR -> progressBar
        HudControlGroup.TRANSPORT -> transport
        HudControlGroup.LOCK -> lock
        HudControlGroup.ASPECT -> aspect
        HudControlGroup.START_OVER -> startOver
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
            HudControlGroup.START_OVER -> copy(startOver = safe)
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
        put("startOver", startOver.toJsonObject())
    }.toString()

    companion object {
        val DEFAULT_TOP_TITLE = HudControlTransform(offsetYDp = -15f)
        val DEFAULT_TOP_ACTIONS = HudControlTransform(scale = 1.0f, offsetYDp = -15f)
        val DEFAULT_TOOL_ROW = HudControlTransform(scale = 1.0f, offsetXDp = 35f, offsetYDp = 30f)
        val DEFAULT_PROGRESS_BAR = HudControlTransform(scale = 1.14f, offsetYDp = 20f, widthFactor = 1.08f)
        val DEFAULT_LOCK = HudControlTransform(offsetXDp = 23f)
        val DEFAULT_ASPECT = HudControlTransform(offsetXDp = -23f)
        val DEFAULT_START_OVER = HudControlTransform(scale = 0.87f, offsetXDp = -5f, offsetYDp = 77f)

        val DEFAULT = PlayerHudLayout(
            topTitle = DEFAULT_TOP_TITLE,
            topActions = DEFAULT_TOP_ACTIONS,
            toolRow = DEFAULT_TOOL_ROW,
            progressBar = DEFAULT_PROGRESS_BAR,
            lock = DEFAULT_LOCK,
            aspect = DEFAULT_ASPECT,
            startOver = DEFAULT_START_OVER
        )

        fun fromJson(json: String?): PlayerHudLayout {
            if (json.isNullOrBlank()) return DEFAULT
            return runCatching {
                val obj = JSONObject(json)
                PlayerHudLayout(
                    topTitle = obj.optJSONObject("topTitle")?.let { HudControlTransform.fromJsonObject(it) } ?: DEFAULT_TOP_TITLE,
                    topActions = obj.optJSONObject("topActions")?.let { HudControlTransform.fromJsonObject(it) } ?: DEFAULT_TOP_ACTIONS,
                    toolRow = obj.optJSONObject("toolRow")?.let { HudControlTransform.fromJsonObject(it) } ?: DEFAULT_TOOL_ROW,
                    progressBar = obj.optJSONObject("progressBar")?.let { HudControlTransform.fromJsonObject(it) } ?: DEFAULT_PROGRESS_BAR,
                    transport = HudControlTransform.fromJsonObject(obj.optJSONObject("transport")),
                    lock = obj.optJSONObject("lock")?.let { HudControlTransform.fromJsonObject(it) } ?: DEFAULT_LOCK,
                    aspect = obj.optJSONObject("aspect")?.let { HudControlTransform.fromJsonObject(it) } ?: DEFAULT_ASPECT,
                    startOver = obj.optJSONObject("startOver")?.let { HudControlTransform.fromJsonObject(it) } ?: DEFAULT_START_OVER
                )
            }.getOrDefault(DEFAULT)
        }
    }
}
