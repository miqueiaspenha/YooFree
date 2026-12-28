package br.yoofree.app.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamPathTest {
    private val base = "rtsp://192.0.2.1/onvif2"
    private val main = "rtsp://192.0.2.1/onvif1"

    @Test fun lightUsesSecondaryAndHdUsesMain() {
        val a = NetAddress("192.0.2.1")
        assertEquals(StreamPath.Choice("onvif2", "onvif1"), StreamPath.choose(a, light = true))
        assertEquals(StreamPath.Choice("onvif1"), StreamPath.choose(a, light = false))
    }

    @Test fun typedPathWins() {
        val a = NetAddress("192.0.2.1", path = "live/ch0")
        assertEquals(StreamPath.Choice("live/ch0"), StreamPath.choose(a, light = true))
        assertEquals(StreamPath.Choice("live/ch0"), StreamPath.choose(a, light = false))
    }

    @Test fun okamPortsUnchanged() {
        for (port in listOf(10554, 10555)) for (light in listOf(true, false)) {
            assertEquals(StreamPath.Choice("tcp/av0_0"), StreamPath.choose(NetAddress("192.0.2.1", port), light))
        }
    }

    @Test fun detectsWhenCameraServedAnotherStream() {
        assertTrue(StreamPath.isRequested("$base/track1", base, null, main))
        assertTrue(StreamPath.isRequested(base, base, null, main))
        assertFalse(StreamPath.isRequested("$main/track1", base, null, main))
        assertFalse(StreamPath.isRequested("rtsp://192.0.2.1/onvif20", base, null, main))
        assertFalse(StreamPath.isRequested("rtsp://192.0.2.1/media/video1", base, null, main))
    }

    @Test fun trackFromSdpCountsUnlessItIsTheMainStream() {
        val odd = "rtsp://192.0.2.1:554/sub/trackID=0"
        assertTrue(StreamPath.isRequested(odd, base, odd, main))
        assertFalse(StreamPath.isRequested("$main/track1", base, "$main/track1", main))
    }

    @Test fun heavySizes() {
        assertTrue(StreamPath.isHeavy(1920, 1080))
        assertTrue(StreamPath.isHeavy(1280, 720))
        assertFalse(StreamPath.isHeavy(640, 360))
        assertFalse(StreamPath.isHeavy(704, 576))
    }
}
