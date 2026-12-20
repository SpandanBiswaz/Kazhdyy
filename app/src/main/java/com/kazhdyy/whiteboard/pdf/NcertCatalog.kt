package com.kazhdyy.whiteboard.pdf

enum class NcertSubject(val label: String) {
    MATHEMATICS("Mathematics"),
    SCIENCE("Science"),
    SOCIAL_SCIENCE("Social Science"),
}

data class NcertChapter(
    val code: String,
    val subject: NcertSubject,
    val chapterNumber: Int,
    val title: String,
    val subtitle: String = "",
) {
    val downloadUrl: String
        get() = "https://ncert.nic.in/textbook/pdf/$code.pdf"
}

object NcertCatalog {

    val chapters: List<NcertChapter> = listOf(
        // Class 10 Mathematics (jemh1)
        NcertChapter("jemh101", NcertSubject.MATHEMATICS, 1, "Real Numbers"),
        NcertChapter("jemh102", NcertSubject.MATHEMATICS, 2, "Polynomials"),
        NcertChapter("jemh103", NcertSubject.MATHEMATICS, 3, "Pair of Linear Equations in Two Variables"),
        NcertChapter("jemh104", NcertSubject.MATHEMATICS, 4, "Quadratic Equations"),
        NcertChapter("jemh105", NcertSubject.MATHEMATICS, 5, "Arithmetic Progressions"),
        NcertChapter("jemh106", NcertSubject.MATHEMATICS, 6, "Triangles"),
        NcertChapter("jemh107", NcertSubject.MATHEMATICS, 7, "Coordinate Geometry"),
        NcertChapter("jemh108", NcertSubject.MATHEMATICS, 8, "Introduction to Trigonometry"),
        NcertChapter("jemh109", NcertSubject.MATHEMATICS, 9, "Some Applications of Trigonometry"),
        NcertChapter("jemh110", NcertSubject.MATHEMATICS, 10, "Circles"),
        NcertChapter("jemh111", NcertSubject.MATHEMATICS, 11, "Areas Related to Circles"),
        NcertChapter("jemh112", NcertSubject.MATHEMATICS, 12, "Surface Areas and Volumes"),
        NcertChapter("jemh113", NcertSubject.MATHEMATICS, 13, "Statistics"),
        NcertChapter("jemh114", NcertSubject.MATHEMATICS, 14, "Probability"),

        // Class 10 Science (jesc1)
        NcertChapter("jesc101", NcertSubject.SCIENCE, 1, "Chemical Reactions and Equations"),
        NcertChapter("jesc102", NcertSubject.SCIENCE, 2, "Acids, Bases and Salts"),
        NcertChapter("jesc103", NcertSubject.SCIENCE, 3, "Metals and Non-metals"),
        NcertChapter("jesc104", NcertSubject.SCIENCE, 4, "Carbon and its Compounds"),
        NcertChapter("jesc105", NcertSubject.SCIENCE, 5, "Life Processes"),
        NcertChapter("jesc106", NcertSubject.SCIENCE, 6, "Control and Coordination"),
        NcertChapter("jesc107", NcertSubject.SCIENCE, 7, "How do Organisms Reproduce?"),
        NcertChapter("jesc108", NcertSubject.SCIENCE, 8, "Heredity"),
        NcertChapter("jesc109", NcertSubject.SCIENCE, 9, "Light – Reflection and Refraction"),
        NcertChapter("jesc110", NcertSubject.SCIENCE, 10, "The Human Eye and the Colourful World"),
        NcertChapter("jesc111", NcertSubject.SCIENCE, 11, "Electricity"),
        NcertChapter("jesc112", NcertSubject.SCIENCE, 12, "Magnetic Effects of Electric Current"),
        NcertChapter("jesc113", NcertSubject.SCIENCE, 13, "Our Environment"),

        // Class 10 Social Science (jess1 Geography, jess2 Economics, jess3 History, jess4 Civics)
        // History
        NcertChapter("jess301", NcertSubject.SOCIAL_SCIENCE, 1, "The Rise of Nationalism in Europe", "History"),
        NcertChapter("jess302", NcertSubject.SOCIAL_SCIENCE, 2, "Nationalism in India", "History"),
        NcertChapter("jess303", NcertSubject.SOCIAL_SCIENCE, 3, "The Making of a Global World", "History"),
        NcertChapter("jess304", NcertSubject.SOCIAL_SCIENCE, 4, "The Age of Industrialisation", "History"),
        NcertChapter("jess305", NcertSubject.SOCIAL_SCIENCE, 5, "Print Culture and the Modern World", "History"),
        // Geography
        NcertChapter("jess101", NcertSubject.SOCIAL_SCIENCE, 1, "Resources and Development", "Geography"),
        NcertChapter("jess102", NcertSubject.SOCIAL_SCIENCE, 2, "Forest and Wildlife Resources", "Geography"),
        NcertChapter("jess103", NcertSubject.SOCIAL_SCIENCE, 3, "Water Resources", "Geography"),
        NcertChapter("jess104", NcertSubject.SOCIAL_SCIENCE, 4, "Agriculture", "Geography"),
        NcertChapter("jess105", NcertSubject.SOCIAL_SCIENCE, 5, "Minerals and Energy Resources", "Geography"),
        NcertChapter("jess106", NcertSubject.SOCIAL_SCIENCE, 6, "Manufacturing Industries", "Geography"),
        NcertChapter("jess107", NcertSubject.SOCIAL_SCIENCE, 7, "Lifelines of National Economy", "Geography"),
        // Civics (Political Science)
        NcertChapter("jess401", NcertSubject.SOCIAL_SCIENCE, 1, "Power-sharing", "Civics"),
        NcertChapter("jess402", NcertSubject.SOCIAL_SCIENCE, 2, "Federalism", "Civics"),
        NcertChapter("jess403", NcertSubject.SOCIAL_SCIENCE, 3, "Gender, Religion and Caste", "Civics"),
        NcertChapter("jess404", NcertSubject.SOCIAL_SCIENCE, 4, "Political Parties", "Civics"),
        NcertChapter("jess405", NcertSubject.SOCIAL_SCIENCE, 5, "Outcomes of Democracy", "Civics"),
        NcertChapter("jess406", NcertSubject.SOCIAL_SCIENCE, 6, "Challenges to Democracy", "Civics"),
        // Economics
        NcertChapter("jess201", NcertSubject.SOCIAL_SCIENCE, 1, "Development", "Economics"),
        NcertChapter("jess202", NcertSubject.SOCIAL_SCIENCE, 2, "Sectors of the Indian Economy", "Economics"),
        NcertChapter("jess203", NcertSubject.SOCIAL_SCIENCE, 3, "Money and Credit", "Economics"),
        NcertChapter("jess204", NcertSubject.SOCIAL_SCIENCE, 4, "Globalisation and the Indian Economy", "Economics"),
        NcertChapter("jess205", NcertSubject.SOCIAL_SCIENCE, 5, "Consumer Rights", "Economics"),
    )

    fun chaptersFor(subject: NcertSubject): List<NcertChapter> =
        chapters.filter { it.subject == subject }
}
