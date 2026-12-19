package com.akshysasi.daylog.data.gratitude

data class GratitudePrompt(val id: String, val text: String)

/** Bundled gratitude prompt catalog (32 prompts). Ids are stable; saved entries snapshot the text. */
object GratitudePrompts {
    val ALL: List<GratitudePrompt> = listOf(
        GratitudePrompt("g01", "I am grateful for…"),
        GratitudePrompt("g02", "Someone who made my day better today was…"),
        GratitudePrompt("g03", "Something small that made me smile today…"),
        GratitudePrompt("g04", "Something I usually take for granted that I appreciate today…"),
        GratitudePrompt("g05", "A challenge that taught me something was…"),
        GratitudePrompt("g06", "Something beautiful I noticed today…"),
        GratitudePrompt("g07", "Something about myself that I appreciate…"),
        GratitudePrompt("g08", "A moment I wish I could experience again…"),
        GratitudePrompt("g09", "Something that made today worthwhile…"),
        GratitudePrompt("g10", "A person I am lucky to have in my life…"),
        GratitudePrompt("g11", "A place that makes me feel calm…"),
        GratitudePrompt("g12", "A simple pleasure I enjoyed today…"),
        GratitudePrompt("g13", "Something my body did for me today…"),
        GratitudePrompt("g14", "A kindness someone showed me recently…"),
        GratitudePrompt("g15", "Something I learned in the last week that I appreciate…"),
        GratitudePrompt("g16", "A memory I am glad I have…"),
        GratitudePrompt("g17", "Something I once wished for that I have now…"),
        GratitudePrompt("g18", "A difficulty that made me stronger…"),
        GratitudePrompt("g19", "Technology or a tool that made life easier today…"),
        GratitudePrompt("g20", "A piece of music, a book or a story I am grateful for…"),
        GratitudePrompt("g21", "A teacher or mentor who shaped me…"),
        GratitudePrompt("g22", "Something in nature I am grateful for…"),
        GratitudePrompt("g23", "A small comfort in my daily routine…"),
        GratitudePrompt("g24", "Something I can look forward to…"),
        GratitudePrompt("g25", "A mistake that turned out to teach me something valuable…"),
        GratitudePrompt("g26", "Someone whose effort I often overlook…"),
        GratitudePrompt("g27", "A sound, taste or smell I enjoyed today…"),
        GratitudePrompt("g28", "Something about my home or surroundings I appreciate…"),
        GratitudePrompt("g29", "A person who believes in me…"),
        GratitudePrompt("g30", "Something that went better than expected…"),
        GratitudePrompt("g31", "A part of my life that is easier than it used to be…"),
        GratitudePrompt("g32", "One ordinary thing today that was quietly good…")
    )

    fun byId(id: String): GratitudePrompt? = ALL.firstOrNull { it.id == id }
}
