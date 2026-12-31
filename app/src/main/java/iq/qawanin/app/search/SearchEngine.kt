package iq.qawanin.app.search

import iq.qawanin.app.data.FlatArticle
import iq.qawanin.app.data.Law

data class SearchHit(
    val law: Law,
    val flat: FlatArticle,
    val score: Double,
    val matchedTokens: Int,
    val totalTokens: Int,
) {
    /** نسبة كلمات الاستعلام الموجودة في المادة (0..1). */
    val coverage: Double
        get() = if (totalTokens == 0) 0.0 else matchedTokens.toDouble() / totalTokens
}

/**
 * بحث محلي في النصوص المضمّنة فقط، بتطبيع عربي. استعلام رقمي خالص = بحث برقم المادة. غير ذلك:
 * مطابقة كلمات وعبارة.
 */
object SearchEngine {

    private val explicitNumber = Regex("""(?:^| )(?:الماده|ماده)\s*(?:رقم\s*)?([0-9]+)(?: |$)""")
    private val bareNumber = Regex("""^(?:رقم )?([0-9]+)(?: مكرر(?:ا)?)?$""")
    private val lawTerms =
        linkedMapOf(
            "jaafari-code" to listOf("الجعفريه", "الجعفري", "المدونه"),
            "personal-status" to listOf("الاحوال الشخصيه", "الاحوال"),
            "criminal-procedure" to
                listOf("اصول المحاكمات الجزاييه", "المحاكمات الجزاييه", "الاصول الجزاييه"),
            "civil-procedure" to listOf("المرافعات المدنيه", "المرافعات"),
            "penal-code" to listOf("العقوبات", "عقوبات"),
            "civil-code" to listOf("القانون المدني", "قانون مدني", "المدني", "مدني"),
            "constitution" to listOf("الدستور", "دستور"),
        )

    fun mentionedLaw(query: String): String? {
        val text = " ${ArabicText.normalize(query)} "
        return lawTerms.entries
            .firstOrNull { (_, terms) ->
                terms.any { " $it " in text || " ب$it " in text || " ل$it " in text }
            }
            ?.key
    }

    fun requestedNumber(query: String): Int? {
        val text = ArabicText.normalize(query)
        return (explicitNumber.find(text) ?: bareNumber.matchEntire(text))
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
    }

    /** كلمات استفهام/ربط لا تحمل معنى قانونياً؛ تُستبعد من مطابقة السؤال. */
    private val stopWords =
        setOf(
            "في",
            "من",
            "علي",
            "الى",
            "عن",
            "ان",
            "ما",
            "ماذا",
            "شنو",
            "شو",
            "هو",
            "هي",
            "هل",
            "كيف",
            "متى",
            "اين",
            "لماذا",
            "ليش",
            "كان",
            "يكون",
            "هذا",
            "هذه",
            "ذلك",
            "التي",
            "الذي",
            "او",
            "ام",
            "لا",
            "لم",
            "لن",
            "قد",
            "لقد",
            "عند",
            "لدى",
            "بين",
            "غير",
            "كل",
            "اي",
            "بعد",
            "قبل",
            "حتى",
            "اذا",
            "لو",
            "مع",
            "ضد",
            "نحو",
            "الماده",
            "ماده",
            "نص",
            "قانون",
            "القانون",
            "حكم",
            "احكام",
        )

    fun contentTokens(query: String): List<String> {
        val all = ArabicText.tokens(query).filter { !it.all { ch -> ch.isDigit() } }
        val content = all.filter { it !in stopWords && it.length > 1 }
        // تجريد «ال» التعريف: «السرقة» في السؤال تطابق «سرقة» في النص
        return content
            .ifEmpty { all }
            .map { token ->
                if (token.length > 4 && token.startsWith("ال")) token.drop(2) else token
            }
    }

    fun search(query: String, laws: List<Law>, limit: Int = 40): List<SearchHit> {
        val trimmed = query.trim().take(2000)
        if (limit <= 0 || trimmed.isBlank()) return emptyList()

        requestedNumber(trimmed)?.let { number ->
            val id = mentionedLaw(trimmed)
            val repeated = ArabicText.normalize(trimmed).contains("مكرر")
            return laws
                .filter { id == null || it.id == id }
                .mapNotNull { law ->
                    law.findByNumber(number)
                        ?.takeIf { !repeated || "مكرر" in it.article.text }
                        ?.let { SearchHit(law, it, 100.0, 1, 1) }
                }
                .take(limit)
        }

        val tokens = contentTokens(trimmed).distinct().take(48)
        if (tokens.isEmpty()) return emptyList()
        val phrase = ArabicText.normalize(trimmed)

        val hits = ArrayList<SearchHit>()
        for (law in laws) {
            val lawTitleNorm = ArabicText.normalize(law.title)
            val index = law.searchIndex
            for ((i, flat) in law.allArticles.withIndex()) {
                val (textNorm, sectionNorm) = index[i]
                var matched = 0
                var score = 0.0
                for (token in tokens) {
                    val inText = countOccurrences(textNorm, token)
                    val inSection = sectionNorm.contains(token)
                    val inTitle = lawTitleNorm.contains(token)
                    if (inText > 0 || inSection || inTitle) {
                        matched++
                        score += 1.0 + minOf(inText, 5) * 0.15
                        if (inSection) score += 0.4
                        if (inTitle) score += 0.3
                    }
                }
                if (matched == 0) continue
                if (flat.article.status == "ملغاة") score -= 2.5
                if (phrase.length > 3 && textNorm.contains(phrase)) score += 3.0
                // تغطية أعلى تتقدم على تكرار كلمة واحدة
                score += (matched.toDouble() / tokens.size) * 2.0
                // المادة العامة المختصرة تتقدم على الطويلة المشددة عند تساوي التغطية
                // (مثال: عقوبة السرقة العامة قبل صورها المشددة الطويلة)
                score += 600.0 / (300 + flat.article.text.length)
                hits.add(SearchHit(law, flat, score, matched, tokens.size))
            }
        }
        return hits
            .sortedWith(
                compareByDescending<SearchHit> { it.coverage }
                    .thenByDescending { it.score }
                    .thenBy { it.law.id }
                    .thenBy { it.flat.position }
            )
            .take(limit)
    }

    fun searchInLaw(query: String, law: Law, limit: Int = 60): List<SearchHit> =
        search(query, listOf(law), limit)

    private fun countOccurrences(haystack: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var count = 0
        var idx = haystack.indexOf(needle)
        while (idx >= 0 && count < 5) {
            count++
            idx = haystack.indexOf(needle, idx + needle.length)
        }
        return count
    }
}
