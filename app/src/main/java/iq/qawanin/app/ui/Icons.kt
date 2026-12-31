package iq.qawanin.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * أيقونات خطية مرسومة (Vector/Canvas) بنفس روح المعاينة المعتمدة — لا إيموجي. كلها على شبكة 24×24
 * وبحدّ 1.7.
 */
private fun lineIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

private fun ImageVector.Builder.strokePath(
    pathData: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
) {
    path(
        fill = null,
        stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = pathData,
    )
}

/** ميزان العدالة. */
val IconScales: ImageVector =
    lineIcon("scales") {
        strokePath {
            moveTo(12f, 3f)
            lineTo(12f, 21f)
            moveTo(8f, 21f)
            lineTo(16f, 21f)
            moveTo(5f, 5f)
            lineTo(19f, 5f)
            moveTo(5f, 5f)
            lineTo(2.8f, 10f)
            arcTo(3.4f, 3.4f, 0f, false, false, 7.2f, 10f)
            close()
            moveTo(19f, 5f)
            lineTo(16.8f, 10f)
            arcTo(3.4f, 3.4f, 0f, false, false, 21.2f, 10f)
            close()
        }
        strokePath {
            moveTo(13f, 3f)
            arcTo(1f, 1f, 0f, true, true, 11f, 3f)
            arcTo(1f, 1f, 0f, true, true, 13f, 3f)
        }
    }

val IconSearch: ImageVector =
    lineIcon("search") {
        strokePath {
            moveTo(18f, 11f)
            arcTo(7f, 7f, 0f, true, true, 4f, 11f)
            arcTo(7f, 7f, 0f, true, true, 18f, 11f)
            moveTo(20f, 20f)
            lineTo(16.2f, 16.2f)
        }
    }

val IconHome: ImageVector =
    lineIcon("home") {
        strokePath {
            moveTo(4f, 11f)
            lineTo(12f, 4f)
            lineTo(20f, 11f)
            moveTo(6f, 9.5f)
            lineTo(6f, 20f)
            lineTo(18f, 20f)
            lineTo(18f, 9.5f)
        }
    }

val IconSpark: ImageVector =
    lineIcon("spark") {
        strokePath {
            moveTo(12f, 4f)
            lineTo(13.7f, 8.3f)
            lineTo(18f, 10f)
            lineTo(13.7f, 11.7f)
            lineTo(12f, 16f)
            lineTo(10.3f, 11.7f)
            lineTo(6f, 10f)
            lineTo(10.3f, 8.3f)
            close()
            moveTo(18.5f, 15.5f)
            lineTo(19.3f, 17.5f)
            lineTo(21.3f, 18.3f)
            lineTo(19.3f, 19.1f)
            lineTo(18.5f, 21.1f)
            lineTo(17.7f, 19.1f)
            lineTo(15.7f, 18.3f)
            lineTo(17.7f, 17.5f)
            close()
        }
    }

/** سهم تقدم (في RTL يشير لليسار). */
val IconChevron: ImageVector =
    lineIcon("chevron") {
        strokePath {
            moveTo(14.5f, 5.5f)
            lineTo(8f, 12f)
            lineTo(14.5f, 18.5f)
        }
    }

/** سهم رجوع (في RTL يشير لليمين). */
val IconBack: ImageVector =
    lineIcon("back") {
        strokePath {
            moveTo(9.5f, 5.5f)
            lineTo(16f, 12f)
            lineTo(9.5f, 18.5f)
        }
    }

val IconSend: ImageVector =
    lineIcon("send") {
        strokePath {
            moveTo(20.5f, 3.5f)
            lineTo(11f, 13f)
            moveTo(20.5f, 3.5f)
            lineTo(14f, 20.5f)
            lineTo(11f, 13f)
            lineTo(3.5f, 10f)
            close()
        }
    }

val IconBook: ImageVector =
    lineIcon("book") {
        strokePath {
            moveTo(5f, 4f)
            arcTo(1f, 1f, 0f, false, true, 6f, 3f)
            lineTo(19f, 3f)
            lineTo(19f, 19f)
            lineTo(6f, 19f)
            arcTo(1f, 1f, 0f, false, false, 5f, 20f)
            close()
            moveTo(5f, 19f)
            arcTo(1f, 1f, 0f, false, true, 6f, 18f)
            lineTo(19f, 18f)
            lineTo(19f, 21f)
            lineTo(6f, 21f)
            arcTo(1f, 1f, 0f, false, true, 5f, 20f)
        }
    }

val IconColumns: ImageVector =
    lineIcon("columns") {
        strokePath {
            moveTo(3f, 21f)
            lineTo(21f, 21f)
            moveTo(5f, 21f)
            lineTo(5f, 10f)
            moveTo(9.7f, 21f)
            lineTo(9.7f, 10f)
            moveTo(14.3f, 21f)
            lineTo(14.3f, 10f)
            moveTo(19f, 21f)
            lineTo(19f, 10f)
            moveTo(2.5f, 10f)
            lineTo(12f, 3f)
            lineTo(21.5f, 10f)
            close()
        }
    }

val IconDocument: ImageVector =
    lineIcon("document") {
        strokePath {
            moveTo(7f, 3f)
            lineTo(14f, 3f)
            lineTo(18f, 7f)
            lineTo(18f, 21f)
            lineTo(7f, 21f)
            close()
            moveTo(14f, 3f)
            lineTo(14f, 7f)
            lineTo(18f, 7f)
            moveTo(10f, 12f)
            lineTo(15f, 12f)
            moveTo(10f, 16f)
            lineTo(15f, 16f)
        }
    }

val IconGavel: ImageVector =
    lineIcon("gavel") {
        strokePath {
            moveTo(13.5f, 4.5f)
            lineTo(19.5f, 10.5f)
            moveTo(11f, 7f)
            lineTo(17f, 13f)
            moveTo(9.5f, 8.5f)
            lineTo(4f, 14f)
            lineTo(10f, 20f)
            lineTo(15.5f, 14.5f)
            moveTo(14f, 3f)
            lineTo(21f, 10f)
        }
    }

val IconPeople: ImageVector =
    lineIcon("people") {
        strokePath {
            moveTo(12.2f, 8f)
            arcTo(3.2f, 3.2f, 0f, true, true, 5.8f, 8f)
            arcTo(3.2f, 3.2f, 0f, true, true, 12.2f, 8f)
            moveTo(3.5f, 20f)
            curveTo(4.1f, 16.8f, 6.3f, 15f, 9f, 15f)
            curveTo(11.7f, 15f, 13.9f, 16.8f, 14.5f, 20f)
            moveTo(16f, 5.4f)
            arcTo(3.2f, 3.2f, 0f, false, true, 16f, 11.3f)
            moveTo(17.8f, 15.4f)
            curveTo(19.4f, 16.1f, 20.4f, 17.8f, 20.7f, 20f)
        }
    }

val IconCopy: ImageVector =
    lineIcon("copy") {
        strokePath {
            moveTo(9f, 9f)
            lineTo(20f, 9f)
            lineTo(20f, 20f)
            lineTo(9f, 20f)
            close()
            moveTo(5f, 15f)
            lineTo(4f, 15f)
            lineTo(4f, 4f)
            lineTo(15f, 4f)
            lineTo(15f, 5f)
        }
    }

val IconSettings: ImageVector =
    lineIcon("settings") {
        strokePath {
            moveTo(15f, 12f)
            arcTo(3f, 3f, 0f, true, true, 9f, 12f)
            arcTo(3f, 3f, 0f, true, true, 15f, 12f)
            moveTo(12f, 2.5f)
            lineTo(12f, 5f)
            moveTo(12f, 19f)
            lineTo(12f, 21.5f)
            moveTo(2.5f, 12f)
            lineTo(5f, 12f)
            moveTo(19f, 12f)
            lineTo(21.5f, 12f)
            moveTo(5.3f, 5.3f)
            lineTo(7f, 7f)
            moveTo(17f, 17f)
            lineTo(18.7f, 18.7f)
            moveTo(18.7f, 5.3f)
            lineTo(17f, 7f)
            moveTo(7f, 17f)
            lineTo(5.3f, 18.7f)
        }
    }

/** مفتاح — مدخل إعداد مفتاح Gemini. */
val IconKey: ImageVector =
    lineIcon("key") {
        strokePath {
            // حلقة المفتاح يساراً وجسم أفقي بسنّين نازلين — يُقرأ مفتاحاً فوراً
            moveTo(11f, 12f)
            arcTo(4f, 4f, 0f, true, true, 3f, 12f)
            arcTo(4f, 4f, 0f, true, true, 11f, 12f)
            moveTo(11f, 12f)
            lineTo(21f, 12f)
            moveTo(17f, 12f)
            lineTo(17f, 16.5f)
            moveTo(20.5f, 12f)
            lineTo(20.5f, 17.5f)
        }
    }

val IconEye: ImageVector =
    lineIcon("eye") {
        strokePath {
            moveTo(2.5f, 12f)
            curveTo(5.5f, 6.5f, 9f, 4.5f, 12f, 4.5f)
            curveTo(15f, 4.5f, 18.5f, 6.5f, 21.5f, 12f)
            curveTo(18.5f, 17.5f, 15f, 19.5f, 12f, 19.5f)
            curveTo(9f, 19.5f, 5.5f, 17.5f, 2.5f, 12f)
            close()
            moveTo(15f, 12f)
            arcTo(3f, 3f, 0f, true, true, 9f, 12f)
            arcTo(3f, 3f, 0f, true, true, 15f, 12f)
        }
    }

val IconEyeOff: ImageVector =
    lineIcon("eye-off") {
        strokePath {
            moveTo(4f, 4f)
            lineTo(20f, 20f)
            moveTo(9.9f, 5.2f)
            curveTo(10.6f, 5f, 11.3f, 4.8f, 12f, 4.8f)
            curveTo(15f, 4.8f, 18.5f, 6.8f, 21.5f, 12f)
            curveTo(20f, 14.7f, 18.2f, 16.8f, 16.2f, 18.2f)
            moveTo(6.6f, 6.9f)
            curveTo(5f, 8.2f, 3.6f, 10f, 2.5f, 12f)
            curveTo(5.5f, 17.2f, 9f, 19.2f, 12f, 19.2f)
            curveTo(12.9f, 19.2f, 13.7f, 19f, 14.5f, 18.7f)
        }
    }

val IconPaste: ImageVector =
    lineIcon("paste") {
        strokePath {
            moveTo(8f, 4f)
            lineTo(16f, 4f)
            lineTo(16f, 7f)
            lineTo(8f, 7f)
            close()
            moveTo(8f, 5.5f)
            lineTo(6f, 5.5f)
            lineTo(6f, 20f)
            lineTo(18f, 20f)
            lineTo(18f, 5.5f)
            lineTo(16f, 5.5f)
            moveTo(9.5f, 12f)
            lineTo(14.5f, 12f)
            moveTo(9.5f, 15.5f)
            lineTo(14.5f, 15.5f)
        }
    }

val IconCheck: ImageVector =
    lineIcon("check") {
        strokePath {
            moveTo(4.5f, 12.5f)
            lineTo(9.5f, 17.5f)
            lineTo(19.5f, 6.5f)
        }
    }

val IconExternal: ImageVector =
    lineIcon("external") {
        strokePath {
            moveTo(14f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 10f)
            moveTo(20f, 4f)
            lineTo(11f, 13f)
            moveTo(19f, 14f)
            lineTo(19f, 20f)
            lineTo(5f, 20f)
            lineTo(5f, 6f)
            lineTo(11f, 6f)
        }
    }

/** خط أفق مبنى المحكمة في رأس الفهرس. جميع الأبعاد نسبة إلى عرض الرسم. */
@Composable
fun CourtFacade(modifier: Modifier) {
    Canvas(modifier) {
        val scale = size.width / 152f
        val ink = Palette.Gold.copy(alpha = 0.82f)
        val fine = Palette.Gold.copy(alpha = .45f)
        fun line(x: Float, y: Float, x2: Float, y2: Float, thin: Boolean = false) {
            drawLine(
                if (thin) fine else ink,
                Offset(x * scale, y * scale),
                Offset(x2 * scale, y2 * scale),
                (if (thin) .7f else 1.25f) * scale,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(Palette.Gold.copy(alpha = .065f), 46f * scale, Offset(76f * scale, 61f * scale))
        drawArc(
            fine,
            197f,
            146f,
            false,
            Offset(23f * scale, 8f * scale),
            androidx.compose.ui.geometry.Size(106f * scale, 106f * scale),
            style = Stroke(.7f * scale),
        )
        for (i in 0..14) {
            val a = (202.0 + i * 9.75) * Math.PI / 180.0
            val dx = kotlin.math.cos(a).toFloat()
            val dy = kotlin.math.sin(a).toFloat()
            val r = if (i % 2 == 0) 60 else 57
            line(76 + dx * 56, 61 + dy * 56, 76 + dx * r, 61 + dy * r, true)
        }
        line(17f, 50f, 76f, 21f)
        line(76f, 21f, 135f, 50f)
        line(19f, 51f, 133f, 51f)
        line(32f, 47f, 76f, 26f, true)
        line(76f, 26f, 120f, 47f, true)
        line(32f, 47f, 120f, 47f, true)
        drawCircle(ink, 4f * scale, Offset(76f * scale, 38f * scale), style = Stroke(scale))
        line(23f, 55f, 129f, 55f)
        repeat(6) { i ->
            val x = 26f + i * 20f
            line(x - 5, 58f, x + 5, 58f)
            line(x - 3.3f, 61f, x - 3.3f, 92f)
            line(x, 61f, x, 92f, true)
            line(x + 3.3f, 61f, x + 3.3f, 92f)
            line(x - 5, 95f, x + 5, 95f)
        }
        line(18f, 98f, 134f, 98f)
        line(13f, 102f, 139f, 102f)
        line(6f, 106f, 146f, 106f, true)
    }
}

val IconArrowLeft =
    lineIcon("arrowLeft") {
        strokePath {
            moveTo(20f, 12f)
            lineTo(4f, 12f)
            moveTo(11f, 5f)
            lineTo(4f, 12f)
            lineTo(11f, 19f)
        }
    }
