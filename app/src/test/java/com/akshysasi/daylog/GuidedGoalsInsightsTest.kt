package com.akshysasi.daylog

import com.akshysasi.daylog.data.Goal
import com.akshysasi.daylog.data.GoalProgressCalculator
import com.akshysasi.daylog.data.GoalProgressType
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.ReflectionResponse
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.data.guided.PromptSelector
import com.akshysasi.daylog.data.guided.ReflectionPrompts
import com.akshysasi.daylog.ui.JournalInsightsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GuidedGoalsInsightsTest {

    private val today = LocalDate.of(2026, 12, 17)

    @Test
    fun `prompt selection is deterministic`() {
        val first = PromptSelector.promptAt(listOf("p01"), today, 0)
        val second = PromptSelector.promptAt(listOf("p01"), today, 0)
        assertEquals(first, second)
        assertEquals(24, ReflectionPrompts.ALL.size)
        assertEquals(24, ReflectionPrompts.ALL.map { it.id }.distinct().size)
    }

    @Test
    fun `recently answered prompts are excluded`() {
        val recent = ReflectionPrompts.ALL.take(20).map { it.id }
        val prompt = PromptSelector.promptAt(recent, today, 0)
        assertTrue(prompt.id !in recent)
    }

    @Test
    fun `all prompts excluded falls back to the full catalog`() {
        val recent = ReflectionPrompts.ALL.map { it.id }
        val prompt = PromptSelector.promptAt(recent, today, 0)
        assertTrue(ReflectionPrompts.ALL.contains(prompt))
    }

    @Test
    fun `different offsets give different prompts`() {
        val a = PromptSelector.promptAt(emptyList(), today, 0)
        val b = PromptSelector.promptAt(emptyList(), today, 1)
        assertTrue(a.id != b.id)
    }

    private fun manualGoal(current: Int, target: Int?) = Goal(
        id = 1, title = "Read", category = "LEARNING", progressType = GoalProgressType.MANUAL.name,
        manualTarget = target, manualCurrent = current, createdAt = 0L
    )

    private fun routineGoal(target: Int?) = Goal(
        id = 2, title = "Fitness", category = "HEALTH", progressType = GoalProgressType.ROUTINE.name,
        manualTarget = target, createdAt = 0L
    )

    @Test
    fun `manual goal progress percent`() {
        val progress = GoalProgressCalculator.calculate(manualGoal(4, 12), emptySet(), emptyList(), LocalDate.of(2026, 12, 1))
        assertEquals(4, progress.currentValue)
        assertEquals(33, progress.percent)
        assertTrue(!progress.isRoutineLinked)
    }

    @Test
    fun `manual goal without target has no percent`() {
        val progress = GoalProgressCalculator.calculate(manualGoal(4, null), emptySet(), emptyList(), LocalDate.of(2026, 12, 1))
        assertEquals(4, progress.currentValue)
        assertNull(progress.percent)
    }

    @Test
    fun `routine linked progress counts distinct completions since creation`() {
        val completions = listOf(
            RoutineCompletion(1L, "2026-12-10", true),
            RoutineCompletion(1L, "2026-12-11", true),
            RoutineCompletion(2L, "2026-12-11", true),
            RoutineCompletion(2L, "2026-12-11", true), // duplicate key in raw list still counted once via distinct below only if same pair
            RoutineCompletion(1L, "2026-12-12", false), // unchecked does not count
            RoutineCompletion(3L, "2026-12-12", true), // unlinked routine ignored
            RoutineCompletion(1L, "2026-11-30", true) // before creation ignored
        )
        val progress = GoalProgressCalculator.calculate(
            routineGoal(10), setOf(1L, 2L), completions, LocalDate.of(2026, 12, 1)
        )
        assertEquals(3, progress.currentValue)
        assertEquals(30, progress.percent)
        assertTrue(progress.isRoutineLinked)
    }

    @Test
    fun `journal insights mood windows and streaks`() {
        val entries = listOf(
            JournalEntry(date = "2026-12-17", text = "walk walk walk morning", mood = Mood.GOOD.name),
            JournalEntry(date = "2026-12-16", text = "morning walk calm", mood = Mood.GOOD.name),
            JournalEntry(date = "2026-12-15", text = "quiet day", mood = null),
            JournalEntry(date = "2026-12-10", text = "walk again", mood = Mood.GREAT.name)
        )
        val result = JournalInsightsCalculator.calculate(entries, emptyList(), today, includeTextAnalysis = true)
        assertEquals(4, result.totalEntries)
        assertEquals(3, result.currentWritingStreak) // 15,16,17
        assertEquals(3, result.longestWritingStreak)
        val window30 = result.moodWindows[30]!!
        assertEquals(2, window30.counts[Mood.GOOD])
        assertEquals(1, window30.counts[Mood.GREAT])
        assertEquals(Mood.GOOD, window30.mostFrequentMood)
        assertEquals(3, window30.recordedMoodDays)
        assertEquals(27, window30.daysWithoutMood)
        assertEquals(0, result.moodWindows[7]!!.counts[Mood.GREAT])
    }

    @Test
    fun `text analysis finds keywords without stop words`() {
        val entries = listOf(
            JournalEntry(date = "2026-12-17", text = "The morning walk and the morning i"),
            JournalEntry(date = "2026-12-16", text = "A walk in the morning light")
        )
        val result = JournalInsightsCalculator.calculate(entries, emptyList(), today, includeTextAnalysis = true)
        assertEquals(listOf("morning" to 3, "walk" to 2), result.textStats!!.topKeywords.take(2))
    }

    @Test
    fun `text analysis handles Malayalam tokens`() {
        val entries = listOf(JournalEntry(date = "2026-12-17", text = "മലയാളം വാക്കുകൾ മലയാളം"))
        val result = JournalInsightsCalculator.calculate(entries, emptyList(), today, includeTextAnalysis = true)
        assertTrue(result.textStats!!.topKeywords.any { it.first == "മലയാളം" })
    }

    @Test
    fun `privacy off skips text analysis entirely`() {
        val entries = listOf(JournalEntry(date = "2026-12-17", text = "secret words here", mood = Mood.OKAY.name))
        val result = JournalInsightsCalculator.calculate(entries, emptyList(), today, includeTextAnalysis = false)
        assertNull(result.textStats)
        assertEquals(Mood.OKAY, result.moodWindows[7]!!.mostFrequentMood)
    }

    @Test
    fun `empty journal insights are safe`() {
        val result = JournalInsightsCalculator.calculate(emptyList(), emptyList(), today, includeTextAnalysis = true)
        assertEquals(0, result.totalEntries)
        assertEquals(0.0, result.averageEntriesPerWeek, 0.001)
        assertEquals(0, result.currentWritingStreak)
        assertTrue(result.summaries.isEmpty())
        assertEquals(0, result.textStats!!.totalWords)
    }

    @Test
    fun `reflection statistics use prompts and categories`() {
        val reflections = listOf(
            ReflectionResponse(id = 1, date = "2026-12-17", promptId = "p01", promptText = "What made you happy today?", category = "Gratitude", responseText = "x"),
            ReflectionResponse(id = 2, date = "2026-12-16", promptId = "p01", promptText = "What made you happy today?", category = "Gratitude", responseText = "y"),
            ReflectionResponse(id = 3, date = "2026-12-01", promptId = "p07", promptText = "What did you learn today?", category = "Learning", responseText = "z")
        )
        val result = JournalInsightsCalculator.calculate(emptyList(), reflections, today, includeTextAnalysis = false)
        assertEquals(3, result.reflections.totalResponses)
        assertEquals("What made you happy today?", result.reflections.mostAnsweredPrompt)
        assertEquals(2, result.reflections.categoriesExplored)
        assertEquals(2, result.reflections.responsesLast7Days)
    }
}
