package iq.qawanin.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import iq.qawanin.app.assistant.ApiKeyStore
import iq.qawanin.app.assistant.AssistantEngine
import iq.qawanin.app.data.Law
import iq.qawanin.app.data.LawCatalog
import iq.qawanin.app.data.LawRepository
import iq.qawanin.app.data.stateFor
import iq.qawanin.app.ui.ApiKeySheetContent
import iq.qawanin.app.ui.ApiKeySheetStatus
import iq.qawanin.app.ui.ArticleScreen
import iq.qawanin.app.ui.AssistantScreen
import iq.qawanin.app.ui.AssistantState
import iq.qawanin.app.ui.BottomBar
import iq.qawanin.app.ui.ChatMessage
import iq.qawanin.app.ui.ComprehensiveSearchScreen
import iq.qawanin.app.ui.HeaderBrush
import iq.qawanin.app.ui.HomeScreen
import iq.qawanin.app.ui.LawScreen
import iq.qawanin.app.ui.Palette
import iq.qawanin.app.ui.QawaninTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * لقطات حقيقية من شاشات التطبيق وبياناته المضمّنة (assets/laws) بمقاس هاتف 412×915dp عبر
 * Robolectric native graphics. الإخراج إلى build/screenshots نسبة إلى مجلد وحدة التطبيق.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class ScreenshotTest {

    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val shotsDir: File = File("build/screenshots").apply { mkdirs() }
    private val context
        get() = RuntimeEnvironment.getApplication()

    private val laws: Map<String, Law> by lazy { runBlocking { LawRepository.loadAll(context) } }

    @Test
    fun realDataLoadsWithExpectedCounts() {
        val expected =
            mapOf(
                "constitution" to 144,
                "civil-code" to 1383,
                "penal-code" to 506,
                "civil-procedure" to 325,
                "criminal-procedure" to 373,
                "personal-status" to 94,
                "jaafari-code" to 337,
            )
        assertEquals(expected.keys, laws.keys)
        expected.forEach { (id, count) ->
            assertEquals("$id article count", count, laws.getValue(id).articleCount)
            assertEquals("$id totalArticles", count, laws.getValue(id).totalArticles)
        }
        println("LAW_COUNTS " + laws.entries.joinToString { "${it.key}=${it.value.articleCount}" })
    }

    private fun capture(
        name: String,
        withBottomBar: Boolean = true,
        fontScale: Float = 1.0f,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            QawaninTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(density.density, fontScale),
                ) {
                    Column(Modifier.fillMaxSize().background(Palette.Background)) {
                        Box(Modifier.weight(1f)) { content() }
                        if (withBottomBar) {
                            BottomBar(assistantSelected = false, onHome = {}, onAssistant = {})
                        }
                    }
                }
            }
        }
        if (name.startsWith("04-") || name.startsWith("12-")) {
            composeRule.waitUntil(15000) {
                composeRule
                    .onAllNodesWithText("عدد النتائج", substring = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
        }
        composeRule.waitForIdle()
        File(shotsDir, name).outputStream().use { output ->
            val frame =
                composeRule.runOnIdle {
                    val root = composeRule.activity.findViewById<View>(android.R.id.content)
                    Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
                        root.draw(Canvas(it))
                    }
                }
            check(frame.width > 0 && frame.height > 0)
            check(frame.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
        println("SHOT $name -> ${File(shotsDir, name).absolutePath}")
    }

    @Test
    fun home() =
        capture("01-home.png") {
            HomeScreen(laws = laws, loading = false, onOpenLaw = {}, onOpenSearch = {})
        }

    @Test
    fun constitutionChapters() =
        capture("02-constitution.png") {
            val meta = LawCatalog.meta("constitution")!!
            LawScreen(
                meta = meta,
                state = stateFor(meta, laws),
                jaafariState = null,
                onBack = {},
                onOpenSection = { _, _ -> },
                onOpenArticle = { _, _ -> },
                onOpenJaafari = {},
                onOpenChapter = { _, _ -> },
            )
        }

    @Test
    fun disputedArticle() =
        capture("13-civil-513.png") {
            ArticleScreen(
                law = laws.getValue("civil-code"),
                position = 513,
                onBack = {},
                onNavigate = {},
                onDiscuss = { _, _ -> },
            )
        }

    @Test
    fun article446() =
        capture("03-article-446.png") {
            val penal = laws.getValue("penal-code")
            val flat = penal.findByNumber(446)!!
            ArticleScreen(
                law = penal,
                position = flat.position,
                onBack = {},
                onNavigate = {},
                onDiscuss = { _, _ -> },
            )
        }

    @Test
    fun comprehensiveSearch() =
        capture("04-search.png") {
            ComprehensiveSearchScreen(
                laws = laws,
                initialQuery = "السرقة",
                onBack = {},
                onOpenArticle = { _, _ -> },
            )
        }

    @Test
    fun assistantTheftAnswer() {
        val answer = AssistantEngine.answer("شنو عقوبة السرقة؟", laws.values.toList())
        assertTrue("assistant must find a text", answer is AssistantEngine.Answer.Found)
        val hits = (answer as AssistantEngine.Answer.Found).hits
        println(
            "ASSISTANT_TOP " +
                hits.take(5).joinToString {
                    "${it.law.id}:${it.flat.article.number}(${String.format("%.2f", it.score)})"
                }
        )
        val state =
            AssistantState().apply {
                welcomed = true
                messages.add(ChatMessage.User("شنو عقوبة السرقة؟"))
                messages.add(ChatMessage.AnswerCard(hits.first(), hits.drop(1).take(2)))
            }
        capture("05-assistant.png", withBottomBar = false) {
            AssistantScreen(
                state = state,
                laws = laws,
                keyStore = ApiKeyStore(context),
                onBack = {},
                onOpenArticle = { _, _ -> },
            )
        }
    }

    // مقياس خط أكبر كما على الهواتف الصغيرة: لا قص ولا تفاوت بطاقات
    @Test
    fun homeLargeFont() =
        capture("08-home-fs130.png", fontScale = 1.3f) {
            HomeScreen(laws = laws, loading = false, onOpenLaw = {}, onOpenSearch = {})
        }

    @Test
    fun assistantLargeFont() {
        val state =
            AssistantState().apply {
                welcomed = true
                messages.add(
                    ChatMessage.Plain(
                        "أهلاً بك. اسألني عن أي موضوع قانوني، وسأبحث أولاً في نصوص القوانين المضمّنة " +
                            "وأعرض نص المادة كما هو مع مصدره. إن لم أجد نصاً واضحاً سأقول ذلك صراحة دون تخمين."
                    )
                )
            }
        capture("09-assistant-fs130.png", withBottomBar = false, fontScale = 1.3f) {
            AssistantScreen(
                state = state,
                laws = laws,
                keyStore = ApiKeyStore(context),
                onBack = {},
                onOpenArticle = { _, _ -> },
            )
        }
    }

    @Test
    fun lawSectionsLargeFont() =
        capture("10-law-fs115.png", fontScale = 1.15f) {
            val meta = LawCatalog.meta("criminal-procedure")!!
            LawScreen(
                meta = meta,
                state = stateFor(meta, laws),
                jaafariState = null,
                onBack = {},
                onOpenSection = { _, _ -> },
                onOpenArticle = { _, _ -> },
                onOpenJaafari = {},
                onOpenChapter = { _, _ -> },
            )
        }

    @Test
    fun articleLargeFont() =
        capture("11-article-fs115.png", fontScale = 1.15f) {
            val penal = laws.getValue("penal-code")
            val flat = penal.findByNumber(446)!!
            ArticleScreen(
                law = penal,
                position = flat.position,
                onBack = {},
                onNavigate = {},
                onDiscuss = { _, _ -> },
            )
        }

    @Test
    fun searchLargeFont() =
        capture("12-search-fs115.png", fontScale = 1.15f) {
            ComprehensiveSearchScreen(
                laws = laws,
                initialQuery = "السرقة",
                onBack = {},
                onOpenArticle = { _, _ -> },
            )
        }

    @Test
    fun repealedArticleWithFootnotes() =
        capture("06-article-repealed-footnotes.png") {
            val civil = laws.getValue("civil-code")
            val flat = civil.findByNumber(13)!!
            assertEquals("ملغاة", flat.article.status)
            assertTrue("footnotes must reach article screen", flat.article.footnotes.isNotBlank())
            ArticleScreen(
                law = civil,
                position = flat.position,
                onBack = {},
                onNavigate = {},
                onDiscuss = { _, _ -> },
            )
        }

    @Test
    fun assistantRepealedAnswer() {
        val civil = laws.getValue("civil-code")
        val flat = civil.findByNumber(13)!!
        val hit = iq.qawanin.app.search.SearchHit(civil, flat, 100.0, 1, 1)
        val card =
            ChatMessage.AnswerCard(hit, emptyList()).apply {
                explanation = "هذه المادة ملغاة بموجب قانون الإثبات، فلا تُعتمد كحكم سارٍ."
            }
        val state =
            AssistantState().apply {
                welcomed = true
                messages.add(ChatMessage.User("شنو نص المادة 13 مدني؟"))
                messages.add(card)
            }
        capture("07-assistant-repealed.png", withBottomBar = false) {
            AssistantScreen(
                state = state,
                laws = laws,
                keyStore = ApiKeyStore(context),
                onBack = {},
                onOpenArticle = { _, _ -> },
            )
        }
    }

    /**
     * لقطة Edge-to-edge: أشرطة نظام ظاهرة فوق المحتوى كما على الجهاز — شريط حالة شفاف بأيقونات
     * فاتحة فوق امتداد الترويسة الزرقاء، ومقبض تنقل أسفل الشاشة فوق الخلفية. (Robolectric لا يرسم
     * أشرطة النظام، فتُرسم هنا بنفس المواضع والألوان التي يفرضها enableEdgeToEdge + حشوات insets في
     * التطبيق.)
     */
    private fun captureEdge(
        name: String,
        withBottomBar: Boolean = true,
        fontScale: Float = 1.15f,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            QawaninTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(density.density, fontScale),
                ) {
                    Box(Modifier.fillMaxSize().background(Palette.Background)) {
                        Column(Modifier.fillMaxSize()) {
                            // امتداد الترويسة الزرقاء تحت شريط الحالة الشفاف
                            Box(Modifier.fillMaxWidth().height(30.dp).background(HeaderBrush))
                            Box(Modifier.weight(1f)) { content() }
                            if (withBottomBar) {
                                BottomBar(assistantSelected = false, onHome = {}, onAssistant = {})
                            }
                            Spacer(Modifier.height(26.dp))
                        }
                        // شريط الحالة: وقت وأيقونات فاتحة فوق الأزرق
                        Row(
                            Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "3:19 PM",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "79%",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        // مقبض التنقل بالإيماءات أسفل الشاشة
                        Box(
                            Modifier.align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .width(120.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF3A4150))
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        File(shotsDir, name).outputStream().use { output ->
            val frame =
                composeRule.runOnIdle {
                    val root = composeRule.activity.findViewById<View>(android.R.id.content)
                    Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
                        root.draw(Canvas(it))
                    }
                }
            check(frame.width > 0 && frame.height > 0)
            check(frame.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
        println("SHOT $name -> ${File(shotsDir, name).absolutePath}")
    }

    @Test
    fun homeEdgeToEdge() =
        captureEdge("15-home-edge.png") {
            HomeScreen(laws = laws, loading = false, onOpenLaw = {}, onOpenSearch = {})
        }

    @Test
    fun assistantEdgeToEdge() {
        val state =
            AssistantState().apply {
                welcomed = true
                messages.add(
                    ChatMessage.Plain(
                        "أهلاً بك. اسألني عن أي موضوع قانوني، وسأبحث أولاً في نصوص القوانين المضمّنة " +
                            "وأعرض نص المادة كما هو مع مصدره."
                    )
                )
            }
        captureEdge("16-assistant-edge.png", withBottomBar = false) {
            AssistantScreen(
                state = state,
                laws = laws,
                keyStore = ApiKeyStore(context),
                onBack = {},
                onOpenArticle = { _, _ -> },
            )
        }
    }

    /** ورقة مفتاح Gemini كما تظهر أسفل الشاشة، بخط أكبر. */
    private fun captureKeySheet(
        name: String,
        hasKey: Boolean,
        status: ApiKeySheetStatus = ApiKeySheetStatus.Idle,
        message: String? = null,
    ) {
        composeRule.setContent {
            QawaninTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(density.density, 1.15f),
                ) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF20242E))) {
                        Column(
                            Modifier.align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                                .background(Color.White)
                                .padding(top = 10.dp)
                        ) {
                            ApiKeySheetContent(
                                hasKey = hasKey,
                                onSaveKey = { true },
                                onDeleteKey = {},
                                initialStatus = status,
                                initialStatusMessage = message,
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        File(shotsDir, name).outputStream().use { output ->
            val frame =
                composeRule.runOnIdle {
                    val root = composeRule.activity.findViewById<View>(android.R.id.content)
                    Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
                        root.draw(Canvas(it))
                    }
                }
            check(frame.width > 0 && frame.height > 0)
            check(frame.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
        println("SHOT $name -> ${File(shotsDir, name).absolutePath}")
    }

    @Test fun apiKeySheetNoKey() = captureKeySheet("17-apikey-sheet-nokey.png", hasKey = false)

    @Test
    fun apiKeySheetSaved() =
        captureKeySheet(
            "18-apikey-sheet-saved.png",
            hasKey = true,
            status = ApiKeySheetStatus.Success,
            message = "نجح الاختبار وتم حفظ المفتاح مشفراً على جهازك. الشرح الذكي مفعّل الآن.",
        )
}
