package nl.linkedtoday.pixellight

import android.app.Notification
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.StatusBarNotification
import android.util.Log

/** Reads only the notification fields needed by the selected rule or explicit learning request. */
object NotificationPeek {

    fun callerName(n: Notification): String? = runCatching {
        val extras = n.extras
        extras.getParcelable(Notification.EXTRA_CALL_PERSON, android.app.Person::class.java)
            ?.name.clean() ?: extras.charSeq(Notification.EXTRA_TITLE).clean()
    }.getOrNull()

    fun read(sbn: StatusBarNotification, readConversation: Boolean): MessageInfo {
        val bare = MessageInfo(pkg = sbn.packageName, notifKey = sbn.key, postTimeMs = sbn.postTime)
        return runCatching {
            val notification = sbn.notification
            val metadata = bare.copy(
                isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                isOngoing = notification.flags and
                    (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0,
            )
            if (metadata.isGroupSummary || metadata.isOngoing) metadata
            else readFrom(metadata, notification, readConversation)
        }.getOrElse {
            Log.w("PixeLightPeek", "unreadable notification metadata")
            bare.copy(readFailed = true)
        }
    }

    /** The selected rule supplies its opt-in keyword. No text leaves this comparison. */
    fun matchesKeyword(n: Notification, info: MessageInfo, keyword: String): Boolean {
        if (keyword.isBlank()) return true
        val extras = n.extras
        val fields = listOf(
            extras.charSeq(Notification.EXTRA_TITLE),
            extras.charSeq(Notification.EXTRA_TEXT) ?: extras.charSeq(Notification.EXTRA_BIG_TEXT),
            info.sender,
            info.conversationTitle,
        )
        return fields.joinToString(" ") { it?.toString()?.trim().orEmpty() }
            .contains(keyword.trim(), ignoreCase = true)
    }

    private fun readFrom(metadata: MessageInfo, n: Notification, readConversation: Boolean): MessageInfo {
        val extras = n.extras
        val newest = newestBy(legacyMessageBundles(extras)) { it.longOrZero(KEY_TIME) }
        val timed = metadata.copy(messageStampMs = newest?.longOrZero(KEY_TIME) ?: 0L)
        if (!readConversation) return timed
        return timed.copy(
            shortcutId = n.shortcutId.clean(),
            sender = newest?.let { it.charSeq(KEY_SENDER).clean() ?: legacyPersonName(it) },
            conversationTitle = groupTitle(extras),
            title = extras.charSeq(Notification.EXTRA_TITLE).clean(),
            isMessagingStyle = newest != null,
        )
    }

    // Android MessagingStyle stores metadata in each message Bundle. Leave the text field unread.
    private const val KEY_TIME = "time"
    private const val KEY_SENDER = "sender"
    private const val KEY_SENDER_PERSON = "sender_person"

    @Suppress("DEPRECATION")
    private fun legacyMessageBundles(extras: Bundle?): List<Bundle> = runCatching {
        // The typed getParcelableArray overload is the one that is not deprecated, but it hands
        // back null when the parcel was written as a plain Parcelable[] — which is exactly how the
        // platform writes EXTRA_MESSAGES. androidx suppresses this same warning in its own reader
        // for this same reason, and losing every message to a tidier call is a poor trade.
        extras?.getParcelableArray(Notification.EXTRA_MESSAGES)
            ?.filterIsInstance<Bundle>()
            .orEmpty()
    }.getOrDefault(emptyList())

    /**
     * The sender of a legacy message bundle when it was stored as a Person rather than a name.
     *
     * The framework's own builder writes the plain `sender` string only for the deprecated
     * CharSequence overload; anything built with a Person lands under `sender_person` instead, so
     * this is the common case rather than the exotic one.
     */
    @Suppress("DEPRECATION")
    private fun legacyPersonName(message: Bundle): String? {
        // Read it as a bare Parcelable and cast here rather than letting getParcelable's own type
        // parameter do it: that cast is erased, so a bundle holding something else would sail
        // straight through and throw later, somewhere with no context left.
        val raw = runCatching { message.getParcelable<Parcelable>(KEY_SENDER_PERSON) }.getOrNull()
        val person = raw as? android.app.Person ?: return null
        return pickName(
            runCatching { person.name }.getOrNull(),
            runCatching { person.uri }.getOrNull(),
        )
    }

    // ------------------------------------------------------------------ group or one-to-one

    private fun groupTitle(extras: Bundle?): String? {
        val visible = extras.charSeq(Notification.EXTRA_CONVERSATION_TITLE).clean()
        return when (extras.boolOrNull(Notification.EXTRA_IS_GROUP_CONVERSATION)) {
            false -> null
            true -> visible ?: extras.charSeq("android.hiddenConversationTitle").clean()
            null -> visible
        }
    }

    // ------------------------------------------------------------------ small mercies

    /**
     * The newest entry in [items] by [stamp], tolerating either ordering.
     *
     * Nearly every app appends oldest-first, so taking the last entry would usually do — but not
     * always, and a rule that lights for the wrong speaker is worse than one that stays dark.
     * Comparing stamps is therefore the primary route, with position as the fallback for the apps
     * that leave every timestamp at zero. Ties go to the later entry, because two messages sharing
     * a millisecond were still written in order.
     */
    private fun <T> newestBy(items: List<T>, stamp: (T) -> Long): T? {
        var best: T? = null
        var bestStamp = Long.MIN_VALUE
        for (item in items) {
            val s = stamp(item)
            if (s >= bestStamp) {
                best = item
                bestStamp = s
            }
        }
        return if (bestStamp > 0L) best else items.lastOrNull()
    }

    /**
     * A person's display name, or null when all the app offered was a machine identifier.
     *
     * The name is what the user recognises and what the contact picker produces on the other side
     * of the match, so anything else is a near-certain miss. Some apps do leave the name empty and
     * fill only the uri, which makes it worth a look — but a Person uri is usually
     * `tel:+441632960123` or `content://com.android.contacts/...`, and offering that in the rule
     * picker, or remembering it as a conversation name, is worse than admitting we do not know who
     * sent this.
     */
    private fun pickName(name: CharSequence?, uri: String?): String? {
        name.clean()?.let { return it }
        val handle = uri.clean() ?: return null
        return handle.takeUnless { isMachineId(it) }
    }

    /** The uri shapes seen in practice when an app puts an identifier where a name should be. */
    private val ID_SCHEMES = listOf(
        "tel:", "sms:", "smsto:", "mms:", "mmsto:", "mailto:", "content:", "im:", "imto:",
    )

    private fun isMachineId(s: String): Boolean =
        s.contains("://") || ID_SCHEMES.any { s.startsWith(it, ignoreCase = true) }

    /**
     * Blank is the same as absent.
     *
     * The matcher normalises both away, but the diagnostics screen prints these raw, and an empty
     * string there reads as "the app told us the sender is nothing" rather than "the app told us
     * nothing", which is the opposite of helpful.
     */
    private fun CharSequence?.clean(): String? =
        this?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    private fun Bundle?.charSeq(key: String): CharSequence? =
        runCatching { this?.getCharSequence(key) }.getOrNull()

    private fun Bundle.longOrZero(key: String): Long =
        runCatching { getLong(key, 0L) }.getOrDefault(0L)

    /** Null means the app never set the flag, a different answer from setting it to false. */
    private fun Bundle?.boolOrNull(key: String): Boolean? =
        runCatching { if (this != null && containsKey(key)) getBoolean(key) else null }.getOrNull()
}
