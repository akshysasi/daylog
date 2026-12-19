package com.akshysasi.daylog.data.person

data class PersonProfile(
    val id: String,
    val name: String,
    val years: String,
    val category: String,
    val summary: String,
    val contributions: List<String>,
    val researchTopics: List<String>
)

/**
 * Bundled introductory profiles for Person of the Week. Facts are kept to
 * widely documented basics; the reflection prompts invite the user to
 * research further rather than treating these sketches as complete.
 */
object PersonCatalog {
    val ALL: List<PersonProfile> = listOf(
        PersonProfile(
            id = "marie-curie",
            name = "Marie Curie",
            years = "1867–1935",
            category = "Scientist",
            summary = "Polish-born physicist and chemist who worked in Paris. She coined the term radioactivity, discovered the elements polonium and radium, and remains the only person to win Nobel Prizes in two different sciences (Physics and Chemistry).",
            contributions = listOf(
                "Pioneered research into radioactivity",
                "Discovered polonium and radium",
                "Won Nobel Prizes in Physics (1903) and Chemistry (1911)"
            ),
            researchTopics = listOf("Her laboratory notebooks and health risks", "The mobile X-ray units ('petites Curies') in WWI", "How she balanced research, teaching and family")
        ),
        PersonProfile(
            id = "leonardo-da-vinci",
            name = "Leonardo da Vinci",
            years = "1452–1519",
            category = "Artist and Inventor",
            summary = "Italian painter, sculptor, engineer and anatomist of the Renaissance. His notebooks mix painting, anatomy, optics, water studies and machine designs, many left unfinished.",
            contributions = listOf(
                "Painted the Mona Lisa and The Last Supper",
                "Produced detailed anatomical studies from dissections",
                "Left thousands of notebook pages on art, science and engineering"
            ),
            researchTopics = listOf("How he prepared and layered the Mona Lisa", "His anatomical drawings versus modern anatomy", "Why so many projects remained unfinished")
        ),
        PersonProfile(
            id = "mahatma-gandhi",
            name = "Mahatma Gandhi",
            years = "1869–1948",
            category = "Historical Figure",
            summary = "Indian lawyer and political leader who led India's independence movement against British rule using nonviolent resistance (satyagraha), including the 1930 Salt March.",
            contributions = listOf(
                "Led the Salt March of 1930 in protest of the salt tax",
                "Developed satyagraha, organized nonviolent resistance",
                "Influenced civil rights movements worldwide"
            ),
            researchTopics = listOf("The Dandi March diary accounts", "How newspapers and photography shaped the movement", "Criticisms and complexities in his legacy")
        ),
        PersonProfile(
            id = "alan-turing",
            name = "Alan Turing",
            years = "1912–1954",
            category = "Scientist",
            summary = "English mathematician and logician. He formalized computation with the Turing machine (1936), helped break Enigma codes at Bletchley Park during WWII, and contributed to early computer design at Manchester.",
            contributions = listOf(
                "Introduced the Turing machine model of computation",
                "Worked on Enigma cryptanalysis at Bletchley Park",
                "Contributed to the design of early stored-program computers"
            ),
            researchTopics = listOf("How the Bombe machines worked", "The 1936 paper 'On Computable Numbers'", "His later work on morphogenesis in biology")
        ),
        PersonProfile(
            id = "katherine-johnson",
            name = "Katherine Johnson",
            years = "1918–2020",
            category = "Scientist",
            summary = "American mathematician at NASA whose orbital mechanics calculations were critical to early US human spaceflight, including John Glenn's 1962 orbital mission.",
            contributions = listOf(
                "Calculated flight trajectories for Mercury missions",
                "Verified Glenn's orbital equations by hand before launch",
                "Co-authored reports that advanced understanding of orbital mechanics"
            ),
            researchTopics = listOf("How hand computation worked before digital flight dynamics", "Her education path in segregated West Virginia", "The women 'computers' at Langley")
        ),
        PersonProfile(
            id = "amelia-earhart",
            name = "Amelia Earhart",
            years = "1897–1937",
            category = "Aviator",
            summary = "American aviation pioneer. In 1928 she became the first woman to fly across the Atlantic (as a passenger), and in 1932 the first woman — and second person — to fly solo nonstop across the Atlantic. She disappeared over the Pacific in 1937 attempting a world flight.",
            contributions = listOf(
                "First woman to fly across the Atlantic (1928)",
                "First woman to fly solo nonstop across the Atlantic (1932)",
                "Co-founded the Ninety-Nines, an organization for women pilots"
            ),
            researchTopics = listOf("Her 1932 solo crossing route", "The final leg of the 1937 world flight and search efforts", "Her writing and lectures on aviation for women")
        ),
        PersonProfile(
            id = "jane-austen",
            name = "Jane Austen",
            years = "1775–1817",
            category = "Writer",
            summary = "English novelist known for works including Pride and Prejudice (1813), Emma and Sense and Sensibility. Her novels examine society, economics and marriage through irony and dialogue, and she published anonymously during her lifetime.",
            contributions = listOf(
                "Published Pride and Prejudice in 1813",
                "Helped shape the modern novel of manners and free indirect discourse",
                "Achieved lasting fame largely after her death"
            ),
            researchTopics = listOf("How she revised Pride and Prejudice from an earlier draft", "The economics of marriage in her novels", "Her letters as a window into her voice")
        ),
        PersonProfile(
            id = "frida-kahlo",
            name = "Frida Kahlo",
            years = "1907–1954",
            category = "Artist",
            summary = "Mexican painter known for self-portraits that confront pain, identity and Mexican folk traditions. After a serious bus accident in 1925, painting became central to her life. Recognition grew greatly after her death.",
            contributions = listOf(
                "Painted works such as The Two Fridas (1939)",
                "Developed a highly personal symbolic style rooted in Mexican folk art",
                "Her 1939 Louvre exhibition made her the first Mexican artist in its collection"
            ),
            researchTopics = listOf("Her diary and letters as primary sources", "How she used symbolism and medical imagery", "Recent scholarship beyond the popular image")
        ),
        PersonProfile(
            id = "nikola-tesla",
            name = "Nikola Tesla",
            years = "1856–1943",
            category = "Inventor",
            summary = "Serbian-American inventor and electrical engineer. He made foundational contributions to alternating-current (AC) power systems, including induction motor designs, and demonstrated long-distance AC transmission at Niagara in the 1890s.",
            contributions = listOf(
                "Developed polyphase AC induction motor designs",
                "Worked on AC power distribution with Westinghouse",
                "Held hundreds of patents across electrical engineering"
            ),
            researchTopics = listOf("The AC/DC 'war of currents'", "Niagara Falls power transmission 1896", "Separating his documented inventions from later myths")
        ),
        PersonProfile(
            id = "muhammad-ali",
            name = "Muhammad Ali",
            years = "1942–2016",
            category = "Athlete",
            summary = "American heavyweight boxer, three-time world champion, Olympic gold medalist in Rome (1960). He refused military service during the Vietnam War on conscientious grounds, losing years of his career, and became a global symbol of conviction and civil rights.",
            contributions = listOf(
                "Olympic gold medal, Rome 1960",
                "Three-time heavyweight champion of the world",
                "Lit the Olympic flame at Atlanta 1996, decades after his career"
            ),
            researchTopics = listOf("The Supreme Court case that restored his license", "His poetry and press conferences as rhetoric", "The 'Rumble in the Jungle' 1974 in Zaire")
        )
    )

    fun byId(id: String): PersonProfile? = ALL.firstOrNull { it.id == id }
}

/** Unified view of a bundled profile or a user-added custom person. */
data class PersonOption(
    val key: String,
    val name: String,
    val subtitle: String,
    val summary: String,
    val contributions: List<String>,
    val researchTopics: List<String>,
    val admiration: String? = null,
    val imageUrl: String? = null,
    val isCustom: Boolean
)

object PersonOptions {
    fun bundled(profile: PersonProfile): PersonOption = PersonOption(
        key = profile.id,
        name = profile.name,
        subtitle = "${profile.years} · ${profile.category}",
        summary = profile.summary,
        contributions = profile.contributions,
        researchTopics = profile.researchTopics,
        isCustom = false
    )

    fun custom(person: com.akshysasi.daylog.data.CustomPerson): PersonOption = PersonOption(
        key = person.personKey,
        name = person.name,
        subtitle = person.field.ifBlank { "Custom person" },
        summary = person.biography,
        contributions = person.contributions.lines().map { it.trim() }.filter { it.isNotEmpty() },
        researchTopics = person.researchTopics.lines().map { it.trim() }.filter { it.isNotEmpty() },
        admiration = person.admiration.ifBlank { null },
        imageUrl = person.imageUrl,
        isCustom = true
    )

    fun all(customPeople: List<com.akshysasi.daylog.data.CustomPerson>): List<PersonOption> =
        PersonCatalog.ALL.map { bundled(it) } + customPeople.map { custom(it) }

    fun resolve(key: String, customPeople: List<com.akshysasi.daylog.data.CustomPerson>): PersonOption? =
        PersonCatalog.byId(key)?.let { bundled(it) }
            ?: customPeople.firstOrNull { it.personKey == key }?.let { custom(it) }

    fun search(options: List<PersonOption>, query: String): List<PersonOption> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return options
        return options.filter { option ->
            listOf(option.name, option.subtitle, option.summary, option.admiration ?: "")
                .any { it.contains(trimmed, ignoreCase = true) }
        }
    }
}
