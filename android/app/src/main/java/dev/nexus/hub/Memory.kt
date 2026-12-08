package dev.nexus.hub

import org.json.JSONObject

/** What was observed about one sender in one source: a name, counts and the sum of rule scores. Never message text. */
data class Fact(val who: String, val source: String, val name: String, val seen: Int, val opened: Int, val dismissed: Int,
    val total: Int, val category: String, val last: Long)

/** One sender across every source. */
data class Person(val who: String, val name: String, val sources: List<String>, val seen: Int, val opened: Int, val dismissed: Int,
    val score: Int, val category: String, val last: Long) {
    val level: Level get() = Memory.level(opened, dismissed)
    /** Position of the sender: its typical rule score, moved by habit. One strong alert cannot carry a noisy sender. */
    val rank: Int get() = Memory.adjust(Decision(category, score), level, false).score
    val reason: String get() = if (opened + dismissed == 0) "seen $seen, nothing opened or swiped yet"
        else "seen $seen · opened $opened · ignored $dismissed"
}

/** Plain counting rules, so every position in the list can be explained. */
object Memory {
    private val counter = Regex("""\s*\(\d+[^)]*\)\s*$""")

    /** Returns the lookup key and display name for a sender, or null if there is none. */
    fun identity(sender: String): Pair<String, String>? {
        val clean = sender.replace(counter, "").trim().take(60)
        if (clean.isEmpty()) return null
        val digits = clean.filter(Char::isDigit)
        val name = if (digits.length >= 7 && clean.none(Char::isLetter)) "Number ending " + digits.takeLast(4) else Rules.mask(clean)
        return name.lowercase() to name
    }

    /** Needs repeated evidence in one direction. Arrival volume alone changes nothing. */
    fun level(opened: Int, dismissed: Int): Level {
        val total = opened + dismissed
        return when {
            total >= 3 && opened * 4 >= total * 3 -> Level.High
            total >= 5 && opened * 4 <= total -> Level.Low
            else -> Level.Normal
        }
    }

    /** Habits never lower calls, alarms or protected wording such as transactions, security and emergencies. */
    fun adjust(base: Decision, level: Level, critical: Boolean, protected: Boolean = false): Decision = when {
        critical -> base
        level == Level.High -> base.copy(score = maxOf(base.score, 85))
        level == Level.Low && !protected -> base.copy(score = minOf(base.score, 40))
        else -> base
    }

    fun people(facts: List<Fact>): List<Person> = facts.groupBy { it.who }.map { (who, rows) ->
        val latest = rows.maxBy { it.last }
        val seen = rows.sumOf { it.seen }
        val typical = Math.round(rows.sumOf { it.total }.toDouble() / maxOf(seen, 1)).toInt()
        Person(who, latest.name, rows.map { it.source }.distinct().sorted(), seen, rows.sumOf { it.opened },
            rows.sumOf { it.dismissed }, typical, latest.category, latest.last)
    }.sortedWith(compareByDescending<Person> { it.rank }.thenByDescending { it.opened - it.dismissed }.thenByDescending { it.last })
}

/** Headers and labels of one email. The subject is scored and then discarded. */
data class Mail(val from: String, val subject: String, val labels: Set<String>, val at: Long)

object MailMemory {
    const val SOURCE = "Mail scan"
    private val address = Regex("""^\s*"?([^"<]*?)"?\s*<([^>]*)>\s*$""")

    /** One message as returned by the Gmail API in metadata format. */
    fun parse(message: JSONObject): Mail {
        val headers = message.optJSONObject("payload")?.optJSONArray("headers")
        fun header(name: String) = (0 until (headers?.length() ?: 0)).map { headers!!.getJSONObject(it) }
            .firstOrNull { it.optString("name").equals(name, ignoreCase = true) }?.optString("value").orEmpty()
        val labels = message.optJSONArray("labelIds")
        return Mail(header("From"), header("Subject"), (0 until (labels?.length() ?: 0)).map { labels!!.getString(it) }.toSet(),
            message.optLong("internalDate"))
    }

    /** A recent message for the Mail screen. Held in memory only. */
    data class Row(val sender: String, val subject: String, val folder: String, val decision: Decision, val at: Long, val unread: Boolean)

    fun rows(mails: List<Mail>, rules: Rules): List<Row> = mails
        .filterNot { "SPAM" in it.labels || "TRASH" in it.labels || "SENT" in it.labels }
        .map { mail ->
            val hidden = Rules.sensitive(mail.subject)
            val folder = when {
                "CATEGORY_PROMOTIONS" in mail.labels -> "Promotions"
                mail.labels.any { it == "CATEGORY_UPDATES" || it == "CATEGORY_FORUMS" || it == "CATEGORY_SOCIAL" } -> "Updates"
                else -> "Primary"
            }
            Row(Rules.mask(senderName(mail.from).ifEmpty { "Unknown sender" }).take(80),
                if (hidden) "Hidden: looks like a sign-in code" else Rules.mask(mail.subject.ifEmpty { "(no subject)" }).take(200),
                folder, if (hidden) Decision("security", 0) else rules.decide(mail.subject, false), mail.at, "UNREAD" in mail.labels)
        }

    fun senderName(from: String): String {
        val match = address.find(from) ?: return from.substringBefore('@').trim()
        return match.groupValues[1].trim().ifEmpty { match.groupValues[2].substringBefore('@') }
    }

    /** Read or starred mail counts as interest; promotions and mail left unread for two days count against. */
    fun facts(mails: List<Mail>, rules: Rules, now: Long): List<Fact> = mails
        .filterNot { "SPAM" in it.labels || "TRASH" in it.labels || "SENT" in it.labels || Rules.sensitive(it.subject) }
        .mapNotNull { mail ->
            val (who, name) = Memory.identity(senderName(mail.from)) ?: return@mapNotNull null
            val promotion = "CATEGORY_PROMOTIONS" in mail.labels
            val unread = "UNREAD" in mail.labels
            val opened = (if (!unread && !promotion) 1 else 0) + (if ("STARRED" in mail.labels) 2 else 0)
            val dismissed = if (promotion || (unread && now - mail.at > 2 * 86400000L)) 1 else 0
            val decision = rules.decide(mail.subject, false)
            Fact(who, SOURCE, name, 1, opened, dismissed, decision.score, decision.category, mail.at)
        }
        .groupBy { it.who }
        .map { (_, rows) ->
            rows.maxBy { it.last }.copy(seen = rows.size, opened = rows.sumOf { it.opened }, dismissed = rows.sumOf { it.dismissed },
                total = rows.sumOf { it.total })
        }
}
