package iq.qawanin.app

import iq.qawanin.app.assistant.AssistantEngine
import iq.qawanin.app.data.*
import iq.qawanin.app.search.SearchEngine
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CorpusTest {
    private companion object {
        val corpus by lazy {
            LawCatalog.all.associate { meta ->
                val text = File("src/main/assets/laws/${meta.id}.json").readText()
                meta.id to requireNotNull(parseLaw(text))
            }
        }
    }

    private fun article(id: String, n: Int) = corpus.getValue(id).findByNumber(n)!!.article

    @Test
    fun corpusIsNumberedAndQualified() {
        val all = corpus.values.flatMap { it.allArticles }.map { it.article }
        assertEquals(3162, all.size)
        assertEquals(189, all.count { it.status == "ملغاة" })
        assertEquals(49, all.count { it.needsReview })
        assertTrue(all.all { !it.needsReview || it.reviewNote.isNotBlank() })
        assertTrue(all.all { it.status != "ملغاة" || it.footnotes.isNotBlank() })
        corpus.forEach { (id, law) ->
            assertEquals(id, law.id)
            assertFalse(id, law.isIncomplete)
            assertEquals((1..law.totalArticles).toList(), law.allArticles.map { it.article.number })
            law.allArticles.forEach { flat ->
                val lines = flat.article.text.lines().filter { it.isNotBlank() }
                assertFalse(
                    "$id ${flat.position}",
                    lines.zipWithNext().any { it.first == it.second && it.first.length > 15 },
                )
            }
        }
    }

    @Test
    fun proofreadingPreservesWordBoundariesAndPunctuation() {
        assertTrue(article("civil-code", 795).text.contains("إن كان الزرع"))
        assertTrue(article("civil-code", 803).text.contains("أوان حصاده"))
        assertTrue(article("civil-code", 1377).text.contains("الامتيازان"))
        assertTrue(article("penal-code", 440).text.contains("كسر باب"))
        assertTrue(article("jaafari-code", 305).text.contains("نصيبه الأعلى"))
        assertTrue(article("criminal-procedure", 303).text.contains("ما سبق أن حكم"))
        assertTrue(article("civil-procedure", 200).text.contains("طلب إعادة المحاكمة"))
        corpus.values.flatMap { it.allArticles }.forEach {
            val text = it.article.text
            assertEquals(text.count { ch -> ch == '(' }, text.count { ch -> ch == ')' })
            assertFalse(text.contains("ًً") || text.contains("ّّ") || text.contains("�"))
        }
    }

    @Test
    fun duplicateNumberAndPlaceholderDoNotPassOnCountAlone() {
        fun bad(a: Article) =
            Law(
                "sample",
                "نص",
                totalArticles = 2,
                sections = listOf(LawSection("أحكام", listOf(Article(1, "أول"), a))),
            )
        assertTrue(bad(Article(1, "ثان")).isIncomplete)
        assertTrue(bad(Article(3, "ثان")).isIncomplete)
        assertTrue(bad(Article(2, "غير واردة في النص")).isIncomplete)
        assertTrue(bad(Article(2, "  ")).isIncomplete)
        assertFalse(bad(Article(2, "ثان")).isIncomplete)
        val json = File("src/main/assets/laws/constitution.json").readText()
        assertNull(parseLaw(json.replaceFirst("{", "{\"id\":\"bad\",")))
        assertNull(parseLaw(json.dropLast(8)))
    }

    @Test
    fun correctedCivilProvisionsRetainProvenance() {
        val civil = corpus.getValue("civil-code")
        assertTrue(article("civil-code", 29).text.contains("معاهدة"))
        assertTrue(article("civil-code", 512).text.contains("خيار الشرط"))
        assertTrue(article("civil-code", 513).text.contains("تلف المبيع"))
        assertTrue(article("civil-code", 1125).text.contains("منقولان"))
        for (n in listOf(29, 512, 513, 1125)) {
            val a = article("civil-code", n)
            assertTrue(a.needsReview)
            val copy = civil.articleCopy(a)
            assertTrue(
                copy.contains(a.reviewNote) && copy.contains(a.status) && copy.contains(a.text)
            )
        }
        assertTrue(article("civil-code", 1220).text.contains("رابعاً"))
        assertTrue(article("penal-code", 169).text.startsWith("يعاقب بالسجن"))
        assertTrue(article("jaafari-code", 127).text.contains("فالقول قول"))
    }

    @Test
    fun referencesStayWithTheirProvisions() {
        for ((id, n, mark) in
            listOf(
                Triple("penal-code", 25, "(١-١)"),
                Triple("penal-code", 210, "(٦٧)"),
                Triple("civil-code", 1072, "(٧-١)"),
                Triple("criminal-procedure", 218, "(٩٦)"),
                Triple("personal-status", 14, "(٩-١)"),
                Triple("personal-status", 31, "(١٥-١)"),
                Triple("personal-status", 87, "(٣٢-١)"),
                Triple("personal-status", 90, "(٣٤-١)"),
            )) assertTrue("$id $n", article(id, n).footnotes.contains(mark))
    }

    @Test
    fun typedArticleReferencesResolveWithoutCrossingLaws() {
        val laws = corpus.values.toList()
        for (num in listOf("٤٤٦", "446", "۴۴۶")) {
            val hit = SearchEngine.search("المادّة $num من قانون العقوبات", laws).single()
            assertEquals("penal-code", hit.law.id)
            assertEquals(446, hit.flat.article.number)
        }
        for ((id, law) in corpus) {
            val hit = SearchEngine.search("المادة رقم (١) من ${law.title}", laws).single()
            assertEquals(id, hit.law.id)
        }
        assertEquals(7, SearchEngine.search("١", laws).size)
        assertTrue(SearchEngine.search("المادة ٥١٣ من قانون العقوبات", laws).isEmpty())
        assertEquals(1355, SearchEngine.search("١٣٥٥ مكرر", laws).single().flat.article.number)
    }

    @Test
    fun ambiguousReferencesAndGapsAreNotSentAsAnswers() {
        val answer = AssistantEngine.answer("المادة ٤٤٦", corpus.values.toList())
        assertTrue(answer is AssistantEngine.Answer.MultipleLaws)
        val hit =
            SearchEngine.search("المادة ٤٤٦ من قانون العقوبات", corpus.values.toList()).single()
        val broken = hit.copy(law = hit.law.copy(totalArticles = 999))
        assertFalse(
            AssistantEngine.explanationPrompt("اشرحها", listOf(broken))
                .contains(broken.flat.article.text)
        )
        assertNull(AssistantEngine.verifyExplanation("شرح بلا مرجع", listOf(broken)))
    }

    @Test
    fun disputedTextStaysOutOfExplanation() {
        val hits = SearchEngine.search("المادة ٥١٣ من القانون المدني", corpus.values.toList())
        assertFalse(
            AssistantEngine.explanationPrompt("اشرحها", hits)
                .contains(hits.single().flat.article.text)
        )
        assertNull(AssistantEngine.verifyExplanation("حكم المادة ٥١٣", hits))
    }
}
