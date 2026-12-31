package iq.qawanin.app

import iq.qawanin.app.assistant.GeminiClient
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GeminiClientTest {

    @Test
    fun formatErrorAcceptsCurrentAndLegacyGeminiKeyShapes() {
        assertNull(GeminiClient.formatError("AQ." + "a".repeat(40)))
        assertNull(GeminiClient.formatError("AIza" + "b".repeat(35)))
    }

    @Test
    fun formatErrorRejectsSpacesAndUnexpectedSymbols() {
        assertNotNull(GeminiClient.formatError("AQ." + "a".repeat(20) + " " + "b".repeat(20)))
        assertNotNull(GeminiClient.formatError("AQ." + "a".repeat(40) + "!"))
    }
}

class GeminiErrorTest {

    @org.junit.Test
    fun friendlyErrorNamesTheRealCause() {
        org.junit.Assert.assertTrue(
            GeminiClient.friendlyError(403, "Your API key was reported as leaked")
                .contains("انكشف")
        )
        org.junit.Assert.assertTrue(
            GeminiClient.friendlyError(403, "The Gemini API free tier is not available for this project")
                .contains("المجاني")
        )
        org.junit.Assert.assertTrue(
            GeminiClient.friendlyError(400, "API_KEY_INVALID").contains("غير مقبول")
        )
    }
}
