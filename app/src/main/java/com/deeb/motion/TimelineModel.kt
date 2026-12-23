package com.deeb.motion

import java.text.BreakIterator
import java.util.Locale

/** Serializable-ready editing model: each visual object owns its timing and keyframes. */
enum class LayerKind { IMAGE, TEXT, SHAPE, OVERLAY }
enum class MotionEasing { LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT }

data class MotionKeyframe(
    val timeMs: Long,
    val x: Float,
    val y: Float,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f
) {
    init {
        require(timeMs >= 0)
        require(scale > 0f)
        require(opacity in 0f..1f)
    }
}

data class TimelineLayer(
    val id: String,
    val name: String,
    val kind: LayerKind,
    val startMs: Long,
    val durationMs: Long,
    val text: String? = null,
    val assetUri: String? = null,
    val keyframes: List<MotionKeyframe> = emptyList(),
    val easing: MotionEasing = MotionEasing.EASE_IN_OUT,
    val typewriter: Boolean = false,
    val rtl: Boolean = true
) {
    init {
        require(id.isNotBlank())
        require(name.isNotBlank())
        require(startMs >= 0)
        require(durationMs > 0)
        require(kind != LayerKind.TEXT || !text.isNullOrBlank())
        require(kind != LayerKind.IMAGE || !assetUri.isNullOrBlank())
        require(keyframes.zipWithNext().all { (a, b) -> a.timeMs < b.timeMs })
        require(keyframes.all { it.timeMs <= durationMs })
    }

    val endMs: Long get() = startMs + durationMs
    fun isVisibleAt(timeMs: Long): Boolean = timeMs >= startMs && timeMs < endMs
}

object TimelineMath {
    fun clampPlayhead(timeMs: Long, durationMs: Long): Long {
        require(durationMs > 0)
        return timeMs.coerceIn(0L, durationMs)
    }

    fun progressAt(layer: TimelineLayer, timeMs: Long): Float {
        if (timeMs <= layer.startMs) return 0f
        if (timeMs >= layer.endMs) return 1f
        return (timeMs - layer.startMs).toFloat() / layer.durationMs.toFloat()
    }

    fun easedProgress(progress: Float, easing: MotionEasing): Float {
        val t = progress.coerceIn(0f, 1f)
        return when (easing) {
            MotionEasing.LINEAR -> t
            MotionEasing.EASE_IN -> t * t
            MotionEasing.EASE_OUT -> 1f - (1f - t) * (1f - t)
            MotionEasing.EASE_IN_OUT -> if (t < 0.5f) 2f * t * t else 1f - ((-2f * t + 2f).let { it * it }) / 2f
        }
    }

    /** Number of Unicode code points revealed, avoiding splits inside surrogate pairs. */
    fun revealedCodePoints(text: String, progress: Float): Int {
        val count = text.codePointCount(0, text.length)
        return (count * progress.coerceIn(0f, 1f)).toInt().coerceIn(0, count)
    }

    /** Reveal complete character boundaries so Arabic combining marks stay with their letters. */
    fun revealedText(text: String, progress: Float, locale: Locale = Locale("ar")): String {
        if (text.isEmpty()) return text
        val iterator = BreakIterator.getCharacterInstance(locale)
        iterator.setText(text)
        val boundaries = mutableListOf<Int>()
        var boundary = iterator.first()
        while (boundary != BreakIterator.DONE) {
            boundaries.add(boundary)
            boundary = iterator.next()
        }
        val clusterCount = (boundaries.size - 1).coerceAtLeast(0)
        val visibleClusters = (clusterCount * progress.coerceIn(0f, 1f)).toInt().coerceIn(0, clusterCount)
        return text.substring(0, boundaries[visibleClusters])
    }
}
