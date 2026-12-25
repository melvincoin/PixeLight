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

    @Test fun changingTargetKeepsPriorityIdentityAndClearsPreviousChat() {
        val old = AppRule("org.chat", "Messages", stableId = "rule-1", conversationKey = "chat-1",
            conversationName = "Robin", includeGroups = true, pattern = Pattern.HEARTBEAT, durationMs = 10000)
        val changed = old.retarget("org.calendar", "Calendar")
        assertEquals(old.id, changed.id)
        assertFalse(changed.isConversationRule)
        assertFalse(changed.includeGroups)
        assertEquals(old.effectiveLook(), changed.effectiveLook())
        assertEquals(old.durationMs, changed.durationMs)
        assertTrue(runCatching { old.retarget("org.calendar", "Calendar", ConversationRef("org.chat", "Robin")) }.isFailure)
    }

    @Test fun conversationSelectionUsesOnlyNotificationsAndPreservesSavedPreset() {
        val look = Ambient(pattern = Pattern.GRADIENT, color = 0xffff4081.toInt(), secondColor = 0xff1199dd.toInt())
        val original = AppRule("org.test", "Test", trigger = Trigger.FOREGROUND, stableId = "stable")
        val edited = original.withLook(look).retarget("org.chat", "Messages", ConversationRef("org.chat", "Robin ❤️"))
        assertEquals(Trigger.NOTIFICATION, edited.trigger)
        val restored = RuleBackup.decode(RuleBackup.encode(listOf(edited))).single()
        assertEquals(edited, restored)
        assertEquals(look, restored.effectiveLook())
        assertEquals(Trigger.FOREGROUND, original.trigger)
    }

    @Test fun groupAndTextFiltersKeepFirstMatchAndSeparateDuplicateIds() {
        val first = AppRule("org.test", "Messages", stableId = "a", keyword = "urgent")
        val second = first.copy(stableId = "b", enabled = false)
        val all = listOf(first, second, AppRule("org.other", "Mail", stableId = "c"))
        assertEquals(listOf(first, second), visibleRules(all, "MESS", false))
        val copy = RuleBackup.decode(RuleBackup.encode(all))
        val result = RuleBackup.merge(all, copy)
        assertEquals(3, result.skipped)
        assertEquals(all, result.rules)
    }

    @Test fun callerRulesRequireExactNameAndPhonePackage() {
        val phone = AppRule(pkg = "dialer", label = "Phone", conversationName = "Ann ❤️")
        val unrelated = listOf(
            phone.copy(pkg = "chat"), phone.copy(pkg = AppRule.ANY_APP),
            phone.copy(enabled = false), phone.copy(conversationIsGroup = true),
            phone.copy(keyword = "word"), phone.copy(conversationName = null),
            phone.copy(trigger = Trigger.FOREGROUND),
        )
        val candidates = callerRules(unrelated + phone + phone.copy(speedMs = 1200), "dialer")
        assertEquals(2, candidates.size)
        assertEquals(phone, matchingCaller(candidates, " ANN "))
        for (invalid in listOf(null, "❤", "Joanne", "Ann B", "Unknown")) {
            assertNull(matchingCaller(candidates, invalid))
        }
    }
}
