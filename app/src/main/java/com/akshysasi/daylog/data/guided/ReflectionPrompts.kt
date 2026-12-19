package com.akshysasi.daylog.data.guided

import java.time.LocalDate

data class ReflectionPrompt(val id: String, val text: String, val category: String)

/** Static, locally bundled prompt catalog. Ids are stable - saved responses reference them. */
object ReflectionPrompts {
    val ALL: List<ReflectionPrompt> = listOf(
        ReflectionPrompt("p01", "What made you happy today?", "Gratitude"),
        ReflectionPrompt("p02", "What are you grateful for right now?", "Gratitude"),
        ReflectionPrompt("p03", "Who made a difference to your day, and how?", "Gratitude"),
        ReflectionPrompt("p04", "What challenged you today?", "Challenges"),
        ReflectionPrompt("p05", "What felt difficult, and how did you handle it?", "Challenges"),
        ReflectionPrompt("p06", "What could you have done differently today?", "Challenges"),
        ReflectionPrompt("p07", "What did you learn today?", "Learning"),
        ReflectionPrompt("p08", "What is something you understand better than yesterday?", "Learning"),
        ReflectionPrompt("p09", "What surprised you today?", "Learning"),
        ReflectionPrompt("p10", "What is on your mind right now?", "Reflection"),
        ReflectionPrompt("p11", "How are you feeling, honestly?", "Reflection"),
        ReflectionPrompt("p12", "What took most of your energy today?", "Reflection"),
        ReflectionPrompt("p13", "What are you looking forward to?", "Future"),
        ReflectionPrompt("p14", "What would a good tomorrow look like?", "Future"),
        ReflectionPrompt("p15", "What is one small step you want to take next?", "Future"),
        ReflectionPrompt("p16", "What did you accomplish today, however small?", "Accomplishment"),
        ReflectionPrompt("p17", "What are you proud of this week?", "Accomplishment"),
        ReflectionPrompt("p18", "Where did you show up well today?", "Accomplishment"),
        ReflectionPrompt("p19", "What is something you want to remember from today?", "Memory"),
        ReflectionPrompt("p20", "Describe a small moment from today in detail.", "Memory"),
        ReflectionPrompt("p21", "What would you like to remember about this period of your life?", "Memory"),
        ReflectionPrompt("p22", "What would you like to improve tomorrow?", "Tomorrow"),
        ReflectionPrompt("p23", "How will you take care of yourself tomorrow?", "Tomorrow"),
        ReflectionPrompt("p24", "What is one thing you can let go of tonight?", "Tomorrow")
    )

    fun byId(id: String): ReflectionPrompt? = ALL.firstOrNull { it.id == id }
}

/**
 * Deterministic prompt selection. Candidates (excluding recently answered
 * prompts) are rotated by a hash of the date, so the same date + same history
 * always yields the same order - no randomness, fully testable offline.
 */
object PromptSelector {

    fun orderedCandidates(recentPromptIds: List<String>, date: LocalDate): List<ReflectionPrompt> {
        val excluded = recentPromptIds.toSet()
        var candidates = ReflectionPrompts.ALL.filter { it.id !in excluded }
        if (candidates.isEmpty()) candidates = ReflectionPrompts.ALL
        val start = Math.floorMod(date.toEpochDay() * 7 + 3, candidates.size.toLong()).toInt()
        return candidates.drop(start) + candidates.take(start)
    }

    fun promptAt(recentPromptIds: List<String>, date: LocalDate, offset: Int): ReflectionPrompt {
        val ordered = orderedCandidates(recentPromptIds, date)
        return ordered[Math.floorMod(offset, ordered.size)]
    }

    /** Same deterministic rotation for any prompt-like catalog (used by Gratitude). */
    fun <T> rotate(catalog: List<T>, idOf: (T) -> String, recentIds: List<String>, date: LocalDate): List<T> {
        val excluded = recentIds.toSet()
        var candidates = catalog.filter { idOf(it) !in excluded }
        if (candidates.isEmpty()) candidates = catalog
        val start = Math.floorMod(date.toEpochDay() * 7 + 3, candidates.size.toLong()).toInt()
        return candidates.drop(start) + candidates.take(start)
    }
}
