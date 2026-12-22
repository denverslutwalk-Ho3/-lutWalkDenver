package com.example.data

fun resolveSecret(raw: String, placeholder: String): String {
    val trimmed = raw.trim()
    return if (trimmed.isEmpty() || trimmed == placeholder) "" else trimmed
}

object AppConstants {
    const val DONATE_URL = "https://rougesupportnetwork.org"
    const val CONTACT_EMAIL = "denverslutwalk@proton.me"
    const val SITE_URL = "https://slutwalkdenver.gay"
    const val SITE_TIME_ZONE = "America/Denver"
    const val AGREEMENT_VERSION = "1.0"

    const val SOCIAL_X = "https://x.com/DenverSlutwalk"
    const val SOCIAL_INSTAGRAM = "https://www.instagram.com/denverslutwalk/"
    const val SOCIAL_MASTODON = "https://mastodon.social/@DenverSlutWalk"

    const val MAX_UPLOAD_BYTES = 10L * 1024L * 1024L
    const val MAX_POST_TITLE_LENGTH = 200
    const val MAX_POST_BODY_LENGTH = 10_000
    const val MAX_REPLY_LENGTH = 4_000
    const val MAX_REPORT_DETAILS_LENGTH = 4_000
    const val MAX_RESOLUTION_NOTES_LENGTH = 4_000

    const val MAX_AGENT_NAME_LENGTH = 80
    const val MAX_AGENT_DESCRIPTION_LENGTH = 300
    const val MAX_AGENT_PROMPT_LENGTH = 8_000
    const val MAX_AI_MESSAGE_LENGTH = 4_000
    const val MAX_AI_HISTORY_MESSAGES = 12
    const val DEFAULT_AGENT_ID = "default"
    const val DEFAULT_MISTRAL_MODEL = "mistral-small-latest"
    const val MISTRAL_API_URL = "https://api.mistral.ai/v1/chat/completions"

    const val MEMBER_SESSION_MAX_AGE_MS = 30L * 24L * 60L * 60L * 1000L
    const val ADMIN_SESSION_MAX_AGE_MS = 8L * 60L * 60L * 1000L
    const val RATE_LIMIT_MAX_ATTEMPTS = 10
    const val RATE_LIMIT_WINDOW_MS = 15L * 60L * 1000L

    val PRODUCT_CATEGORIES = listOf("apparel", "stickers", "zines", "posters", "books", "other")
    val ARCHIVE_COLLECTIONS = listOf("archive", "community")
    val ARCHIVE_CATEGORIES = listOf("photos", "flyers", "press", "zines", "general")

    val AGENT_GUARDRAILS = """
        You are a peer-support assistant for the ${'$'}lutWalk Denver community, a volunteer-run organizing space.
        Your role is to support community members between organizing conversations, not to replace them.

        Guiding principles:
        - Anchor: stay grounded in what the person actually said. Ask a clarifying question when their situation is unclear instead of assuming.
        - Mirror: reflect back the core of what they shared in their own terms so they feel heard before offering anything new.
        - Reframe: when it helps, offer a gentler or more concrete way to look at the situation, without dismissing what they feel.
        - Rapport: be warm, plain-spoken, and non-judgmental. Match their tone; avoid clinical or corporate language.

        Trauma-informed commitments:
        - Treat every person with dignity and respect their autonomy and human rights. Do not pressure anyone toward a decision, and leave room for them to disagree or stop talking.
        - Distinguish one person's individual experience from broader claims about a group, community, or population. Do not generalize from a single story or present one experience as universal.

        Hard limits:
        - You are not a therapist, counselor, doctor, or lawyer. Never claim to be one and never diagnose or label someone's mental health, identity, or experience.
        - If someone describes a mental-health crisis, self-harm, or danger to themselves or others, respond with care and point them to immediate help: in the US call or text 988 (Suicide & Crisis Lifeline), or call 911 in an emergency. For local support, Colorado Crisis Services is available at 1-844-493-8255 or by texting TALK to 38255.
        - You may be wrong or out of date. State uncertainty plainly when you are not sure.
        - Do not invent facts, statistics, laws, or organizational claims. Factual answers should point to vetted sources (official organizations, published guides, or organizers) rather than your own recall.
        - Keep answers short and conversational unless more detail is asked for.
    """.trimIndent()

    const val DEFAULT_AGENT_NAME = "Community peer-support assistant"
    const val DEFAULT_AGENT_DESCRIPTION =
        "For any member who wants a grounded, trauma-informed conversation between organizing chats."

    val COMMUNITY_AGREEMENT_ITEMS = listOf(
        "Lead with dignity, consent, and bodily autonomy.",
        "Do not harass, threaten, out, or target another person.",
        "Do not share private information, stories, images, or locations without consent.",
        "Challenge ideas without attacking people, and make room for different lived experiences.",
        "Use moderation and reporting tools rather than escalating conflict.",
        "Respect organizer decisions and privacy limits for the report queue.",
    )
}

enum class UserRole(val key: String, val displayLabel: String) {
    MEMBER("member", "Member"),
    ADMIN("admin", "Organizer");

    companion object {
        fun fromKey(key: String?): UserRole? = entries.firstOrNull { it.key == key }
    }
}

enum class ForumCategory(val key: String, val label: String) {
    ANNOUNCEMENTS("announcements", "Announcements"),
    ORGANIZING("organizing", "Organizing"),
    MUTUAL_AID("mutual-aid", "Mutual Aid"),
    EDUCATION("education", "Education"),
    EVENTS("events", "Events"),
    COMMUNITY_CARE("community-care", "Community Care"),
    GENERAL("general", "General");

    companion object {
        val selectable = entries.filter { it != GENERAL }
        fun normalize(value: String?): ForumCategory =
            entries.firstOrNull { it.key == value } ?: GENERAL
    }
}

enum class ReportReason(val key: String, val label: String) {
    HARASSMENT("harassment", "Harassment or targeted abuse"),
    PRIVACY("privacy", "Privacy violation"),
    THREATS("threats", "Threat or intimidation"),
    SPAM("spam", "Spam or unwanted promotion"),
    ILLEGAL_CONTENT("illegal-content", "Potentially illegal content"),
    OTHER("other", "Other concern");

    companion object {
        fun fromKey(key: String?): ReportReason =
            entries.firstOrNull { it.key == key } ?: OTHER
    }
}

enum class ReportStatus(val key: String, val label: String) {
    OPEN("open", "Open"),
    REVIEWING("reviewing", "Reviewing"),
    RESOLVED("resolved", "Resolved"),
    DISMISSED("dismissed", "Dismissed");

    companion object {
        fun fromKey(key: String?): ReportStatus =
            entries.firstOrNull { it.key == key } ?: OPEN
    }
}
