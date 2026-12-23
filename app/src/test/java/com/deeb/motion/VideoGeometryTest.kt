package com.deeb.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoGeometryTest {
    @Test fun portraitImageFitsLandscapeWithoutCropOrStretch() {
        val rect = VideoGeometry.fitRect(1080, 1920, 1920, 1080)
        assertEquals(607.5f, rect.width, 0.01f)
        assertEquals(1080f, rect.height, 0.01f)
        assertEquals((1920f - rect.width) / 2f, rect.left, 0.01f)
        assertEquals(0f, rect.top, 0.01f)
    }

    @Test fun landscapeImageFitsPortraitWithoutCropOrStretch() {
        val rect = VideoGeometry.fitRect(1920, 1080, 1080, 1920)
        assertEquals(1080f, rect.width, 0.01f)
        assertEquals(607.5f, rect.height, 0.01f)
        assertEquals(0f, rect.left, 0.01f)
        assertEquals((1920f - rect.height) / 2f, rect.top, 0.01f)
    }

    @Test fun squareFitsSquareExactly() {
        val rect = VideoGeometry.fitRect(1000, 1000, 1080, 1080)
        assertEquals(1080f, rect.width, 0.01f)
        assertEquals(1080f, rect.height, 0.01f)
        assertEquals(0f, rect.left, 0.01f)
        assertEquals(0f, rect.top, 0.01f)
    }

    @Test fun publishingPresetsCoverCommonSocialAspectRatios() {
        assertEquals(VideoGeometry.Dimensions(1080, 1920), VideoGeometry.preset("TikTok / Reels / Shorts 9:16"))
        assertEquals(VideoGeometry.Dimensions(1920, 1080), VideoGeometry.preset("YouTube أفقي 16:9"))
        assertEquals(VideoGeometry.Dimensions(1080, 1350), VideoGeometry.preset("منشور طولي 4:5"))
        assertEquals(VideoGeometry.Dimensions(1028, 1536), VideoGeometry.preset("منشور طولي 2:3"))
        assertTrue(VideoGeometry.publishingPresets.size >= 8)
    }

    @Test fun customDimensionsAcceptArbitraryEvenCanvasSizes() {
        assertEquals(VideoGeometry.Dimensions(864, 1536), VideoGeometry.custom("864", "1536"))
        assertEquals(VideoGeometry.Dimensions(1028, 1536), VideoGeometry.custom("1028", "1536"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun customDimensionsRejectOddVideoWidth() {
        VideoGeometry.custom("1081", "1920")
    }

    @Test fun fittedRectangleAlwaysStaysInsideOutput() {
        val rect = VideoGeometry.fitRect(4032, 3024, 1080, 1920)
        assertTrue(rect.left >= 0f && rect.top >= 0f)
        assertTrue(rect.right <= 1080f && rect.bottom <= 1920f)
        assertEquals(4f / 3f, rect.width / rect.height, 0.001f)
    }

    @Test fun presetsHaveExpectedDimensions() {
        assertEquals(VideoGeometry.Dimensions(1080, 1920), VideoGeometry.preset("عمودي 9:16"))
        assertEquals(VideoGeometry.Dimensions(1920, 1080), VideoGeometry.preset("أفقي 16:9"))
        assertEquals(VideoGeometry.Dimensions(1080, 1080), VideoGeometry.preset("مربع 1:1"))
    }
}
