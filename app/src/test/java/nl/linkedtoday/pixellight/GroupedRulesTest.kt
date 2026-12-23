package nl.linkedtoday.pixellight

import org.junit.Assert.*
import org.junit.Test

class GroupedRulesTest {
    private val fallback = AppRule("example.app", "Example", stableId = "fallback")
    private val invoice = fallback.copy(stableId = "invoice", keyword = "invoice")
    private val urgent = fallback.copy(stableId = "urgent", keyword = "urgent")
    private fun resolve(rules: List<AppRule>, info: MessageInfo, text: String): AppRule? =
        resolveNotificationRule(rules, info) { text.contains(it.trim(), ignoreCase = true) }

    @Test fun nonmatchingTextRuleDoesNotSwallowFallback() {
        val info = MessageInfo(pkg = "example.app")
        assertEquals(fallback, resolve(listOf(invoice, fallback), info, "hello"))
    }

    @Test fun textConditionsWinOverFallbackAndOrderBreaksEqualSpecificityTies() {
        val info = MessageInfo(pkg = "example.app")
        assertEquals(invoice, resolve(listOf(fallback, invoice, urgent), info, "URGENT invoice"))
        assertEquals(urgent, resolve(listOf(fallback, urgent, invoice), info, "URGENT invoice"))
    }

    @Test fun disabledRuleAndCatchAllExclusionStillApply() {
        val any = fallback.copy(pkg = AppRule.ANY_APP, stableId = "any", excludedPackages = setOf("example.app"))
        val info = MessageInfo(pkg = "example.app")
        assertNull(resolveNotificationRule(listOf(invoice.copy(enabled = false), any), info) {
            fail("Excluded and disabled rules must not read the text")
            false
        })
    }

    @Test fun onlyRelevantOptedInRulesInspectText() {
        val other = invoice.copy(pkg = "other.app")
        val foreground = urgent.copy(trigger = Trigger.FOREGROUND)
        val requested = mutableListOf<String>()
        val rule = resolveNotificationRule(listOf(other, foreground, fallback, invoice), MessageInfo(fallback.pkg)) {
            requested += it
            false
        }
        assertEquals(fallback, rule)
        assertEquals(listOf("invoice"), requested)
    }

    @Test fun keyedConversationKeepsPrecedenceAndTextConditionIsRequired() {
        val chat = fallback.copy(stableId = "chat", conversationKey = "chat-key", keyword = "invoice")
        val info = MessageInfo(pkg = "example.app", shortcutId = "chat-key")
        assertEquals(chat, resolve(listOf(invoice, fallback, chat), info, "invoice"))
        assertEquals(fallback, resolve(listOf(chat, fallback), info, "hello"))
    }
}
