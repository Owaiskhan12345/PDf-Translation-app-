package com.example.data.books

import com.example.data.model.BookSourceType
import com.example.data.model.ReaderBook

object BuiltInBooksProvider {
    val books: List<ReaderBook> = listOf(
        ReaderBook(
            id = "builtin_secret_garden",
            title = "The Secret Garden",
            author = "Frances Hodgson Burnett",
            category = "Classic Fiction",
            level = "Intermediate",
            description = "A young girl discovers a hidden, neglected garden behind high stone walls and brings it back to life.",
            sourceType = BookSourceType.BUILTIN,
            coverColorHex = 0xFF163A6B,
            pages = listOf(
                "Mary Lennox had never seen a garden quite like the one behind the ivy-covered wall. She stood quietly near the wooden door and breathed in the cool morning air.\n\nShe has a beautiful garden, thought Mary, filled with sleeping roses, silver mist, and patient earth waiting for spring. Even the quiet robin perched upon the mossy branch seemed to watch her with bright, curious eyes.",
                "Over the next several weeks, Mary returned every morning with small tools and a determined spirit. She cleared away dry weeds so the green shoots could reach the sunlight.\n\nHer hands grew warm from the soil, and her mind became calm and focused. Work that once felt difficult now brought her genuine joy and quiet confidence.",
                "One afternoon, Dickon arrived carrying a basket of fresh seeds. He spoke softly so he would not frighten the wild birds nesting near the stone fountain.\n\n\"If you treat the earth kindly,\" Dickon explained with a gentle smile, \"every tiny seed remembers how to bloom when the warm rain arrives.\"",
                "By the middle of May, delicate purple crocuses and golden daffodils brightened the winding gravel paths. What had been silent and forgotten was now alive with fragrance and color.\n\nColin sat in his wooden chair beneath the blossoming apple tree, amazed at how the fresh air restored his strength day by day.",
                "Learning a new language is much like tending a secret garden. Each unfamiliar word you discover is a seed planted in your memory.\n\nWith patience, curiosity, and daily practice, small efforts slowly grow into fluent understanding."
            )
        ),
        ReaderBook(
            id = "builtin_river_bank",
            title = "Along the River Bank",
            author = "Tariq Mahmood",
            category = "Short Stories",
            level = "Beginner – Intermediate",
            description = "A vivid story crafted to demonstrate how English words change meaning with context—from a river bank to a city bank.",
            sourceType = BookSourceType.BUILTIN,
            coverColorHex = 0xFF0284C7,
            pages = listOf(
                "Early in the morning, Amir walked down to the grassy bank of the Swat River. Clear mountain water rushed smoothly over smooth grey stones while mist floated above the pine trees.\n\nHe sat on the cool bank with his notebook open, watching fishermen prepare their wooden boats for the day.",
                "Before noon, Amir rode his bicycle into the town market. He needed to visit the national bank to deposit his father's monthly savings and check the exchange rate.\n\nInside the busy bank, polite clerks helped customers open accounts and review financial documents with careful accuracy.",
                "Later that evening, Amir met his teacher near the library steps. \"Notice how one English word can carry two completely different meanings,\" his teacher remarked.\n\n\"When you read carefully, the surrounding sentence guides your mind. The river bank holds water, while the city bank holds money.\"",
                "Amir also noticed words like light, fair, and spring inside his storybook. A feather is light, yet a lamp gives light in a dark room.\n\nA judge must be fair, while a spring fair brings neighbors together with books, music, and sweet fruit.",
                "That night, Amir underlined every interesting phrase in his notebook. By studying words inside real sentences rather than isolated lists, his English comprehension improved faster than ever before."
            )
        ),
        ReaderBook(
            id = "builtin_curious_mind",
            title = "Wonders of Everyday Science",
            author = "Dr. Sanaullah Khan",
            category = "Science & Nature",
            level = "Intermediate",
            description = "Accessible essays explaining light, gravity, memory, and renewable energy in clear everyday English.",
            sourceType = BookSourceType.BUILTIN,
            coverColorHex = 0xFF0D9488,
            pages = listOf(
                "Every morning when sunlight enters your bedroom window, it travels nearly one hundred and fifty million kilometers through empty space in just eight minutes.\n\nThough sunlight looks pure white to our eyes, it actually contains every color of the rainbow blended together in harmony.",
                "Inside the human brain, billions of tiny neurons form new connections whenever you read, listen, and practice a new skill.\n\nScientists call this remarkable ability neuroplasticity. It means that your mind continues growing stronger throughout your entire life whenever you challenge it with meaningful learning.",
                "Consider how modern solar panels capture invisible photons from the sky and convert them cleanly into electricity for schools, hospitals, and homes.\n\nClean energy protects mountain glaciers, keeps city air breathable, and empowers remote villages with reliable lighting for evening study.",
                "Water itself is one of nature's most resilient molecules. It evaporates from warm oceans, rises into cool clouds, falls as nourishing rain upon dry valleys, and returns patiently to the sea.\n\nProtecting clean rivers is therefore one of the wisest investments any community can make for future generations."
            )
        ),
        ReaderBook(
            id = "builtin_peshawar_traveler",
            title = "The Wise Traveler of Peshawar",
            author = "Nadia Afridi",
            category = "Cultural Stories",
            level = "Beginner",
            description = "An inspiring tale of hospitality, courage, and lifelong learning across historic mountain passes.",
            sourceType = BookSourceType.BUILTIN,
            coverColorHex = 0xFF1E3A8A,
            pages = listOf(
                "In the bustling old bazaar of Peshawar, a young student named Bilal worked beside his grandfather in a small bookshop filled with poetry, maps, and weathered manuscripts.\n\nTravelers from distant valleys often stopped by the shop to drink green tea and share stories about the places they had visited.",
                "One autumn afternoon, an elderly scholar stepped inside carrying a leather satchel. His cloak was dusty from a long journey, yet his voice was warm and clear.\n\n\"A single honest book,\" the scholar told Bilal, \"can carry a student farther than the fastest caravan.\"",
                "Bilal listened attentively and asked how he could master difficult foreign texts. The scholar smiled and pointed toward a brass lantern glowing beside the counter.\n\n\"Do not fear unfamiliar words,\" he advised. \"Pause, examine their meaning patiently, and speak them aloud until they become trusted friends.\"",
                "Years later, Bilal opened a community reading hall where young boys and girls gathered freely after school. Every shelf held stories in English, Urdu, and Pashto side by side, reminding students that knowledge belongs to everyone who seeks it."
            )
        ),
        ReaderBook(
            id = "builtin_academic_english",
            title = "Academic Reading Essentials",
            author = "Oxford Study Collective",
            category = "Academic & IELTS",
            level = "Advanced",
            description = "Structured reading passages designed to build university-level vocabulary, critical thinking, and fluency.",
            sourceType = BookSourceType.BUILTIN,
            coverColorHex = 0xFF334155,
            pages = listOf(
                "Effective reading comprehension requires active engagement rather than passive scanning. Skilled readers constantly evaluate evidence, recognize subtle transitions, and distinguish central arguments from supporting examples.\n\nWhen encountering specialized terminology, inferring meaning from context clues strengthens retention far more reliably than rote memorization.",
                "Urban planners around the world increasingly emphasize walkable neighborhoods and accessible public transit. Research demonstrates that communities designed around green parks and safe bicycle lanes foster stronger social cohesion and measurable improvements in public health.\n\nConversely, unchecked urban sprawl often amplifies traffic congestion and strains municipal infrastructure.",
                "Digital literacy has evolved well beyond basic computer operation. Today, students must verify the credibility of online sources, synthesize contrasting viewpoints, and communicate complex ideas with clarity and precision.\n\nDeveloping bilingual mastery—bridging English academic discourse with one's native heritage—positions learners to contribute meaningfully in global research and leadership."
            )
        )
    )
}
