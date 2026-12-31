package iq.qawanin.app.assistant

import iq.qawanin.app.data.FlatArticle
import iq.qawanin.app.data.Law
import iq.qawanin.app.search.ArabicText
import iq.qawanin.app.search.SearchEngine
import iq.qawanin.app.search.SearchHit

/**
 * منطق المساعد: بحث أولاً في النصوص المضمّنة، ولا جواب بلا نص مطابق. الشرح الذكي (إن وُجد مفتاح)
 * يشرح المواد المسترجعة فقط ولا يتجاوزها.
 */
object AssistantEngine {

    sealed interface Answer {
        data class Found(val hits: List<SearchHit>) : Answer

        data class MultipleLaws(val titles: List<String>) : Answer

        data object NotFound : Answer

        /** طلب أحكام/سوابق: لا بيانات أحكام مضمّنة، يُجاب بصدق ولا يُبحث نصياً. */
        data object SimilarCases : Answer
    }

    /**
     * كشف نية طلب الأحكام/السوابق بصيغ واسعة (مفرداً وجمعاً). «شنو حكم السرقة؟» سؤال عن الحكم
     * القانوني لا عن سوابق، فلا يُحتجز هنا.
     */
    fun asksSimilarCases(query: String): Boolean {
        val n = ArabicText.normalize(query)
        val patterns =
            listOf(
                "احكام مشابهه",
                "احكام تمييزيه",
                "احكام قضائيه",
                "احكام سابقه",
                "قرارات تمييزيه",
                "قرارات مشابهه",
                "قرارات قضائيه",
                "قرارات محكمه التمييز",
                "قرار تمييزي",
                "قرار مشابه",
                "حكم مشابه",
                "حكم تمييزي",
                "حكم سابق",
                "سوابق",
                "اجتهادات قضائيه",
                "اجتهاد قضائي",
                "احكام القضاء",
            )
        if (patterns.any { n.contains(it) }) return true
        // صيغ بتنوين/لواحق: «أحكاماً تمييزية» — كلمة أحكام/قرارات مع وصف قضائي
        val toks = n.split(' ')
        val caseWord =
            toks.any {
                it.startsWith("احكام") ||
                    it.startsWith("قرارات") ||
                    it.startsWith("سوابق") ||
                    it.startsWith("اجتهاد")
            }
        val qualifier =
            toks.any {
                it.startsWith("مشابه") ||
                    it.startsWith("تمييز") ||
                    it.startsWith("قضائي") ||
                    it.startsWith("سابق")
            }
        return caseWord && qualifier
    }

    /** سؤال متابعة صريح عن مادة المناقشة نفسها («اشرح هذه المادة») لا موضوع جديد. */
    fun isContextFollowUp(query: String): Boolean {
        val n = ArabicText.normalize(query)
        val patterns =
            listOf(
                "هذه الماده",
                "هاي الماده",
                "الماده نفسها",
                "ناقشها",
                "اشرحها",
                "شرحها",
                "ناقش الماده",
                "اشرح الماده",
                "شرح الماده",
                "ماذا تعني الماده",
                "شنو تعني الماده",
            )
        return patterns.any { n.contains(it) }
    }

    const val NOT_FOUND_MESSAGE =
        "لم أجد مادة تطابق سؤالك بوضوح. جرّب كلمات من نص المادة أو اذكر رقمها واسم القانون."

    /**
     * حد القبول: مادة واحدة على الأقل تطابق نصف كلمات السؤال الجوهرية فأكثر، أو تطابق كلمة جوهرية
     * وحيدة. دون ذلك: «ما لقيت نص واضح».
     */
    fun answer(query: String, laws: List<Law>): Answer {
        val trimmed = query.trim()
        if (trimmed.isBlank() || laws.isEmpty()) return Answer.NotFound
        if (asksSimilarCases(trimmed)) return Answer.SimilarCases

        // سؤال برقم مادة: «شنو نص المادة ٤٤٦؟» أو رقم خالص
        if (SearchEngine.requestedNumber(trimmed) != null) {
            val exact = SearchEngine.search(trimmed, laws)
            return when (exact.size) {
                0 -> Answer.NotFound
                1 -> Answer.Found(exact)
                else -> Answer.MultipleLaws(exact.map { it.law.title })
            }
        }
        val selectedLaw = SearchEngine.mentionedLaw(trimmed)
        val scope = laws.filter { selectedLaw == null || selectedLaw == it.id }
        val hits = SearchEngine.search(trimmed, scope, limit = 12)
        val best = hits.firstOrNull() ?: return Answer.NotFound
        val acceptable = best.coverage >= 0.5 || (best.totalTokens == 1 && best.matchedTokens == 1)
        if (!acceptable) return Answer.NotFound
        // المادة الملغاة لا تتقدم كجواب أول إن وُجدت سارية مطابقة؛ تبقى قابلة للفتح بعدها
        val sorted =
            hits
                .filter { it.coverage >= 0.5 }
                .sortedBy { if (it.flat.article.status == "ملغاة") 1 else 0 }
        return Answer.Found(sorted)
    }

    /** لا بيانات أحكام/قرارات تمييزية مضمّنة حالياً — يُقال ذلك بصدق ولا تُخترع قرارات. */
    fun similarCasesMessage(): String =
        "ما عندي حالياً بيانات أحكام أو قرارات تمييزية مضمّنة في التطبيق، فما أقدر أعرض أحكاماً مشابهة ولا أخترع قرارات. " +
            "اللي أقدر أسويه: أعرض نص المادة ذات العلاقة وأشرحها، وتبقى مراجعة الأحكام من مصادرها الرسمية."

    /**
     * خطوات عملية عامة مبنية على المادة المسترجعة نفسها (بدون مفتاح ذكاء). ليست نصاً قانونياً
     * جديداً؛ إرشاد لقراءة المادة وتطبيقها بحذر.
     */
    fun caseSteps(law: Law, flat: FlatArticle): List<String> =
        if (flat.article.needsReview || flat.article.status == "ملغاة" || law.isIncomplete)
            listOf(
                "تحقّق من النص النافذ في الوقائع العراقية قبل أي إجراء.",
                "اعرض حالة المادة وملاحظات النقل على محامٍ مختص.",
            )
        else
            listOf(
                "اقرأ نص المادة ${flat.article.number} من ${law.title} كاملاً وحدّد شروطها واستثناءاتها كما هي مكتوبة.",
                "طابِق وقائع قضيتك مع كل شرط في النص واحداً واحداً، ودوّن ما ينقصك من مستندات تثبت كل شرط.",
                "راجع المواد المجاورة في ${flat.sectionTitle} لأنها غالباً تكمّل الحكم أو تقيّده.",
                "تحقق من حالة المادة (سارية/معدّلة) ومن ملاحظة التعديلات ومصدر النص المعروض أسفل المادة.",
                "قبل أي إجراء رسمي، اعرض الوقائع والنص على محامٍ مختص؛ هذا الإرشاد لا يغني عن استشارة قانونية.",
            )

    /** تعليمات صارمة لنموذج الشرح: لا يتجاوز المواد المسترجعة أبداً. */
    fun strictSystemPrompt(): String =
        "أنت مساعد قانوني عراقي. أجب بالعربية حصراً. " +
            "يُمنع منعاً باتاً تجاوز نصوص المواد المرفقة: لا تستشهد بأي مادة أو قانون أو حكم غير مرفق، " +
            "ولا تخترع أرقام مواد أو عقوبات أو قرارات قضائية. " +
            "إن لم تكفِ المواد المرفقة للإجابة فقل صراحة: ما لقيت نص واضح في القوانين المضمّنة. " +
            "اشرح ببساطة واذكر رقم المادة وقانونها عند كل نقطة. " +
            "إن كانت حالة مادة مرفقة «ملغاة» أو غير سارية فبيّن ذلك صراحة في أول الشرح ولا تقدّمها كأنها سارية. " +
            "لا تطلب بيانات شخصية ولا تكرر أي اسم أو معلومة سرية قد ترد في السؤال."

    fun explanationPrompt(question: String, hits: List<SearchHit>): String {
        val sb = StringBuilder()
        sb.append("سؤال المستخدم: ").append(question).append("\n\n")
        sb.append("المواد المسترجعة من القوانين المضمّنة (هي مصدرك الوحيد):\n")
        hits
            .filter { !it.flat.article.needsReview && !it.law.isIncomplete }
            .take(4)
            .forEach { hit ->
                sb.append("\n— المادة ")
                    .append(hit.flat.article.number)
                    .append(" من ")
                    .append(hit.law.title)
                if (hit.law.numberYearLine.isNotBlank())
                    sb.append(" (").append(hit.law.numberYearLine).append(")")
                if (hit.flat.article.status.isNotBlank()) {
                    sb.append(" — حالة المادة: ").append(hit.flat.article.status)
                }
                sb.append(":\n«").append(hit.flat.article.text).append("»\n")
                if (hit.flat.article.footnotes.isNotBlank()) {
                    sb.append("ملاحظات/تعديلات على المادة: ")
                        .append(hit.flat.article.footnotes)
                        .append("\n")
                }
            }
        sb.append("\nاشرح الجواب اعتماداً على هذه المواد فقط، بفقرات قصيرة واضحة.")
        return sb.toString()
    }

    /**
     * فحص لاحق لشرح Gemini: أي «المادة N» مذكورة يجب أن تكون ضمن المواد المرسلة فعلاً. يرجع الشرح
     * كما هو إن سلم، وnull إن ذكر مادة غريبة (يُحذف ويُستبدل بتنبيه). حدوده: لا يتحقق من صحة الشرح
     * ذاته، لذلك يبقى وسم «شرح مساعد، النص هو المعتمد».
     */
    fun verifyExplanation(text: String, hits: List<SearchHit>): String? {
        val allowed =
            hits
                .filter { !it.flat.article.needsReview && !it.law.isIncomplete }
                .take(4)
                .map { it.flat.article.number }
                .toSet()
        if (allowed.isEmpty() || text.isBlank()) return null
        val normalized = ArabicText.normalize(text)
        val mentioned =
            Regex("""(?:الماده|ماده)\s*(?:رقم\s*)?\(?\s*(\d{1,4})""")
                .findAll(normalized)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toSet()
        return if (mentioned.all { it in allowed }) text else null
    }

    const val EXPLANATION_REJECTED_MESSAGE =
        "حذفت الشرح الذكي لأنه ذكر مادة غير موجودة في النصوص المسترجعة أعلاه. النص المقتبس أعلاه هو المعتمد."
}
