package iq.qawanin.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import iq.qawanin.app.assistant.ApiKeyStore
import iq.qawanin.app.assistant.AssistantEngine
import iq.qawanin.app.assistant.GeminiClient
import iq.qawanin.app.data.Law
import iq.qawanin.app.search.SearchHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ChatMessage {
    data class User(val text: String) : ChatMessage

    data class Plain(val text: String) : ChatMessage

    data class Steps(val title: String, val steps: List<String>) : ChatMessage

    class AnswerCard(val primary: SearchHit, val others: List<SearchHit>) : ChatMessage {
        var explanation by mutableStateOf<String?>(null)
        var explaining by mutableStateOf(false)
        var explanationError by mutableStateOf<String?>(null)
    }
}

/** حالة المحادثة تُحفظ على مستوى التطبيق حتى لا تضيع عند الرجوع. */
class AssistantState {
    val messages = mutableStateListOf<ChatMessage>()
    var contextHit by mutableStateOf<SearchHit?>(null)
    var welcomed by mutableStateOf(false)
}

@Composable
fun AssistantScreen(
    state: AssistantState,
    laws: Map<String, Law>,
    keyStore: ApiKeyStore,
    onBack: () -> Unit,
    onOpenArticle: (lawId: String, position: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var hasKey by remember { mutableStateOf(keyStore.hasKey()) }
    val listState = rememberLazyListState()
    val loadedLaws = remember(laws) { laws.values.toList() }

    LaunchedEffect(Unit) {
        if (!state.welcomed) {
            state.welcomed = true
            if (state.messages.isEmpty()) {
                state.messages.add(
                    ChatMessage.Plain(
                        "اكتب سؤالك بأي صياغة، أو رقم المادة واسم القانون. " +
                            "أفهم كل القوانين المضمّنة، وأعرض النص ومصدره وأشرحه لك."
                    )
                )
            }
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            // إبقاء فقاعة السؤال ظاهرة فوق الجواب كما في المعاينة
            val keepVisiblePx = with(density) { 72.dp.roundToPx() }
            listState.animateScrollToItem(state.messages.lastIndex, scrollOffset = -keepVisiblePx)
        }
    }

    fun explainWithGemini(card: ChatMessage.AnswerCard, question: String, hits: List<SearchHit>) {
        if (
            card.primary.flat.article.status == "ملغاة" ||
                card.primary.flat.article.needsReview ||
                card.primary.law.isIncomplete
        )
            return
        card.explaining = true
        card.explanationError = null
        scope.launch {
            try {
                val key = withContext(Dispatchers.IO) { keyStore.load() }
                if (key == null) {
                    hasKey = false
                    card.explanationError = "تعذّرت قراءة المفتاح المحفوظ. أعد إدخاله من الإعدادات."
                    return@launch
                }
                when (
                    val result =
                        GeminiClient.explain(
                            key,
                            AssistantEngine.strictSystemPrompt(),
                            AssistantEngine.explanationPrompt(question, hits),
                        )
                ) {
                    is GeminiClient.Result.Success -> {
                        val verified = AssistantEngine.verifyExplanation(result.text, hits)
                        if (verified != null) card.explanation = verified
                        else card.explanationError = AssistantEngine.EXPLANATION_REJECTED_MESSAGE
                    }
                    is GeminiClient.Result.Failure ->
                        card.explanation =
                            "الشرح الذكي ما اشتغل هسه: " + result.message + "\n\n" +
                                AssistantEngine.localExplanation(question, hits)
                }
            } finally {
                card.explaining = false
            }
        }
    }

    /** أي سؤال بأي صياغة يروح للذكاء مع أقرب المواد، وجوابه يُفحص قبل عرضه. */
    suspend fun geminiGeneralAnswer(
        question: String,
        hits: List<SearchHit>,
        context: SearchHit?,
    ): String {
        val key = withContext(Dispatchers.IO) { keyStore.load() }
        if (key == null) {
            hasKey = false
            return AssistantEngine.localExplanation(question, hits)
        }
        val usable =
            hits.filter { !it.flat.article.needsReview && !it.law.isIncomplete }.take(6)
        suspend fun ask(prompt: String): GeminiClient.Result =
            GeminiClient.explain(key, AssistantEngine.strictSystemPrompt(), prompt)
        var result = ask(AssistantEngine.generalPrompt(question, usable, context))
        if (result is GeminiClient.Result.Success && usable.isNotEmpty()) {
            val verified = AssistantEngine.verifyExplanation(result.text, usable)
            if (verified == null) {
                val allowed =
                    usable.joinToString("، ") { "المادة ${it.flat.article.number} من ${it.law.title}" }
                result =
                    ask(
                        AssistantEngine.generalPrompt(question, usable, context) +
                            "\nتنبيه: جوابك السابق ذكر مادة غير مرفقة. أعد الجواب واذكر فقط: " +
                            allowed +
                            ". لا تذكر أي رقم مادة آخر."
                    )
            }
        }
        return when (result) {
            is GeminiClient.Result.Success -> {
                if (usable.isEmpty()) result.text
                else
                    AssistantEngine.verifyExplanation(result.text, usable)
                        ?: AssistantEngine.localExplanation(question, usable)
            }
            is GeminiClient.Result.Failure ->
                if (usable.isNotEmpty())
                    "الشرح الذكي ما اشتغل هسه: " + result.message + "\n\n" +
                        AssistantEngine.localExplanation(question, usable)
                else
                    AssistantEngine.NOT_FOUND_MESSAGE + "\n" + result.message
        }
    }

    fun send(raw: String) {
        val question = raw.trim()
        if (question.isBlank() || searching) return
        input = ""
        state.messages.add(ChatMessage.User(question))

        val context = state.contextHit
        searching = true
        scope.launch {
            try {
                val answer =
                    withContext(Dispatchers.Default) {
                        if (
                            context != null &&
                                AssistantEngine.isContextFollowUp(question) &&
                                iq.qawanin.app.search.SearchEngine.requestedNumber(question) ==
                                    null &&
                                !AssistantEngine.asksSimilarCases(question) &&
                                iq.qawanin.app.search.SearchEngine.mentionedLaw(question) == null
                        )
                            AssistantEngine.Answer.Found(listOf(context))
                        else {
                            val requested =
                                iq.qawanin.app.search.SearchEngine.requestedNumber(question)
                            val named = iq.qawanin.app.search.SearchEngine.mentionedLaw(question)
                            val scope =
                                if (requested != null && named == null && context != null)
                                    listOf(context.law)
                                else loadedLaws
                            AssistantEngine.answer(question, scope)
                        }
                    }
                when (answer) {
                    // طلب الأحكام يمر ببوابة الصدق حتى أثناء مناقشة مادة
                    AssistantEngine.Answer.SimilarCases ->
                        state.messages.add(
                            ChatMessage.Plain(
                                if (hasKey)
                                    geminiGeneralAnswer(
                                        question +
                                            " (اشرح المادة ذات العلاقة وخطوات البحث عن حكم مشابه في مصدر رسمي، ولا تخترع أي حكم أو قرار.)",
                                        iq.qawanin.app.search.SearchEngine.search(
                                            question,
                                            loadedLaws,
                                            limit = 8,
                                        ),
                                        context,
                                    )
                                else AssistantEngine.similarCasesMessage()
                            )
                        )
                    is AssistantEngine.Answer.Found -> {
                        var hits = answer.hits
                        // مادة السياق تتقدم فقط إن طابقت السؤال فعلاً وكانت ضمن النتائج
                        if (context != null) {
                            val inHits =
                                hits.firstOrNull {
                                    it.law.id == context.law.id &&
                                        it.flat.position == context.flat.position
                                }
                            if (inHits != null)
                                hits = listOf(inHits) + hits.filter { it !== inHits }
                        }
                        val card = ChatMessage.AnswerCard(hits.first(), hits.drop(1).take(4))
                        state.messages.add(card)
                        if (hasKey)
                            explainWithGemini(
                                card,
                                question,
                                hits.filter {
                                    it.law.id == card.primary.law.id &&
                                        it.flat.article.status != "ملغاة"
                                },
                            )
                    }
                    is AssistantEngine.Answer.MultipleLaws ->
                        state.messages.add(
                            ChatMessage.Plain(
                                if (hasKey)
                                    geminiGeneralAnswer(
                                        question +
                                            " (هذا الرقم متكرر في أكثر من قانون؛ اشرح المادة في كل قانون مرفق وبيّن الفرق باختصار.)",
                                        iq.qawanin.app.search.SearchEngine.search(
                                            question,
                                            loadedLaws,
                                            limit = 12,
                                        ),
                                        context,
                                    )
                                else
                                    "يتكرر هذا الرقم في أكثر من قانون. اذكر اسم القانون مع رقم المادة.\n" +
                                        answer.titles.joinToString("، ")
                            )
                        )
                    AssistantEngine.Answer.NotFound ->
                        state.messages.add(
                            ChatMessage.Plain(
                                if (hasKey)
                                    geminiGeneralAnswer(
                                        question,
                                        iq.qawanin.app.search.SearchEngine.search(
                                            question,
                                            loadedLaws,
                                            limit = 8,
                                        ),
                                        context,
                                    )
                                else
                                    AssistantEngine.NOT_FOUND_MESSAGE +
                                        "\nفعّل مفتاح Gemini من أيقونة المفتاح حتى أجاوبك بأي صياغة تكتبها، أو اذكر رقم المادة واسم القانون."
                            )
                        )
                }
            } finally {
                searching = false
            }
        }
    }

    fun discuss(hit: SearchHit) {
        state.contextHit = hit
        state.messages.add(
            ChatMessage.Plain(
                "نناقش الآن المادة ${hit.flat.article.number} من ${hit.law.title}. " +
                    "اكتب سؤالك عنها، وسأجيب من نصها والنصوص المضمّنة فقط."
            )
        )
    }

    fun similarCases() {
        state.messages.add(ChatMessage.Plain(AssistantEngine.similarCasesMessage()))
    }

    fun caseSteps(hit: SearchHit) {
        scope.launch {
            val key =
                if (
                    hasKey &&
                        !hit.flat.article.needsReview &&
                        !hit.law.isIncomplete &&
                        hit.flat.article.status != "ملغاة"
                )
                    withContext(Dispatchers.IO) { keyStore.load() }
                else null
            if (key == null) {
                state.messages.add(
                    ChatMessage.Steps(
                        "خطوات عملية بناءً على المادة ${hit.flat.article.number}",
                        AssistantEngine.caseSteps(hit.law, hit.flat),
                    )
                )
                return@launch
            }
            val card = ChatMessage.AnswerCard(hit, emptyList())
            state.messages.add(card)
            card.explaining = true
            try {
                val prompt =
                    AssistantEngine.explanationPrompt(
                        "رتّب خطوات عملية مرقّمة للتعامل مع قضية تتعلق بهذه المادة، اعتماداً على نصها فقط، " +
                            "مع التنبيه أن هذا إرشاد عام لا يغني عن محامٍ مختص.",
                        listOf(hit),
                    )
                when (
                    val result =
                        GeminiClient.explain(key, AssistantEngine.strictSystemPrompt(), prompt)
                ) {
                    is GeminiClient.Result.Success -> {
                        val verified = AssistantEngine.verifyExplanation(result.text, listOf(hit))
                        if (verified != null) card.explanation = verified
                        else card.explanationError = AssistantEngine.EXPLANATION_REJECTED_MESSAGE
                    }
                    is GeminiClient.Result.Failure -> {
                        card.explanation =
                            "الشرح الذكي ما اشتغل هسه: " + result.message + "\n\n" +
                                AssistantEngine.localExplanation("خطوات عملية", listOf(hit))
                        state.messages.add(
                            ChatMessage.Steps(
                                "خطوات عملية بناءً على المادة ${hit.flat.article.number}",
                                AssistantEngine.caseSteps(hit.law, hit.flat),
                            )
                        )
                    }
                }
            } finally {
                card.explaining = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize()
            // Edge-to-edge: حقل الإدخال فوق شريط التنقل، والكيبورد ما يغطيه
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
    ) {
        BlueHeader(
            title = "المساعد القانوني",
            subtitle = "يفهم سؤالك بأي صياغة ويجاوب من كل القوانين",
            onBack = onBack,
            trailing = {
                // أيقونة مفتاح واضحة (لا شمس/ثيمات) مع نقطة حالة:
                // خضراء = مفتاح محفوظ، حمراء = غير مفعّل بعد
                Box {
                    CircleIconButton(IconKey, "مفتاح Gemini للشرح الذكي") { showSettings = true }
                    Box(
                        Modifier.align(Alignment.TopEnd)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (hasKey) Color(0xFF2ECC71) else Palette.Red)
                            .border(2.dp, Color.White, CircleShape)
                    )
                }
            },
            titleSize = 18,
            subtitleSize = 12f,
        )

        // حالة مفتاح Gemini واضحة وقابلة للضغط
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (hasKey) Color(0xFFE7F4EA) else Palette.ChipBg)
                .border(
                    1.dp,
                    if (hasKey) Color(0xFFB9DCC2) else Palette.BorderSoft,
                    RoundedCornerShape(16.dp),
                )
                .clickable { showSettings = true }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (hasKey) IconCheck else IconKey,
                contentDescription = null,
                tint = if (hasKey) Color(0xFF1E7A34) else Palette.Primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (hasKey) "شرح Gemini مفعّل" else "يعمل البحث محلياً. اضغط لإعداد شرح Gemini",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = if (hasKey) Color(0xFF1E7A34) else Palette.Primary,
                modifier = Modifier.weight(1f),
            )
        }

        state.contextHit?.let { context ->
            Row(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Palette.ChipBg)
                    .border(1.dp, Palette.BorderSoft, RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "سياق المناقشة: المادة ${context.flat.article.number} — ${context.law.title}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Palette.Primary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "إنهاء",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Palette.Red,
                    modifier = Modifier.clickable { state.contextHit = null },
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(state.messages) { _, message ->
                when (message) {
                    is ChatMessage.User -> UserBubble(message.text)
                    is ChatMessage.Plain -> PlainBubble(message.text)
                    is ChatMessage.Steps -> StepsCard(message)
                    is ChatMessage.AnswerCard ->
                        AnswerCardView(
                            card = message,
                            hasKey = hasKey,
                            onOpenArticle = onOpenArticle,
                            onOpenSettings = { showSettings = true },
                            onDiscuss = { discuss(message.primary) },
                            onSimilar = { similarCases() },
                            onSteps = { caseSteps(message.primary) },
                        )
                }
            }
        }

        // اقتراحات سريعة
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 4.dp).height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            SuggestionChip("ابحث عن مادة", Modifier.weight(1f)) { input = "شنو نص المادة " }
            SuggestionChip("حلّل قضية", Modifier.weight(1f)) { input = "عندي قضية عن " }
            SuggestionChip("أحكام تمييزية", Modifier.weight(1f)) { similarCases() }
        }

        Text(
            "لا تكتب أسماءً أو بيانات سرية.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
        )

        // صندوق الإدخال
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .clip(RoundedCornerShape(29.dp))
                .background(Color.White)
                .border(1.dp, Palette.BorderSoft, RoundedCornerShape(29.dp))
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (input.isEmpty()) {
                    Text(
                        "اكتب سؤالك القانوني…",
                        color = Palette.TextSecondary,
                        fontFamily = SansArabic,
                        fontSize = 15.5.sp,
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = { input = it.take(2000) },
                    maxLines = 3,
                    textStyle =
                        TextStyle(
                            fontFamily = SansArabic,
                            fontSize = 15.5.sp,
                            color = Palette.Text,
                        ),
                    cursorBrush = SolidColor(Palette.Primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(46.dp)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(HeaderBrush)
                    .clickable(enabled = !searching && input.isNotBlank()) { send(input) },
                contentAlignment = Alignment.Center,
            ) {
                if (searching)
                    CircularProgressIndicator(
                        Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                else
                    Icon(
                        IconSend,
                        contentDescription = "إرسال",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
            }
        }
    }

    if (showSettings) {
        ApiKeyBottomSheet(
            hasKey = hasKey,
            onDismiss = { showSettings = false },
            onSaveKey = { key ->
                val saved = withContext(Dispatchers.IO) { keyStore.save(key) }
                hasKey = keyStore.hasKey()
                saved && hasKey
            },
            onDeleteKey = {
                keyStore.clear()
                hasKey = false
            },
            onSavedMessage = {
                state.messages.add(
                    ChatMessage.Plain(
                        "تم حفظ مفتاح Gemini مشفراً على جهازك واختباره بنجاح. " +
                            "الشرح الذكي صار مفعّلاً للمواد المسترجعة فقط."
                    )
                )
            },
            onDeletedMessage = {
                state.messages.add(
                    ChatMessage.Plain(
                        "تم حذف مفتاح Gemini من الجهاز. البحث وعرض النصوص يستمران بالعمل بدونه."
                    )
                )
            },
        )
    }
}

@Composable
private fun SuggestionChip(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxHeight()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Palette.ChipBg)
            .border(1.dp, Color(0xFFC9D6F0), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = Palette.Primary,
            fontFamily = SansArabic,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun UserBubble(text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Box(
            Modifier.fillMaxWidth(0.82f)
                .shadow(
                    4.dp,
                    RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = 6.dp,
                        bottomEnd = 20.dp,
                    ),
                )
                .clip(
                    RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = 6.dp,
                        bottomEnd = 20.dp,
                    )
                )
                .background(HeaderBrush)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Text(
                text,
                color = Color.White,
                fontFamily = SansArabic,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 26.sp,
            )
        }
    }
}

@Composable
private fun PlainBubble(text: String) {
    BlueCard(Modifier.fillMaxWidth()) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Text,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun StepsCard(message: ChatMessage.Steps) {
    BlueCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                message.title,
                fontFamily = KufiArabic,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Palette.Primary,
            )
            Spacer(Modifier.height(8.dp))
            message.steps.forEachIndexed { index, step ->
                Row(Modifier.padding(vertical = 4.dp)) {
                    NumberChipSmall(index + 1)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.Text,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberChipSmall(number: Int) {
    Box(
        Modifier.size(28.dp)
            .clip(CircleShape)
            .background(Palette.ChipBg)
            .border(1.dp, Palette.BorderSoft, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            number.toString(),
            color = Palette.Primary,
            fontFamily = SansArabic,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun AnswerCardView(
    card: ChatMessage.AnswerCard,
    hasKey: Boolean,
    onOpenArticle: (String, Int) -> Unit,
    onOpenSettings: () -> Unit,
    onDiscuss: () -> Unit,
    onSimilar: () -> Unit,
    onSteps: () -> Unit,
) {
    val hit = card.primary
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BlueCard(Modifier.fillMaxWidth(), borderWidth = 1.6f) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "المادة ${hit.flat.article.number} — ${hit.law.title}" +
                            if (hit.law.numberYearLine.isNotBlank()) " ${hit.law.numberYearLine}"
                            else "",
                        fontFamily = KufiArabic,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = Palette.Primary,
                        modifier =
                            Modifier.weight(1f).clickable {
                                onOpenArticle(hit.law.id, hit.flat.position)
                            },
                    )
                }
                if (hit.flat.article.status.isNotBlank() && hit.flat.article.status != "سارية") {
                    Spacer(Modifier.height(8.dp))
                    StatusBadge(hit.flat.article.status)
                    if (hit.flat.article.status == "ملغاة") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "تنبيه: هذه المادة ملغاة، فلا تُعتمد كحكم سارٍ.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.Red,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (hit.flat.article.reviewNote.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    ReviewText(hit.flat.article.reviewNote, hit.flat.article.needsReview)
                }
                if (hit.law.isIncomplete) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        hit.law.incompleteWarning,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Red,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(11.dp))
                Box(Modifier.fillMaxWidth().height(1.5.dp).background(Palette.BorderSoft))
                // نص المادة منفصل عن الشرح
                Row(
                    Modifier.padding(top = 14.dp)
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Palette.QuoteBg)
                        .border(1.dp, Palette.BorderSoft, RoundedCornerShape(14.dp))
                ) {
                    // شريط بداية الاقتباس 4dp كما في المعاينة
                    Box(Modifier.width(4.dp).fillMaxHeight().background(Palette.Border))
                    Text(
                        "«${hit.flat.article.text}»",
                        fontFamily = NaskhArabic,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        lineHeight = 33.sp,
                        color = Palette.Text,
                        modifier =
                            Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 16.dp,
                                bottom = 16.dp,
                            ),
                    )
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    "الشرح — قد يخطئ المساعد. راجع المصدر الرسمي.",
                    color = Palette.Primary,
                    fontFamily = SansArabic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(5.dp))
                when {
                    hit.flat.article.needsReview || hit.law.isIncomplete ->
                        Text(
                            "توقّف الشرح التلقائي لأن هذا النص يحتاج إلى مطابقة مع الوقائع العراقية.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.Amber,
                        )
                    hit.flat.article.status == "ملغاة" ->
                        Text(
                            "تُعرض المادة للتوثيق. راجع هامش الإلغاء.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.Red,
                        )
                    card.explaining ->
                        Text(
                            "جارٍ شرح المادة من نصها فقط…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                        )
                    card.explanation != null ->
                        Text(
                            card.explanation!!,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 15.5.sp,
                            lineHeight = 29.sp,
                            color = Color(0xFF2A3038),
                        )
                    card.explanationError != null ->
                        Text(
                            card.explanationError!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.Red,
                        )
                    !hasKey ->
                        Column {
                            Text(
                                "يمكنك البحث دون مفتاح. أضف مفتاح Gemini لتفعيل الشرح.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.TextSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            ActionPill("إضافة مفتاح الشرح", filled = true) { onOpenSettings() }
                        }
                    else ->
                        Text(
                            "اضغط «ناقش المادة» أو اسأل سؤال متابعة ليشرح المساعد هذه المادة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                        )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(999.dp))
                        .background(Palette.ChipBg)
                        .border(1.dp, Palette.BorderSoft, RoundedCornerShape(999.dp))
                        .padding(horizontal = 15.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        IconBook,
                        contentDescription = null,
                        tint = Palette.Primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        // شارة مختصرة؛ نص المصدر الكامل في بطاقة مصدر المادة
                        "المصدر: " +
                            when {
                                hit.law.sourceName.contains("التسوية") ->
                                    "قاعدة التشريعات العراقية عبر التسوية"
                                hit.law.sourceName.contains("قضيتي") ->
                                    "قاعدة التشريعات العراقية عبر قضيتي"
                                hit.law.sourceName.isNotBlank() -> hit.law.sourceName
                                else -> "النص المضمّن في التطبيق"
                            },
                        color = Palette.Primary,
                        fontFamily = SansArabic,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        Row(
            Modifier.height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            ActionPill("ناقش المادة", Modifier.weight(1f)) { onDiscuss() }
            ActionPill("أحكام مشابهة", Modifier.weight(1f)) { onSimilar() }
            ActionPill("خطوات القضية", Modifier.weight(1f)) { onSteps() }
        }

        if (card.others.isNotEmpty()) {
            Text(
                "مواد أخرى ذات صلة:",
                style = MaterialTheme.typography.labelLarge,
                color = Palette.Primary,
            )
            card.others.forEach { other ->
                BlueCard(
                    Modifier.fillMaxWidth(),
                    onClick = { onOpenArticle(other.law.id, other.flat.position) },
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(
                            "المادة ${other.flat.article.number} — ${other.law.title}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Palette.Primary,
                        )
                        if (
                            other.flat.article.status.isNotBlank() &&
                                other.flat.article.status != "سارية"
                        ) {
                            StatusBadge(other.flat.article.status)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            other.flat.article.text,
                            fontFamily = NaskhArabic,
                            fontSize = 15.sp,
                            lineHeight = 25.sp,
                            color = Palette.Text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** حالة نتيجة حفظ/اختبار المفتاح داخل الورقة. */
enum class ApiKeySheetStatus {
    Idle,
    Testing,
    Success,
    Failure,
}

/**
 * ورقة سفلية لإدخال مفتاح Gemini: خطوات، رابط Google AI Studio، لصق من الحافظة، إظهار/إخفاء، تحقق
 * فوري من الصيغة، واختبار اتصال حقيقي عند الحفظ. المفتاح يُحفظ مشفراً بـ Keystore ولا يظهر كاملاً
 * بعد الحفظ، ولا يُطلب إرساله لأي أحد.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApiKeyBottomSheet(
    hasKey: Boolean,
    onDismiss: () -> Unit,
    onSaveKey: suspend (String) -> Boolean,
    onDeleteKey: () -> Unit,
    onSavedMessage: () -> Unit,
    onDeletedMessage: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        ApiKeySheetContent(
            hasKey = hasKey,
            onSaveKey = onSaveKey,
            onDeleteKey = onDeleteKey,
            onSavedMessage = onSavedMessage,
            onDeletedMessage = onDeletedMessage,
            onClose = onDismiss,
        )
    }
}

@Composable
internal fun ApiKeySheetContent(
    hasKey: Boolean,
    onSaveKey: suspend (String) -> Boolean,
    onDeleteKey: () -> Unit,
    onSavedMessage: () -> Unit = {},
    onDeletedMessage: () -> Unit = {},
    onClose: () -> Unit = {},
    initialStatus: ApiKeySheetStatus = ApiKeySheetStatus.Idle,
    initialStatusMessage: String? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(initialStatus) }
    var statusMessage by remember { mutableStateOf(initialStatusMessage) }
    var savedNow by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val formatError = GeminiClient.formatError(key)
    val effectiveHasKey = hasKey || savedNow

    Column(
        Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(HeaderBrush),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    IconKey,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "مفتاح Gemini للشرح الذكي",
                    fontFamily = KufiArabic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = Palette.Primary,
                )
                Text(
                    if (effectiveHasKey) "الحالة: مفتاح محفوظ ومفعّل على هذا الجهاز"
                    else "الحالة: لا يوجد مفتاح محفوظ بعد",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (effectiveHasKey) Color(0xFF1E7A34) else Palette.TextSecondary,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // خطوات الحصول على المفتاح
        StepRow(1, "افتح Google AI Studio بحساب Google الخاص بك.")
        StepRow(2, "اضغط «Get API key» ثم «Create API key» وانسخ المفتاح.")
        StepRow(3, "ارجع هنا والصقه بالأسفل ثم اضغط «حفظ واختبار». لا ترسل المفتاح لأي أحد.")

        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Palette.ChipBg)
                .border(1.dp, Palette.BorderSoft, RoundedCornerShape(16.dp))
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, "https://aistudio.google.com/apikey".toUri())
                        )
                    }
                }
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                IconExternal,
                contentDescription = null,
                tint = Palette.Primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "افتح Google AI Studio لإنشاء مفتاح",
                fontFamily = SansArabic,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Palette.Primary,
            )
        }

        Spacer(Modifier.height(16.dp))

        if (effectiveHasKey && key.isEmpty() && status != ApiKeySheetStatus.Failure) {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFE7F4EA))
                    .border(1.dp, Color(0xFFB9DCC2), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    IconCheck,
                    contentDescription = null,
                    tint = Color(0xFF1E7A34),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "المفتاح المحفوظ: •••••••••••• (مشفر على جهازك ولا يظهر كاملاً)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E7A34),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "لاستبداله الصق مفتاحاً جديداً بالأسفل:",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = key,
            onValueChange = {
                key = it
                if (status != ApiKeySheetStatus.Testing) {
                    status = ApiKeySheetStatus.Idle
                    statusMessage = null
                }
            },
            label = { Text("مفتاح Gemini", fontFamily = SansArabic) },
            placeholder = { Text("الصق المفتاح هنا", fontFamily = SansArabic) },
            singleLine = true,
            isError = formatError != null,
            visualTransformation =
                if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions =
                KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            trailingIcon = {
                Icon(
                    if (visible) IconEyeOff else IconEye,
                    contentDescription = if (visible) "إخفاء المفتاح" else "إظهار المفتاح",
                    tint = Palette.Primary,
                    modifier = Modifier.size(24.dp).clickable { visible = !visible },
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )

        when {
            formatError != null -> StatusText(formatError, Palette.Red)
            key.isNotBlank() ->
                StatusText(
                    "صيغة المفتاح سليمة ظاهرياً — الحفظ يختبر الاتصال فعلياً.",
                    Color(0xFF1E7A34),
                )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // لصق من الحافظة بضغطة
            Row(
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .border(1.4.dp, Palette.Border, RoundedCornerShape(16.dp))
                    .clickable {
                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                        if (pasted.isNotEmpty()) {
                            key = pasted
                            status = ApiKeySheetStatus.Idle
                            statusMessage = null
                        } else {
                            status = ApiKeySheetStatus.Failure
                            statusMessage = "الحافظة فارغة — انسخ المفتاح أولاً ثم اضغط لصق."
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    IconPaste,
                    contentDescription = null,
                    tint = Palette.Primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    "لصق المفتاح",
                    fontFamily = SansArabic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = Palette.Primary,
                )
            }
            // حفظ + اختبار اتصال حقيقي
            Row(
                Modifier.weight(1.2f)
                    .fillMaxHeight()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (
                            key.isNotBlank() &&
                                formatError == null &&
                                status != ApiKeySheetStatus.Testing
                        )
                            HeaderBrush
                        else BrushSolidDisabled
                    )
                    .clickable(
                        enabled =
                            key.isNotBlank() &&
                                formatError == null &&
                                status != ApiKeySheetStatus.Testing
                    ) {
                        val candidate = key.trim()
                        status = ApiKeySheetStatus.Testing
                        statusMessage = "جارٍ اختبار الاتصال مع Google…"
                        scope.launch {
                            when (val result = GeminiClient.testKey(candidate)) {
                                is GeminiClient.Result.Success -> {
                                    if (onSaveKey(candidate)) {
                                        savedNow = true
                                        key = ""
                                        visible = false
                                        status = ApiKeySheetStatus.Success
                                        statusMessage =
                                            "نجح الاختبار وتم حفظ المفتاح مشفراً على جهازك. الشرح الذكي مفعّل الآن."
                                        onSavedMessage()
                                    } else {
                                        status = ApiKeySheetStatus.Failure
                                        statusMessage =
                                            "المفتاح صحيح لكن تعذّر حفظه مشفراً على هذا الجهاز. حاول مرة ثانية."
                                    }
                                }
                                is GeminiClient.Result.Failure -> {
                                    status = ApiKeySheetStatus.Failure
                                    statusMessage = result.message + " لم يُحفظ شيء."
                                }
                            }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (status == ApiKeySheetStatus.Testing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (status == ApiKeySheetStatus.Testing) "جارٍ الاختبار…" else "حفظ واختبار",
                    fontFamily = SansArabic,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }

        statusMessage?.let { message ->
            Spacer(Modifier.height(12.dp))
            val (bg, fg) =
                when (status) {
                    ApiKeySheetStatus.Success -> Color(0xFFE7F4EA) to Color(0xFF1E7A34)
                    ApiKeySheetStatus.Failure -> Color(0xFFFDECEA) to Palette.Red
                    else -> Palette.ChipBg to Palette.Primary
                }
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (status == ApiKeySheetStatus.Success) {
                    Icon(
                        IconCheck,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            "تنبيه خصوصية: المفتاح يبقى مشفراً على جهازك (Android Keystore) ولا يُرسل إلا إلى Google " +
                "عند طلب الشرح، وعندها يُرسل سؤالك والمواد المسترجعة أيضاً إلى Google لمعالجتها، " +
                "فلا تدخل أسماء أو بيانات سرية في أسئلتك. بدون مفتاح يعمل البحث وعرض النصوص كاملاً.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
            lineHeight = 21.sp,
        )

        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (effectiveHasKey) {
                TextButton(onClick = { confirmDelete = true }) {
                    Text(
                        "حذف المفتاح",
                        fontFamily = SansArabic,
                        fontWeight = FontWeight.Bold,
                        color = Palette.Red,
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }
            TextButton(onClick = onClose) {
                Text(
                    if (status == ApiKeySheetStatus.Success) "تم" else "إغلاق",
                    fontFamily = SansArabic,
                    fontWeight = FontWeight.Bold,
                    color = Palette.Primary,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Color.White,
            title = {
                Text(
                    "حذف مفتاح Gemini؟",
                    fontFamily = KufiArabic,
                    fontWeight = FontWeight.Bold,
                    color = Palette.Primary,
                )
            },
            text = {
                Text(
                    "سيُحذف المفتاح من هذا الجهاز ويتوقف الشرح الذكي، " +
                        "بينما يستمر البحث وعرض نصوص القوانين بالعمل كاملاً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Text,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteKey()
                        savedNow = false
                        key = ""
                        status = ApiKeySheetStatus.Idle
                        statusMessage = "تم حذف المفتاح من الجهاز."
                        onDeletedMessage()
                    }
                ) {
                    Text(
                        "حذف",
                        fontFamily = SansArabic,
                        fontWeight = FontWeight.Bold,
                        color = Palette.Red,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("إلغاء", fontFamily = SansArabic, color = Palette.TextSecondary)
                }
            },
        )
    }
}

private val BrushSolidDisabled = androidx.compose.ui.graphics.SolidColor(Color(0xFF9DB1D8))

@Composable
private fun StepRow(number: Int, text: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        NumberChipSmall(number)
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Text,
            modifier = Modifier.weight(1f).padding(top = 3.dp),
        )
    }
}

@Composable
private fun StatusText(text: String, color: Color) {
    Spacer(Modifier.height(6.dp))
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Bold,
        color = color,
    )
}
