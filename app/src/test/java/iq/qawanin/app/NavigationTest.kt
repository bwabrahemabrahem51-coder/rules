package iq.qawanin.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForText(label: String) {
        compose.waitUntil(15000) {
            compose.onAllNodesWithText(label, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun openSearchReadReturnAndRestore() =
        with(compose) {
            waitForText("٣١٦٢ مادة")
            onNodeWithContentDescription("البحث الشامل").performClick()
            onNode(hasSetTextAction()).performTextInput("المادة ٤٤٦ من قانون العقوبات")
            val item = "المادة ٤٤٦  ·  قانون العقوبات"
            waitForText(item)
            onNodeWithText(item).performClick()
            waitForText("نسخ النص")
            activityRule.scenario.recreate()
            waitForText("نسخ النص")
            onNodeWithContentDescription("رجوع").performClick()
            waitForText(item)
            onNodeWithContentDescription("رجوع").performClick()
            waitForText("٣١٦٢ مادة")
        }
}
