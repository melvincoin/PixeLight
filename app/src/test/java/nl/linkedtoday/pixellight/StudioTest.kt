package nl.linkedtoday.pixellight

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class StudioTest {
    @Test fun destinationsRestoreOrFallBackToHome() {
        assertEquals(5, Tab.entries.size)
        Tab.entries.forEach { assertEquals(it, restoredTab(it.ordinal)) }
        assertEquals(Tab.LIVE, restoredTab(-1))
        assertEquals(Tab.LIVE, restoredTab(7))
    }

    @Test fun rgbAndHexMatchAndRejectMalformedInput() {
        assertEquals(0xff00aaff.toInt(), parseLedColor(" #00AaFF "))
        assertEquals(parseLedColor("00aaff"), parseLedColor("0, 170,255"))
        listOf("0,256,1", "fff", "1,2", "-1,1,1", "0x000000").forEach { assertNull(parseLedColor(it)) }
    }

    @Test fun maskDoesNotChangeSourceOrOtherLights() {
        val original = Ambient(pattern = Pattern.CUSTOM)
        val draft = original.paint(129, -1)
        assertEquals(listOf(0, 7), draft.perLed.indices.filter { draft.perLed[it] == -1 })
        assertEquals(List(8) { -1 }, draft.paint(255, -1).perLed)
        assertFalse(original.perLed.contains(-1))
        assertEquals(draft, Ambient.fromJson(JSONObject(draft.toPrefsJson().toString())))
    }

    @Test fun favoritesAreReversibleAndIndependent() {
        val original = setOf("comet")
        val edited = toggleFavorite(original, "spin")
        assertEquals(setOf("comet", "spin"), edited)
        assertEquals(original, toggleFavorite(edited, "spin"))
    }

    @Test fun presetValidationRejectsInvalidBatchBeforeMerge() {
        val look = Ambient(pattern = Pattern.SPIN, speedMs = 321, brightness = .56f)
        val good = Preset("demo", look)
        val array = JSONArray().put(good.toJson())
        val doc = JSONObject().put("presets", array)
        assertEquals(listOf(good), decodePresets(doc.toString()))
        array.put(Preset("bad", look.copy(brightness = 3f)).toJson())
        assertTrue(runCatching { decodePresets(doc.toString()) }.isFailure)
    }

    @Test fun localFramesMatchRendererAndRespectBrightness() {
        for (pattern in listOf(Pattern.SPIN, Pattern.TWINKLE)) {
            val cfg = Ambient(pattern = pattern, brightness = .25f, speedMs = 1000, color = -1)
            val frames = PreviewFrames(cfg)
            val start = frames.frame(0)
            val next = frames.frame(314)
            assertEquals(8, next.size)
            assertFalse(start.contentEquals(next))
            assertTrue(next.all { (it and 255) <= 64 })
            assertArrayEquals(nl.linkedtoday.pixellight.core.Renderer().frame(cfg.toJson(), 314, 8), next)
            assertFalse(next.contentEquals(PreviewFrames(cfg.copy(speedMs = 3000)).frame(314)))
        }
    }

    @Test fun searchPreservesPriorityAndDoesNotSearchPrivateFilters() {
        val app = AppRule("org.chat", "Chat", keyword = "private")
        val chat = app.copy(enabled = false, conversationName = "Eva")
        val all = listOf(chat, app)
        assertEquals(all, visibleRules(all, " CHAT ", false))
        assertEquals(listOf(app), visibleRules(all, "org", true))
        assertEquals(listOf(chat), visibleRules(all, "eva", false))
        assertTrue(visibleRules(all, "private", false).isEmpty())
        assertTrue(app.safeRepeatIntervalMs >= 5 * app.safeRepeatPulseMs)
    }
}
