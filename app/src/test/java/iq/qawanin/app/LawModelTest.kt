package iq.qawanin.app

import iq.qawanin.app.data.Article
import iq.qawanin.app.data.Law
import iq.qawanin.app.data.LawCatalog
import iq.qawanin.app.data.LawSection
import iq.qawanin.app.data.LawState
import iq.qawanin.app.data.parseLaw
import iq.qawanin.app.data.stateFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LawModelTest {
    private val law =
        Law(
            id = "constitution",
            title = "الدستور",
            number = "",
            year = "2005",
            sourceUrl = "https://example.invalid",
            sourceName = "مصدر",
            retrievedAt = "2026-12-31",
            amendmentsNote = "",
            gazette = "",
            totalArticles = 3,
            sections =
                listOf(
                    LawSection("الباب الأول", listOf(Article(1, "نص أول"), Article(2, "نص ثانٍ"))),
                    LawSection("الباب الثاني", listOf(Article(3, "نص ثالث"))),
                ),
        )

    @Test
    fun flattenKeepsOrderAndPositionsAcrossSections() {
        val flat = law.allArticles
        assertEquals(listOf(1, 2, 3), flat.map { it.article.number })
        assertEquals(listOf(1, 2, 3), flat.map { it.position })
        assertEquals("الباب الثاني", flat[2].sectionTitle)
    }

    @Test
    fun neighborsRespectBoundaries() {
        val (prevFirst, nextFirst) = law.neighbors(1)
        assertNull(prevFirst)
        assertEquals(2, nextFirst?.article?.number)
        val (prevLast, nextLast) = law.neighbors(3)
        assertEquals(2, prevLast?.article?.number)
        assertNull(nextLast)
        val (prevMid, nextMid) = law.neighbors(2)
        assertEquals(1, prevMid?.article?.number)
        assertEquals(3, nextMid?.article?.number)
    }

    @Test
    fun findByNumberAndMissingNumber() {
        assertEquals(2, law.findByNumber(2)?.position)
        assertNull(law.findByNumber(999))
    }

    @Test
    fun catalogHasSixHomeLawsAndJaafariSeparate() {
        assertEquals(6, LawCatalog.homeLaws.size)
        assertEquals(
            listOf(
                "constitution",
                "civil-code",
                "penal-code",
                "civil-procedure",
                "criminal-procedure",
                "personal-status",
            ),
            LawCatalog.homeLaws.map { it.id },
        )
        assertTrue(LawCatalog.homeLaws.none { it.id == "jaafari-code" })
        assertEquals("jaafari-code", LawCatalog.jaafari.id)
    }

    @Test
    fun missingLawYieldsHonestMissingState() {
        val meta = LawCatalog.homeLaws.first { it.id == "civil-code" }
        val state = stateFor(meta, emptyMap())
        assertTrue(state is LawState.Missing)
        val loaded = stateFor(LawCatalog.homeLaws[0], mapOf("constitution" to law))
        assertTrue(loaded is LawState.Loaded)
    }

    @Test
    fun parseLawReadsContractJson() {
        val json =
            """
            {"id":"penal-code","title":"قانون العقوبات","number":"111","year":"1969",
             "sourceUrl":"https://example.invalid","sourceName":"قاعدة التشريعات العراقية",
             "retrievedAt":"2026-12-31","amendmentsNote":"معدل","gazette":"الوقائع العراقية",
             "totalArticles":2,
             "sections":[{"title":"الباب الأول","articles":[
               {"number":1,"text":"نص \"مقتبس\" وسطر\nجديد","status":"سارية","footnotes":[]},
               {"number":2,"text":"نص ثانٍ","status":"ملغاة","footnotes":["ألغيت بقانون لاحق","هامش ثانٍ"]}
             ]}]}
        """
                .trimIndent()
        val parsed = parseLaw(json)
        assertEquals("penal-code", parsed?.id)
        assertEquals("111", parsed?.number)
        assertEquals(2, parsed?.allArticles?.size)
        assertEquals("ملغاة", parsed?.allArticles?.get(1)?.article?.status)
        // الهوامش قائمة في البيانات الحقيقية ويجب أن تصل لشاشة المادة
        assertEquals(
            "ألغيت بقانون لاحق\nهامش ثانٍ",
            parsed?.allArticles?.get(1)?.article?.footnotes,
        )
        assertEquals("", parsed?.allArticles?.get(0)?.article?.footnotes)
        assertTrue(parsed!!.allArticles[0].article.text.contains("مقتبس"))
    }

    @Test
    fun parseLawRejectsBrokenOrEmptyData() {
        assertNull(parseLaw("ليس JSON"))
        assertNull(parseLaw("""{"id":"x","title":"t","sections":[]}"""))
        assertNull(
            parseLaw("""{"id":"x","title":"t","sections":[{"title":"باب","articles":[]}]}""")
        )
    }

    @Test
    fun parseLawReadsNumericNumberAndYear() {
        // البيانات الحقيقية تحمل رقم القانون وسنته عددين لا نصين
        val json =
            """{"id":"penal-code","title":"قانون العقوبات","number":111,"year":1969,"sections":[{"title":"باب","articles":[{"number":1,"text":"نص"}]}]}"""
        val parsed = parseLaw(json)
        assertEquals("111", parsed?.number)
        assertEquals("1969", parsed?.year)
        assertEquals("رقم 111 لسنة 1969", parsed?.numberYearLine)
    }

    @Test
    fun parseLawStillAcceptsStringFootnotesAndReadsOfficialUrl() {
        val json =
            """{"id":"x","title":"t","officialUrl":"https://example.invalid/official","totalArticles":5,"sections":[{"title":"باب","articles":[{"number":1,"text":"نص","footnotes":"هامش نصي"}]}]}"""
        val parsed = parseLaw(json)
        assertEquals("هامش نصي", parsed?.allArticles?.first()?.article?.footnotes)
        assertEquals("https://example.invalid/official", parsed?.officialUrl)
        // العدد الفعلي 1 مقابل 5 معلنة = نقص صريح لا عرض كامل
        assertTrue(parsed!!.isIncomplete)
        assertTrue(parsed.incompleteWarning.contains("ناقص"))
    }

    @Test
    fun completeLawIsNotIncomplete() {
        assertTrue(!law.copy(totalArticles = 3).isIncomplete)
    }
}
