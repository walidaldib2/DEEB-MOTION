package com.deeb.motion

import org.json.JSONArray
import org.json.JSONObject

/** Versioned, portable JSON representation of an editable DEEB MOTION project. */
object ProjectCodec {
    private const val VERSION = 1

    fun encode(
        sourceUri: String,
        aspect: String,
        customWidth: String,
        customHeight: String,
        durationSeconds: Float,
        typing: Boolean,
        cinematic: Boolean,
        goldShine: Boolean,
        layers: List<TimelineLayer>
    ): String {
        val root = JSONObject()
            .put("format", "DEEB_MOTION_PROJECT")
            .put("version", VERSION)
            .put("sourceUri", sourceUri)
            .put("aspect", aspect)
            .put("customWidth", customWidth)
            .put("customHeight", customHeight)
            .put("durationSeconds", durationSeconds.toDouble())
            .put("typing", typing)
            .put("cinematic", cinematic)
            .put("goldShine", goldShine)
        val layerArray = JSONArray()
        layers.forEach { layer ->
            val item = JSONObject()
                .put("id", layer.id)
                .put("name", layer.name)
                .put("kind", layer.kind.name)
                .put("startMs", layer.startMs)
                .put("durationMs", layer.durationMs)
                .put("text", layer.text)
                .put("assetUri", layer.assetUri)
                .put("easing", layer.easing.name)
                .put("typewriter", layer.typewriter)
                .put("rtl", layer.rtl)
                .put("textColor", layer.textColor)
                .put("textSizeSp", layer.textSizeSp.toDouble())
                .put("textBold", layer.textBold)
                .put("textAlignment", layer.textAlignment.name)
                .put("fontFamily", layer.fontFamily.name)
            val frames = JSONArray()
            layer.keyframes.forEach { frame ->
                frames.put(JSONObject()
                    .put("timeMs", frame.timeMs)
                    .put("x", frame.x.toDouble())
                    .put("y", frame.y.toDouble())
                    .put("scale", frame.scale.toDouble())
                    .put("rotationDegrees", frame.rotationDegrees.toDouble())
                    .put("opacity", frame.opacity.toDouble()))
            }
            item.put("keyframes", frames)
            layerArray.put(item)
        }
        root.put("layers", layerArray)
        return root.toString(2)
    }

    fun decode(json: String): ProjectData {
        val root = JSONObject(json)
        require(root.optString("format") == "DEEB_MOTION_PROJECT") { "ملف المشروع غير صالح" }
        require(root.optInt("version", -1) in 1..VERSION) { "إصدار ملف المشروع غير مدعوم" }
        val layersJson = root.optJSONArray("layers") ?: JSONArray()
        val layers = buildList {
            for (i in 0 until layersJson.length()) {
                val item = layersJson.getJSONObject(i)
                val framesJson = item.optJSONArray("keyframes") ?: JSONArray()
                val frames = buildList {
                    for (j in 0 until framesJson.length()) {
                        val frame = framesJson.getJSONObject(j)
                        add(MotionKeyframe(
                            timeMs = frame.getLong("timeMs"),
                            x = frame.getDouble("x").toFloat(),
                            y = frame.getDouble("y").toFloat(),
                            scale = frame.optDouble("scale", 1.0).toFloat(),
                            rotationDegrees = frame.optDouble("rotationDegrees", 0.0).toFloat(),
                            opacity = frame.optDouble("opacity", 1.0).toFloat()
                        ))
                    }
                }
                add(TimelineLayer(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    kind = LayerKind.valueOf(item.getString("kind")),
                    startMs = item.getLong("startMs"),
                    durationMs = item.getLong("durationMs"),
                    text = item.optString("text").takeUnless { it == "null" || it.isEmpty() },
                    assetUri = item.optString("assetUri").takeUnless { it == "null" || it.isEmpty() },
                    keyframes = frames,
                    easing = MotionEasing.valueOf(item.optString("easing", MotionEasing.EASE_IN_OUT.name)),
                    typewriter = item.optBoolean("typewriter", false),
                    rtl = item.optBoolean("rtl", true),
                    textColor = item.optInt("textColor", android.graphics.Color.WHITE),
                    textSizeSp = item.optDouble("textSizeSp", 23.0).toFloat(),
                    textBold = item.optBoolean("textBold", true),
                    textAlignment = LayerTextAlignment.valueOf(item.optString("textAlignment", LayerTextAlignment.CENTER.name)),
                    fontFamily = LayerFontFamily.valueOf(item.optString("fontFamily", LayerFontFamily.SANS.name))
                ))
            }
        }
        return ProjectData(
            sourceUri = root.optString("sourceUri").takeUnless { it.isBlank() || it == "null" },
            aspect = root.optString("aspect", "TikTok / Reels / Shorts 9:16"),
            customWidth = root.optString("customWidth", "1080"),
            customHeight = root.optString("customHeight", "1920"),
            durationSeconds = root.optDouble("durationSeconds", 8.0).toFloat().coerceIn(4f, 30f),
            typing = root.optBoolean("typing", true),
            cinematic = root.optBoolean("cinematic", true),
            goldShine = root.optBoolean("goldShine", true),
            layers = layers
        )
    }
}

data class ProjectData(
    val sourceUri: String?,
    val aspect: String,
    val customWidth: String,
    val customHeight: String,
    val durationSeconds: Float,
    val typing: Boolean,
    val cinematic: Boolean,
    val goldShine: Boolean,
    val layers: List<TimelineLayer>
)
