package iq.qawanin.app.assistant

import iq.qawanin.app.data.JsonParser
import iq.qawanin.app.data.jsonEscape
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * شرح المواد المسترجعة فقط عبر Gemini بمفتاح العميل نفسه. المفتاح يُرسل في ترويسة x-goog-api-key
 * إلى Google مباشرة، ولا يُحفظ إلا مشفراً محلياً.
 */
object GeminiClient {

    // موحّد مع نسخة الموقع
    private const val MODEL = "gemini-2.5-flash"
    private const val ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"

    sealed interface Result {
        data class Success(val text: String) : Result

        data class Failure(val message: String) : Result
    }

    suspend fun explain(apiKey: String, systemPrompt: String, userPrompt: String): Result =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val body = buildString {
                    append("{\"systemInstruction\":{\"parts\":[{\"text\":\"")
                    append(jsonEscape(systemPrompt))
                    append("\"}]},\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":\"")
                    append(jsonEscape(userPrompt))
                    append(
                        "\"}]}],\"generationConfig\":{\"temperature\":0.2,\"maxOutputTokens\":1024}}"
                    )
                }
                connection =
                    (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 20_000
                        readTimeout = 45_000
                        doOutput = true
                        instanceFollowRedirects = false
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        setRequestProperty("x-goog-api-key", apiKey)
                    }
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream =
                    if (code in 200..299) connection.inputStream else connection.errorStream
                // حد أعلى لحجم الرد حتى لا يُستهلك ذاكرة بلا سقف
                val response =
                    stream
                        ?.use { input ->
                            val buf = ByteArray(8192)
                            val out = java.io.ByteArrayOutputStream()
                            while (true) {
                                val read = input.read(buf)
                                if (read < 0) break
                                out.write(buf, 0, read)
                                if (out.size() > 512 * 1024) break
                            }
                            out.toString(Charsets.UTF_8.name())
                        }
                        .orEmpty()
                if (code !in 200..299) {
                    return@withContext Result.Failure(friendlyError(code))
                }
                val text = extractText(response)
                if (text.isNullOrBlank())
                    Result.Failure("وصل رد فارغ من خدمة الشرح. حاول مرة ثانية.")
                else Result.Success(text.trim())
            } catch (e: Exception) {
                Result.Failure(
                    "ما قدرت أوصل لخدمة الشرح. تأكد من الإنترنت وحاول مرة ثانية؛ نصوص القوانين والبحث يشتغلان بدون إنترنت."
                )
            } finally {
                connection?.disconnect()
            }
        }

    /**
     * اختبار اتصال خفيف عند حفظ المفتاح: طلب GET لبيانات النموذج فقط (بلا توليد وبلا إرسال أي
     * سؤال). النجاح يعني المفتاح مقبول لدى Google.
     */
    suspend fun testKey(apiKey: String): Result =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection =
                    (URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL")
                            .openConnection() as HttpURLConnection)
                        .apply {
                            requestMethod = "GET"
                            connectTimeout = 15_000
                            readTimeout = 20_000
                            instanceFollowRedirects = false
                            setRequestProperty("x-goog-api-key", apiKey.trim())
                        }
                val code = connection.responseCode
                // استهلاك الرد وإغلاقه دون الاحتفاظ به
                runCatching {
                    (if (code in 200..299) connection.inputStream else connection.errorStream)
                        ?.use { it.readBytes() }
                }
                if (code in 200..299) Result.Success("ok") else Result.Failure(friendlyError(code))
            } catch (e: Exception) {
                Result.Failure(
                    "ما قدرت أوصل إلى Google لاختبار المفتاح. تأكد من الإنترنت وحاول مرة ثانية."
                )
            } finally {
                connection?.disconnect()
            }
        }

    /** تحقق فوري من صيغة المفتاح قبل أي اتصال. يرجع رسالة عربية أو null إن سليم. */
    fun formatError(raw: String): String? {
        val key = raw.trim()
        if (key.isEmpty()) return null
        if (key.any { it.isWhitespace() }) return "المفتاح بيه مسافات — الصقه كما هو دون مسافات."
        if (!key.all { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }) {
            return "المفتاح بيه رموز غير متوقعة — تأكد أنك نسخته كاملاً فقط."
        }
        if (key.length < 30)
            return "المفتاح قصير (${key.length} حرفاً) — يبدو ناقصاً، انسخه كاملاً."
        return null
    }

    private fun friendlyError(code: Int): String =
        when (code) {
            400 -> "المفتاح أو الطلب غير مقبول. تأكد أنك نسخت مفتاح Gemini كاملاً كما هو."
            401,
            403 -> "المفتاح مرفوض. تأكد من صحته وأنه مفعّل لخدمة Gemini."
            429 -> "تجاوزت حد الاستخدام المجاني مؤقتاً. انتظر قليلاً وحاول مرة ثانية."
            else -> "خدمة الشرح ردّت بخطأ ($code). حاول مرة ثانية بعد قليل."
        }

    /** يستخرج candidates[0].content.parts[].text */
    internal fun extractText(responseJson: String): String? {
        val root =
            try {
                JsonParser(responseJson).parse() as? Map<*, *> ?: return null
            } catch (e: Exception) {
                return null
            } catch (e: StackOverflowError) {
                return null
            }
        val candidates = root["candidates"] as? List<*> ?: return null
        val first = candidates.firstOrNull() as? Map<*, *> ?: return null
        val content = first["content"] as? Map<*, *> ?: return null
        val parts = content["parts"] as? List<*> ?: return null
        val texts = parts.mapNotNull { (it as? Map<*, *>)?.get("text") as? String }
        return texts.joinToString("\n").ifBlank { null }
    }
}
