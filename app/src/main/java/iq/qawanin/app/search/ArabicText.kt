package iq.qawanin.app.search

/**
 * تطبيع عربي للبحث: همزات، تشكيل، تاء مربوطة، ألف مقصورة، وأرقام مشرقية (٠-٩) وفارسية (۰-۹) إلى
 * لاتينية.
 */
object ArabicText {

    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (raw in input) {
            val c =
                when (raw) {
                    'أ',
                    'إ',
                    'آ',
                    'ٱ' -> 'ا'
                    'ة' -> 'ه'
                    'ى' -> 'ي'
                    'ؤ' -> 'و'
                    'ئ' -> 'ي'
                    in '٠'..'٩' -> ('0' + (raw - '٠'))
                    in '۰'..'۹' -> ('0' + (raw - '۰'))
                    else -> raw
                }
            when {
                // تشكيل وتطويل وعلامات قرآنية: تُحذف
                c.code in 0x064B..0x065F ||
                    c.code == 0x0670 ||
                    c.code == 0x0640 ||
                    c.code in 0x06D6..0x06ED -> Unit
                c.isLetterOrDigit() -> sb.append(c.lowercaseChar())
                sb.isEmpty() || sb.last() == ' ' -> Unit
                else -> sb.append(' ')
            }
        }
        return sb.toString().trimEnd()
    }

    fun tokens(input: String): List<String> = normalize(input).split(' ').filter { it.isNotBlank() }

    /** الاستعلام رقم مادة خالص (بأي نظام أرقام)؟ */
    fun parseArticleNumber(query: String): Int? {
        val normalized = normalize(query)
        if (normalized.isBlank() || !normalized.all { it.isDigit() }) return null
        return normalized.toIntOrNull()
    }

    /** أول رقم يظهر داخل سؤال مثل «شنو نص المادة ٤٤٦؟». */
    fun extractNumber(query: String): Int? =
        tokens(query).firstOrNull { t -> t.all { it.isDigit() } }?.toIntOrNull()
}
