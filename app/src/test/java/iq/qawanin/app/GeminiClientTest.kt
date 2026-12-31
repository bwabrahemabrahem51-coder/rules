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
