package iq.qawanin.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import iq.qawanin.app.data.*
import iq.qawanin.app.search.SearchEngine
import iq.qawanin.app.search.SearchHit
import kotlinx.coroutines.*

private fun lawIcon(id: String): ImageVector =
    when (id) {
        "constitution" -> IconColumns
        "civil-code" -> IconBook
        "penal-code" -> IconScales
        "civil-procedure" -> IconDocument
        "criminal-procedure" -> IconGavel
        "personal-status" -> IconPeople
        else -> IconBook
    }

private fun accent(id: String) =
    when (id) {
        "constitution" -> Color(0xFFA26B20)
        "penal-code" -> Color(0xFFAC4D46)
        "civil-procedure" -> Color(0xFF3469A4)
        "criminal-procedure" -> Color(0xFF725596)
        "personal-status" -> Color(0xFF23777D)
        else -> Palette.Primary
    }

private val cardGap = Arrangement.spacedBy(10.dp)
private val listPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 22.dp)

@Composable
fun HomeScreen(
    laws: Map<String, Law>,
    loading: Boolean,
    onOpenLaw: (String) -> Unit,
    onOpenSearch: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val total = laws.values.sumOf { it.articleCount }
    val ready = !loading && laws.size == LawCatalog.all.size && laws.values.none { it.isIncomplete }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "title") {
            Box(Modifier.fillMaxWidth()) {
                Box(Modifier.matchParentSize().padding(bottom = 27.dp).background(HeaderBrush))
                Column(Modifier.statusBarsPadding().padding(horizontal = 17.dp)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 122.dp).padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                Modifier.width(32.dp)
                                    .height(3.dp)
                                    .background(Palette.Gold, RoundedCornerShape(3.dp))
                            )
                            Text(
                                "القوانين العراقية",
                                fontFamily = KufiArabic,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                lineHeight = 37.sp,
                                color = Color.White,
                            )
                            Text(
                                when {
                                    loading -> "جارٍ تحميل القوانين…"
                                    !ready -> "تعذّر تحميل بعض النصوص"
                                    else -> "${digits(total)} مادة في المكتبة"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD6E6E8),
                            )
                        }
                        Box(Modifier.fillMaxWidth(.32f)) {
                            CourtFacade(Modifier.fillMaxWidth().aspectRatio(1.4f))
                        }
                    }
                    SearchField(
                        query,
                        { query = it },
                        "ابحث بكلمة أو رقم مادة",
                        onSearch = { onOpenSearch(query.trim()) },
                        height = 59,
                        cornerRadius = 18,
                    )
                }
            }
        }
        item(key = "heading") {
            Row(
                Modifier.fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 21.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                Text(
                    "فهرس القوانين",
                    fontFamily = KufiArabic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    lineHeight = 26.sp,
                    color = Palette.Text,
                )
                HorizontalDivider(Modifier.weight(1f), color = Palette.BorderSoft)
            }
        }
        items(LawCatalog.homeLaws, key = { it.id }) { meta ->
            val law = laws[meta.id]
            val detail =
                when {
                    loading -> "جارٍ التحميل…"
                    law == null -> "تعذّر تحميل النص"
                    law.isIncomplete -> "النص غير مكتمل"
                    else -> {
                        val line =
                            if (law.number.isBlank()) "لسنة ${law.year}" else law.numberYearLine
                        "$line  ·  ${countText(law.articleCount)}"
                    }
                }
            BlueCard(
                Modifier.padding(horizontal = 16.dp).padding(bottom = 9.dp).fillMaxWidth(),
                onClick = if (loading) null else ({ onOpenLaw(meta.id) }),
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 78.dp)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconChip(lawIcon(meta.id), accent(meta.id))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (meta.id == "constitution") "دستور جمهورية العراق"
                            else meta.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Palette.Text,
                        )
                        Text(
                            detail,
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                if (!loading && (law == null || law.isIncomplete)) Palette.Red
                                else Palette.TextSecondary,
                        )
                    }
                    Chevron()
                }
            }
        }
    }
}

@Composable
private fun Chevron() {
    Icon(IconChevron, null, Modifier.size(18.dp), tint = Color(0xFF8397A4))
}

// Discard superseded queries before updating the UI. No indexing on the main thread.
@Composable
private fun resultsFor(query: String, laws: List<Law>): List<SearchHit>? {
    val term = query.trim()
    val result = remember(term, laws) { mutableStateOf<List<SearchHit>?>(null) }
    LaunchedEffect(term, laws) {
        if (term.isEmpty()) return@LaunchedEffect
        if (SearchEngine.requestedNumber(term) == null) delay(140)
        result.value =
            withContext(Dispatchers.Default) {
                SearchEngine.search(term, laws, limit = Int.MAX_VALUE)
            }
    }
    return result.value
}

private fun LazyListScope.hits(
    results: List<SearchHit>?,
    showLaw: Boolean,
    open: (SearchHit) -> Unit,
) {
    when {
        results == null ->
            item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Palette.Primary) }
        results.isEmpty() ->
            item { EmptyMessage("لا توجد نتائج", "جرّب رقم المادة أو كلمات من نصّها.") }
        else -> {
            item {
                Text(
                    "عدد النتائج  ${digits(results.size)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.TextSecondary,
                )
            }
            items(results, key = { "${it.law.id}-${it.flat.position}" }) { hit ->
                ArticleRow(
                    hit.flat,
                    showSection = true,
                    lawTitle = if (showLaw) hit.law.title else null,
                ) {
                    open(hit)
                }
            }
        }
    }
}

@Composable
fun ComprehensiveSearchScreen(
    laws: Map<String, Law>,
    initialQuery: String,
    onBack: () -> Unit,
    onOpenArticle: (String, Int) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    val all = remember(laws) { LawCatalog.all.mapNotNull { laws[it.id] } }
    val results = resultsFor(query, all)
    Column(Modifier.fillMaxSize()) {
        BlueHeader("البحث الشامل", onBack = onBack)
        SearchField(
            query,
            { query = it },
            "كلمة أو عبارة أو رقم مادة",
            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp),
        )
        key(query) {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = listPadding,
                verticalArrangement = cardGap,
            ) {
                if (query.isBlank())
                    item {
                        EmptyMessage(
                            "ابحث في المكتبة",
                            "اكتب كلمة من النص، أو اذكر رقم المادة واسم القانون معاً.",
                        )
                    }
                else hits(results, true) { onOpenArticle(it.law.id, it.flat.position) }
            }
        }
    }
}

data class ChapterGroup(val title: String, val sectionIndices: List<Int>)

val constitutionChapters =
    listOf(
        ChapterGroup("المبادئ الأساسية", listOf(0)),
        ChapterGroup("الحقوق والحريات", listOf(1, 2, 3)),
        ChapterGroup("السلطات الاتحادية", (4..15).toList()),
        ChapterGroup("اختصاصات السلطات الاتحادية", listOf(16)),
        ChapterGroup("سلطات الأقاليم", (17..20).toList()),
        ChapterGroup("الأحكام الختامية والانتقالية", listOf(21, 22)),
    )

private fun rangeText(items: List<Article>): String {
    if (items.isEmpty()) return ""
    if (items.size == 1) return "المادة ${digits(items.first().number)}"
    return "المواد من ${digits(items.first().number)} إلى ${digits(items.last().number)}"
}

@Composable
private fun SectionCard(title: String, detail: String, index: Int?, onClick: () -> Unit) {
    BlueCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 76.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (index != null) NumberChip(index) else IconChip(IconBook)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                )
            }
            Chevron()
        }
    }
}

@Composable
fun LawScreen(
    meta: LawMeta,
    state: LawState,
    jaafariState: LawState?,
    onBack: () -> Unit,
    onOpenSection: (String, Int) -> Unit,
    onOpenArticle: (String, Int) -> Unit,
    onOpenJaafari: () -> Unit,
    onOpenChapter: (String, Int) -> Unit = { _, _ -> },
) {
    val law = (state as? LawState.Loaded)?.law
    Column(Modifier.fillMaxSize()) {
        BlueHeader(
            meta.displayName,
            law?.let { "${it.numberYearLine}  ·  ${countText(it.articleCount)}" },
            onBack = onBack,
        )
        if (law == null) {
            EmptyMessage(
                "تعذّر تحميل النص",
                "لم تفتح نسخة هذا القانون. راجع بيانات التطبيق.",
                Modifier.padding(16.dp),
            )
            return@Column
        }
        var query by rememberSaveable(law.id) { mutableStateOf("") }
        val results = resultsFor(query, remember(law.id) { listOf(law) })
        SearchField(
            query,
            { query = it },
            "ابحث في هذا القانون",
            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp),
        )
        key(query) {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = listPadding,
                verticalArrangement = cardGap,
            ) {
                if (law.isIncomplete) item { EmptyMessage("نص غير مكتمل", law.incompleteWarning) }
                if (query.isNotBlank()) {
                    hits(results, false) { onOpenArticle(law.id, it.flat.position) }
                } else {
                    if (law.id == "personal-status" && jaafariState != null)
                        item("jaafari") {
                            val count = (jaafariState as? LawState.Loaded)?.law?.articleCount
                            SectionCard(
                                "المدونة الجعفرية",
                                if (count != null) "ملحق مستقل بشروط تطبيقه  ·  ${countText(count)}"
                                else "تعذّر تحميل الملحق",
                                null,
                                onOpenJaafari,
                            )
                        }
                    if (law.id == "constitution") {
                        itemsIndexed(constitutionChapters, key = { i, _ -> i }) { i, chapter ->
                            val articles =
                                chapter.sectionIndices.flatMap {
                                    law.sections.getOrNull(it)?.articles.orEmpty()
                                }
                            SectionCard(chapter.title, rangeText(articles), i + 1) {
                                onOpenChapter(law.id, i)
                            }
                        }
                    } else {
                        itemsIndexed(law.sections, key = { i, _ -> i }) { i, sec ->
                            SectionCard(sec.title, rangeText(sec.articles), i + 1) {
                                onOpenSection(law.id, i)
                            }
                        }
                    }
                    item { SourceCard(law) }
                    // The older app ignored these parts of the same document.
                    if (law.preamble.isNotBlank())
                        documentPart(
                            if (law.id == "constitution") "الديباجة" else "المقدمة",
                            law.preamble,
                        )
                    if (law.closingText.isNotBlank())
                        documentPart("خاتمة النص والهوامش الملحقة", law.closingText)
                }
            }
        }
    }
}

private fun LazyListScope.documentPart(label: String, content: String) {
    item { Text(label, style = MaterialTheme.typography.titleMedium, color = Palette.Primary) }
    items(content.split('\n').filter { it.isNotBlank() }) { line ->
        Text(
            line,
            fontFamily = NaskhArabic,
            fontSize = 19.sp,
            lineHeight = 32.sp,
            color = Palette.Text,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun ChapterScreen(
    law: Law,
    chapterIndex: Int,
    onBack: () -> Unit,
    onOpenSection: (Int) -> Unit,
    onOpenArticle: (Int) -> Unit,
) {
    val chapter = constitutionChapters.getOrNull(chapterIndex)
    Column(Modifier.fillMaxSize()) {
        BlueHeader(chapter?.title ?: "أبواب الدستور", law.title, onBack)
        if (chapter == null) {
            EmptyMessage("الباب غير موجود", "تعذّر العثور على هذا الباب.", Modifier.padding(16.dp))
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = listPadding,
            verticalArrangement = cardGap,
        ) {
            if (chapter.sectionIndices.size == 1) {
                sectionArticles(law, chapter.sectionIndices.first(), onOpenArticle)
            } else
                itemsIndexed(chapter.sectionIndices) { i, index ->
                    law.sections.getOrNull(index)?.let {
                        SectionCard(it.title, rangeText(it.articles), i + 1) {
                            onOpenSection(index)
                        }
                    }
                }
        }
    }
}

private fun LazyListScope.sectionArticles(
    law: Law,
    sectionIndex: Int,
    onOpenArticle: (Int) -> Unit,
) {
    val list = law.allArticles.filter { it.sectionIndex == sectionIndex }
    if (list.isEmpty()) item { EmptyMessage("القسم غير موجود", "تعذّر العثور على نصوص هذا القسم.") }
    items(list, key = { it.position }) { flat ->
        ArticleRow(flat, false) { onOpenArticle(flat.position) }
    }
}

@Composable
fun SectionScreen(law: Law, sectionIndex: Int, onBack: () -> Unit, onOpenArticle: (Int) -> Unit) {
    val title = law.sections.getOrNull(sectionIndex)?.title
    Column(Modifier.fillMaxSize()) {
        BlueHeader(law.title, "مواد القسم", onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = listPadding,
            verticalArrangement = cardGap,
        ) {
            if (title != null)
                item {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.Primary,
                    )
                }
            sectionArticles(law, sectionIndex, onOpenArticle)
        }
    }
}

@Composable
private fun ArticleRow(
    flat: FlatArticle,
    showSection: Boolean,
    lawTitle: String? = null,
    onClick: () -> Unit,
) {
    BlueCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "المادة ${digits(flat.article.number)}" + (lawTitle?.let { "  ·  $it" } ?: ""),
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.Primary,
                )
                if (showSection)
                    Text(
                        flat.sectionTitle,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = Palette.TextSecondary,
                    )
                if (flat.article.status != "سارية") StatusBadge(flat.article.status)
                if (flat.article.status != "ملغاة")
                    Text(
                        flat.article.text,
                        fontFamily = NaskhArabic,
                        fontSize = 18.sp,
                        lineHeight = 28.sp,
                        color = Palette.Text,
                        maxLines = if (showSection) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
            }
            Chevron()
        }
    }
}

@Composable
fun ArticleScreen(
    law: Law,
    position: Int,
    onBack: () -> Unit,
    onNavigate: (Int) -> Unit,
    onDiscuss: (String, Int) -> Unit,
) {
    val flat = law.articleAt(position)
    Column(Modifier.fillMaxSize()) {
        BlueHeader(law.title, law.numberYearLine, onBack)
        if (flat == null) {
            EmptyMessage(
                "المادة غير موجودة",
                "تعذّر العثور على المادة المطلوبة.",
                Modifier.padding(16.dp),
            )
            return@Column
        }
        val article = flat.article
        val (prev, next) = law.neighbors(position)
        val clipboard = LocalClipboardManager.current
        var copied by remember(position) { mutableStateOf(false) }
        LaunchedEffect(copied) {
            if (copied) {
                delay(1800)
                copied = false
            }
        }
        key(law.id, position) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = listPadding,
                verticalArrangement = cardGap,
            ) {
                item {
                    Text(
                        flat.sectionTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp),
                    )
                }
                item {
                    BlueCard(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 19.dp),
                            verticalArrangement = Arrangement.spacedBy(13.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "المادة ${digits(article.number)}",
                                    fontFamily = KufiArabic,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp,
                                    lineHeight = 32.sp,
                                    color = Palette.PrimaryDark,
                                    modifier = Modifier.weight(1f),
                                )
                                if (LocalDensity.current.fontScale <= 1.15f)
                                    StatusBadge(article.status)
                            }
                            if (LocalDensity.current.fontScale > 1.15f) StatusBadge(article.status)
                            HorizontalDivider(color = Palette.BorderSoft)
                            if (law.isIncomplete)
                                Text(
                                    law.incompleteWarning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.Red,
                                )
                            if (article.status == "ملغاة")
                                Text(
                                    "هذه المادة ملغاة. يُرجع إلى هامش الإلغاء.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Palette.Red,
                                )
                            if (article.reviewNote.isNotEmpty())
                                ReviewText(article.reviewNote, article.needsReview)
                            if (article.status != "ملغاة" || article.text.length > 14)
                                SelectionContainer {
                                    Text(
                                        article.text,
                                        fontFamily = NaskhArabic,
                                        fontSize = 21.sp,
                                        lineHeight = 37.sp,
                                        color = Palette.Text,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ActionPill(
                                    if (copied) "تم النسخ" else "نسخ النص",
                                    Modifier.weight(1f),
                                ) {
                                    clipboard.setText(AnnotatedString(law.articleCopy(article)))
                                    copied = true
                                }
                                ActionPill("ناقش المادة", Modifier.weight(1f), filled = true) {
                                    onDiscuss(law.id, position)
                                }
                            }
                        }
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ActionPill(
                            prev?.let { "السابقة  ·  ${digits(it.article.number)}" } ?: "السابقة",
                            Modifier.weight(1f),
                            enabled = prev != null,
                        ) {
                            prev?.let { onNavigate(it.position) }
                        }
                        ActionPill(
                            next?.let { "التالية  ·  ${digits(it.article.number)}" } ?: "التالية",
                            Modifier.weight(1f),
                            enabled = next != null,
                        ) {
                            next?.let { onNavigate(it.position) }
                        }
                    }
                }
                if (article.footnotes.isNotBlank()) {
                    item {
                        Text(
                            "الهوامش والتعديلات",
                            style = MaterialTheme.typography.titleMedium,
                            color = Palette.Primary,
                            modifier = Modifier.padding(top = 7.dp),
                        )
                    }
                    items(article.footnotes.lines().filter { it.isNotBlank() }) { part ->
                        Text(
                            part,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 27.sp,
                            color = Palette.TextSecondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                item { SourceCard(law) }
            }
        }
    }
}

@Composable
fun ReviewText(message: String, warning: Boolean) {
    Text(
        message,
        style = MaterialTheme.typography.bodySmall,
        color = if (warning) Palette.Amber else Palette.TextSecondary,
        modifier =
            Modifier.fillMaxWidth()
                .background(
                    if (warning) Palette.AmberBg else Palette.QuoteBg,
                    RoundedCornerShape(11.dp),
                )
                .padding(12.dp),
    )
}

@Composable
fun ActionPill(
    label: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val bg =
        when {
            !enabled -> Palette.QuoteBg
            filled -> Palette.Primary
            else -> Color.White
        }
    val fg =
        when {
            !enabled -> Palette.TextSecondary
            filled -> Color.White
            else -> Palette.Primary
        }
    Box(
        modifier
            .fillMaxHeight()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, if (filled && enabled) Palette.Primary else Palette.BorderSoft, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = fg,
            fontFamily = SansArabic,
            fontWeight = FontWeight.Bold,
            fontSize = 13.5.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center,
        )
    }
}
