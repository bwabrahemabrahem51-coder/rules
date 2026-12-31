package iq.qawanin.app.assistant

import iq.qawanin.app.data.JsonParser
import iq.qawanin.app.data.jsonEscape
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * شرح المواد عبر Gemini بمفتاح المستخدم نفسه. المفتاح يُرسل في ترويسة x-goog-api-key إلى Google
 * مباشرة، ولا يُحفظ إلا مشفراً محلياً. عند تعذّر نموذج يُجرَّب النموذج التالي، وسبب رفض Google
 * الحقيقي يُعرض بالعربية بدل رقم خطأ مجرد.
 */
object GeminiClient {

    private val MODELS = listOf("gemini-3.8-flash", "gemini-2.5-flash", "gemini-2.5-flash-lite")

    sealed interface Result {
        data class Success(val text: String) : Result

        data class Failure(val message: String) : Result
    }

    private data class Raw(val code: Int, val body: String)

    private fun post(model: String, apiKey: String, body: String): Raw {
        var connection: HttpURLConnection? = null
        try {
            connection =
                (URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
                    )
                        .openConnection() as HttpURLConnection)
                    .apply {
                        requestMethod = "POST"
                        connectTimeout = 20_000
                        readTimeout = 60_000
                        doOutput = true
                        instanceFollowRedirects = false
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        setRequestProperty("x-goog-api-key", apiKey.trim())
                    }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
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
            return Raw(code, response)
        } finally {
            connection?.disconnect()
        }
    }

    private fun generate(apiKey: String, systemPrompt: String, userPrompt: String, maxTokens: Int): Result {
        val body = buildString {
            append("{\"systemInstruction\":{\"parts\":[{\"text\":\"")
            append(jsonEscape(systemPrompt))
            append("\"}]},\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":\"")
            append(jsonEscape(userPrompt))
            append("\"}]}],\"generationConfig\":{\"temperature\":0.2,\"maxOutputTokens\":")
            append(maxTokens)
            append("}}")
        }
        var lastFailure: Result.Failure? = null
        for (model in MODELS) {
            val raw =
                try {
                    post(model, apiKey, body)
                } catch (e: Exception) {
                    return Result.Failure(
                        "ما قدرت أوصل لخدمة الشرح. تأكد من الإنترنت وحاول مرة ثانية؛ نصوص القوانين والبحث يشتغلان بدون إنترنت."
                    )
                }
            if (raw.code in 200..299) {
                val text = extractText(raw.body)
                return if (text.isNullOrBlank())
                    Result.Failure("وصل رد فارغ من خدمة الشرح. حاول مرة ثانية.")
                else Result.Success(text.trim())
            }
            lastFailure = Result.Failure(friendlyError(raw.code, raw.body))
            // نموذج غير متاح أو مزدحم أو حد مؤقت: جرّب النموذج التالي، وغيرها سببها المفتاح أو المشروع
            if (raw.code !in listOf(404, 429, 500, 503)) break
        }
        return lastFailure ?: Result.Failure("خدمة الشرح ما ردّت. حاول مرة ثانية بعد قليل.")
    }

    suspend fun explain(apiKey: String, systemPrompt: String, userPrompt: String): Result =
        withContext(Dispatchers.IO) { generate(apiKey, systemPrompt, userPrompt, 2048) }

    /**
     * اختبار حقيقي عند حفظ المفتاح: طلب توليد صغير، لأن فحص بيانات النموذج وحده قد ينجح بينما
     * التوليد مرفوض بسبب حالة المشروع.
     */
    suspend fun testKey(apiKey: String): Result =
        withContext(Dispatchers.IO) {
            when (val result = generate(apiKey, "أجب بكلمة واحدة.", "قل: جاهز", 16)) {
                is Result.Success -> Result.Success("ok")
                is Result.Failure -> result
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

    /** يحوّل رد Google إلى سبب مفهوم بالعربية، مع بقاء الرقم للتشخيص. */
    internal fun friendlyError(code: Int, body: String = ""): String {
        val lower = body.lowercase()
        return when {
            "leaked" in lower ->
                "هذا المفتاح انحظر لأنه انكشف. احذفه من Google AI Studio وسوّي مفتاحاً جديداً، ولا ترسله لأي أحد ولا تصوّره."
            "free_tier_verification_required" in lower || "verification" in lower && code == 403 ->
                "مشروع المفتاح يحتاج تحققاً في Google AI Studio قبل الاستخدام. افتح AI Studio وأكمل التحقق، أو سوّي مفتاحاً بمشروع ثانٍ."
            "free tier is not available" in lower || "free_tier" in lower ->
                "الاستخدام المجاني غير مفعّل لمشروع هذا المفتاح. فعّل الفوترة أو التحقق في Google AI Studio، أو سوّي مفتاحاً بمشروع ثانٍ."
            "api_key_invalid" in lower || "access_token_type_unsupported" in lower || code == 400 ->
                "المفتاح غير مقبول. انسخه كاملاً كما هو، وإذا سوّيته هسه انتظر دقيقة ثم حاول مرة ثانية."
            code == 401 ->
                "المفتاح غير مقبول بعد. إذا سوّيته هسه انتظر دقيقة، وتأكد أنك نسخته كاملاً دون نقص."
            code == 403 ->
                "Google رفضت مشروع هذا المفتاح (403). راجع حالة المشروع في Google AI Studio: قد يحتاج تحققاً أو تفعيل فوترة، أو سوّي مفتاحاً بمشروع ثانٍ."
            code == 404 -> "نموذج الشرح غير متاح حالياً. حاول مرة ثانية بعد قليل."
            code == 429 -> "تجاوزت حد الاستخدام المؤقت. انتظر قليلاً وحاول مرة ثانية."
            code >= 500 -> "خدمة الشرح مزدحمة حالياً. حاول مرة ثانية بعد قليل."
            else -> "خدمة الشرح ردّت بخطأ ($code). حاول مرة ثانية بعد قليل."
        }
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
