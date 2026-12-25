package nl.linkedtoday.pixellight

/** Prefer the missing trigger for a second rule; additional rules get independent identities. */
internal fun nextWholeAppRule(
    pkg: String,
    label: String,
    existing: List<AppRule>,
): AppRule? {
    val used = existing.filter { it.pkg == pkg && !it.isConversationRule }.map { it.trigger }.toSet()
    val trigger = if (Trigger.NOTIFICATION in used && Trigger.FOREGROUND !in used)
        Trigger.FOREGROUND else Trigger.NOTIFICATION
    return AppRule(pkg = pkg, label = label, trigger = trigger, stableId = java.util.UUID.randomUUID().toString())
}

/** Copies portable settings to another app while dropping notification identity tied to the source. */
internal fun copyWholeAppRule(
    source: AppRule,
    targetPkg: String,
    targetLabel: String,
): AppRule {
    require(!source.isConversationRule) { "conversation rules cannot be copied between apps" }
    return source.copy(
        stableId = java.util.UUID.randomUUID().toString(),
        pkg = targetPkg,
        label = targetLabel,
        keyword = "",
        conversationKey = null,
        conversationName = null,
        includeGroups = false,
        conversationIsGroup = false,
    )
}

/** True when saving this editor would replace a different rule at the destination identity. */
internal fun replacesExistingRule(
    existing: List<AppRule>,
    candidate: AppRule,
    openedRule: AppRule,
    isNew: Boolean,
): Boolean = existing.any { saved ->
    saved.id == candidate.id && (isNew || saved != openedRule)
}

internal fun AppRule.withStableIdentity(): AppRule = copy(stableId = id)

/** A nonmatching keyword rule must leave the app fallback eligible. */
internal fun resolveNotificationRule(
    rules: List<AppRule>,
    info: MessageInfo,
    matchesKeyword: (String) -> Boolean,
): AppRule? {
    val candidates = ConversationMatch.notificationCandidates(rules, info.pkg)
    return ConversationMatch.resolve(
        candidates.filter { it.keyword.isBlank() || matchesKeyword(it.keyword) }
            .sortedBy { it.keyword.isBlank() },
        info,
    )
}

/** A user-selected target replaces only the matching fields. Keep editor values and rule priority. */
internal fun AppRule.retarget(target: String, title: String, chat: ConversationRef? = null): AppRule {
    require(chat == null || chat.pkg == target && target != AppRule.ANY_APP)
    return copy(pkg = target, label = title, conversationName = chat?.name, conversationKey = chat?.key,
        conversationIsGroup = chat?.isGroup ?: false, includeGroups = false,
        trigger = if (chat == null) trigger else Trigger.NOTIFICATION,
        excludedPackages = if (target == AppRule.ANY_APP) excludedPackages else emptySet(),
        useAppColor = useAppColor && target != AppRule.ANY_APP)
}

// No catch-all, app-wide, group or message-content rules for ringing. In particular,
// a partial title such as "Ann" in "Joanne" must never identify a caller.
internal fun callerRules(rules: List<AppRule>, pkg: String) = rules.filter {
    it.enabled && it.trigger == Trigger.NOTIFICATION && !it.isCatchAll && it.pkg == pkg &&
        !it.conversationName.isNullOrBlank() && !it.conversationIsGroup && it.keyword.isBlank()
}

internal fun matchingCaller(candidates: List<AppRule>, name: String?): AppRule? {
    val want = ConversationMatch.normalise(name)
    if (want.isEmpty()) return null
    return candidates.firstOrNull { ConversationMatch.normalise(it.conversationName) == want }
}
