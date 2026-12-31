package iq.qawanin.app

import iq.qawanin.app.assistant.AssistantEngine
import iq.qawanin.app.data.Article
import iq.qawanin.app.data.Law
import iq.qawanin.app.data.LawSection
import iq.qawanin.app.search.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {
    private fun law(id: String, title: String, vararg sections: LawSection) =
        Law(
            id = id,
            title = title,
            number = "1",
            year = "2000",
            sourceUrl = "",
            sourceName = "مصدر اختبار",
            retrievedAt = "",
            amendmentsNote = "",
            gazette = "",
            totalArticles = 0,
            sections = sections.toList(),
        )

    private val penal =
        law(
            "penal-code",
            "قانون العقوبات",
            LawSection(
                "الباب الأول",
                listOf(
                    Article(
                        1,
                        "لا عقاب على فعل أو امتناع إلا بناء على قانون ينص على تجريمه وقت اقترافه",
                    ),
                    Article(446, "يعاقب بالحبس مدة لا تزيد على ثلاث سنوات كل من ارتكب سرقة"),
                ),
            ),
        )
    private val personal =
        law(
            "personal-status",
            "قانون الأحوال الشخصية",
            LawSection(
                "الباب الأول",
                listOf(Article(1, "تسري أحكام هذا القانون على العراقيين في مسائل الأحوال الشخصية")),
            ),
        )
    private val jaafari =
        law(
            "jaafari-code",
            "المدونة الجعفرية",
            LawSection("أحكام عامة", listOf(Article(1, "نص عينة من المدونة الجعفرية المشروطة"))),
        )
    private val laws = listOf(penal, personal, jaafari)

    @Test
    fun wordSearchFindsArticleAcrossLaws() {
        val hits = SearchEngine.search("سرقة", laws)
        assertTrue(hits.isNotEmpty())
        assertEquals("penal-code", hits.first().law.id)
        assertEquals(446, hits.first().flat.article.number)
    }

    @Test
    fun searchIgnoresHamzaAndDiacriticsInQuery() {
        val hits = SearchEngine.search("الأحْوال الشَّخصية", laws)
        assertTrue(hits.isNotEmpty())
        assertEquals("personal-status", hits.first().law.id)
    }

    @Test
    fun numericQueryFindsArticleByNumberInEveryLaw() {
        val hits = SearchEngine.search("١", laws)
        // المادة 1 موجودة في القوانين الثلاثة، والجعفرية منفصلة لا تختلط
        assertEquals(
            setOf("penal-code", "personal-status", "jaafari-code"),
            hits.map { it.law.id }.toSet(),
        )
        assertTrue(hits.all { it.flat.article.number == 1 })
    }

    @Test
    fun searchInsideOneLawDoesNotLeakToOthers() {
        val hits = SearchEngine.searchInLaw("الأحوال", penal)
        assertTrue(hits.isEmpty())
    }

    @Test
    fun assistantAnswersFromEmbeddedText() {
        val answer = AssistantEngine.answer("شنو عقوبة السرقة؟", laws)
        assertTrue(answer is AssistantEngine.Answer.Found)
        val found = answer as AssistantEngine.Answer.Found
        assertEquals(446, found.hits.first().flat.article.number)
    }

    @Test
    fun conciseGeneralArticleBeatsLongAggravatedOne() {
        val longAggravated =
            Article(
                441,
                "يعاقب بالسجن المؤبد على السرقة التي تقع في ظروف مشددة كثيرة " +
                    "وتكون العقوبة أشد إذا وقعت السرقة ليلا أو بسلاح أو من شخصين فأكثر " +
                    "أو في محل مسكون أو معد للسكنى أو أحد ملحقاته أو محل معد للعبادة " +
                    "أو في محطة سكة حديد أو ميناء أو مطار أو غير ذلك من الظروف المشددة الكثيرة",
            )
        val general = Article(446, "يعاقب بالحبس على السرقة. ويجوز تبديل العقوبة بالغرامة")
        val lawWithBoth =
            law(
                "penal-code",
                "قانون العقوبات",
                LawSection("جريمة السرقة", listOf(longAggravated, general)),
            )
        val answer = AssistantEngine.answer("شنو عقوبة السرقة؟", listOf(lawWithBoth))
        assertTrue(answer is AssistantEngine.Answer.Found)
        assertEquals(446, (answer as AssistantEngine.Answer.Found).hits.first().flat.article.number)
    }

    @Test
    fun assistantAdmitsWhenNoTextMatches() {
        val answer = AssistantEngine.answer("شنو حكم السفر إلى المريخ بمركبة فضائية؟", laws)
        assertTrue(answer is AssistantEngine.Answer.NotFound)
    }

    @Test
    fun assistantFindsArticleByNumberMention() {
        val answer = AssistantEngine.answer("شنو نص المادة ٤٤٦؟", laws)
        assertTrue(answer is AssistantEngine.Answer.Found)
        assertEquals(446, (answer as AssistantEngine.Answer.Found).hits.first().flat.article.number)
    }

    @Test
    fun similarCasesIntentDetectedInWideForms() {
        for (q in
            listOf(
                "أعطني أحكاماً تمييزية مشابهة",
                "حكم مشابه لقضيتي",
                "قرار تمييزي عن السرقة",
                "أريد سوابق قضائية",
                "قرارات محكمة التمييز",
                "اجتهادات قضائية مشابهة",
            )) {
            assertTrue(q, AssistantEngine.answer(q, laws) is AssistantEngine.Answer.SimilarCases)
        }
        // سؤال عن الحكم القانوني نفسه لا يُحتجز كبوابة أحكام
        assertTrue(AssistantEngine.answer("شنو حكم السرقة؟", laws) is AssistantEngine.Answer.Found)
    }

    @Test
    fun repealedArticleIsDemotedBehindActiveMatch() {
        val mixed =
            law(
                "civil-code",
                "القانون المدني",
                LawSection(
                    "باب",
                    listOf(
                        Article(10, "التناقض سبق كلام موجب لبطلان الدعوى", status = "ملغاة"),
                        Article(
                            11,
                            "التناقض في الدعوى يمنع سماعها إلا بتصديق الخصم",
                            status = "سارية",
                        ),
                    ),
                ),
            )
        val answer = AssistantEngine.answer("التناقض في الدعوى", listOf(mixed))
        assertTrue(answer is AssistantEngine.Answer.Found)
        assertEquals(11, (answer as AssistantEngine.Answer.Found).hits.first().flat.article.number)
    }

    @Test
    fun explanationPromptCarriesStatusAndVerifyRejectsForeignArticle() {
        // The earlier two-entry fixture (1, 446) is deliberately incomplete. A valid
        // corpus is required for sending any text to the explanation service.
        val complete =
            requireNotNull(
                iq.qawanin.app.data.parseLaw(
                    java.io.File("src/main/assets/laws/penal-code.json").readText()
                )
            )
        val hit = SearchEngine.search("446", listOf(complete)).single()
        val repealedHit =
            hit.copy(
                flat =
                    hit.flat.copy(
                        article =
                            hit.flat.article.copy(status = "ملغاة", footnotes = "ألغيت لاحقاً")
                    )
            )
        val prompt = AssistantEngine.explanationPrompt("سؤال", listOf(repealedHit))
        assertTrue(prompt.contains("حالة المادة: ملغاة"))
        assertTrue(prompt.contains("ألغيت لاحقاً"))
        assertTrue(AssistantEngine.strictSystemPrompt().contains("ملغاة"))
        assertEquals(
            "المادة 446 تعاقب على السرقة",
            AssistantEngine.verifyExplanation("المادة 446 تعاقب على السرقة", listOf(hit)),
        )
        assertEquals(
            null,
            AssistantEngine.verifyExplanation("وكما في المادة 999 والمادة ٤٤٦", listOf(hit)),
        )
    }

    @Test
    fun contextFollowUpDetectionIsExplicitOnly() {
        assertTrue(AssistantEngine.isContextFollowUp("اشرح هذه المادة"))
        assertTrue(!AssistantEngine.isContextFollowUp("شنو عقوبة القتل؟"))
        assertTrue(!AssistantEngine.isContextFollowUp("أعطني أحكاماً مشابهة"))
        assertTrue(AssistantEngine.isContextFollowUp("اشرح لي هاي المادة"))
        assertTrue(AssistantEngine.isContextFollowUp("بسّطها وأعطني مثال"))
        assertTrue(AssistantEngine.isContextFollowUp("سوي هيج ورتّبها خطوات"))
        assertTrue(AssistantEngine.strictSystemPrompt().contains("كل القوانين المضمّنة"))
        assertTrue(AssistantEngine.strictSystemPrompt().contains("لا ترفض"))
    }

    @Test
    fun similarCasesMessageIsHonestAboutMissingData() {
        val msg = AssistantEngine.similarCasesMessage()
        assertTrue(msg.contains("ما عندي"))
        assertTrue(msg.contains("أحكام"))
    }
}
