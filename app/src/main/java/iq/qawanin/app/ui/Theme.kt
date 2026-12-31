package iq.qawanin.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import iq.qawanin.app.R

object Palette {
    val Primary = Color(0xFF09665F)
    val PrimaryDark = Color(0xFF102A40)
    val PrimaryLight = Color(0xFF19465B)
    val Border = Color(0xFF346974)
    val BorderSoft = Color(0xFFDCE4E4)
    val ChipBg = Color(0xFFE3F2EE)
    val QuoteBg = Color(0xFFF5F8F7)
    val Background = Color(0xFFF4F6F6)
    val Card = Color.White
    val Text = Color(0xFF152D41)
    val TextSecondary = Color(0xFF516579)
    val Red = Color(0xFFAB3235)
    val Gold = Color(0xFFEED1A1)
    val Amber = Color(0xFF855310)
    val AmberBg = Color(0xFFFFF4DD)
}

val SansArabic =
    FontFamily(
        Font(R.font.noto_sans_arabic_regular, FontWeight.Normal),
        Font(R.font.noto_sans_arabic_medium, FontWeight.Medium),
        Font(R.font.noto_sans_arabic_semibold, FontWeight.SemiBold),
        Font(R.font.noto_sans_arabic_bold, FontWeight.Bold),
    )

val KufiArabic = FontFamily(Font(R.font.noto_kufi_arabic_bold, FontWeight.Bold))

/** نص المادة بخط نسخي بحجم وسط ~18sp كما في المعاينة المعتمدة. */
val NaskhArabic =
    FontFamily(
        Font(R.font.noto_naskh_arabic_regular, FontWeight.Normal),
        Font(R.font.noto_naskh_arabic_semibold, FontWeight.SemiBold),
        Font(R.font.noto_naskh_arabic_bold, FontWeight.Bold),
    )

@Composable
fun QawaninTheme(content: @Composable () -> Unit) {
    val colors =
        lightColorScheme(
            primary = Palette.Primary,
            onPrimary = Color.White,
            background = Palette.Background,
            onBackground = Palette.Text,
            surface = Palette.Card,
            onSurface = Palette.Text,
            error = Palette.Red,
        )
    val typography =
        Typography(
            headlineMedium =
                TextStyle(
                    fontFamily = KufiArabic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 25.sp,
                    lineHeight = 34.sp,
                ),
            titleLarge =
                TextStyle(
                    fontFamily = KufiArabic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    lineHeight = 28.sp,
                ),
            titleMedium =
                TextStyle(
                    fontFamily = SansArabic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    lineHeight = 25.sp,
                ),
            bodyLarge = TextStyle(fontFamily = SansArabic, fontSize = 16.sp, lineHeight = 26.sp),
            bodyMedium = TextStyle(fontFamily = SansArabic, fontSize = 15.sp, lineHeight = 24.sp),
            bodySmall = TextStyle(fontFamily = SansArabic, fontSize = 13.sp, lineHeight = 21.sp),
            labelLarge =
                TextStyle(
                    fontFamily = SansArabic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                ),
        )
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
