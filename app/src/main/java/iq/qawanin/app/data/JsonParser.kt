package iq.qawanin.app.data

/**
 * محلل JSON صغير بلا تبعيات خارجية: كائنات/مصفوفات/نصوص/أرقام/بوليان/null. يكفي لعقد بيانات
 * القوانين ولردود Gemini، ويعمل في اختبارات الوحدة على JVM.
 */
class JsonParser(private val input: String) {
    private var pos = 0
    private var depth = 0

    fun parse(): Any? {
        val value = readValue()
        skipWhitespace()
        if (pos != input.length) throw IllegalArgumentException("Trailing content at $pos")
        return value
    }

    private fun skipWhitespace() {
        while (pos < input.length && input[pos].isWhitespace()) pos++
    }

    private fun peek(): Char {
        skipWhitespace()
        if (pos >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
        return input[pos]
    }

    private fun readValue(): Any? {
        if (++depth > 64) throw IllegalArgumentException("JSON nesting too deep")
        try {
            return readValueInner()
        } finally {
            depth--
        }
    }

    private fun readValueInner(): Any? =
        when (peek()) {
            '{' -> readObject()
            '[' -> readArray()
            '"' -> readString()
            't' -> readLiteral("true", true)
            'f' -> readLiteral("false", false)
            'n' -> readLiteral("null", null)
            else -> readNumber()
        }

    private fun readLiteral(literal: String, value: Any?): Any? {
        if (!input.startsWith(literal, pos)) throw IllegalArgumentException("Bad literal at $pos")
        pos += literal.length
        return value
    }

    private fun readObject(): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        pos++ // {
        if (peek() == '}') {
            pos++
            return map
        }
        while (true) {
            val key = readString()
            require(!map.containsKey(key)) { "Duplicate key at $pos" }
            if (peek() != ':') throw IllegalArgumentException("Expected ':' at $pos")
            pos++
            map[key] = readValue()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return map
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
            }
        }
    }

    private fun readArray(): List<Any?> {
        val list = ArrayList<Any?>()
        pos++ // [
        if (peek() == ']') {
            pos++
            return list
        }
        while (true) {
            list.add(readValue())
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return list
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
            }
        }
    }

    private fun readString(): String {
        if (peek() != '"') throw IllegalArgumentException("Expected string at $pos")
        pos++
        val sb = StringBuilder()
        while (pos < input.length) {
            val c = input[pos++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= input.length) break
                    when (val esc = input[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > input.length)
                                throw IllegalArgumentException("Bad \\u escape")
                            val hex = input.substring(pos, pos + 4)
                            pos += 4
                            val code =
                                hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Bad \\u escape")
                            // زوج بديل (surrogate pair) إن تبعه \uXXXX
                            if (
                                code in 0xD800..0xDBFF &&
                                    input.startsWith("\\u", pos) &&
                                    pos + 6 <= input.length
                            ) {
                                val low = input.substring(pos + 2, pos + 6).toIntOrNull(16)
                                if (low != null && low in 0xDC00..0xDFFF) {
                                    pos += 6
                                    sb.appendCodePoint(
                                        Character.toCodePoint(code.toChar(), low.toChar())
                                    )
                                } else sb.append(code.toChar())
                            } else sb.append(code.toChar())
                        }
                        else -> throw IllegalArgumentException("Bad escape \\$esc")
                    }
                }
                else -> {
                    require(c.code >= 32) { "Invalid control character" }
                    sb.append(c)
                }
            }
        }
        throw IllegalArgumentException("Unterminated string")
    }

    private fun readNumber(): Number {
        val start = pos
        if (pos < input.length && input[pos] == '-') pos++
        while (pos < input.length && (input[pos].isDigit() || input[pos] in ".eE+-")) pos++
        val raw = input.substring(start, pos)
        if (raw.isEmpty() || raw == "-") throw IllegalArgumentException("Bad number at $start")
        return raw.toLongOrNull()
            ?: raw.toDoubleOrNull()
            ?: throw IllegalArgumentException("Bad number: $raw")
    }
}

/** هروب نص لبناء JSON (لطلبات Gemini). */
fun jsonEscape(s: String): String {
    val sb = StringBuilder(s.length + 16)
    for (c in s) {
        when (c) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            '\b' -> sb.append("\\b")
            '\u000C' -> sb.append("\\f")
            else -> if (c.code < 0x20) sb.append(String.format("\\u%04x", c.code)) else sb.append(c)
        }
    }
    return sb.toString()
}
