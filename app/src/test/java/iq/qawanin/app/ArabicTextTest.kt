package iq.qawanin.app

import iq.qawanin.app.search.ArabicText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArabicTextTest {
    @Test
    fun hamzaVariantsNormalizeToPlainAlef() {
        assertEquals("الاحوال الشخصيه", ArabicText.normalize("الأحوال الشخصية"))
        assertEquals("ايمان", ArabicText.normalize("إيمان"))
        assertEquals("امنه", ArabicText.normalize("آمنة"))
    }

    @Test
    fun diacriticsAndTatweelAreRemoved() {
        assertEquals("يعاقب بالحبس", ArabicText.normalize("يُعَاقَبُ بِالْحَبْسِ"))
        assertEquals("القانون", ArabicText.normalize("القانـــون"))
    }

    @Test
    fun tehMarbutaAndAlefMaqsuraNormalize() {
        assertEquals("محكمه", ArabicText.normalize("محكمة"))
        assertEquals("علي", ArabicText.normalize("على"))
    }

    @Test
    fun easternAndArabicIndicDigitsBecomeLatin() {
        assertEquals("446", ArabicText.normalize("٤٤٦"))
        assertEquals("446", ArabicText.normalize("۴۴۶"))
        assertEquals("الماده 23", ArabicText.normalize("المادة ٢٣"))
    }

    @Test
    fun punctuationBecomesSpacesAndWhitespaceCollapses() {
        assertEquals("سرقه ليلا كسر", ArabicText.normalize("سرقة،  ليلاً؛ (كسر)."))
    }

    @Test
    fun parseArticleNumberAcceptsAllDigitSystems() {
        assertEquals(446, ArabicText.parseArticleNumber("446"))
        assertEquals(446, ArabicText.parseArticleNumber("٤٤٦"))
        assertEquals(23, ArabicText.parseArticleNumber(" ۲۳ "))
        assertNull(ArabicText.parseArticleNumber("سرقة"))
        assertNull(ArabicText.parseArticleNumber("مادة 446"))
        assertNull(ArabicText.parseArticleNumber(""))
    }

    @Test
    fun extractNumberFindsNumberInsideQuestion() {
        assertEquals(446, ArabicText.extractNumber("شنو نص المادة ٤٤٦؟"))
        assertNull(ArabicText.extractNumber("شنو عقوبة السرقة؟"))
    }
}
