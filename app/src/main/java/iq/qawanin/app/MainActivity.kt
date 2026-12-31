package iq.qawanin.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import iq.qawanin.app.assistant.ApiKeyStore
import iq.qawanin.app.data.Law
import iq.qawanin.app.data.LawCatalog
import iq.qawanin.app.data.LawRepository
import iq.qawanin.app.data.stateFor
import iq.qawanin.app.search.SearchHit
import iq.qawanin.app.ui.ArticleScreen
import iq.qawanin.app.ui.AssistantScreen
import iq.qawanin.app.ui.AssistantState
import iq.qawanin.app.ui.BlueHeader
import iq.qawanin.app.ui.BottomBar
import iq.qawanin.app.ui.ChapterScreen
import iq.qawanin.app.ui.ComprehensiveSearchScreen
import iq.qawanin.app.ui.EmptyMessage
import iq.qawanin.app.ui.HomeScreen
import iq.qawanin.app.ui.LawScreen
import iq.qawanin.app.ui.Palette
import iq.qawanin.app.ui.QawaninTheme
import iq.qawanin.app.ui.SectionScreen

private sealed interface Screen {
    data object Home : Screen

    data class LawDetail(val lawId: String) : Screen

    data class SectionDetail(val lawId: String, val sectionIndex: Int) : Screen

    data class ChapterDetail(val lawId: String, val chapterIndex: Int) : Screen

    data class ArticleDetail(val lawId: String, val position: Int) : Screen

    data class Search(val initialQuery: String) : Screen

    data object Assistant : Screen
}

// Keep loaded text and the back stack through rotation. Neither the chat nor the
// API key is serialized into the system's saved-instance bundle.
private class LibrarySession : ViewModel() {
    var laws by mutableStateOf<Map<String, Law>>(emptyMap())
    var loading by mutableStateOf(true)
    val stack = mutableStateListOf<Screen>(Screen.Home)
    val assistant = AssistantState()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge-to-edge كامل: المحتوى يمتد تحت شريطي الحالة والتنقل الشفافين.
        // أيقونات حالة فاتحة (dark style) فوق الترويسة الزرقاء، وأيقونات تنقل
        // داكنة (light style) فوق خلفية التطبيق الفاتحة أسفل الشاشة.
        // الحشوات الفعلية داخل الواجهة: statusBarsPadding في BlueHeader،
        // وnavigationBarsPadding حول الشريط السفلي، واتحاد navigationBars+ime
        // في شاشة المساعد حتى لا يختفي حقل الإدخال تحت أي منهما.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle =
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            QawaninTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    QawaninApp()
                }
            }
        }
    }
}

@Composable
private fun QawaninApp() {
    val context = LocalContext.current
    val session = viewModel { LibrarySession() }
    val laws = session.laws
    val loading = session.loading
    val stack = session.stack
    val assistantState = session.assistant
    val savedScreens = rememberSaveableStateHolder()
    val keyStore = remember { ApiKeyStore(context.applicationContext) }

    LaunchedEffect(Unit) {
        if (session.loading) {
            session.laws = LawRepository.loadAll(context.applicationContext)
            session.loading = false
        }
    }

    val current = stack.last()
    fun back() {
        if (stack.size > 1) {
            savedScreens.removeState(stack.lastIndex)
            stack.removeAt(stack.lastIndex)
        }
    }
    fun push(screen: Screen) {
        if (stack.last() == screen) return
        // Returning to a conversation must not create an endless article/chat loop.
        if (screen is Screen.Assistant && stack.contains(Screen.Assistant)) {
            while (stack.last() != Screen.Assistant) back()
        } else stack.add(screen)
    }
    fun openArticle(lawId: String, position: Int) = push(Screen.ArticleDetail(lawId, position))
    fun discuss(lawId: String, position: Int) {
        val law = laws[lawId]
        val flat = law?.articleAt(position)
        if (law != null && flat != null) {
            assistantState.contextHit =
                SearchHit(law, flat, score = 100.0, matchedTokens = 1, totalTokens = 1)
        }
        if (current !is Screen.Assistant) push(Screen.Assistant)
    }

    BackHandler(enabled = stack.size > 1) { back() }

    Box(Modifier.fillMaxSize().background(Palette.Background)) {
        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        ) {
            Box(Modifier.weight(1f)) {
                savedScreens.SaveableStateProvider(stack.lastIndex) {
                    when (val screen = current) {
                        Screen.Home ->
                            HomeScreen(
                                laws = laws,
                                loading = loading,
                                onOpenLaw = { push(Screen.LawDetail(it)) },
                                onOpenSearch = { push(Screen.Search(it)) },
                            )
                        is Screen.LawDetail -> {
                            val meta = LawCatalog.meta(screen.lawId)
                            if (meta == null) {
                                MissingLawScreen { back() }
                            } else {
                                LawScreen(
                                    meta = meta,
                                    state = stateFor(meta, laws),
                                    jaafariState = stateFor(LawCatalog.jaafari, laws),
                                    onBack = { back() },
                                    onOpenSection = { lawId, idx ->
                                        push(Screen.SectionDetail(lawId, idx))
                                    },
                                    onOpenArticle = { lawId, pos -> openArticle(lawId, pos) },
                                    onOpenJaafari = {
                                        push(Screen.LawDetail(LawCatalog.jaafari.id))
                                    },
                                    onOpenChapter = { lawId, idx ->
                                        push(Screen.ChapterDetail(lawId, idx))
                                    },
                                )
                            }
                        }
                        is Screen.ChapterDetail -> {
                            val law = laws[screen.lawId]
                            if (law == null) {
                                MissingLawScreen { back() }
                            } else {
                                ChapterScreen(
                                    law = law,
                                    chapterIndex = screen.chapterIndex,
                                    onBack = { back() },
                                    onOpenSection = { idx ->
                                        push(Screen.SectionDetail(screen.lawId, idx))
                                    },
                                    onOpenArticle = { pos -> openArticle(screen.lawId, pos) },
                                )
                            }
                        }
                        is Screen.SectionDetail -> {
                            val law = laws[screen.lawId]
                            if (law == null) {
                                MissingLawScreen { back() }
                            } else {
                                SectionScreen(
                                    law = law,
                                    sectionIndex = screen.sectionIndex,
                                    onBack = { back() },
                                    onOpenArticle = { pos -> openArticle(screen.lawId, pos) },
                                )
                            }
                        }
                        is Screen.ArticleDetail -> {
                            val law = laws[screen.lawId]
                            if (law == null) {
                                MissingLawScreen { back() }
                            } else {
                                ArticleScreen(
                                    law = law,
                                    position = screen.position,
                                    onBack = { back() },
                                    onNavigate = { pos ->
                                        // السابق/التالي يستبدل المادة الحالية حتى لا يتضخم مكدس
                                        // الرجوع
                                        stack[stack.lastIndex] =
                                            Screen.ArticleDetail(screen.lawId, pos)
                                    },
                                    onDiscuss = { lawId, pos -> discuss(lawId, pos) },
                                )
                            }
                        }
                        is Screen.Search ->
                            ComprehensiveSearchScreen(
                                laws = laws,
                                initialQuery = screen.initialQuery,
                                onBack = { back() },
                                onOpenArticle = { lawId, pos -> openArticle(lawId, pos) },
                            )
                        Screen.Assistant ->
                            AssistantScreen(
                                state = assistantState,
                                laws = laws,
                                keyStore = keyStore,
                                onBack = { back() },
                                onOpenArticle = { lawId, pos -> openArticle(lawId, pos) },
                            )
                    }
                }
            }
            // التبويبات تختفي داخل المساعد (شاشة محادثة كاملة بزر رجوع)
            if (current !is Screen.Assistant) {
                Box(Modifier.background(Palette.Card).navigationBarsPadding()) {
                    BottomBar(
                        assistantSelected = false,
                        onHome = { while (stack.size > 1) back() },
                        onAssistant = { push(Screen.Assistant) },
                    )
                }
            }
        }
    }
}

/** قانون غائب/تالف: رسالة صريحة مع رجوع بدل صندوق فارغ. */
@Composable
private fun MissingLawScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BlueHeader(title = "تعذّر عرض النص", onBack = onBack)
        Column(Modifier.padding(18.dp)) {
            EmptyMessage(title = "تعذّر عرض النص", body = "تعذّر فتح هذا القانون من ملفات التطبيق.")
        }
    }
}
