package iq.qawanin.app.data

/** عقد البيانات الثابت: assets/laws/<id>.json — انظر README في جذر المشروع. */
data class Article(
    val number: Int,
    val text: String,
    val status: String = "",
    val footnotes: String = "",
    val reviewNote: String = "",
) {
    val needsReview
        get() = status.isNotEmpty() && status != "سارية" && status != "ملغاة"

    val statusLabel
        get() = if (status == "سارية") "سارية بحسب المصدر" else status
}

data class LawSection(val title: String, val articles: List<Article>)

/** مادة ضمن تسلسل القانون الكامل، مع موقعها (1-based) لعرض «المادة س من المجموع». */
data class FlatArticle(
    val sectionIndex: Int,
    val sectionTitle: String,
    val article: Article,
    val position: Int,
)

data class Law(
    val id: String,
    val title: String,
    val number: String = "",
    val year: String = "",
    val sourceUrl: String = "",
    val officialUrl: String = "",
    val sourceName: String = "",
    val retrievedAt: String = "",
    val amendmentsNote: String = "",
    val gazette: String = "",
    val totalArticles: Int = 0,
    val sections: List<LawSection> = emptyList(),
    val preamble: String = "",
    val closingText: String = "",
) {
    val allArticles: List<FlatArticle> by lazy {
        val out = ArrayList<FlatArticle>()
        var pos = 0
        sections.forEachIndexed { sIdx, section ->
            section.articles.forEach { article ->
                pos++
                out.add(FlatArticle(sIdx, section.title, article, pos))
            }
        }
        out
    }

    val articleCount: Int
        get() = allArticles.size

    // An ordinary count cannot detect a repeated number, an out-of-order entry,
    // or a placeholder occupying the slot of a missing article.
    val isIncomplete: Boolean by lazy {
        (totalArticles > 0 && totalArticles != articleCount) ||
            allArticles.withIndex().any { (i, flat) ->
                val a = flat.article
                a.number != i + 1 ||
                    a.text.isBlank() ||
                    a.status == "غير واردة في المصدر" ||
                    a.text.contains("حجبناه") ||
                    a.text.startsWith("غير واردة في النص")
            }
    }
    val incompleteWarning: String
        get() =
            if (isIncomplete)
                "النص ناقص أو ترقيم المواد غير متسلسل. راجع الوقائع العراقية قبل الاعتماد عليه."
            else ""

    // Bound the lifetime of the search index to the immutable law snapshot.
    internal val searchIndex by lazy {
        val titles = sections.map { iq.qawanin.app.search.ArabicText.normalize(it.title) }
        allArticles.map {
            iq.qawanin.app.search.ArabicText.normalize(it.article.text) to titles[it.sectionIndex]
        }
    }

    fun articleAt(position: Int): FlatArticle? = allArticles.getOrNull(position - 1)

    /** (السابق، التالي) ضمن تسلسل القانون كاملاً؛ null عند الطرفين. */
    fun neighbors(position: Int): Pair<FlatArticle?, FlatArticle?> =
        articleAt(position - 1) to articleAt(position + 1)

    fun findByNumber(number: Int): FlatArticle? =
        articleAt(number)?.takeIf { it.article.number == number }
            ?: allArticles.firstOrNull { it.article.number == number }

    /** سطر تعريفي مثل «رقم 111 لسنة 1969» إن توفرت البيانات. */
    val numberYearLine: String
        get() =
            when {
                number.isNotBlank() && year.isNotBlank() -> "رقم $number لسنة $year"
                year.isNotBlank() -> "لسنة $year"
                number.isNotBlank() -> "رقم $number"
                else -> ""
            }
}

data class LawMeta(val id: String, val displayName: String, val subtitle: String)

object LawCatalog {
    /** القوانين الستة في الرئيسية، بترتيب المعاينة المعتمدة. الدستور واحد منها. */
    val homeLaws: List<LawMeta> =
        listOf(
            LawMeta("constitution", "الدستور", "دستور جمهورية العراق لسنة 2005"),
            LawMeta("civil-code", "القانون المدني", "رقم 40 لسنة 1951 المعدل"),
            LawMeta("penal-code", "قانون العقوبات", "رقم 111 لسنة 1969 المعدل"),
            LawMeta("civil-procedure", "قانون المرافعات المدنية", "رقم 83 لسنة 1969 المعدل"),
            LawMeta(
                "criminal-procedure",
                "قانون أصول المحاكمات الجزائية",
                "رقم 23 لسنة 1971 المعدل",
            ),
            LawMeta("personal-status", "قانون الأحوال الشخصية", "رقم 188 لسنة 1959 المعدل"),
        )

    /** المدونة الجعفرية: مجموعة منفصلة مشروطة داخل الأحوال الشخصية، ليست قانوناً سابعاً. */
    val jaafari: LawMeta =
        LawMeta("jaafari-code", "المدونة الجعفرية", "مجموعة مستقلة مشروطة ضمن الأحوال الشخصية")

    val all: List<LawMeta> = homeLaws + jaafari

    fun meta(id: String): LawMeta? = all.firstOrNull { it.id == id }
}

sealed interface LawState {
    val meta: LawMeta

    data class Loaded(override val meta: LawMeta, val law: Law) : LawState

    /** ملف القانون غائب أو ناقص: تظهر البطاقة بحالة صادقة ولا ينهار التطبيق. */
    data class Missing(override val meta: LawMeta) : LawState
}

fun stateFor(meta: LawMeta, laws: Map<String, Law>): LawState {
    val law = laws[meta.id]
    return if (law != null && law.articleCount > 0) LawState.Loaded(meta, law)
    else LawState.Missing(meta)
}

/**
 * يقرأ JSON بعقد البيانات. يرجع null عند أي خلل أو فراغ (لا أقسام/لا مواد) حتى يظهر القانون بحالة
 * «النص قيد الإعداد» بدل الانهيار أو عرض نص ناقص كأنه كامل.
 */
fun parseLaw(json: String): Law? {
    val root =
        try {
            JsonParser(json).parse() as? Map<*, *> ?: return null
        } catch (e: Exception) {
            return null
        } catch (e: StackOverflowError) {
            return null
        }
    // رقم القانون وسنته قد يأتيان عددين في JSON الحقيقي لا نصين
    fun str(key: String): String =
        when (val v = root[key]) {
            is String -> v.trim()
            is Number -> if (v.toDouble() % 1.0 == 0.0) v.toLong().toString() else v.toString()
            else -> ""
        }
    fun int(key: String): Int =
        when (val v = root[key]) {
            is Number -> v.toString().toIntOrNull() ?: 0
            is String -> v.trim().toIntOrNull() ?: 0
            else -> 0
        }
    val id = str("id")
    val title = str("title")
    if (id.isBlank() || title.isBlank()) return null

    val rawSections = root["sections"] as? List<*> ?: return null
    val sections = ArrayList<LawSection>()
    for (rawSection in rawSections) {
        val section = rawSection as? Map<*, *> ?: return null
        val sectionTitle = (section["title"] as? String)?.trim().orEmpty()
        val rawArticles = section["articles"] as? List<*> ?: return null
        val articles = ArrayList<Article>()
        for (rawArticle in rawArticles) {
            val a = rawArticle as? Map<*, *> ?: return null
            val number =
                when (val v = a["number"]) {
                    is Number -> v.toString().toIntOrNull()
                    is String -> v.trim().toIntOrNull()
                    else -> null
                } ?: return null
            val text = (a["text"] as? String)?.trim().orEmpty()
            if (number <= 0 || text.isBlank()) return null
            articles.add(
                Article(
                    number = number,
                    text = text,
                    reviewNote = (a["reviewNote"] as? String)?.trim().orEmpty(),
                    status = (a["status"] as? String)?.trim().orEmpty(),
                    // البيانات الحقيقية تحمل الهوامش قائمة؛ نقبل النص أيضاً للتوافق
                    footnotes =
                        when (val f = a["footnotes"]) {
                            is List<*> ->
                                f.filterIsInstance<String>()
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .joinToString("\n")
                            is String -> f.trim()
                            else -> ""
                        },
                )
            )
        }
        if (articles.isEmpty()) return null
        else {
            sections.add(LawSection(sectionTitle.ifBlank { "مواد القانون" }, articles))
        }
    }
    if (sections.isEmpty()) return null

    return Law(
        id = id,
        title = title,
        number = str("number"),
        year = str("year"),
        sourceUrl = str("sourceUrl"),
        officialUrl = str("officialUrl"),
        sourceName = str("sourceName"),
        retrievedAt = str("retrievedAt"),
        amendmentsNote = str("amendmentsNote"),
        gazette = str("gazette"),
        totalArticles = int("totalArticles"),
        sections = sections,
        preamble = str("preamble"),
        closingText = str("closingText"),
    )
}

/** A copied excerpt must carry the same qualification as the article on screen. */
fun Law.articleCopy(article: Article): String = buildString {
    appendLine("المادة ${article.number} — $title $numberYearLine".trim())
    if (article.status.isNotBlank()) appendLine(article.statusLabel)
    if (isIncomplete) appendLine(incompleteWarning)
    if (article.reviewNote.isNotBlank()) appendLine("ملاحظة المحرّر — ${article.reviewNote}")
    appendLine(article.text)
    if (article.footnotes.isNotBlank()) appendLine("الهوامش والتعديلات\n${article.footnotes}")
    if (sourceName.isNotBlank()) appendLine(sourceName)
    if (gazette.isNotBlank()) appendLine(gazette)
    if (officialUrl.startsWith("https://")) append(officialUrl)
}
