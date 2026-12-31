package iq.qawanin.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import iq.qawanin.app.data.Law

val HeaderBrush = Brush.horizontalGradient(listOf(Palette.PrimaryLight, Palette.PrimaryDark))

fun digits(value: Int): String =
    value.toString().map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")

fun countText(count: Int) =
    when {
        count == 1 -> "مادة واحدة"
        count == 2 -> "مادتان"
        count % 100 in 3..10 -> "${digits(count)} مواد"
        else -> "${digits(count)} مادة"
    }

@Composable
fun BlueHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    titleSize: Int = 19,
    subtitleSize: Float = 13.5f,
) {
    Row(
        Modifier.fillMaxWidth()
            .background(HeaderBrush)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) CircleIconButton(IconBack, "رجوع", onBack)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontFamily = KufiArabic,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = titleSize.sp,
                lineHeight = (titleSize * 1.55f).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = subtitleSize.sp,
                    lineHeight = (subtitleSize * 1.6f).sp,
                    color = Color(0xFFD6E5EC),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun CircleIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(.1f))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(23.dp))
    }
}

@Composable
fun BottomBar(assistantSelected: Boolean, onHome: () -> Unit, onAssistant: () -> Unit) {
    Column(Modifier.background(Color.White)) {
        HorizontalDivider(color = Palette.BorderSoft)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BottomTab(IconHome, "الرئيسية", !assistantSelected, Modifier.weight(1f), onHome)
            BottomTab(IconSpark, "المساعد", assistantSelected, Modifier.weight(1f), onAssistant)
        }
    }
}

@Composable
private fun BottomTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val ink = if (selected) Palette.Primary else Palette.TextSecondary
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Palette.ChipBg else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(9.dp))
        Text(label, color = ink, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    height: Int = 55,
    cornerRadius: Int = 17,
) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(cornerRadius.dp)
    fun submit() {
        focus.clearFocus()
        onSearch?.invoke()
    }
    BasicTextField(
        value = value,
        onValueChange = { onValueChange(it.take(500)) },
        singleLine = true,
        textStyle =
            TextStyle(
                fontFamily = SansArabic,
                fontSize = 16.sp,
                lineHeight = 25.sp,
                color = Palette.Text,
                textDirection = TextDirection.ContentOrRtl,
            ),
        cursorBrush = SolidColor(Palette.Primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submit() }),
        modifier =
            modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .clip(shape)
                .background(Color.White)
                .border(
                    if (focused) 1.5.dp else 1.dp,
                    if (focused) Palette.Primary else Palette.BorderSoft,
                    shape,
                )
                .semantics { contentDescription = placeholder },
        decorationBox = { field ->
            Row(
                Modifier.heightIn(min = height.dp).padding(start = 15.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(IconSearch, null, tint = Palette.Primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f).padding(vertical = 5.dp)) {
                    if (value.isEmpty())
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                        )
                    field()
                }
                if (onSearch != null)
                    Box(
                        Modifier.size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { submit() }
                            .padding(3.dp)
                            .background(Palette.Primary, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            IconArrowLeft,
                            "البحث الشامل",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
            }
        },
    )
}

@Composable
fun BlueCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderWidth: Float = 1f,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val tap =
        if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Box(
        modifier
            .clip(shape)
            .background(Color.White)
            .border(borderWidth.coerceAtMost(1f).dp, Palette.BorderSoft, shape)
            .then(tap)
    ) {
        content()
    }
}

@Composable
fun IconChip(icon: ImageVector, color: Color = Palette.Primary) {
    Box(
        Modifier.size(47.dp).background(color.copy(.095f), RoundedCornerShape(15.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(27.dp))
    }
}

@Composable
fun NumberChip(number: Int) {
    Box(
        Modifier.widthIn(min = 45.dp)
            .heightIn(min = 45.dp)
            .background(Palette.ChipBg, RoundedCornerShape(14.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            digits(number),
            color = Palette.Primary,
            fontFamily = SansArabic,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            lineHeight = 26.sp,
        )
    }
}

@Composable
fun StatusBadge(status: String) {
    if (status.isBlank()) return
    val (bg, ink) =
        when (status) {
            "ملغاة" -> Color(0xFFFCEDEE) to Palette.Red
            "سارية" -> Palette.ChipBg to Palette.Primary
            else -> Palette.AmberBg to Palette.Amber
        }
    val label =
        when (status) {
            "ملغاة" -> "مادة ملغاة"
            "سارية" -> "سارية بحسب المصدر"
            else -> status
        }
    Text(
        label,
        style = MaterialTheme.typography.bodySmall,
        color = ink,
        fontWeight = FontWeight.SemiBold,
        modifier =
            Modifier.background(bg, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun SourceCard(law: Law, modifier: Modifier = Modifier) {
    BlueCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(IconBook, null, tint = Palette.Primary, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "مصدر النص",
                    color = Palette.Primary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            listOf(
                    law.sourceName,
                    law.gazette,
                    law.amendmentsNote,
                    if (law.retrievedAt.isBlank()) "" else "تاريخ جمع النص  ${law.retrievedAt}",
                    law.incompleteWarning,
                )
                .filter(String::isNotBlank)
                .forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
            listOf(
                    "قاعدة التشريعات العراقية" to law.officialUrl,
                    "النسخة المنقولة" to law.sourceUrl,
                )
                .filter { it.second.startsWith("https://") }
                .forEach { (label, url) ->
                    HorizontalDivider(color = Palette.BorderSoft)
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Text,
                        fontWeight = FontWeight.SemiBold,
                    )
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            url,
                            style =
                                MaterialTheme.typography.bodySmall.copy(
                                    textDirection = TextDirection.Ltr
                                ),
                            fontSize = 12.sp,
                            color = Palette.Primary,
                        )
                    }
                }
        }
    }
}

@Composable
fun EmptyMessage(title: String, body: String, modifier: Modifier = Modifier) {
    BlueCard(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconChip(IconScales)
            Spacer(Modifier.height(12.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = Palette.Text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
