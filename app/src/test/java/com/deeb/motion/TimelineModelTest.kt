package com.deeb.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineModelTest {
    private val title = TimelineLayer(
        id = "title-1", name = "العنوان", kind = LayerKind.TEXT,
        startMs = 1000, durationMs = 2000, text = "أهلاً بالعالم", typewriter = true
    )

    @Test fun layerVisibilityUsesHalfOpenTimeRange() {
        assertFalse(title.isVisibleAt(999))
        assertTrue(title.isVisibleAt(1000))
        assertTrue(title.isVisibleAt(2999))
        assertFalse(title.isVisibleAt(3000))
    }

    @Test fun progressIsClampedAtLayerBoundaries() {
        assertEquals(0f, TimelineMath.progressAt(title, 0), 0.001f)
        assertEquals(0.5f, TimelineMath.progressAt(title, 2000), 0.001f)
        assertEquals(1f, TimelineMath.progressAt(title, 4000), 0.001f)
    }

    @Test fun easingPreservesEndpointsAndMidpoint() {
        for (easing in MotionEasing.values()) {
            assertEquals(0f, TimelineMath.easedProgress(0f, easing), 0.001f)
            assertEquals(1f, TimelineMath.easedProgress(1f, easing), 0.001f)
            val expectedMidpoint = when (easing) {
                MotionEasing.LINEAR, MotionEasing.EASE_IN_OUT -> 0.5f
                MotionEasing.EASE_IN -> 0.25f
                MotionEasing.EASE_OUT -> 0.75f
            }
            assertEquals(expectedMidpoint, TimelineMath.easedProgress(0.5f, easing), 0.001f)
        }
    }

    @Test fun typewriterCountsUnicodeCodePoints() {
        val text = "A😀ب"
        assertEquals(3, text.codePointCount(0, text.length))
        assertEquals(1, TimelineMath.revealedCodePoints(text, 0.5f))
        assertEquals(3, TimelineMath.revealedCodePoints(text, 1f))
    }

    @Test fun typewriterKeepsArabicDiacriticsWithTheirLetters() {
        val vocalized = "مُحَمَّد"
        assertEquals("", TimelineMath.revealedText(vocalized, 0f))
        assertEquals(vocalized, TimelineMath.revealedText(vocalized, 1f))
        val partial = TimelineMath.revealedText(vocalized, 0.5f)
        assertTrue(vocalized.startsWith(partial))
    }

    @Test fun playheadCannotLeaveProjectDuration() {
        assertEquals(0L, TimelineMath.clampPlayhead(-100, 8000))
        assertEquals(8000L, TimelineMath.clampPlayhead(9000, 8000))
    }
    @Test fun keyframesInterpolatePositionScaleRotationAndOpacity() {
        val layer = TimelineLayer(
            id = "motion", name = "عنصر", kind = LayerKind.TEXT,
            startMs = 1000, durationMs = 2000, text = "عنوان",
            easing = MotionEasing.LINEAR,
            keyframes = listOf(
                MotionKeyframe(0, 0.1f, 0.2f, 1f, 0f, 1f),
                MotionKeyframe(2000, 0.9f, 0.8f, 2f, 90f, 0.2f)
            )
        )
        val middle = TimelineMath.transformAt(layer, 2000)
        assertEquals(0.5f, middle.x, 0.001f)
        assertEquals(0.5f, middle.y, 0.001f)
        assertEquals(1.5f, middle.scale, 0.001f)
        assertEquals(45f, middle.rotationDegrees, 0.001f)
        assertEquals(0.6f, middle.opacity, 0.001f)
    }

    @Test fun keyframeTransformHoldsEndpointsAndDefaultsToCentered() {
        val empty = TimelineLayer("empty", "فارغ", LayerKind.TEXT, 0, 1000, text = "نص")
        val centered = TimelineMath.transformAt(empty, 500)
        assertEquals(0.5f, centered.x, 0.001f)
        assertEquals(1f, centered.opacity, 0.001f)

        val keyed = empty.copy(keyframes = listOf(
            MotionKeyframe(300, 0.2f, 0.3f),
            MotionKeyframe(800, 0.7f, 0.6f)
        ))
        assertEquals(0.2f, TimelineMath.transformAt(keyed, 0).x, 0.001f)
        assertEquals(0.7f, TimelineMath.transformAt(keyed, 1000).x, 0.001f)
    }

}
