package br.yoofree.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoFitTest {
    private val views = listOf(1000f to 1600f, 1600f to 1000f, 2712f to 1220f)

    @Test fun portraitViewGetsBarsAboveAndBelow() {
        val (w, h) = VideoFit.shown(1000f, 1600f, 640, 360, 0)
        assertEquals(1000f, w, 0.01f)
        assertEquals(562.5f, h, 0.01f)
    }

    @Test fun rotatedVideoStandsUpAndFits() {
        val (w, h) = VideoFit.shown(1000f, 1600f, 640, 360, 90)
        assertEquals(900f, w, 0.01f)
        assertEquals(1600f, h, 0.01f)
    }

    /** Depois da escala, o video na TextureView volta a ter a proporcao real. */
    @Test fun neverDistortsAndNeverOverflows() {
        for ((vw, vh) in views) for (rot in listOf(0, 90, 180, 270)) {
            val (sx, sy) = VideoFit.scale(vw, vh, 640, 360, rot)
            assertEquals(640f / 360f, (vw * sx) / (vh * sy), 0.001f)
            val (w, h) = VideoFit.shown(vw, vh, 640, 360, rot)
            assertTrue(w <= vw + 0.01f && h <= vh + 0.01f)
        }
    }

    @Test fun unknownSizeFillsTheView() {
        assertEquals(1f to 1f, VideoFit.scale(1000f, 1600f, 0, 0, 90))
        assertEquals(1000f to 1600f, VideoFit.shown(1000f, 1600f, 0, 0, 0))
    }
}
