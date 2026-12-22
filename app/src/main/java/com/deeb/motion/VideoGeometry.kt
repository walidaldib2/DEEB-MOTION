package com.deeb.motion

import kotlin.math.min

/** Pure geometry shared by preview and export. Coordinates are expressed in output pixels. */
data class VideoRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

object VideoGeometry {
    data class Dimensions(val width: Int, val height: Int)

    fun preset(name: String): Dimensions = when (name) {
        "أفقي 16:9" -> Dimensions(1920, 1080)
        "مربع 1:1" -> Dimensions(1080, 1080)
        else -> Dimensions(1080, 1920)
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
