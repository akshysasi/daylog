package com.akshysasi.daylog.data.wisdom

import java.time.LocalDate

/**
 * Bundled Words of Wisdom. [kind] distinguishes widely-attested quotations
 * ("QUOTE", still translations vary) from labelled paraphrases of a teaching
 * ("THOUGHT") so nothing paraphrased is presented as a verbatim quotation.
 */
data class WisdomEntry(
    val id: String,
    val text: String,
    val author: String,
    val kind: String,
    val explanation: String
)

object WisdomCatalog {
    const val KIND_QUOTE = "QUOTE"
    const val KIND_THOUGHT = "THOUGHT"

    val ALL: List<WisdomEntry> = listOf(
        WisdomEntry(
            id = "w01",
            text = "The impediment to action advances action. What stands in the way becomes the way.",
            author = "Marcus Aurelius",
            kind = KIND_QUOTE,
            explanation = "From the Meditations, in a widely used translation. Aurelius treats obstacles as material for practice rather than as a verdict."
        ),
        WisdomEntry(
            id = "w02",
            text = "We suffer more often in imagination than in reality.",
            author = "Seneca",
            kind = KIND_QUOTE,
            explanation = "From Seneca's Letters to Lucilius. A reminder that anticipated fears are often heavier than events themselves."
        ),
        WisdomEntry(
            id = "w03",
            text = "Nature does not hurry, yet everything is accomplished.",
            author = "Laozi",
            kind = KIND_QUOTE,
            explanation = "A saying attributed to Laozi and associated with the Tao Te Ching; translations vary. It points to accomplishment without forcing."
        ),
        WisdomEntry(
            id = "w04",
            text = "The roots of education are bitter, but the fruit is sweet.",
            author = "Aristotle",
            kind = KIND_QUOTE,
            explanation = "Widely attributed to Aristotle. Learning often feels hard at the start and rewarding later."
        ),
        WisdomEntry(
            id = "w05",
            text = "Everything has beauty, but not everyone sees it.",
            author = "Confucius",
            kind = KIND_QUOTE,
            explanation = "A saying widely attributed to Confucius, often read as a call to look more carefully at ordinary things."
        ),
        WisdomEntry(
            id = "w06",
            text = "There is no greater agony than bearing an untold story inside you.",
            author = "Maya Angelou",
            kind = KIND_QUOTE,
            explanation = "Widely attributed to Maya Angelou. Writing is one quiet way of telling the story."
        ),
        WisdomEntry(
            id = "w07",
            text = "Life is like riding a bicycle. To keep your balance, you must keep moving.",
            author = "Albert Einstein",
            kind = KIND_QUOTE,
            explanation = "Widely attributed to Einstein, including in a letter to his daughter. Small continuities keep larger directions stable."
        ),
        WisdomEntry(
            id = "w08",
            text = "Breathing in, I calm body and mind. Breathing out, I smile.",
            author = "Thich Nhat Hanh",
            kind = KIND_QUOTE,
            explanation = "From Thich Nhat Hanh's mindfulness verses. Attention to the breath is presented as a way back to the present moment."
        ),
        WisdomEntry(
            id = "w09",
            text = "When we are no longer able to change a situation, we are challenged to change ourselves.",
            author = "Viktor Frankl",
            kind = KIND_QUOTE,
            explanation = "Widely attributed to Viktor Frankl of Man's Search for Meaning. Even when circumstances cannot change, our stance toward them can."
        ),
        WisdomEntry(
            id = "w10",
            text = "I am because we are.",
            author = "Ubuntu philosophy, Southern Africa",
            kind = KIND_THOUGHT,
            explanation = "A short expression of the Ubuntu idea that personhood is formed through relationships with others. Presented as a teaching, not a single person's quotation."
        ),
        WisdomEntry(
            id = "w11",
            text = "Keep the mind still and clear, like water that reflects without grasping — this is Takuan Sōhō's teaching of the immovable mind (fudōshin), paraphrased here.",
            author = "After Takuan Sōhō",
            kind = KIND_THOUGHT,
            explanation = "Takuan Sōhō (1573–1645), a Zen monk, taught that a mind that does not stop on any one thing — neither rushing nor freezing — stays free to respond. This is a paraphrase of that teaching, not a verbatim quotation."
        ),
        WisdomEntry(
            id = "w12",
            text = "Some things are up to us and some are not. Wisdom begins in telling them apart — a Stoic teaching associated with Epictetus, paraphrased here.",
            author = "After Epictetus",
            kind = KIND_THOUGHT,
            explanation = "The Stoic dichotomy of control: our judgments and actions are ours; outcomes and other people largely are not. Paraphrased, not quoted."
        ),
        WisdomEntry(
            id = "w13",
            text = "Everything changes. Holding lightly what we love, and letting moments pass without clutching at them, is the practice of impermanence — paraphrased here.",
            author = "Buddhist teaching on impermanence (anicca)",
            kind = KIND_THOUGHT,
            explanation = "Anicca, impermanence, is a central Buddhist teaching: all conditioned things arise and pass away. This wording is a modern paraphrase."
        ),
        WisdomEntry(
            id = "w14",
            text = "Effortless action does not mean doing nothing; it means acting in tune with the situation instead of forcing it — the idea of wu wei, paraphrased here.",
            author = "After the Taoist tradition",
            kind = KIND_THOUGHT,
            explanation = "Wu wei ('non-forcing') describes action that moves with the grain of circumstances. This is a paraphrase of the concept, not a quotation."
        ),
        WisdomEntry(
            id = "w15",
            text = "Attention is a form of care: what we notice repeatedly, we slowly become. A modern paraphrase of mindfulness teachings.",
            author = "Modern mindfulness teaching (paraphrased)",
            kind = KIND_THOUGHT,
            explanation = "Mindfulness traditions describe present-moment attention as care for experience as it is. This sentence is a paraphrase, not a cited quotation."
        ),
        WisdomEntry(
            id = "w16",
            text = "A mistake examined becomes information; a mistake hidden becomes a pattern. A reflective paraphrase on learning from failure.",
            author = "Reflective paraphrase",
            kind = KIND_THOUGHT,
            explanation = "No single author is claimed. The thought: reviewing errors honestly turns them into usable knowledge."
        )
    )

    fun byId(id: String): WisdomEntry? = ALL.firstOrNull { it.id == id }

    /** Deterministic daily wisdom with an offset for browsing ("another wisdom"). */
    fun forDate(date: LocalDate, offset: Int = 0): WisdomEntry {
        val index = Math.floorMod(date.toEpochDay() + offset, ALL.size.toLong()).toInt()
        return ALL[index]
    }
}
