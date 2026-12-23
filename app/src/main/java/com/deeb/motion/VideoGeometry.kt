package com.deeb.motion

import kotlin.math.min

/** Output geometry is independent from source-slide geometry. */
data class VideoRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

object VideoGeometry {
    data class Dimensions(val width: Int, val height: Int) {
        init {
            require(width in 2..8192 && height in 2..8192) { "الأبعاد يجب أن تكون بين 2 و8192 بكسل" }
            require(width % 2 == 0 && height % 2 == 0) { "أبعاد الفيديو يجب أن تكون أرقامًا زوجية لترميز MP4" }
        }
    }

    /** Common publishing canvases; custom dimensions remain available for every other ratio. */
    val publishingPresets: List<Pair<String, Dimensions>> = listOf(
        "TikTok / Reels / Shorts 9:16" to Dimensions(1080, 1920),
        "YouTube أفقي 16:9" to Dimensions(1920, 1080),
        "منشور مربع 1:1" to Dimensions(1080, 1080),
        "منشور طولي 4:5" to Dimensions(1080, 1350),
        "منشور طولي 2:3" to Dimensions(1028, 1536),
        "أفقي 4:3" to Dimensions(1440, 1080),
        "أفقي 3:2" to Dimensions(1620, 1080),
        "سينمائي 21:9" to Dimensions(2520, 1080)
    )

    fun preset(name: String): Dimensions = publishingPresets.firstOrNull { it.first == name }?.second
        ?: when (name) {
            "عمودي 9:16" -> Dimensions(1080, 1920)
            "أفقي 16:9" -> Dimensions(1920, 1080)
            "مربع 1:1" -> Dimensions(1080, 1080)
            else -> Dimensions(1080, 1920)
        }

    fun custom(width: String, height: String): Dimensions {
        val w = width.toIntOrNull() ?: throw IllegalArgumentException("أدخل عرضًا صحيحًا")
        val h = height.toIntOrNull() ?: throw IllegalArgumentException("أدخل ارتفاعًا صحيحًا")
        return Dimensions(w, h)
    }

    fun fitRect(sourceWidth: Int, sourceHeight: Int, outputWidth: Int, outputHeight: Int): VideoRect {
        require(sourceWidth > 0 && sourceHeight > 0)
        require(outputWidth > 0 && outputHeight > 0)
        val scale = min(outputWidth.toFloat() / sourceWidth, outputHeight.toFloat() / sourceHeight)
        val fittedWidth = sourceWidth * scale
        val fittedHeight = sourceHeight * scale
        val left = (outputWidth - fittedWidth) / 2f
        val top = (outputHeight - fittedHeight) / 2f
        return VideoRect(left, top, left + fittedWidth, top + fittedHeight)
    }
}
